package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MesserLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = SoftBlueSurface,
    onPrimaryContainer = NavyPrimary,
    secondary = AccentBlue,
    onSecondary = PureWhite,
    secondaryContainer = IceBlueSurface,
    onSecondaryContainer = NavyPrimary,
    tertiary = GetGreen,
    onTertiary = PureWhite,
    tertiaryContainer = GetGreenBg,
    onTertiaryContainer = GetGreen,
    error = PayRed,
    onError = PureWhite,
    errorContainer = PayRedBg,
    onErrorContainer = PayRed,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = IceBlueSurface,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = TableHeaderBg
)

val MesserShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MesserHisabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MesserLightColorScheme,
        typography = AppTypography,
        shapes = MesserShapes,
        content = content
    )
}
