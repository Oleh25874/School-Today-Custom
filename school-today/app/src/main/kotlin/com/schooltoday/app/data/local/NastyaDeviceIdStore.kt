package com.schooltoday.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * DeviceIdProvider для акаунта Насті — окремі SharedPreferences (`nastya_device_ids.xml`).
 * Генерує та зберігає власні DeviceId / OSDeviceId для Насті.
 */
class NastyaDeviceIdStore(context: Context) : DeviceIdProvider {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("nastya_device_ids", Context.MODE_PRIVATE)

    override val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null) ?: generateAndSave(KEY_DEVICE_ID)

    override val osDeviceId: String
        get() = prefs.getString(KEY_OS_DEVICE_ID, null) ?: generateAndSave(KEY_OS_DEVICE_ID)

    private fun generateAndSave(key: String): String {
        val id = java.util.UUID.randomUUID().toString()
        prefs.edit { putString(key, id) }
        return id
    }

    private companion object {
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_OS_DEVICE_ID = "os_device_id"
    }
}