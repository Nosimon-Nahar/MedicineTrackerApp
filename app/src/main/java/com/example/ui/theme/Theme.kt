package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepSageGreen,
    onPrimary = Color.White,
    primaryContainer = PaleSageMist,
    onPrimaryContainer = DeepForestCharcoal,
    secondary = CalmTealAccent,
    onSecondary = Color.White,
    secondaryContainer = PaleSageMist,
    onSecondaryContainer = DeepForestCharcoal,
    tertiary = SoftCoralAccent,
    onTertiary = Color.White,
    tertiaryContainer = SoftCoralBg,
    onTertiaryContainer = SoftCoralText,
    background = WarmCreamBg,
    onBackground = DeepForestCharcoal,
    surface = SoftAlabasterCard,
    onSurface = DeepForestCharcoal,
    surfaceVariant = SoftAlabasterWarm,
    onSurfaceVariant = MutedOliveGray,
    surfaceContainerLowest = SoftAlabasterCard,
    surfaceContainerLow = WarmCreamBg,
    surfaceContainer = SoftAlabasterWarm,
    surfaceContainerHigh = PaleSageMist,
    surfaceContainerHighest = PaleSageMist,
    surfaceDim = SoftAlabasterWarm,
    surfaceBright = SoftAlabasterCard,
    outline = WarmSandBorder,
    outlineVariant = WarmSandBorder,
    error = SoftCoralText,
    onError = Color.White,
    errorContainer = SoftCoralBg,
    onErrorContainer = SoftCoralText,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSagePrimary,
    onPrimary = Color(0xFF102417),
    primaryContainer = Color(0xFF23372A),
    onPrimaryContainer = DarkInk,
    secondary = DarkTealAccent,
    onSecondary = Color(0xFF0E2928),
    secondaryContainer = Color(0xFF233229),
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFFEA9078),
    onTertiary = Color(0xFF3A1810),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF2B3932),
    surfaceContainerHighest = Color(0xFF32423A),
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFF5B19E),
    onError = Color(0xFF3A1810),
    errorContainer = DarkCoralBg,
    onErrorContainer = Color(0xFFF5B19E),
)

val DoseKeeperShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

val LocalDoseKeeperColors = staticCompositionLocalOf { LightDoseKeeperSemanticColors }

object DoseKeeperTheme {
    val colors: DoseKeeperSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDoseKeeperColors.current
}

@Composable
fun DoseKeeperTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkDoseKeeperSemanticColors else LightDoseKeeperSemanticColors

    CompositionLocalProvider(LocalDoseKeeperColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DoseKeeperTypography,
            shapes = DoseKeeperShapes,
            content = content,
        )
    }
}
