package com.schooltoday.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Доступні дизайн-системи застосунку з перемиканням у реальному часі.
 */
enum class AppDesignStyle {
    CLASSIC,
    EDITORIAL,
    LIQUID_GLASS,
}

/**
 * Режим теми для будь-якого зі стилів.
 */
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * Повна візуальна специфікація активного стилю та теми.
 */
@Immutable
data class AppDesignSpec(
    val style: AppDesignStyle,
    val isDark: Boolean,
    val backgroundColor: Color,
    val surfaceColor: Color,
    val surfaceNestedColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentColor: Color,
    val borderWidth: Dp,
    val borderColor: Color,
    val borderBrush: Brush? = null,
    val cardRadius: Dp,
    val controlRadius: Dp,
    val badgeRadius: Dp,
    val useTabularNums: Boolean = false,
    val ambientGlowColors: List<Color> = emptyList(),
    val floatingNavBar: Boolean = false,
)

fun designSpecOf(style: AppDesignStyle, darkTheme: Boolean): AppDesignSpec = when (style) {
    AppDesignStyle.CLASSIC -> if (darkTheme) {
        AppDesignSpec(
            style = AppDesignStyle.CLASSIC,
            isDark = true,
            backgroundColor = DarkColors.background,
            surfaceColor = DarkColors.surfaceContainerLow,
            surfaceNestedColor = DarkColors.surfaceContainerHigh,
            textPrimary = DarkColors.onSurface,
            textSecondary = DarkColors.onSurfaceVariant,
            accentColor = DarkColors.primary,
            borderWidth = 1.dp,
            borderColor = DarkColors.outlineVariant.copy(alpha = 0.08f),
            cardRadius = AppRadius.card,
            controlRadius = AppRadius.control,
            badgeRadius = AppRadius.badge,
        )
    } else {
        AppDesignSpec(
            style = AppDesignStyle.CLASSIC,
            isDark = false,
            backgroundColor = LightColors.background,
            surfaceColor = LightColors.surfaceContainerLow,
            surfaceNestedColor = LightColors.surfaceContainerHigh,
            textPrimary = LightColors.onSurface,
            textSecondary = LightColors.onSurfaceVariant,
            accentColor = LightColors.primary,
            borderWidth = 1.dp,
            borderColor = LightColors.outlineVariant.copy(alpha = 0.08f),
            cardRadius = AppRadius.card,
            controlRadius = AppRadius.control,
            badgeRadius = AppRadius.badge,
        )
    }

    AppDesignStyle.EDITORIAL -> if (darkTheme) {
        AppDesignSpec(
            style = AppDesignStyle.EDITORIAL,
            isDark = true,
            backgroundColor = Color(0xFF111110),
            surfaceColor = Color(0xFF191917),
            surfaceNestedColor = Color(0xFF22211E),
            textPrimary = Color(0xFFECEAE4),
            textSecondary = Color(0xFFA8A29E),
            accentColor = Color(0xFFF06436),
            borderWidth = 1.dp,
            borderColor = Color(0xFF2E2D29),
            cardRadius = 8.dp,
            controlRadius = 6.dp,
            badgeRadius = 4.dp,
            useTabularNums = true,
        )
    } else {
        AppDesignSpec(
            style = AppDesignStyle.EDITORIAL,
            isDark = false,
            backgroundColor = Color(0xFFF6F4EF),
            surfaceColor = Color(0xFFFFFFFF),
            surfaceNestedColor = Color(0xFFEFECE6),
            textPrimary = Color(0xFF141413),
            textSecondary = Color(0xFF57534E),
            accentColor = Color(0xFFD94E1F),
            borderWidth = 1.dp,
            borderColor = Color(0xFFD8D3C8),
            cardRadius = 8.dp,
            controlRadius = 6.dp,
            badgeRadius = 4.dp,
            useTabularNums = true,
        )
    }

    AppDesignStyle.LIQUID_GLASS -> if (darkTheme) {
        AppDesignSpec(
            style = AppDesignStyle.LIQUID_GLASS,
            isDark = true,
            backgroundColor = Color(0xFF070B14),
            surfaceColor = Color(0xFF131B2E).copy(alpha = 0.58f),
            surfaceNestedColor = Color(0xFF1B253E).copy(alpha = 0.52f),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            accentColor = Color(0xFF38BDF8),
            borderWidth = 1.dp,
            borderColor = Color.White.copy(alpha = 0.16f),
            borderBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.05f)),
            ),
            cardRadius = 22.dp,
            controlRadius = 14.dp,
            badgeRadius = 10.dp,
            ambientGlowColors = listOf(
                Color(0xFF162B56).copy(alpha = 0.50f),
                Color(0xFF1E1B4B).copy(alpha = 0.50f),
            ),
            floatingNavBar = true,
        )
    } else {
        AppDesignSpec(
            style = AppDesignStyle.LIQUID_GLASS,
            isDark = false,
            backgroundColor = Color(0xFFEEF3FA),
            surfaceColor = Color.White.copy(alpha = 0.68f),
            surfaceNestedColor = Color.White.copy(alpha = 0.46f),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            accentColor = Color(0xFF0284C7),
            borderWidth = 1.dp,
            borderColor = Color.White.copy(alpha = 0.55f),
            borderBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.18f)),
            ),
            cardRadius = 22.dp,
            controlRadius = 14.dp,
            badgeRadius = 10.dp,
            ambientGlowColors = listOf(
                Color(0xFFBFD7FF).copy(alpha = 0.45f),
                Color(0xFFD8CCFF).copy(alpha = 0.45f),
            ),
            floatingNavBar = true,
        )
    }
}

val LocalAppDesignSpec = staticCompositionLocalOf {
    designSpecOf(AppDesignStyle.CLASSIC, darkTheme = false)
}
