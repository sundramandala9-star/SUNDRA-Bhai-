package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class NeonThemeMode(val label: String) {
    BLUE_NEON("Blue Neon"),
    GOLDEN_NEON("Golden Neon")
}

@Immutable
data class HudPalette(
    val mode: NeonThemeMode,
    val background: Color,
    val backgroundDeep: Color,
    val panel: Color,
    val panelStrong: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val dimGlow: Color,
    val border: Color,
    val warning: Color,
    val error: Color,
    val online: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val BlueHudPalette = HudPalette(
    mode = NeonThemeMode.BLUE_NEON,
    background = ObsidianVoid,
    backgroundDeep = MidnightDeep,
    panel = HudPanelBlue,
    panelStrong = HudPanelBlueStrong,
    primaryGlow = NeonCyan,
    secondaryGlow = NeonCyanSoft,
    dimGlow = NeonCyanDim,
    border = NeonBorderBlue,
    warning = TelemetryAmber,
    error = TelemetryCrimson,
    online = TelemetryEmerald,
    textPrimary = HudTextPrimary,
    textSecondary = HudTextSecondary
)

private val GoldHudPalette = HudPalette(
    mode = NeonThemeMode.GOLDEN_NEON,
    background = ObsidianGoldVoid,
    backgroundDeep = MidnightGoldDeep,
    panel = HudPanelGold,
    panelStrong = HudPanelGoldStrong,
    primaryGlow = NeonGold,
    secondaryGlow = NeonGoldSoft,
    dimGlow = NeonGoldDim,
    border = NeonBorderGold,
    warning = NeonCyan,
    error = TelemetryCrimson,
    online = TelemetryEmerald,
    textPrimary = HudTextGoldPrimary,
    textSecondary = HudTextGoldSecondary
)

val LocalHudPalette = staticCompositionLocalOf { BlueHudPalette }

private val BlueColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = NeonCyanDim,
    onPrimaryContainer = HudTextPrimary,
    secondary = TelemetryAmber,
    onSecondary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = HudTextPrimary,
    surface = HudPanelBlueStrong,
    onSurface = HudTextPrimary,
    surfaceVariant = HudPanelBlue,
    onSurfaceVariant = HudTextSecondary,
    outline = NeonBorderBlue,
    error = TelemetryCrimson,
    onError = ObsidianVoid
)

private val GoldColorScheme = darkColorScheme(
    primary = NeonGold,
    onPrimary = ObsidianGoldVoid,
    primaryContainer = NeonGoldDim,
    onPrimaryContainer = HudTextGoldPrimary,
    secondary = NeonCyan,
    onSecondary = ObsidianGoldVoid,
    background = ObsidianGoldVoid,
    onBackground = HudTextGoldPrimary,
    surface = HudPanelGoldStrong,
    onSurface = HudTextGoldPrimary,
    surfaceVariant = HudPanelGold,
    onSurfaceVariant = HudTextGoldSecondary,
    outline = NeonBorderGold,
    error = TelemetryCrimson,
    onError = ObsidianGoldVoid
)

val ItachiShapes = Shapes(
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(12.dp),
    large = CutCornerShape(16.dp)
)

@Composable
fun ItachiTheme(
    themeMode: NeonThemeMode = NeonThemeMode.GOLDEN_NEON,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode == NeonThemeMode.GOLDEN_NEON) GoldHudPalette else BlueHudPalette
    val colorScheme = if (themeMode == NeonThemeMode.GOLDEN_NEON) GoldColorScheme else BlueColorScheme

    CompositionLocalProvider(LocalHudPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ItachiTypography,
            shapes = ItachiShapes,
            content = content
        )
    }
}
