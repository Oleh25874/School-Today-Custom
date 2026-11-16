package com.schooltoday.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.UUID

/**
 * Постійні ідентифікатори пристрою для відправки серверу.
 * Analog `DeviceIdentity.InstallationId` у старому .NET додатку —
 * генерується один раз і триває між запусками.
 */
class DeviceIdStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("device_ids", Context.MODE_PRIVATE)

    val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null) ?: generateAndSave(KEY_DEVICE_ID)

    val osDeviceId: String
        get() = prefs.getString(KEY_OS_DEVICE_ID, null) ?: generateAndSave(KEY_OS_DEVICE_ID)

    private fun generateAndSave(key: String): String {
        val id = UUID.randomUUID().toString()
        prefs.edit { putString(key, id) }
        return id
    }

    private companion object {
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_OS_DEVICE_ID = "os_device_id"
    }
}
