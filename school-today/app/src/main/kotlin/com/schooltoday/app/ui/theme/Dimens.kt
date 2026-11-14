package com.schooltoday.app.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Єдина сітка відступів: усе кратне 4, основні кроки — 8 і 16.
 * Використовується замість «магічних чисел» у компонентах.
 */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Горизонтальні поля екрана. */
    val screenHorizontal = 20.dp

    /** Нижній відступ, щоб контент не лип до панелі навігації. */
    val screenBottom = 24.dp

    /** Мінімальна площа дотику за Material 3. */
    val minTouchTarget = 48.dp
}
