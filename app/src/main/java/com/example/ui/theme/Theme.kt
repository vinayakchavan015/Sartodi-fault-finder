package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ScadaSemanticColors(
    val energizedLine: Color,
    val energizedBg: Color,
    val faultRed: Color,
    val faultBg: Color,
    val voltage33kV: Color,
    val voltage33kVBg: Color,
    val deenergizedLine: Color,
    val blueprintCanvas: Color,
    val blueprintGrid: Color
)

private val DarkScadaColors = ScadaSemanticColors(
    energizedLine = EnergizedEmeraldLight,
    energizedBg = EnergizedContainerDark,
    faultRed = FaultCrimsonLight,
    faultBg = FaultContainerDark,
    voltage33kV = AmberVoltLight,
    voltage33kVBg = AmberContainerDark,
    deenergizedLine = DeenergizedSlate,
    blueprintCanvas = ScadaNavy950,
    blueprintGrid = Color(0xFF152338)
)

private val LightScadaColors = ScadaSemanticColors(
    energizedLine = EnergizedEmerald,
    energizedBg = EnergizedContainerLight,
    faultRed = FaultCrimson,
    faultBg = FaultContainerLight,
    voltage33kV = AmberVolt,
    voltage33kVBg = AmberContainerLight,
    deenergizedLine = DeenergizedSlate,
    blueprintCanvas = Color(0xFF0D1726),
    blueprintGrid = Color(0xFF1A2B45)
)

val LocalScadaColors = staticCompositionLocalOf { DarkScadaColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyanLight,
    onPrimary = ScadaNavy950,
    primaryContainer = ElectricCyanContainerDark,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = AmberVoltLight,
    onSecondary = ScadaNavy950,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = EnergizedEmeraldLight,
    onTertiary = ScadaNavy950,
    tertiaryContainer = EnergizedContainerDark,
    onTertiaryContainer = Color(0xFFD1FAE5),
    error = FaultCrimsonLight,
    onError = ScadaNavy950,
    errorContainer = FaultContainerDark,
    onErrorContainer = Color(0xFFFEE2E2),
    background = ScadaNavy900,
    onBackground = Color(0xFFF1F5F9),
    surface = ScadaNavy800,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = ScadaNavy700,
    onSurfaceVariant = ScadaSlate400,
    outline = ScadaSlate600,
    outlineVariant = Color(0xFF24354F)
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricCyan,
    onPrimary = ScadaWhite,
    primaryContainer = ElectricCyanContainerLight,
    onPrimaryContainer = Color(0xFF082F49),
    secondary = AmberVolt,
    onSecondary = ScadaWhite,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = EnergizedEmerald,
    onTertiary = ScadaWhite,
    tertiaryContainer = EnergizedContainerLight,
    onTertiaryContainer = Color(0xFF022C22),
    error = FaultCrimson,
    onError = ScadaWhite,
    errorContainer = FaultContainerLight,
    onErrorContainer = Color(0xFF450A0A),
    background = ScadaAlabaster,
    onBackground = ScadaNavy900,
    surface = ScadaWhite,
    onSurface = ScadaNavy900,
    surfaceVariant = Color(0xFFE6EEF8),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

@Composable
fun SartodiSldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val scadaColors = if (darkTheme) DarkScadaColors else LightScadaColors

    CompositionLocalProvider(LocalScadaColors provides scadaColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
