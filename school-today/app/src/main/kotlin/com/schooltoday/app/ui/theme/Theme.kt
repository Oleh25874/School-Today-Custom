package com.schooltoday.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Палітра походить від семантики старого застосунку (Bootstrap-кольори),
// але переосмислена під Material 3: синій — акцент, зелений — успіх,
// червоний — пропуск/помилка, янтарний — попередження.
private val Accent = Color(0xFF3B5BDB)
private val AccentDark = Color(0xFF9DB2FF)
private val Success = Color(0xFF2F9E44)
private val Danger = Color(0xFFE03131)
private val Warning = Color(0xFFF08C00)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Color(0xFF5C6B8A),
    tertiary = Color(0xFF0C8599),
    error = Danger,
)

private val DarkColors = darkColorScheme(
    primary = AccentDark,
    onPrimary = Color(0xFF12203F),
    secondary = Color(0xFFB8C4DE),
    tertiary = Color(0xFF66D9E8),
    error = Color(0xFFFF8A8A),
)

val SuccessColor: Color
    @Composable get() = Success

val WarningColor: Color
    @Composable get() = Warning

@Composable
fun SchoolTodayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
