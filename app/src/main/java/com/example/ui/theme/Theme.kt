package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SemanticColors(
    val caution: Color,
    val cautionContainer: Color,
    val onCautionContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
)

private val LightSemanticColors = SemanticColors(
    caution = AmberTone,
    cautionContainer = AmberContainer,
    onCautionContainer = AmberInk,
    success = ForestTeal,
    successContainer = SageContainer,
    onSuccessContainer = SageInk,
)

private val DarkSemanticColors = SemanticColors(
    caution = AmberDark,
    cautionContainer = AmberDarkContainer,
    onCautionContainer = AmberDarkInk,
    success = SeafoamPrimary,
    successContainer = SeafoamContainer,
    onSuccessContainer = SeafoamOnContainer,
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColors = lightColorScheme(
    primary = ForestTeal,
    onPrimary = Color.White,
    primaryContainer = SageContainer,
    onPrimaryContainer = SageInk,
    secondary = SageMuted,
    onSecondary = Color.White,
    secondaryContainer = SoftStone,
    onSecondaryContainer = SlateInk,
    tertiary = AmberTone,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberInk,
    background = Parchment,
    onBackground = SlateInk,
    surface = WarmWhite,
    onSurface = SlateInk,
    surfaceVariant = SoftStone,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmWhite,
    surfaceContainer = Color(0xFFF1EFE8),
    surfaceContainerHigh = SoftStone,
    surfaceContainerHighest = Color(0xFFE4E0D6),
    outline = StoneLine,
    outlineVariant = Color(0xFFE5E1D7),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRedInk,
)

private val DarkColors = darkColorScheme(
    primary = SeafoamPrimary,
    onPrimary = SeafoamOnPrimary,
    primaryContainer = SeafoamContainer,
    onPrimaryContainer = SeafoamOnContainer,
    secondary = NightMuted,
    onSecondary = PineNight,
    secondaryContainer = PineSurfaceHigh,
    onSecondaryContainer = NightInk,
    tertiary = AmberDark,
    onTertiary = AmberDarkContainer,
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = AmberDarkInk,
    background = PineNight,
    onBackground = NightInk,
    surface = PineSurface,
    onSurface = NightInk,
    surfaceVariant = PineSurfaceHigh,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = Color(0xFF0C1211),
    surfaceContainerLow = PineSurface,
    surfaceContainer = Color(0xFF1D2725),
    surfaceContainerHigh = PineSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2B3835),
    outline = PineBorder,
    outlineVariant = Color(0xFF263330),
    error = RedDark,
    onError = RedDarkContainer,
    errorContainer = RedDarkContainer,
    onErrorContainer = RedDarkInk,
)

val SteadyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SteadyGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SteadyTypography,
            shapes = SteadyShapes,
            content = content,
        )
    }
}
