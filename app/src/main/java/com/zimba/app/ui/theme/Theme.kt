package com.zimba.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZimbaDarkColorScheme = darkColorScheme(
    primary = ZimbaForestGreen,
    onPrimary = Color.Black,
    primaryContainer = ZimbaCardElevated,
    onPrimaryContainer = ZimbaLightGreen,
    secondary = ZimbaNeonGreen,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF173822),
    onSecondaryContainer = ZimbaLightGreen,
    tertiary = ZimbaLightGreen,
    onTertiary = Color.Black,
    background = ZimbaCharcoal,
    onBackground = ZimbaTextPrimary,
    surface = ZimbaCardSurface,
    onSurface = ZimbaTextPrimary,
    surfaceVariant = ZimbaCardElevated,
    onSurfaceVariant = ZimbaTextSecondary,
    outline = ZimbaCardBorder,
    error = ZimbaErrorRed,
    onError = Color.White
)

private val ZimbaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun ZimbaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZimbaDarkColorScheme,
        typography = ZimbaTypography,
        shapes = ZimbaShapes,
        content = content
    )
}
