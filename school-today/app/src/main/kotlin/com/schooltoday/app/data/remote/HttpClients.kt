package com.schooltoday.app.data.remote

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Спільний пул HTTP/2 з'єднань [OkHttpClient] для API та зображень.
 *
 * Один екземпляр на процес дозволяє перевикористовувати TCP/TLS-з'єднання
 * та мультиплексувати паралельні запити (наприклад, 14 днів щоденника)
 * поверх одного HTTP/2-з'єднання без витрат на повторні TLS-handshake.
 */
object HttpClients {

    private val sharedDispatcher: Dispatcher = Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 12
    }

    private val sharedPool: ConnectionPool = ConnectionPool(
        maxIdleConnections = 10,
        keepAliveDuration = 5,
        timeUnit = TimeUnit.MINUTES,
    )

    val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedPool)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        apiClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
