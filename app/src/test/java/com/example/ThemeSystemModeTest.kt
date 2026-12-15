package com.example

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.UserAppearanceConfig
import com.example.ui.theme.FollowAppThemeNightMode
import com.example.ui.theme.SalarySaathiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Inside the app theme, isSystemInDarkTheme() follows the app theme, so sheet and dialog bar icons match it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "night")
class ThemeSystemModeTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun darkInsideTheme(config: UserAppearanceConfig): Boolean? {
    var dark: Boolean? = null
    composeRule.setContent {
      SalarySaathiTheme(appearanceConfig = config) { FollowAppThemeNightMode { dark = isSystemInDarkTheme() } }
    }
    composeRule.waitForIdle()
    return dark
  }

  @Test
  fun `default field ink on a night phone reads as light`() {
    assertEquals(false, darkInsideTheme(UserAppearanceConfig()))
  }

  @Test
  fun `midnight graphite reads as dark`() {
    assertEquals(true, darkInsideTheme(UserAppearanceConfig(selectedThemeId = BuiltInThemePreset.MIDNIGHT_GRAPHITE.id)))
  }

  @Test
  fun `system auto on a night phone reads as dark`() {
    assertEquals(true, darkInsideTheme(UserAppearanceConfig(selectedThemeId = BuiltInThemePreset.SYSTEM_AUTO.id)))
  }
}
