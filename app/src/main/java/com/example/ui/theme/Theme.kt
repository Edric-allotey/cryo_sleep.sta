package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorSafeOn = androidx.compose.ui.graphics.Color(0xFF04261D)

private val CryoBagDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    tertiary = StatusSafe,
    onTertiary = ColorSafeOn,
    tertiaryContainer = StatusSafeContainer,
    onTertiaryContainer = StatusSafe,
    background = SlateCanvas,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SlateCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
    error = StatusAlert,
    onError = SlateCanvas,
    errorContainer = StatusAlertContainer,
    onErrorContainer = StatusAlert
)

private val CryoBagShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CryoBagTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CryoBagDarkColorScheme,
        typography = CryoBagTypography,
        shapes = CryoBagShapes,
        content = content
    )
}
