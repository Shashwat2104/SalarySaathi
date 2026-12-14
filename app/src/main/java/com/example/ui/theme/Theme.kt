package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.ColorContrastUtils
import com.example.data.preferences.CustomThemeDefinition
import com.example.data.preferences.UserAppearanceConfig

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

private val WarmSandColorScheme = lightColorScheme(
  primary = Color(0xFF7C2D12),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFFFEDD5),
  onPrimaryContainer = Color(0xFF7C2D12),
  secondary = Color(0xFF15803D),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFDCFCE7),
  onSecondaryContainer = Color(0xFF14532D),
  tertiary = Color(0xFFB45309),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFEF3C7),
  onTertiaryContainer = Color(0xFF78350F),
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonSoft,
  onErrorContainer = OnCrimsonSoft,
  background = Color(0xFFFBF7F0),
  onBackground = Color(0xFF291D14),
  surface = Color(0xFFFFFDF9),
  onSurface = Color(0xFF291D14),
  surfaceVariant = Color(0xFFF3EAE0),
  onSurfaceVariant = Color(0xFF6B584A),
  surfaceContainerLowest = Color(0xFFFFFDF9),
  surfaceContainerLow = Color(0xFFFBF7F0),
  surfaceContainer = Color(0xFFF3EAE0),
  outline = Color(0xFF8F7B66),
  outlineVariant = Color(0xFFE7DCD0),
)

private val ForestLedgerColorScheme = lightColorScheme(
  primary = Color(0xFF065F46),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD1FAE5),
  onPrimaryContainer = Color(0xFF064E3B),
  secondary = Color(0xFF0D9488),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFCCFBF1),
  onSecondaryContainer = Color(0xFF134E4A),
  tertiary = Color(0xFFD97706),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFEF3C7),
  onTertiaryContainer = Color(0xFF92400E),
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonSoft,
  onErrorContainer = OnCrimsonSoft,
  background = Color(0xFFF3F8F5),
  onBackground = Color(0xFF0D241C),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0D241C),
  surfaceVariant = Color(0xFFE6F0EB),
  onSurfaceVariant = Color(0xFF476358),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF3F8F5),
  surfaceContainer = Color(0xFFE6F0EB),
  outline = Color(0xFF6E8F80),
  outlineVariant = Color(0xFFD7E6DF),
)

private val OceanSlateColorScheme = darkColorScheme(
  primary = Color(0xFF38BDF8),
  onPrimary = Color(0xFF082F49),
  primaryContainer = Color(0xFF0C4A6E),
  onPrimaryContainer = Color(0xFFE0F2FE),
  secondary = Color(0xFF2DD4BF),
  onSecondary = Color(0xFF042F2E),
  secondaryContainer = Color(0xFF115E59),
  onSecondaryContainer = Color(0xFFCCFBF1),
  tertiary = Color(0xFFFBBF24),
  onTertiary = Color(0xFF451A03),
  tertiaryContainer = Color(0xFF78350F),
  onTertiaryContainer = Color(0xFFFEF3C7),
  error = Color(0xFFFCA5A5),
  onError = Color(0xFF7F1D1D),
  errorContainer = Color(0xFF450A0A),
  onErrorContainer = Color(0xFFFEE2E2),
  background = Color(0xFF071321),
  onBackground = Color(0xFFF0F9FF),
  surface = Color(0xFF0F2138),
  onSurface = Color(0xFFF0F9FF),
  surfaceVariant = Color(0xFF163050),
  onSurfaceVariant = Color(0xFF94B4D1),
  surfaceContainerLowest = Color(0xFF071321),
  surfaceContainerLow = Color(0xFF0F2138),
  surfaceContainer = Color(0xFF163050),
  outline = Color(0xFF4F7AAE),
  outlineVariant = Color(0xFF1D395B),
)

private val HighContrastColorScheme = lightColorScheme(
  primary = Color(0xFF000000),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0E7FF),
  onPrimaryContainer = Color(0xFF000000),
  secondary = Color(0xFF047857),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFD1FAE5),
  onSecondaryContainer = Color(0xFF000000),
  tertiary = Color(0xFFB45309),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFEF3C7),
  onTertiaryContainer = Color(0xFF000000),
  error = Color(0xFFB91C1C),
  onError = Color.White,
  errorContainer = Color(0xFFFEE2E2),
  onErrorContainer = Color(0xFF000000),
  background = Color(0xFFFFFFFF),
  onBackground = Color(0xFF000000),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF000000),
  surfaceVariant = Color(0xFFE5E7EB),
  onSurfaceVariant = Color(0xFF1F2937),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF9FAFB),
  surfaceContainer = Color(0xFFE5E7EB),
  outline = Color(0xFF111827),
  outlineVariant = Color(0xFF4B5563),
)

fun buildCustomColorScheme(theme: CustomThemeDefinition): ColorScheme {
  val primary = ColorContrastUtils.parseHexOrDefault(theme.primaryHex, InkPrimary)
  val secondary = ColorContrastUtils.parseHexOrDefault(theme.secondaryHex, EmeraldAccent)
  val background = ColorContrastUtils.parseHexOrDefault(theme.backgroundHex, if (theme.isDark) CanvasDark else CanvasLight)
  val surface = ColorContrastUtils.parseHexOrDefault(theme.surfaceHex, if (theme.isDark) SurfaceDark else SurfaceLight)
  val text = ColorContrastUtils.parseHexOrDefault(theme.textHex, ColorContrastUtils.readableOnColor(surface))
  val border = ColorContrastUtils.parseHexOrDefault(theme.borderHex, if (theme.isDark) HairlineDark else HairlineLight)
  val accent = ColorContrastUtils.parseHexOrDefault(theme.accentHex, AmberAccent)

  val surfaceVariant = if (theme.isDark) {
    Color(
      red = (surface.red + 0.06f).coerceAtMost(1f),
      green = (surface.green + 0.06f).coerceAtMost(1f),
      blue = (surface.blue + 0.06f).coerceAtMost(1f),
      alpha = 1f,
    )
  } else {
    Color(
      red = (surface.red - 0.05f).coerceAtLeast(0f),
      green = (surface.green - 0.05f).coerceAtLeast(0f),
      blue = (surface.blue - 0.05f).coerceAtLeast(0f),
      alpha = 1f,
    )
  }
  val onSurfaceVariant = text.copy(alpha = 0.72f)
  val primaryContainer = primary.copy(alpha = if (theme.isDark) 0.28f else 0.14f)
  val secondaryContainer = secondary.copy(alpha = if (theme.isDark) 0.28f else 0.14f)
  val tertiaryContainer = accent.copy(alpha = if (theme.isDark) 0.28f else 0.16f)

  return if (theme.isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = ColorContrastUtils.readableOnColor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = text,
      secondary = secondary,
      onSecondary = ColorContrastUtils.readableOnColor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = text,
      tertiary = accent,
      onTertiary = ColorContrastUtils.readableOnColor(accent),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = text,
      error = Color(0xFFFCA5A5),
      onError = Color(0xFF7F1D1D),
      errorContainer = Color(0xFF450A0A),
      onErrorContainer = Color(0xFFFEE2E2),
      background = background,
      onBackground = text,
      surface = surface,
      onSurface = text,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = background,
      surfaceContainerLow = surface,
      surfaceContainer = surfaceVariant,
      outline = border,
      outlineVariant = border,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = ColorContrastUtils.readableOnColor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = text,
      secondary = secondary,
      onSecondary = ColorContrastUtils.readableOnColor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = text,
      tertiary = accent,
      onTertiary = ColorContrastUtils.readableOnColor(accent),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = text,
      error = CrimsonError,
      onError = Color.White,
      errorContainer = CrimsonSoft,
      onErrorContainer = OnCrimsonSoft,
      background = background,
      onBackground = text,
      surface = surface,
      onSurface = text,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = surface,
      surfaceContainerLow = background,
      surfaceContainer = surfaceVariant,
      outline = border,
      outlineVariant = border,
    )
  }
}

fun resolveColorScheme(
  config: UserAppearanceConfig,
  systemDarkTheme: Boolean,
): ColorScheme {
  val custom = config.activeCustomTheme()
  if (custom != null) return buildCustomColorScheme(custom)

  return when (BuiltInThemePreset.fromId(config.selectedThemeId)) {
    BuiltInThemePreset.QUIET_PAPER -> LightColorScheme
    BuiltInThemePreset.MIDNIGHT_GRAPHITE -> DarkColorScheme
    BuiltInThemePreset.WARM_SAND -> WarmSandColorScheme
    BuiltInThemePreset.FOREST_LEDGER -> ForestLedgerColorScheme
    BuiltInThemePreset.OCEAN_SLATE -> OceanSlateColorScheme
    BuiltInThemePreset.HIGH_CONTRAST -> HighContrastColorScheme
    BuiltInThemePreset.SYSTEM_AUTO, null -> if (systemDarkTheme) DarkColorScheme else LightColorScheme
  }
}

val SalarySaathiShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun SalarySaathiTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  appearanceConfig: UserAppearanceConfig = UserAppearanceConfig(),
  customFontFamily: FontFamily? = null,
  content: @Composable () -> Unit,
) {
  val colorScheme = remember(appearanceConfig.selectedThemeId, appearanceConfig.customThemes, darkTheme) {
    resolveColorScheme(appearanceConfig, darkTheme)
  }
  val typography = remember(appearanceConfig.selectedFontId, appearanceConfig.fontScale, customFontFamily) {
    val (heading, body) = resolveFontPair(appearanceConfig.selectedFontId, customFontFamily)
    buildSalarySaathiTypography(heading, body, appearanceConfig.fontScale)
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = typography,
    shapes = SalarySaathiShapes,
    content = content,
  )
}
