package com.example

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.activity.ComponentDialog
import com.example.ui.screens.EmployeeFormSheet
import com.example.ui.theme.SalarySaathiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class EmployeeFormDiscardTest {

  @get:Rule
  val composeRule = createComposeRule()

  private var dismissCount = 0

  private fun showForm() {
    composeRule.setContent { FormContent() }
    composeRule.waitForIdle()
  }

  @Composable
  private fun FormContent() {
    SalarySaathiTheme {
      EmployeeFormSheet(
        existing = null,
        branches = emptyList(),
        nextEmployeeNumber = 1,
        onDismiss = { dismissCount++ },
        onSave = { _, _ -> },
      )
    }
  }

  private fun pressCancel() {
    composeRule.onNodeWithText("Cancel").performScrollTo().performClick()
    composeRule.waitForIdle()
  }

  @Test
  fun `Back on an untouched Add staff form closes it without a question`() {
    showForm()
    pressBackOnSheet()
    composeRule.waitForIdle()
    assertEquals(1, dismissCount)
    composeRule.onNodeWithTag("employee_form_discard_confirm").assertDoesNotExist()
  }

  @Test
  fun `Back on an Add staff form with typed data asks before discarding`() {
    showForm()
    composeRule.onNodeWithText("Full name *").performTextInput("Raju Kumar")
    pressBackOnSheet()
    composeRule.waitForIdle()
    assertEquals(0, dismissCount)
    composeRule.onNodeWithTag("employee_form_keep_editing").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(0, dismissCount)

    pressBackOnSheet()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("employee_form_discard_confirm").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(1, dismissCount)
  }

  @Test
  fun `Cancel on an untouched Add staff form closes it without a question`() {
    showForm()
    pressCancel()
    assertEquals(1, dismissCount)
    composeRule.onNodeWithTag("employee_form_discard_confirm").assertDoesNotExist()
  }

  @Test
  fun `Cancel on an Add staff form with typed data asks before discarding`() {
    showForm()
    composeRule.onNodeWithText("Full name *").performTextInput("Raju Kumar")
    pressCancel()
    assertEquals(0, dismissCount)
    composeRule.onNodeWithText("Discard this new staff member?").assertIsDisplayed()
    composeRule.onNodeWithTag("employee_form_keep_editing").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(0, dismissCount)

    pressCancel()
    composeRule.onNodeWithTag("employee_form_discard_confirm").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(1, dismissCount)
  }

  @Test
  fun `A personal detail counts as a change, and a second tap clears it`() {
    showForm()
    composeRule.onNodeWithText("More details", substring = true).performScrollTo().performClick()
    composeRule.onNodeWithTag("employee_choice_O+").performScrollTo().performClick()
    pressCancel()
    assertEquals(0, dismissCount)
    composeRule.onNodeWithTag("employee_form_keep_editing").performClick()

    composeRule.onNodeWithTag("employee_choice_O+").performScrollTo().performClick()
    pressCancel()
    assertEquals(1, dismissCount)
  }

  // Emulates the save and restore of a rotation or a font-size change.
  @Test
  fun `Typed data survives a configuration change and still counts as changed`() {
    val restorationTester = StateRestorationTester(composeRule)
    restorationTester.setContent { FormContent() }
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Full name *").performTextInput("Raju Kumar")

    restorationTester.emulateSavedInstanceStateRestore()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("employee_name_input").assertTextContains("Raju Kumar")
    pressBackOnSheet()
    composeRule.waitForIdle()
    assertEquals(0, dismissCount)
    composeRule.onNodeWithTag("employee_form_discard_confirm").assertIsDisplayed()
  }

  // Espresso is not a unit-test dependency, so send Back to the sheet's own dialog,
  // the same dispatcher a real Back key reaches.
  private fun pressBackOnSheet() {
    composeRule.runOnIdle {
      val sheet = ShadowDialog.getShownDialogs()
        .filterIsInstance<ComponentDialog>()
        .last { it.javaClass.simpleName == "ModalBottomSheetDialogWrapper" && it.isShowing }
      sheet.onBackPressedDispatcher.onBackPressed()
    }
  }
}
