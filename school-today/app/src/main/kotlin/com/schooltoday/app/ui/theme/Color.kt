package com.schooltoday.app.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Палітра побудована навколо бірюзи — кольору навігації старого застосунку,
 * але переосмислена під Material 3: тоновані контейнери замість градієнтів,
 * достатній контраст у кожному стані, окремі семантичні кольори для оцінок.
 */

// Бренд
internal val Teal10 = Color(0xFF00201F)
internal val Teal20 = Color(0xFF003736)
internal val Teal30 = Color(0xFF004F4E)
internal val Teal40 = Color(0xFF00696B)
internal val Teal80 = Color(0xFF4CDADC)
internal val Teal90 = Color(0xFF6FF7F8)

internal val TealContainerLight = Color(0xFFB8ECEC)
internal val TealContainerDark = Color(0xFF004F50)

// Нейтральні
internal val Slate10 = Color(0xFF0E1515)
internal val Slate20 = Color(0xFF1A2323)
internal val Slate30 = Color(0xFF2A3434)
internal val Slate90 = Color(0xFFDCE5E3)
internal val Slate95 = Color(0xFFE9F1EF)
internal val Slate99 = Color(0xFFF5FBF9)

// Семантика оцінок і статусів
internal val SuccessLight = Color(0xFF2B7A3D)
internal val SuccessDark = Color(0xFF7ED992)
internal val WarningLight = Color(0xFF9A6500)
internal val WarningDark = Color(0xFFFFC46B)

internal val LightColors = androidx.compose.material3.lightColorScheme(
    primary = Teal40,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = Teal10,
    secondary = Color(0xFF4A6362),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E6),
    onSecondaryContainer = Color(0xFF051F1F),
    tertiary = Color(0xFF4B607C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3E4FF),
    onTertiaryContainer = Color(0xFF041C35),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Slate99,
    onBackground = Slate10,
    surface = Slate99,
    onSurface = Slate10,
    surfaceVariant = Color(0xFFDAE5E3),
    onSurfaceVariant = Color(0xFF3F4948),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Slate95,
    surfaceContainer = Color(0xFFEDF5F3),
    surfaceContainerHigh = Color(0xFFE7EFED),
    surfaceContainerHighest = Color(0xFFE1E9E7),
    outline = Color(0xFF6F7978),
    outlineVariant = Color(0xFFBEC9C7),
    inverseSurface = Slate20,
    inverseOnSurface = Slate95,
    inversePrimary = Teal80,
)

internal val DarkColors = androidx.compose.material3.darkColorScheme(
    primary = Teal80,
    onPrimary = Teal20,
    primaryContainer = Teal30,
    onPrimaryContainer = Teal90,
    secondary = Color(0xFFB0CCCA),
    onSecondary = Color(0xFF1B3534),
    secondaryContainer = Color(0xFF324B4A),
    onSecondaryContainer = Color(0xFFCCE8E6),
    tertiary = Color(0xFFB3C8E8),
    onTertiary = Color(0xFF1C314B),
    tertiaryContainer = Color(0xFF334863),
    onTertiaryContainer = Color(0xFFD3E4FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    // Не чистий Material-червоний: у темній темі він «світиться» на тлі
    // графітових поверхонь, тому беремо глибокий приглушений тон.
    errorContainer = Color(0xFF5C1A17),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Slate10,
    onBackground = Color(0xFFDCE5E3),
    surface = Slate10,
    onSurface = Color(0xFFDCE5E3),
    surfaceVariant = Color(0xFF3F4948),
    onSurfaceVariant = Color(0xFFBEC9C7),
    surfaceContainerLowest = Color(0xFF090F0F),
    surfaceContainerLow = Color(0xFF141B1B),
    surfaceContainer = Color(0xFF181F1F),
    surfaceContainerHigh = Color(0xFF232A2A),
    surfaceContainerHighest = Color(0xFF2E3535),
    outline = Color(0xFF899392),
    outlineVariant = Color(0xFF3F4948),
    inverseSurface = Slate90,
    inverseOnSurface = Slate20,
    inversePrimary = Teal40,
)

/*
 * Акцентні пари для плиток швидкого доступу. Кожна пара — тонований
 * контейнер і контент до нього, з окремими значеннями для світлої й темної теми.
 */
internal val AccentMintLight = AccentColors(Color(0xFFCDF3DF), Color(0xFF0E3D28))
internal val AccentPeachLight = AccentColors(Color(0xFFFFE2C4), Color(0xFF4A2B07))
internal val AccentLavenderLight = AccentColors(Color(0xFFE7DEFF), Color(0xFF2A1B4D))
internal val AccentSkyLight = AccentColors(Color(0xFFD5E7FF), Color(0xFF0B2B4A))

internal val AccentMintDark = AccentColors(Color(0xFF14402B), Color(0xFFB7EBD0))
internal val AccentPeachDark = AccentColors(Color(0xFF4A2E12), Color(0xFFFFDBB5))
internal val AccentLavenderDark = AccentColors(Color(0xFF33265A), Color(0xFFDCCEFF))
internal val AccentSkyDark = AccentColors(Color(0xFF10304F), Color(0xFFCFE4FF))

internal val LightAccentPalette = listOf(
    AccentMintLight,
    AccentPeachLight,
    AccentLavenderLight,
    AccentSkyLight,
)

internal val DarkAccentPalette = listOf(
    AccentMintDark,
    AccentPeachDark,
    AccentLavenderDark,
    AccentSkyDark,
)
