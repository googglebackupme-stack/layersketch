package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AkibukiLightColorScheme = lightColorScheme(
  primary = AkibukiColors.LightPrimary,
  onPrimary = Color.White,
  primaryContainer = AkibukiColors.LightPrimaryContainer,
  onPrimaryContainer = AkibukiColors.LightInk,
  secondary = AkibukiColors.LightAmber,
  onSecondary = Color.White,
  secondaryContainer = AkibukiColors.LightAmberContainer,
  onSecondaryContainer = AkibukiColors.LightInk,
  tertiary = AkibukiColors.RecordRed,
  onTertiary = Color.White,
  background = AkibukiColors.LightBackground,
  onBackground = AkibukiColors.LightInk,
  surface = AkibukiColors.LightSurface,
  onSurface = AkibukiColors.LightInk,
  surfaceVariant = AkibukiColors.LightSurfaceSoft,
  onSurfaceVariant = AkibukiColors.LightSecondary,
  outline = AkibukiColors.LightBorder,
  error = AkibukiColors.RecordRed,
  onError = Color.White
)

private val AkibukiDarkColorScheme = darkColorScheme(
  primary = AkibukiColors.DarkPrimary,
  onPrimary = AkibukiColors.DarkBackground,
  primaryContainer = AkibukiColors.DarkPrimaryContainer,
  onPrimaryContainer = AkibukiColors.DarkText,
  secondary = AkibukiColors.DarkAmber,
  onSecondary = AkibukiColors.DarkBackground,
  secondaryContainer = AkibukiColors.DarkAmberContainer,
  onSecondaryContainer = AkibukiColors.DarkAmber,
  tertiary = AkibukiColors.RecordRed,
  onTertiary = Color.White,
  background = AkibukiColors.DarkBackground,
  onBackground = AkibukiColors.DarkText,
  surface = AkibukiColors.DarkSurface,
  onSurface = AkibukiColors.DarkText,
  surfaceVariant = AkibukiColors.DarkSurfaceElevated,
  onSurfaceVariant = AkibukiColors.DarkSecondary,
  outline = AkibukiColors.DarkBorder,
  error = AkibukiColors.RecordRed,
  onError = Color.White
)

private val AkibukiShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = AkibukiLightColorScheme,
    typography = Typography,
    shapes = AkibukiShapes,
    content = content
  )
}

@Composable
fun AkibukiCreatorTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = AkibukiDarkColorScheme,
    typography = Typography,
    shapes = AkibukiShapes,
    content = content
  )
}
