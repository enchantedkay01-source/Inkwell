package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemePreset

private val ObsidianAmberDarkScheme = darkColorScheme(
    primary = SoftAmber,
    onPrimary = Color(0xFF1A1205),
    primaryContainer = SoftAmberContainer,
    onPrimaryContainer = Color(0xFFF7DFB8),
    secondary = Color(0xFFD8D0C0),
    onSecondary = Color(0xFF1E1B16),
    secondaryContainer = Color(0xFF2B2822),
    onSecondaryContainer = Color(0xFFEDE6D9),
    tertiary = InkSage,
    onTertiary = Color(0xFF0E1D18),
    background = ObsidianBackground,
    onBackground = OnObsidianInk,
    surface = ObsidianSurface,
    onSurface = OnObsidianInk,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = OnObsidianMuted,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF22252E),
    error = InkRose,
    onError = Color(0xFF2B0B08)
)

private val WarmParchmentLightScheme = lightColorScheme(
    primary = SoftAmberDark,
    onPrimary = Color(0xFFFFFBF4),
    primaryContainer = SoftAmberLightContainer,
    onPrimaryContainer = Color(0xFF3E2606),
    secondary = Color(0xFF5D5346),
    onSecondary = Color(0xFFFFFBF4),
    secondaryContainer = Color(0xFFE7DECE),
    onSecondaryContainer = Color(0xFF28221A),
    tertiary = SageAccentDark,
    onTertiary = Color(0xFFFFFFFF),
    background = ParchmentBackground,
    onBackground = EspressoInk,
    surface = ParchmentSurface,
    onSurface = EspressoInk,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = EspressoMuted,
    outline = ParchmentOutline,
    outlineVariant = Color(0xFFE2D9C8),
    error = Color(0xFFA93B32),
    onError = Color(0xFFFFFFFF)
)

private val ForestSageDarkScheme = darkColorScheme(
    primary = SageAccent,
    onPrimary = Color(0xFF0A2016),
    primaryContainer = SageContainer,
    onPrimaryContainer = Color(0xFFCDE9DA),
    secondary = Color(0xFFCFCCBD),
    onSecondary = Color(0xFF1D1D18),
    secondaryContainer = Color(0xFF26302B),
    onSecondaryContainer = Color(0xFFE4E7E0),
    tertiary = SoftAmber,
    onTertiary = Color(0xFF1A1205),
    background = ForestDarkBackground,
    onBackground = Color(0xFFE8ECE7),
    surface = ForestDarkSurface,
    onSurface = Color(0xFFE8ECE7),
    surfaceVariant = ForestDarkVariant,
    onSurfaceVariant = Color(0xFF93A59C),
    outline = ForestDarkOutline,
    outlineVariant = Color(0xFF22302B),
    error = InkRose,
    onError = Color(0xFF2B0B08)
)

private val ForestSageLightScheme = lightColorScheme(
    primary = SageAccentDark,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE5D8),
    onPrimaryContainer = Color(0xFF103121),
    secondary = Color(0xFF535D56),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDEE7E0),
    onSecondaryContainer = Color(0xFF1A241E),
    tertiary = SoftAmberDark,
    onTertiary = Color(0xFFFFFFFF),
    background = ForestLightBackground,
    onBackground = ForestLightInk,
    surface = ForestLightSurface,
    onSurface = ForestLightInk,
    surfaceVariant = ForestLightVariant,
    onSurfaceVariant = Color(0xFF52635A),
    outline = Color(0xFFC0CEC3),
    outlineVariant = Color(0xFFD5E0D7),
    error = Color(0xFFA93B32),
    onError = Color(0xFFFFFFFF)
)

private val ClassicInkDarkScheme = darkColorScheme(
    primary = MonoAccentDark,
    onPrimary = Color(0xFF14161A),
    primaryContainer = Color(0xFF2E323B),
    onPrimaryContainer = Color(0xFFF0F2F5),
    secondary = Color(0xFFB4B9C4),
    onSecondary = Color(0xFF1A1C21),
    secondaryContainer = Color(0xFF252830),
    onSecondaryContainer = Color(0xFFE5E8EE),
    tertiary = SoftAmber,
    onTertiary = Color(0xFF1A1205),
    background = MonoDarkBackground,
    onBackground = Color(0xFFECEEF2),
    surface = MonoDarkSurface,
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = MonoDarkVariant,
    onSurfaceVariant = Color(0xFF969CA8),
    outline = MonoDarkOutline,
    outlineVariant = Color(0xFF262A33),
    error = InkRose,
    onError = Color(0xFF2B0B08)
)

private val ClassicInkLightScheme = lightColorScheme(
    primary = MonoAccentLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E5EB),
    onPrimaryContainer = Color(0xFF14171D),
    secondary = Color(0xFF575C66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECEEF2),
    onSecondaryContainer = Color(0xFF1E222A),
    tertiary = SoftAmberDark,
    onTertiary = Color(0xFFFFFFFF),
    background = MonoLightBackground,
    onBackground = Color(0xFF16181D),
    surface = MonoLightSurface,
    onSurface = Color(0xFF16181D),
    surfaceVariant = MonoLightVariant,
    onSurfaceVariant = Color(0xFF5C626E),
    outline = MonoLightOutline,
    outlineVariant = Color(0xFFE3E6EC),
    error = Color(0xFFA93B32),
    onError = Color(0xFFFFFFFF)
)

val InkwellShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun resolveColorScheme(preset: ThemePreset, darkTheme: Boolean): ColorScheme = when (preset) {
    ThemePreset.OBSIDIAN_AMBER -> if (darkTheme) ObsidianAmberDarkScheme else WarmParchmentLightScheme
    ThemePreset.WARM_PARCHMENT -> if (darkTheme) ObsidianAmberDarkScheme else WarmParchmentLightScheme
    ThemePreset.FOREST_SAGE -> if (darkTheme) ForestSageDarkScheme else ForestSageLightScheme
    ThemePreset.CLASSIC_INK -> if (darkTheme) ClassicInkDarkScheme else ClassicInkLightScheme
}

@Composable
fun InkwellTheme(
    themePreset: ThemePreset = ThemePreset.OBSIDIAN_AMBER,
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveColorScheme(themePreset, darkTheme)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = InkwellTypography,
        shapes = InkwellShapes,
        content = content
    )
}
