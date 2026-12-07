package com.schooltoday.app.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Швидка перевірка, чи є взагалі активна мережа з доступом до інтернету.
 * Це лише оптимізація: якщо перевірка каже «є», запит усе одно може
 * завершитися помилкою — тоді спрацьовує звичайний офлайн-фолбек.
 */
class NetworkStatus(context: Context) {

    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Boolean {
        val manager = connectivityManager ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
