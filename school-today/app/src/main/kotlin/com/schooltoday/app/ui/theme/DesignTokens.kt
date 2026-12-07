package com.schooltoday.app.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Єдина 8pt-сітка відступів (строго кратно 4.dp) за стандартами Apple HIG та Telegram.
 */
object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}

/**
 * Концентричні радіуси заокруглення: вкладений елемент завжди має менший радіус за батьківський.
 */
object AppRadius {
    val badge = 8.dp
    val control = 12.dp
    val card = 16.dp
    val hero = 20.dp
}

/**
 * Ергономічні розміри інтерактивних елементів (Fitts's Law & Thumb Zone).
 */
object AppSize {
    val minTouchTarget = 48.dp
    val primaryButtonHeight = 52.dp
    val borderWidth = 1.dp
}
