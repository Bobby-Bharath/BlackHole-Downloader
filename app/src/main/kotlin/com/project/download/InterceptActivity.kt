package com.project.download

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.project.download.ui.components.DownloadPopupSheet
import com.project.download.ui.theme.AppearanceStore
import com.project.download.ui.theme.ProjectDownloadTheme
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch

/**
 * Translucent overlay Activity (Flux / AB Download Manager style).
 * Opens only a Material 3 bottom sheet directly over the browser and finishes cleanly.
 */
class InterceptActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as ProjectDownloadApp
        val caughtUrl = extractUrlFromIntent(intent)
        if (caughtUrl.isNullOrBlank()) {
            Toast.makeText(this, "No valid download link found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        AppearanceStore.load(this)
        setContent {
            val appearance = AppearanceStore.state.collectAsState().value
            ProjectDownloadTheme(appearance = appearance) {
                val queues = remember { mutableStateOf<List<com.project.download.core.model.DownloadQueue>>(emptyList()) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    app.queueManager.queues.collect { queues.value = it }
                }
                DownloadPopupSheet(
                    initialUrl = caughtUrl,
                    probe = { url, headers -> app.queueManager.probeUrl(url, headers) },
                    fetchYtDlpInfo = { url -> app.queueManager.fetchYtDlpInfo(url) },
                    hasSavedCookies = { url -> app.queueManager.hasSavedCookiesFor(url) },
                    queues = queues.value,
                    onCreateQueue = { name, maxConc, startPaused -> app.queueManager.createQueue(name, maxConc, startPaused) },
                    availableBytes = app.queueManager.availableStorageBytes(),
                    checkDuplicate = { url -> app.queueManager.findDuplicateByUrl(url) != null },
                    onConfirm = { request ->
                        lifecycleScope.launch {
                            app.queueManager.enqueue(request)
                            val label = if (request.startPaused) "Added paused" else "Download started"
                            Toast.makeText(this@InterceptActivity, label, Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                Regex("(https?|magnet):\\S+", RegexOption.IGNORE_CASE).find(text)?.value
            }
            else -> null
        }
    }
}
