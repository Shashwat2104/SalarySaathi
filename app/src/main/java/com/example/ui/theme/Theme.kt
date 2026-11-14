package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
  primary = IndigoPrimary,
  onPrimary = Color.White,
  primaryContainer = IndigoContainer,
  onPrimaryContainer = OnIndigoContainer,
  secondary = EmeraldAccent,
  onSecondary = Color.White,
  secondaryContainer = EmeraldContainer,
  onSecondaryContainer = OnEmeraldContainer,
  tertiary = SaffronAccent,
  onTertiary = Color.White,
  tertiaryContainer = SaffronContainer,
  onTertiaryContainer = OnSaffronContainer,
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonContainer,
  onErrorContainer = OnCrimsonContainer,
  background = CanvasLight,
  onBackground = TextPrimaryLight,
  surface = SurfaceLight,
  onSurface = TextPrimaryLight,
  surfaceVariant = SurfaceVariantLight,
  onSurfaceVariant = TextSecondaryLight,
  outline = OutlineLight,
)

private val DarkColorScheme = darkColorScheme(
  primary = IndigoPrimaryDark,
  onPrimary = Color(0xFF0A1D38),
  primaryContainer = IndigoContainerDark,
  onPrimaryContainer = Color(0xFFDCE6F7),
  secondary = EmeraldAccentDark,
  onSecondary = Color(0xFF022C22),
  secondaryContainer = EmeraldContainerDark,
  onSecondaryContainer = Color(0xFFD1FAE5),
  tertiary = SaffronAccentDark,
  onTertiary = Color(0xFF451A03),
  tertiaryContainer = SaffronContainerDark,
  onTertiaryContainer = Color(0xFFFEF3C7),
  error = Color(0xFFFCA5A5),
  onError = Color(0xFF7F1D1D),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2),
  background = CanvasDark,
  onBackground = TextPrimaryDark,
  surface = SurfaceDark,
  onSurface = TextPrimaryDark,
  surfaceVariant = SurfaceVariantDark,
  onSurfaceVariant = TextSecondaryDark,
  outline = OutlineDark,
)

val SalarySaathiShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SalarySaathiTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SalarySaathiTypography,
    shapes = SalarySaathiShapes,
    content = content,
  )
}
