package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.preferences.ColorContrastUtils
import kotlin.math.max
import kotlin.math.min

/** WCAG contrast ratio between two opaque colours: 1.0 (same) to 21.0 (black on white). */
fun contrastRatio(a: Color, b: Color): Double {
  val la = ColorContrastUtils.relativeLuminance(a)
  val lb = ColorContrastUtils.relativeLuminance(b)
  return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private val NearBlack = Color(0xFF0F172A)

/** White or near-black, whichever has the higher contrast on [background]. */
fun onColorFor(background: Color): Color =
  if (contrastRatio(Color.White, background) >= contrastRatio(NearBlack, background)) Color.White else NearBlack

/** Keeps [fg] when it has at least [minRatio] on [bg]. Otherwise uses the best of white or near-black. */
fun ensureContrast(fg: Color, bg: Color, minRatio: Double): Color =
  if (contrastRatio(fg, bg) >= minRatio) fg else onColorFor(bg)
