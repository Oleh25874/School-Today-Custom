package com.schooltoday.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
 * Тема застосунку: підтримує 3 дизайн-системи ([AppDesignStyle]) × 2 теми (світла/темна)
 * із миттєвим перемиканням у реальному часі.
 */
@Composable
fun SchoolTodayTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    designStyle: AppDesignStyle = AppDesignStyle.CLASSIC,
    accentColorArgb: Long? = null,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val dynamicBase = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val accentOverride = when {
        dynamicBase != null -> dynamicBase.primary
        accentColorArgb != null -> Color(accentColorArgb)
        else -> null
    }
    val designSpec = designSpecOf(designStyle, darkTheme, accentOverride)
    val colorScheme = buildColorScheme(
        style = designStyle,
        darkTheme = darkTheme,
        spec = designSpec,
        dynamicBase = dynamicBase,
        customAccent = if (dynamicBase == null) accentOverride else null,
    )
    val shapes = buildShapes(designSpec)
    val accents = if (darkTheme) DarkAccentPalette else LightAccentPalette
    val success = if (darkTheme) SuccessDark else SuccessLight
    val warning = if (darkTheme) WarningDark else WarningLight

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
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
        LocalAppDesignSpec provides designSpec,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SchoolTypography,
            shapes = shapes,
            content = content,
        )
    }
}

private fun buildColorScheme(
    style: AppDesignStyle,
    darkTheme: Boolean,
    spec: AppDesignSpec,
    dynamicBase: ColorScheme? = null,
    customAccent: Color? = null,
): ColorScheme {
    val base = dynamicBase ?: if (darkTheme) DarkColors else LightColors
    val styled = when (style) {
        AppDesignStyle.CLASSIC -> base
        AppDesignStyle.EDITORIAL -> base.copy(
            primary = spec.accentColor,
            onPrimary = Color.White,
            primaryContainer = spec.accentColor.copy(alpha = if (darkTheme) 0.22f else 0.14f),
            onPrimaryContainer = if (darkTheme) Color(0xFFFFD8CC) else Color(0xFF6B1E05),
            secondaryContainer = spec.surfaceNestedColor,
            onSecondaryContainer = spec.textPrimary,
            background = spec.backgroundColor,
            onBackground = spec.textPrimary,
            surface = spec.surfaceColor,
            onSurface = spec.textPrimary,
            surfaceVariant = spec.surfaceNestedColor,
            onSurfaceVariant = spec.textSecondary,
            surfaceContainerLowest = spec.surfaceColor,
            surfaceContainerLow = spec.surfaceColor,
            surfaceContainer = spec.surfaceNestedColor,
            surfaceContainerHigh = spec.surfaceNestedColor,
            outline = spec.borderColor,
            outlineVariant = spec.borderColor,
        )
        AppDesignStyle.LIQUID_GLASS -> {
            val opaqueSurface = if (darkTheme) Color(0xFF141821) else Color(0xFFF6F9FD)
            val opaqueNested = if (darkTheme) Color(0xFF1E2433) else Color(0xFFEAF0F8)
            base.copy(
                primary = spec.accentColor,
                onPrimary = if (darkTheme) Color(0xFF041C2C) else Color.White,
                primaryContainer = spec.accentColor.copy(alpha = if (darkTheme) 0.24f else 0.16f),
                onPrimaryContainer = spec.textPrimary,
                secondaryContainer = opaqueNested,
                onSecondaryContainer = spec.textPrimary,
                background = spec.backgroundColor,
                onBackground = spec.textPrimary,
                surface = opaqueSurface,
                onSurface = spec.textPrimary,
                surfaceVariant = opaqueNested,
                onSurfaceVariant = spec.textSecondary,
                surfaceContainerLowest = opaqueSurface,
                surfaceContainerLow = opaqueSurface,
                surfaceContainer = opaqueNested,
                surfaceContainerHigh = opaqueNested,
                outline = spec.borderColor,
                outlineVariant = spec.borderColor,
            )
        }
    }
    if (customAccent == null) return styled
    val tones = resolveAccentTones(customAccent, darkTheme)
    return styled.copy(
        primary = tones.primary,
        onPrimary = tones.onPrimary,
        primaryContainer = tones.primaryContainer,
        onPrimaryContainer = tones.onPrimaryContainer,
    )
}

private fun buildShapes(spec: AppDesignSpec): Shapes = Shapes(
    extraSmall = RoundedCornerShape(spec.badgeRadius),
    small = RoundedCornerShape(spec.badgeRadius),
    medium = RoundedCornerShape(spec.controlRadius),
    large = RoundedCornerShape(spec.cardRadius),
    extraLarge = RoundedCornerShape(spec.cardRadius),
)
