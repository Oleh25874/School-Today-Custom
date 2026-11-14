package com.schooltoday.app.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.schooltoday.app.ui.theme.ThemeMode

/**
 * Зберігає вибір теми між запусками. Навмисно на SharedPreferences:
 * для одного ключа Room/DataStore — зайва вага, а повноцінне сховище
 * з'явиться на етапі синхронізації даних.
 */
class ThemeStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun load(): ThemeMode = ThemeMode.fromName(prefs.getString(KEY_THEME, null))

    fun save(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    private companion object {
        const val FILE_NAME = "school_today_settings"
        const val KEY_THEME = "theme_mode"
    }
}
