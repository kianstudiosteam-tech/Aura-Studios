package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
  primary = AccentCyan,
  onPrimary = Color(0xFF041016),
  primaryContainer = StudioSurfaceVariant,
  onPrimaryContainer = AccentCyan,
  secondary = AccentBlue,
  onSecondary = Color.White,
  secondaryContainer = StudioSurfaceElevated,
  onSecondaryContainer = TextPrimary,
  tertiary = AccentAmber,
  onTertiary = Color.Black,
  background = StudioBackground,
  onBackground = TextPrimary,
  surface = StudioSurface,
  onSurface = TextPrimary,
  surfaceVariant = StudioCard,
  onSurfaceVariant = TextSecondary,
  outline = StudioCardBorder,
  outlineVariant = StudioHairline,
  error = AccentRed,
  onError = Color.White
)

val StudioShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit
) {
  MaterialTheme(
    colorScheme = StudioDarkColorScheme,
    typography = Typography,
    shapes = StudioShapes,
    content = content
  )
}
