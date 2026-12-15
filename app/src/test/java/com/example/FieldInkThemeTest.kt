package com.example

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.UserAppearanceConfig
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.resolveColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric: org.json is only a stub in plain JVM tests.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldInkThemeTest {

  private fun scheme(id: String, dark: Boolean): ColorScheme =
    resolveColorScheme(UserAppearanceConfig(selectedThemeId = id), systemDarkTheme = dark)

  @Test
  fun `field ink preset exists, is first and is a light theme`() {
    assertEquals("field_ink", BuiltInThemePreset.FIELD_INK.id)
    assertEquals(BuiltInThemePreset.FIELD_INK, BuiltInThemePreset.fromId("field_ink"))
    assertEquals(BuiltInThemePreset.FIELD_INK, BuiltInThemePreset.entries.first())
    assertEquals(false, BuiltInThemePreset.FIELD_INK.isDark)
  }

  @Test
  fun `field ink is the default and the fallback for unknown ids`() {
    assertEquals(BuiltInThemePreset.FIELD_INK.id, UserAppearanceConfig().selectedThemeId)
    assertEquals(BuiltInThemePreset.FIELD_INK.id, UserAppearanceConfig.fromJsonString(null).selectedThemeId)
    assertEquals(
      BuiltInThemePreset.FIELD_INK.id,
      UserAppearanceConfig.fromJsonString("""{"selectedThemeId":"removed_theme"}""").selectedThemeId,
    )
    // A saved existing theme is kept.
    assertEquals(
      BuiltInThemePreset.QUIET_PAPER.id,
      UserAppearanceConfig.fromJsonString("""{"selectedThemeId":"quiet_paper"}""").selectedThemeId,
    )
    for (dark in listOf(false, true)) {
      assertEquals(scheme("field_ink", dark), resolveColorScheme(UserAppearanceConfig(), dark))
      assertEquals(scheme("field_ink", dark), scheme("removed_theme", dark))
    }
  }

  @Test
  fun `field ink stays light when the phone is in dark mode and system auto is unchanged`() {
    assertEquals(Color(0xFFF4F5F7), scheme("field_ink", false).background)
    assertEquals(Color(0xFFF4F5F7), scheme("field_ink", true).background)
    // A new user on a dark phone gets the light default.
    assertEquals(Color(0xFFF4F5F7), resolveColorScheme(UserAppearanceConfig(), systemDarkTheme = true).background)
    assertNotEquals(scheme("field_ink", false).background, scheme("system_auto", false).background)
    assertNotEquals(scheme("system_auto", false).background, scheme("system_auto", true).background)
  }

  @Test
  fun `every preset id still resolves to its own preset`() {
    for (preset in BuiltInThemePreset.entries) {
      assertEquals(preset, BuiltInThemePreset.fromId(preset.id))
      assertEquals(preset.id, UserAppearanceConfig.fromJsonString("""{"selectedThemeId":"${preset.id}"}""").selectedThemeId)
    }
  }

  @Test
  fun `field ink key pairs meet wcag contrast`() {
    for (dark in listOf(false, true)) {
      val c = scheme("field_ink", dark)
      val pairs = listOf(
        Triple("onPrimary/primary", c.onPrimary to c.primary, 4.5),
        Triple("onPrimaryContainer/primaryContainer", c.onPrimaryContainer to c.primaryContainer, 4.5),
        Triple("onSecondary/secondary", c.onSecondary to c.secondary, 4.5),
        Triple("onSecondaryContainer/secondaryContainer", c.onSecondaryContainer to c.secondaryContainer, 4.5),
        Triple("onTertiary/tertiary", c.onTertiary to c.tertiary, 4.5),
        Triple("onTertiaryContainer/tertiaryContainer", c.onTertiaryContainer to c.tertiaryContainer, 4.5),
        Triple("onError/error", c.onError to c.error, 4.5),
        Triple("onErrorContainer/errorContainer", c.onErrorContainer to c.errorContainer, 4.5),
        Triple("error/errorContainer", c.error to c.errorContainer, 4.5),
        Triple("onSurface/surface", c.onSurface to c.surface, 4.5),
        Triple("onSurfaceVariant/surface", c.onSurfaceVariant to c.surface, 4.5),
        Triple("onSurfaceVariant/surfaceVariant", c.onSurfaceVariant to c.surfaceVariant, 4.5),
        Triple("onBackground/background", c.onBackground to c.background, 4.5),
        Triple("inverseOnSurface/inverseSurface", c.inverseOnSurface to c.inverseSurface, 4.5),
        Triple("outline/surface", c.outline to c.surface, 3.0),
      )
      for ((name, colors, min) in pairs) {
        val ratio = contrastRatio(colors.first, colors.second)
        assertTrue("$name (dark=$dark) is $ratio, needs $min", ratio >= min)
      }
    }
  }
}
