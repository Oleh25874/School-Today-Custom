package com.schooltoday.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Пара «тонований контейнер — контент» для кольорових плиток. */
@Immutable
data class AccentColors(
    val container: Color,
    val content: Color,
)

/** Семантичні кольори, яких немає в ColorScheme: «добре» і «зверніть увагу». */
val LocalSuccessColor = staticCompositionLocalOf { Color.Unspecified }
val LocalWarningColor = staticCompositionLocalOf { Color.Unspecified }

/** Набір акцентів для сітки карток. */
val LocalAccentPalette = staticCompositionLocalOf { LightAccentPalette }

/** Поточна тема — щоб компоненти могли малювати власні тіні/градієнти. */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/**
 * Тема застосунку: світла, темна або системна.
 *
 * @param themeMode ручний вибір користувача; [ThemeMode.System] слухає систему.
 */
@Composable
fun SchoolTodayTheme(
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    val colorScheme = if (darkTheme) DarkColors else LightColors
    val accents = if (darkTheme) DarkAccentPalette else LightAccentPalette
    val success = if (darkTheme) SuccessDark else SuccessLight
    val warning = if (darkTheme) WarningDark else WarningLight

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // Іконки системних панелей мають контрастувати з нашою темою,
            // а не з системною: інакше в ручній темній темі вони зникають.
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalSuccessColor provides success,
        LocalWarningColor provides warning,
        LocalAccentPalette provides accents,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SchoolTypography,
            shapes = SchoolShapes,
            content = content,
        )
    }
}
