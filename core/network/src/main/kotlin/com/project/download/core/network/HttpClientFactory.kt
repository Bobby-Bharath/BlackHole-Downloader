package com.project.download.core.network

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun create(
        connectTimeoutSec: Long = 20,
        readTimeoutSec: Long = 45,
        maxIdleConnections: Int = 32,
        maxRequests: Int = 64,
        maxRequestsPerHost: Int = 32,
    ): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            this.maxRequests = maxRequests
            this.maxRequestsPerHost = maxRequestsPerHost
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS) // Never kill large ongoing downloads
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectionPool(ConnectionPool(maxIdleConnections, 5, TimeUnit.MINUTES))
            .build()
    }
}
