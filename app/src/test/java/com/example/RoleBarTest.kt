package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.model.WorkspaceRole
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.CustomThemeDefinition
import com.example.data.preferences.UserAppearanceConfig
import com.example.ui.components.RoleBar
import com.example.ui.components.roleBarContentColor
import com.example.ui.theme.SalarySaathiTheme
import com.example.ui.theme.buildCustomColorScheme
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.resolveColorScheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The role must be readable on a 320 dp phone, with large text and long company names. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text measurement; the legacy mode does not measure glyphs.
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class RoleBarTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val titles = mapOf(
    WorkspaceRole.OWNER to "Owner dashboard",
    WorkspaceRole.MANAGER to "Manager dashboard",
    WorkspaceRole.STAFF to "Staff dashboard",
  )
  private val longName = "Shree Ganesh Electricals and Hardware Trading Company Private Limited"

  @Test
  fun `each role shows its own dashboard name and follows a role change`() {
    var role by mutableStateOf(WorkspaceRole.OWNER)
    composeRule.setContent { SalarySaathiTheme { RoleBar(role, "Sharma Traders") } }

    for ((shown, title) in titles) {
      role = shown
      composeRule.waitForIdle()
      composeRule.onNodeWithText(title, useUnmergedTree = true).assertIsDisplayed()
      titles.values.filter { it != title }.forEach {
        composeRule.onNodeWithText(it, useUnmergedTree = true).assertDoesNotExist()
      }
      composeRule.onNodeWithContentDescription("You are using the $title of Sharma Traders")
        .assertIsDisplayed()
        .assertHasNoClickAction()
    }
  }

  @Test
  fun `role is never cut and the company stays visible at 320 and 360 dp with large text`() {
    var role by mutableStateOf(WorkspaceRole.OWNER)
    var company by mutableStateOf("Sharma Traders")
    var barWidth by mutableStateOf(320.dp)
    var fontScale by mutableFloatStateOf(1f)
    composeRule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        SalarySaathiTheme { Box(Modifier.width(barWidth)) { RoleBar(role, company) } }
      }
    }

    for (width in listOf(320.dp, 360.dp)) {
      for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
        for (name in listOf("Sharma Traders", longName)) {
          for ((shown, title) in titles) {
            barWidth = width
            fontScale = scale
            company = name
            role = shown
            composeRule.waitForIdle()
            val case = "'$title' with '$name' at $width and font scale $scale"
            val layout = textLayoutOf(title)
            assertFalse("$case is cut", layout.didOverflowHeight)
            assertTrue("$case breaks inside a word", layout.lineCount <= 2)
            for (line in 0 until layout.lineCount) {
              assertTrue("$case is too wide", layout.getLineRight(line) <= layout.size.width + 0.5f)
            }
            val bounds = composeRule.onNodeWithText(name, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$case hides the company", bounds.width >= 40.dp)
          }
        }
      }
    }
  }

  @Test
  fun `bar stays one compact line at normal text size, also with a long company name`() {
    composeRule.setContent {
      SalarySaathiTheme { Box(Modifier.width(320.dp)) { RoleBar(WorkspaceRole.MANAGER, longName) } }
    }
    val bar = composeRule.onNodeWithContentDescription("You are using the Manager dashboard of $longName")
    assertTrue(bar.getUnclippedBoundsInRoot().height <= 37.dp)
    assertTrue(textLayoutOf(longName).isLineEllipsized(0))
  }

  @Test
  fun `bar text has 4_5 to 1 contrast in every theme`() {
    val schemes = BuiltInThemePreset.entries.flatMap { preset ->
      listOf(false, true).map { dark -> resolveColorScheme(UserAppearanceConfig(selectedThemeId = preset.id), dark) }
    } + buildCustomColorScheme(CustomThemeDefinition(name = "Mid grey", primaryHex = "#7A7A7A"))
    for (scheme in schemes) {
      val ratio = contrastRatio(roleBarContentColor(scheme), scheme.primary)
      assertTrue("${scheme.primary}: $ratio", ratio >= 4.5)
    }
  }

  private fun textLayoutOf(text: String): TextLayoutResult {
    val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
    val results = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
  }
}
