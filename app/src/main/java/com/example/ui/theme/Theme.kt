package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val QciDarkColorScheme = darkColorScheme(
    primary = CyanSignal,
    onPrimary = OnCyanSignal,
    primaryContainer = CyanSignalContainer,
    onPrimaryContainer = CyanSignal,
    secondary = EmeraldHealthy,
    onSecondary = OnEmerald,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldHealthy,
    tertiary = AmberCaution,
    onTertiary = OnAmber,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberCaution,
    error = CoralCritical,
    onError = OnCoral,
    errorContainer = CoralContainer,
    onErrorContainer = CoralCritical,
    background = ObsidianBg,
    onBackground = InkPrimary,
    surface = SurfaceBase,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceBase,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceHighest,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle
)

private val QciShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun QciProbeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = QciDarkColorScheme,
        typography = QciTypography,
        shapes = QciShapes,
        content = content
    )
}
