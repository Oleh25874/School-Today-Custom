package com.schooltoday.app.ui.theme

import androidx.annotation.StringRes
import com.schooltoday.app.R

/**
 * Режим теми. «Системна» — типово; ручний вибір зберігається між запусками.
 */
enum class ThemeMode(@StringRes val labelRes: Int) {
    System(R.string.theme_system),
    Light(R.string.theme_light),
    Dark(R.string.theme_dark);

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: System
    }
}
