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
  primary = InkPrimary,
  onPrimary = Color.White,
  primaryContainer = IndigoSoft,
  onPrimaryContainer = OnIndigoSoft,
  secondary = EmeraldAccent,
  onSecondary = Color.White,
  secondaryContainer = EmeraldSoft,
  onSecondaryContainer = OnEmeraldSoft,
  tertiary = AmberAccent,
  onTertiary = Color.White,
  tertiaryContainer = AmberSoft,
  onTertiaryContainer = OnAmberSoft,
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonSoft,
  onErrorContainer = OnCrimsonSoft,
  background = CanvasLight,
  onBackground = TextPrimaryLight,
  surface = SurfaceLight,
  onSurface = TextPrimaryLight,
  surfaceVariant = SurfaceMutedLight,
  onSurfaceVariant = TextSecondaryLight,
  surfaceContainerLowest = SurfaceLight,
  surfaceContainerLow = CanvasLight,
  surfaceContainer = SurfaceMutedLight,
  outline = OutlineLight,
  outlineVariant = HairlineLight,
)

private val DarkColorScheme = darkColorScheme(
  primary = IndigoAccentDark,
  onPrimary = Color(0xFF0A192F),
  primaryContainer = IndigoSoftDark,
  onPrimaryContainer = Color(0xFFDBEAFE),
  secondary = EmeraldAccentDark,
  onSecondary = Color(0xFF022C22),
  secondaryContainer = EmeraldSoftDark,
  onSecondaryContainer = Color(0xFFD1FAE5),
  tertiary = AmberAccentDark,
  onTertiary = Color(0xFF451A03),
  tertiaryContainer = AmberSoftDark,
  onTertiaryContainer = Color(0xFFFEF3C7),
  error = Color(0xFFFCA5A5),
  onError = Color(0xFF7F1D1D),
  errorContainer = Color(0xFF450A0A),
  onErrorContainer = Color(0xFFFEE2E2),
  background = CanvasDark,
  onBackground = TextPrimaryDark,
  surface = SurfaceDark,
  onSurface = TextPrimaryDark,
  surfaceVariant = SurfaceMutedDark,
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLowest = CanvasDark,
  surfaceContainerLow = SurfaceDark,
  surfaceContainer = SurfaceMutedDark,
  outline = OutlineDark,
  outlineVariant = HairlineDark,
)

val SalarySaathiShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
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
