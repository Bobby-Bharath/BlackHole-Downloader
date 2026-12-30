package com.project.download.core.network

import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight shared token-bucket rate limiter for global download speed capping.
 * Setting limitBytesPerSec <= 0 disables throttling completely (zero overhead!).
 */
object BandwidthLimiter {
    private val limitBytesPerSec = AtomicLong(0L)
    private val windowStartMs = AtomicLong(System.currentTimeMillis())
    private val bytesInWindow = AtomicLong(0L)

    fun setGlobalDownloadLimit(bytesPerSec: Long) {
        limitBytesPerSec.set(bytesPerSec.coerceAtLeast(0L))
        bytesInWindow.set(0L)
        windowStartMs.set(System.currentTimeMillis())
    }

    fun getGlobalDownloadLimit(): Long = limitBytesPerSec.get()

    suspend fun acquire(bytes: Int) {
        val limit = limitBytesPerSec.get()
        if (limit <= 0L || bytes <= 0) return

        val now = System.currentTimeMillis()
        val elapsed = now - windowStartMs.get()
        if (elapsed >= 1000L) {
            windowStartMs.set(now)
            bytesInWindow.set(bytes.toLong())
            return
        }
        val used = bytesInWindow.addAndGet(bytes.toLong())
        if (used > limit) {
            val sleepMs = (1000L - elapsed).coerceIn(10L, 500L)
            delay(sleepMs)
        }
    }
}
