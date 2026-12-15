package com.example

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.example.ui.navigation.AppBottomBar
import com.example.ui.navigation.OwnerDestinations
import com.example.ui.theme.SalarySaathiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The owner bar has 5 tabs. Every label must show in full on a 360 dp phone with large system text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text measurement; the legacy mode does not measure glyphs.
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class BottomBarLabelFitTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `owner bar labels show in full at 360 dp for font scale 1_0, 1_3 and 1_5`() {
    var fontScale by mutableFloatStateOf(1f)
    composeRule.setContent {
      val base = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
        SalarySaathiTheme {
          val labels = OwnerDestinations.map { stringResource(it.labelRes) }
          BoxWithConstraints(Modifier.fillMaxWidth()) {
            AppBottomBar(
              destinations = OwnerDestinations,
              labels = labels,
              barWidth = maxWidth,
              selectedIndex = 2,
              onSelect = {},
            )
          }
        }
      }
    }

    val context = RuntimeEnvironment.getApplication()
    val labels = OwnerDestinations.map { context.getString(it.labelRes) }
    for (scale in listOf(1.0f, 1.3f, 1.5f)) {
      fontScale = scale
      composeRule.waitForIdle()
      for (label in labels) {
        val layout = textLayoutOf(label)
        assertEquals("'$label' wraps at font scale $scale", 1, layout.lineCount)
        assertFalse("'$label' is cut with an ellipsis at font scale $scale", layout.isLineEllipsized(0))
        // didOverflowWidth compares against the max constraint, not the glyphs, so check the drawn line end.
        assertTrue(
          "'$label' is too wide at font scale $scale: ${layout.getLineRight(0)} > ${layout.size.width}",
          layout.getLineRight(0) <= layout.size.width + 0.5f,
        )
      }
    }
  }

  private fun textLayoutOf(text: String): TextLayoutResult {
    val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
    val results = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
  }
}
