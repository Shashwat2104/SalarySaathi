package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.BuiltInFontOption
import com.example.data.preferences.FontSizePreset

val PlusJakartaSans = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val InterBody = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
)

val JetBrainsMono = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Normal),
  Font(R.font.jetbrains_mono, FontWeight.Medium),
  Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val RobotoFont = FontFamily(
  Font(R.font.roboto, FontWeight.Normal),
  Font(R.font.roboto, FontWeight.Medium),
  Font(R.font.roboto, FontWeight.SemiBold),
  Font(R.font.roboto, FontWeight.Bold),
)

val MerriweatherFont = FontFamily(
  Font(R.font.merriweather, FontWeight.Normal),
  Font(R.font.merriweather, FontWeight.Medium),
  Font(R.font.merriweather, FontWeight.SemiBold),
  Font(R.font.merriweather, FontWeight.Bold),
)

val NunitoFont = FontFamily(
  Font(R.font.nunito, FontWeight.Normal),
  Font(R.font.nunito, FontWeight.Medium),
  Font(R.font.nunito, FontWeight.SemiBold),
  Font(R.font.nunito, FontWeight.Bold),
)

fun resolveFontPair(
  selectedFontId: String,
  customFontFamily: FontFamily? = null,
): Pair<FontFamily, FontFamily> {
  if (customFontFamily != null && !selectedFontId.startsWith("builtin_")) {
    return customFontFamily to customFontFamily
  }
  return when (BuiltInFontOption.fromId(selectedFontId)) {
    BuiltInFontOption.ROBOTO -> RobotoFont to RobotoFont
    BuiltInFontOption.MERRIWEATHER -> MerriweatherFont to MerriweatherFont
    BuiltInFontOption.NUNITO -> NunitoFont to NunitoFont
    BuiltInFontOption.JETBRAINS_MONO -> JetBrainsMono to JetBrainsMono
    BuiltInFontOption.DEFAULT_PLUS_JAKARTA, null -> PlusJakartaSans to InterBody
  }
}

fun buildSalarySaathiTypography(
  headingFont: FontFamily = PlusJakartaSans,
  bodyFont: FontFamily = InterBody,
  fontScale: Float = FontSizePreset.DEFAULT.scale,
): Typography {
  val scale = fontScale.coerceIn(FontSizePreset.MIN_SCALE, FontSizePreset.MAX_SCALE)
  fun Float.scaled() = (this * scale).sp

  return Typography(
    displaySmall = TextStyle(
      fontFamily = headingFont,
      fontWeight = FontWeight.Bold,
      fontSize = 32f.scaled(),
      lineHeight = 38f.scaled(),
      letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
      fontFamily = headingFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 24f.scaled(),
      lineHeight = 30f.scaled(),
      letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
      fontFamily = headingFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 21f.scaled(),
      lineHeight = 28f.scaled(),
      letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
      fontFamily = headingFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 18f.scaled(),
      lineHeight = 24f.scaled(),
      letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
      fontFamily = headingFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 16f.scaled(),
      lineHeight = 22f.scaled(),
    ),
    titleSmall = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 14f.scaled(),
      lineHeight = 20f.scaled(),
    ),
    bodyLarge = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.Normal,
      fontSize = 15f.scaled(),
      lineHeight = 22f.scaled(),
    ),
    bodyMedium = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.Normal,
      fontSize = 14f.scaled(),
      lineHeight = 21f.scaled(),
    ),
    bodySmall = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.Normal,
      fontSize = 12f.scaled(),
      lineHeight = 17f.scaled(),
    ),
    labelLarge = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 14f.scaled(),
      lineHeight = 20f.scaled(),
    ),
    labelMedium = TextStyle(
      fontFamily = bodyFont,
      fontWeight = FontWeight.Medium,
      fontSize = 12f.scaled(),
      lineHeight = 16f.scaled(),
    ),
    labelSmall = TextStyle(
      fontFamily = if (bodyFont == JetBrainsMono || headingFont != PlusJakartaSans) bodyFont else JetBrainsMono,
      fontWeight = FontWeight.Medium,
      fontSize = 11f.scaled(),
      lineHeight = 15f.scaled(),
    ),
  )
}

val SalarySaathiTypography = buildSalarySaathiTypography()
