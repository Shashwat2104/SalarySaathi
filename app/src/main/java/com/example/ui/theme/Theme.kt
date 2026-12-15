package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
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

// Field Ink: the app default. secondary = money in, tertiary = pending, error = money out.
private val FieldInkLightColorScheme = lightColorScheme(
  primary = Color(0xFF2B2A8C),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFDDDEFF),
  onPrimaryContainer = Color(0xFF16135E),
  inversePrimary = Color(0xFFC0C1FF),
  secondary = Color(0xFF004436),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFA8E8CD),
  onSecondaryContainer = Color(0xFF00382A),
  tertiary = Color(0xFF8A4B00),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFDCA8),
  onTertiaryContainer = Color(0xFF4A2600),
  error = Color(0xFFC42B2B),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFE2DE),
  onErrorContainer = Color(0xFF690005),
  background = Color(0xFFF4F5F7),
  onBackground = Color(0xFF0B1220),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0B1220),
  surfaceVariant = Color(0xFFE4E7EC),
  onSurfaceVariant = Color(0xFF3A4250),
  surfaceTint = Color(0xFF2B2A8C),
  inverseSurface = Color(0xFF1C222C),
  inverseOnSurface = Color(0xFFF1F3F6),
  outline = Color(0xFF5E6675),
  outlineVariant = Color(0xFFC3C8D1),
  scrim = Color(0xFF000000),
  surfaceBright = Color(0xFFFFFFFF),
  surfaceContainer = Color(0xFFEEF0F3),
  surfaceContainerHigh = Color(0xFFEAECEF),
  surfaceContainerHighest = Color(0xFFE5E8EC),
  surfaceContainerLow = Color(0xFFF8F9FA),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceDim = Color(0xFFE5E8EC),
)

fun buildCustomColorScheme(theme: CustomThemeDefinition): ColorScheme {
  val primary = ColorContrastUtils.parseHexOrDefault(theme.primaryHex, InkPrimary)
  val secondary = ColorContrastUtils.parseHexOrDefault(theme.secondaryHex, EmeraldAccent)
  val background = ColorContrastUtils.parseHexOrDefault(theme.backgroundHex, if (theme.isDark) CanvasDark else CanvasLight)
  val surface = ColorContrastUtils.parseHexOrDefault(theme.surfaceHex, if (theme.isDark) SurfaceDark else SurfaceLight)
  // Contrast rules: text 4.5:1 on surface and background, borders 3:1 on surface.
  val text = ensureContrast(ColorContrastUtils.parseHexOrDefault(theme.textHex, onColorFor(surface)), surface, 4.5)
  val textOnBackground = ensureContrast(text, background, 4.5)
  val rawBorder = ColorContrastUtils.parseHexOrDefault(theme.borderHex, if (theme.isDark) HairlineDark else HairlineLight)
  // Only `outline` (input borders) needs 3:1. Hairlines (`outlineVariant`) stay soft, as in the built-in themes.
  val outlineColor = listOf(rawBorder, if (theme.isDark) OutlineDark else OutlineLight)
    .firstOrNull { contrastRatio(it, surface) >= 3.0 } ?: onColorFor(surface)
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
  val onSurfaceVariant = ensureContrast(lerp(surface, text, 0.72f), surface, 4.5)
  val primaryContainer = primary.copy(alpha = if (theme.isDark) 0.28f else 0.14f)
  val secondaryContainer = secondary.copy(alpha = if (theme.isDark) 0.28f else 0.14f)
  val tertiaryContainer = accent.copy(alpha = if (theme.isDark) 0.28f else 0.16f)

  return if (theme.isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = onColorFor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = text,
      secondary = secondary,
      onSecondary = onColorFor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = text,
      tertiary = accent,
      onTertiary = onColorFor(accent),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = text,
      error = Color(0xFFFCA5A5),
      onError = Color(0xFF7F1D1D),
      errorContainer = Color(0xFF450A0A),
      onErrorContainer = Color(0xFFFEE2E2),
      background = background,
      onBackground = textOnBackground,
      surface = surface,
      onSurface = text,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = background,
      surfaceContainerLow = surface,
      surfaceContainer = surfaceVariant,
      outline = outlineColor,
      outlineVariant = rawBorder,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = onColorFor(primary),
      primaryContainer = primaryContainer,
      onPrimaryContainer = text,
      secondary = secondary,
      onSecondary = onColorFor(secondary),
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = text,
      tertiary = accent,
      onTertiary = onColorFor(accent),
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = text,
      error = CrimsonError,
      onError = Color.White,
      errorContainer = CrimsonSoft,
      onErrorContainer = OnCrimsonSoft,
      background = background,
      onBackground = textOnBackground,
      surface = surface,
      onSurface = text,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = surface,
      surfaceContainerLow = background,
      surfaceContainer = surfaceVariant,
      outline = outlineColor,
      outlineVariant = rawBorder,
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
    // null is an unknown id: it gets the app default theme.
    // The app default is always light; it does not follow the phone's dark mode.
    BuiltInThemePreset.FIELD_INK, null -> FieldInkLightColorScheme
    BuiltInThemePreset.SYSTEM_AUTO -> if (systemDarkTheme) DarkColorScheme else LightColorScheme
  }
}

// Design system 2.3. 12 dp is medium because it is the most common radius in the screens.
val SalarySaathiShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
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

  // Bar icons follow the app theme, not the phone's dark mode, so they stay readable on every theme.
  val view = LocalView.current
  if (!view.isInEditMode) {
    val lightBars = colorScheme.background.luminance() > 0.5f
    SideEffect {
      val window = view.context.findActivity()?.window ?: return@SideEffect
      WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = lightBars
        isAppearanceLightNavigationBars = lightBars
      }
      // On API 26-28 enableEdgeToEdge draws a solid nav scrim from the phone mode; match it to the icons.
      if (Build.VERSION.SDK_INT in 26..28) {
        @Suppress("DEPRECATION")
        window.navigationBarColor = if (lightBars) 0xE6FFFFFF.toInt() else 0x801B1B1B.toInt()
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = typography,
    shapes = SalarySaathiShapes,
    content = content,
  )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
