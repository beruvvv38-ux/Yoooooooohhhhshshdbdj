package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val IndustrialDarkColorScheme =
  darkColorScheme(
    primary = PrecisionCyan,
    onPrimary = IndustrialBackground,
    primaryContainer = PrecisionCyanDark,
    onPrimaryContainer = PrecisionCyan,
    secondary = IndustrialAmber,
    onSecondary = IndustrialBackground,
    secondaryContainer = IndustrialAmberDark,
    onSecondaryContainer = IndustrialAmber,
    tertiary = SignalEmerald,
    onTertiary = IndustrialBackground,
    tertiaryContainer = SignalEmeraldDark,
    onTertiaryContainer = SignalEmerald,
    error = SafetyCrimsonBright,
    onError = SteelWhite,
    errorContainer = SafetyCrimsonDark,
    onErrorContainer = SafetyCrimsonBright,
    background = IndustrialBackground,
    onBackground = SteelWhite,
    surface = IndustrialSurface,
    onSurface = SteelWhite,
    surfaceVariant = IndustrialSurfaceVariant,
    onSurfaceVariant = SteelMuted,
    surfaceContainerLowest = IndustrialTerminalWell,
    surfaceContainerLow = IndustrialSurface,
    surfaceContainer = IndustrialSurfaceVariant,
    surfaceContainerHigh = IndustrialSurfaceVariant,
    outline = IndustrialOutline,
    outlineVariant = IndustrialOutlineBright,
  )

@Composable
fun GrblPlotterTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = IndustrialDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
