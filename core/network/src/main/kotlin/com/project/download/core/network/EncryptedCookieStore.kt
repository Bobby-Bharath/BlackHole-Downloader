package com.project.download.core.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StoredCookie(
    val domain: String,
    val includeSubdomains: Boolean,
    val path: String,
    val secure: Boolean,
    val expiresAt: Long,
    val name: String,
    val value: String,
)

/**
 * Single source of truth for domain cookies, encrypted at rest with Android Keystore AES-256-GCM.
 * Shared seamlessly by both OkHttp (via Cookie header) and yt-dlp (via Netscape cookies.txt export).
 */
class EncryptedCookieStore(context: Context) {

    companion object {
        private const val KEYSTORE_ALIAS = "project_download_cookies_aes"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_LENGTH_BITS = 128
        private const val STORE_FILE_NAME = "cookies.enc"
    }

    private val storeFile = File(context.applicationContext.noBackupFilesDir, STORE_FILE_NAME)
    private val cacheDir = context.applicationContext.cacheDir
    private val lock = Any()

    private val cookies = mutableListOf<StoredCookie>()
    private val _domains = MutableStateFlow<Map<String, Int>>(emptyMap())
    val domains: StateFlow<Map<String, Int>> = _domains.asStateFlow()

    init {
        loadFromDisk()
    }

    fun saveFromCookieManager(url: String, rawCookieHeader: String?): Int {
        if (rawCookieHeader.isNullOrBlank()) return 0
        val host = extractHost(url) ?: return 0
        val rootDomain = host.removePrefix("www.")
        val expires = (System.currentTimeMillis() / 1000L) + 30L * 24L * 3600L // 30 days default

        val parsed = rawCookieHeader.split(';')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isEmpty()) return@mapNotNull null
                StoredCookie(
                    domain = ".$rootDomain",
                    includeSubdomains = true,
                    path = "/",
                    secure = url.startsWith("https://", ignoreCase = true),
                    expiresAt = expires,
                    name = name,
                    value = value,
                )
            }

        if (parsed.isEmpty()) return 0
        synchronized(lock) {
            parsed.forEach { incoming ->
                cookies.removeAll { it.domain.equals(incoming.domain, true) && it.name == incoming.name }
                cookies.add(incoming)
            }
            persistToDisk()
            publishDomains()
        }
        return parsed.size
    }

    /**
     * Imports standard Netscape cookies.txt content (exported from desktop browser extensions).
     */
    fun importNetscapeCookies(content: String): Int {
        val imported = mutableListOf<StoredCookie>()
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val cleaned = if (line.startsWith("#HttpOnly_")) line.removePrefix("#HttpOnly_") else line
            if (cleaned.startsWith("#")) return@forEach
            val parts = cleaned.split('\t')
            if (parts.size < 7) return@forEach
            val domain = parts[0].trim()
            val includeSubdomains = parts[1].trim().equals("TRUE", ignoreCase = true)
            val path = parts[2].trim().ifEmpty { "/" }
            val secure = parts[3].trim().equals("TRUE", ignoreCase = true)
            val expires = parts[4].trim().toLongOrNull() ?: 0L
            val name = parts[5].trim()
            val value = parts[6].trim()
            if (domain.isNotEmpty() && name.isNotEmpty()) {
                imported.add(
                    StoredCookie(
                        domain = domain,
                        includeSubdomains = includeSubdomains,
                        path = path,
                        secure = secure,
                        expiresAt = expires,
                        name = name,
                        value = value,
                    ),
                )
            }
        }
        if (imported.isEmpty()) return 0
        synchronized(lock) {
            imported.forEach { incoming ->
                cookies.removeAll {
                    it.domain.equals(incoming.domain, true) &&
                        it.name == incoming.name &&
                        it.path == incoming.path
                }
                cookies.add(incoming)
            }
            persistToDisk()
            publishDomains()
        }
        return imported.size
    }

    fun getCookieHeaderForUrl(url: String): String? {
        val host = extractHost(url)?.lowercase() ?: return null
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val nowSec = System.currentTimeMillis() / 1000L

        val matched = synchronized(lock) {
            cookies.filter { cookie ->
                if (cookie.expiresAt in 1..nowSec) return@filter false
                if (cookie.secure && !isHttps) return@filter false
                val normalizedDomain = cookie.domain.trimStart('.').lowercase()
                host == normalizedDomain || (cookie.includeSubdomains && host.endsWith(".$normalizedDomain"))
            }
        }
        if (matched.isEmpty()) return null
        return matched.joinToString("; ") { "${it.name}=${it.value}" }
    }

    /**
     * Writes cookies in Netscape format to a private cache file for yt-dlp (`--cookies`).
     * Returns null if no cookies are stored.
     */
    fun exportNetscapeFileOrNull(): File? {
        val snapshot = synchronized(lock) { cookies.toList() }
        if (snapshot.isEmpty()) return null
        val outFile = File(cacheDir, "ytdlp_cookies.txt")
        val content = buildString {
            appendLine("# Netscape HTTP Cookie File")
            snapshot.forEach { c ->
                append(c.domain).append('\t')
                append(if (c.includeSubdomains) "TRUE" else "FALSE").append('\t')
                append(c.path).append('\t')
                append(if (c.secure) "TRUE" else "FALSE").append('\t')
                append(c.expiresAt).append('\t')
                append(c.name).append('\t')
                appendLine(c.value)
            }
        }
        outFile.writeText(content)
        return outFile
    }

    fun clearDomain(domain: String) {
        val normalized = domain.trimStart('.').lowercase()
        synchronized(lock) {
            cookies.removeAll { it.domain.trimStart('.').lowercase() == normalized }
            persistToDisk()
            publishDomains()
        }
    }

    fun clearAll() {
        synchronized(lock) {
            cookies.clear()
            if (storeFile.exists()) storeFile.delete()
            File(cacheDir, "ytdlp_cookies.txt").delete()
            publishDomains()
        }
    }

    private fun publishDomains() {
        _domains.value = cookies
            .groupBy { it.domain.trimStart('.').lowercase() }
            .mapValues { it.value.size }
            .toSortedMap()
    }

    private fun extractHost(url: String): String? =
        runCatching { URI(url).host }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun persistToDisk() {
        runCatching {
            val plain = buildString {
                cookies.forEach { c ->
                    append(c.domain).append('\t')
                    append(c.includeSubdomains).append('\t')
                    append(c.path).append('\t')
                    append(c.secure).append('\t')
                    append(c.expiresAt).append('\t')
                    append(c.name).append('\t')
                    appendLine(c.value)
                }
            }.toByteArray(Charsets.UTF_8)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain)
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            storeFile.writeBytes(Base64.encode(combined, Base64.NO_WRAP))
        }
    }

    private fun loadFromDisk() {
        if (!storeFile.exists()) return
        runCatching {
            val combined = Base64.decode(storeFile.readBytes(), Base64.NO_WRAP)
            if (combined.size <= IV_LENGTH) return
            val iv = combined.copyOfRange(0, IV_LENGTH)
            val encrypted = combined.copyOfRange(IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            val plain = String(cipher.doFinal(encrypted), Charsets.UTF_8)
            synchronized(lock) {
                cookies.clear()
                plain.lineSequence().forEach { line ->
                    val parts = line.split('\t')
                    if (parts.size < 7) return@forEach
                    cookies.add(
                        StoredCookie(
                            domain = parts[0],
                            includeSubdomains = parts[1].toBoolean(),
                            path = parts[2],
                            secure = parts[3].toBoolean(),
                            expiresAt = parts[4].toLongOrNull() ?: 0L,
                            name = parts[5],
                            value = parts[6],
                        ),
                    )
                }
                publishDomains()
            }
        }
    }
}
