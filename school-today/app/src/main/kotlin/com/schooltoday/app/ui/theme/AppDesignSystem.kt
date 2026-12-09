package com.schooltoday.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils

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

fun designSpecOf(
    style: AppDesignStyle,
    darkTheme: Boolean,
    accentOverride: Color? = null,
): AppDesignSpec {
    val base = when (style) {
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
            backgroundColor = Color(0xFF0A0D14),
            surfaceColor = Color(0xFF141821).copy(alpha = 0.56f),
            surfaceNestedColor = Color(0xFF1E2433).copy(alpha = 0.48f),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            accentColor = Color(0xFF38BDF8),
            borderWidth = 1.dp,
            borderColor = Color.White.copy(alpha = 0.18f),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.18f),
                ),
            ),
            cardRadius = 22.dp,
            controlRadius = 14.dp,
            badgeRadius = 10.dp,
            ambientGlowColors = listOf(
                Color(0xFF1A3668).copy(alpha = 0.58f),
                Color(0xFF281E5D).copy(alpha = 0.52f),
            ),
            floatingNavBar = true,
        )
    } else {
        AppDesignSpec(
            style = AppDesignStyle.LIQUID_GLASS,
            isDark = false,
            backgroundColor = Color(0xFFEAF0F8),
            surfaceColor = Color.White.copy(alpha = 0.62f),
            surfaceNestedColor = Color.White.copy(alpha = 0.42f),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            accentColor = Color(0xFF0284C7),
            borderWidth = 1.dp,
            borderColor = Color.White.copy(alpha = 0.65f),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.65f),
                ),
            ),
            cardRadius = 22.dp,
            controlRadius = 14.dp,
            badgeRadius = 10.dp,
            ambientGlowColors = listOf(
                Color(0xFFB3D1FF).copy(alpha = 0.52f),
                Color(0xFFD5C6FF).copy(alpha = 0.48f),
            ),
            floatingNavBar = true,
        )
    }
    }
    if (accentOverride == null) return base
    val tones = resolveAccentTones(accentOverride, darkTheme)
    return if (base.style == AppDesignStyle.LIQUID_GLASS) {
        base.copy(
            accentColor = tones.primary,
            ambientGlowColors = listOf(tones.glowPrimary, tones.glowSecondary),
        )
    } else {
        base.copy(accentColor = tones.primary)
    }
}

@Immutable
data class ResolvedAccentTones(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
)

/**
 * Автоматично підбирає контрастні відтінки для світлої й темної теми з одного обраного кольору.
 */
fun resolveAccentTones(seed: Color, darkTheme: Boolean): ResolvedAccentTones {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    val hue = hsl[0]
    val sat = hsl[1].coerceIn(0.15f, 0.90f)

    val primary = if (darkTheme) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceAtMost(0.82f), 0.72f)))
    } else {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.38f)))
    }
    val onPrimary = if (ColorUtils.calculateLuminance(primary.toArgb()) > 0.45) {
        Color(0xFF0E1515)
    } else {
        Color.White
    }
    val primaryContainer = if (darkTheme) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, (sat * 0.75f).coerceAtMost(0.65f), 0.24f)))
    } else {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, (sat * 0.80f).coerceAtMost(0.75f), 0.90f)))
    }
    val onPrimaryContainer = if (darkTheme) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, (sat * 0.85f).coerceAtMost(0.80f), 0.92f)))
    } else {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.18f)))
    }

    val secondHue = (hue + 35f) % 360f
    val glowPrimary = if (darkTheme) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceAtMost(0.75f), 0.22f))).copy(alpha = 0.55f)
    } else {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceAtMost(0.80f), 0.86f))).copy(alpha = 0.48f)
    }
    val glowSecondary = if (darkTheme) {
        Color(ColorUtils.HSLToColor(floatArrayOf(secondHue, sat.coerceAtMost(0.70f), 0.24f))).copy(alpha = 0.50f)
    } else {
        Color(ColorUtils.HSLToColor(floatArrayOf(secondHue, sat.coerceAtMost(0.75f), 0.88f))).copy(alpha = 0.44f)
    }

    return ResolvedAccentTones(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        glowPrimary = glowPrimary,
        glowSecondary = glowSecondary,
    )
}

val AccentPresetColors: List<Long> = listOf(
    0xFF00696B, // Бірюза
    0xFF0284C7, // Небесно-синій
    0xFF4F46E5, // Індиго
    0xFF15803D, // Смарагд
    0xFFD94E1F, // Теракота
    0xFFBE185D, // Малиновий
)

val LocalAppDesignSpec = staticCompositionLocalOf {
    designSpecOf(AppDesignStyle.CLASSIC, darkTheme = false)
}
