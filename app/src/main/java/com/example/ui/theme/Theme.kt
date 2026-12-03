package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class QuantumExtendedColors(
    val emerald: Color = PhosphorEmerald,
    val emeraldContainer: Color = PhosphorEmeraldContainer,
    val amber: Color = ThermalAmber,
    val crimson: Color = CriticalCrimson,
    val crimsonContainer: Color = CriticalCrimsonContainer,
    val border: Color = HairlineBorder,
    val mutedText: Color = TextMuted
)

val LocalQuantumColors = staticCompositionLocalOf { QuantumExtendedColors() }

private val CyberQuantumColorScheme = darkColorScheme(
    primary = QuantumCyan,
    onPrimary = OnQuantumCyan,
    primaryContainer = QuantumCyanContainer,
    onPrimaryContainer = QuantumCyan,
    secondary = PlasmaViolet,
    onSecondary = OnPlasmaViolet,
    secondaryContainer = PlasmaVioletContainer,
    onSecondaryContainer = OnPlasmaViolet,
    tertiary = PhosphorEmerald,
    onTertiary = OnQuantumCyan,
    tertiaryContainer = PhosphorEmeraldContainer,
    onTertiaryContainer = PhosphorEmerald,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepCarbon,
    onSurface = TextPrimary,
    surfaceVariant = SteelSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = DeepCarbon,
    surfaceContainer = SteelSurface,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = ElevatedSlate,
    outline = HairlineBorder,
    outlineVariant = SteelSurface,
    error = CriticalCrimson,
    onError = TextPrimary,
    errorContainer = CriticalCrimsonContainer,
    onErrorContainer = CriticalCrimson
)

private val QuantumShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QuantumCoreTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalQuantumColors provides QuantumExtendedColors()) {
        MaterialTheme(
            colorScheme = CyberQuantumColorScheme,
            typography = QuantumTypography,
            shapes = QuantumShapes,
            content = content
        )
    }
}
