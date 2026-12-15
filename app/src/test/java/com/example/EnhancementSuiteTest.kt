package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.WorkspaceRole
import com.example.data.preferences.BuiltInFontOption
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.ColorContrastUtils
import com.example.data.preferences.CustomThemeDefinition
import com.example.data.preferences.FontSizePreset
import com.example.data.preferences.UserAppearanceConfig
import com.example.data.preferences.UserPreferencesStore
import com.example.domain.FormValidators
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.OnboardingTourDialog
import com.example.ui.components.buildOnboardingSteps
import com.example.ui.theme.SalarySaathiTheme
import com.example.ui.theme.buildSalarySaathiTypography
import com.example.ui.theme.resolveColorScheme
import com.example.ui.theme.resolveFontPair
import com.example.utils.AppErrorHandler
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnhancementSuiteTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val context: Context
    get() = ApplicationProvider.getApplicationContext()

  // =========================================================================
  // 1. FORM VALIDATION TESTS
  // =========================================================================

  @Test
  fun `form validators reject empty and malformed inputs with actionable guidance`() {
    val emptyName = FormValidators.validateRequiredText("Company Name", "   ", minLength = 2, example = "Sharma Constructions")
    assertFalse(emptyName.isValid)
    assertTrue(emptyName.errorMessage!!.contains("Company Name"))
    assertTrue(emptyName.errorMessage!!.contains("required"))
    // The text comes from strings_validation.xml, not from Kotlin code.
    assertEquals(
      context.getString(R.string.validation_required_example, "Company Name", "Sharma Constructions"),
      emptyName.errorMessage,
    )

    val shortPhone = FormValidators.validatePhoneNumber("Business Phone", "98765")
    assertFalse(shortPhone.isValid)
    assertTrue(shortPhone.errorMessage!!.contains("10-digit"))
    assertTrue(FormValidators.validatePhoneNumber("Business Phone", "9").errorMessage!!.contains("(1 digit)"))

    // The overtime multiplier error uses the same words as the field label.
    val badOt = FormValidators.validateCompanyForm(
      name = "Sharma Constructions", phone = "9876543210", whatsappBusiness = "", workingDays = "26",
      otMultiplier = "9", gstin = "", branchName = "", isNewCompany = false,
    )
    assertTrue(badOt.errorFor("otMultiplier")!!.startsWith(context.getString(R.string.home_ot_multiplier)))

    // The overtime rate error uses the Add staff label words and shows the limit as money.
    val badOtRate = FormValidators.validateEmployeeForm(
      name = "Raju Kumar", mobile = "9876543210", whatsapp = "", employmentType = "DAILY",
      wageOrSalary = "650", employeeCode = "EMP-001", otRate = "60000", joiningDate = "",
      effectiveDate = "", upiId = "", bankAccount = "", ifsc = "",
    )
    assertEquals("Overtime rate (₹ per hour) can be at most ₹50,000.", badOtRate.errorFor("otRate"))

    val badEmail = FormValidators.validateEmail(value = "not-an-email")
    assertFalse(badEmail.isValid)
    assertTrue(badEmail.errorMessage!!.contains("user@example.com"))
    assertTrue(FormValidators.validateEmail(value = "owner@salarysaathi.in").isValid)

    val badUrl = FormValidators.validateUrl(value = "ftp://bad-link")
    assertFalse(badUrl.isValid)
    assertTrue(FormValidators.validateUrl(value = "https://salarysaathi.app/pay").isValid)

    val badGstin = FormValidators.validateGstin("12345")
    assertFalse(badGstin.isValid)
    assertTrue(FormValidators.validateGstin("27AAPFU0939F1ZV").isValid)

    val badIfsc = FormValidators.validateIfsc("SBIN123")
    assertFalse(badIfsc.isValid)
    assertTrue(FormValidators.validateIfsc("SBIN0001234").isValid)

    val badUpi = FormValidators.validateUpiId("raju_no_handle")
    assertFalse(badUpi.isValid)
    assertTrue(FormValidators.validateUpiId("raju@okicici").isValid)

    val badBank = FormValidators.validateBankAccount("1234")
    assertFalse(badBank.isValid)
    assertTrue(FormValidators.validateBankAccount("123456789012").isValid)
  }

  @Test
  fun `dependent field validations catch date order, installment cap, repayment cap, and IFSC dependency`() {
    // Salary effective date earlier than joining date
    val badEmployee = FormValidators.validateEmployeeForm(
      name = "Raju Kumar",
      mobile = "+91 9876543210",
      whatsapp = "",
      employmentType = "DAILY",
      wageOrSalary = "650",
      employeeCode = "EMP-001",
      otRate = "120",
      joiningDate = "2026-05-10",
      effectiveDate = "2026-05-01",
      upiId = "",
      bankAccount = "",
      ifsc = "SBIN0001234", // IFSC without bank account
    )
    assertFalse(badEmployee.isValid)
    assertNotNull(badEmployee.errorFor("effectiveDate"))
    assertNotNull(badEmployee.errorFor("bankAccount"))
    assertNull(badEmployee.errorFor("employmentType"))

    // No pay type chosen: the form must not guess one
    val noPayType = FormValidators.validateEmployeeForm(
      name = "Raju Kumar", mobile = "+91 9876543210", whatsapp = "", employmentType = "",
      wageOrSalary = "15000", employeeCode = "EMP-001", otRate = "", joiningDate = "",
      effectiveDate = "", upiId = "", bankAccount = "", ifsc = "",
    )
    assertEquals(setOf("employmentType"), noPayType.fieldErrors.keys)

    // Advance monthly installment exceeds total advance
    val badAdvance = FormValidators.validateAdvanceForm(
      hasSelectedEmployee = true,
      amountRaw = "2000",
      recoveryMode = "FIXED_INSTALLMENT",
      installmentRaw = "3500",
      reason = "Medical",
    )
    assertFalse(badAdvance.isValid)
    assertTrue(badAdvance.errorFor("installment")!!.contains("cannot exceed"))

    // Repayment exceeds remaining balance
    val badRepay = FormValidators.validateRepaymentAmount("1500", remainingBalance = 1000.0)
    assertFalse(badRepay.isValid)
    assertTrue(badRepay.errorFor("repay") == null && badRepay.errorMessage!!.contains("exceeds"))
    assertTrue(FormValidators.validateRepaymentAmount("500", remainingBalance = 1000.0).isValid)
  }

  @Test
  fun `font file validation rejects woff2, executables, oversized files, and accepts valid ttf header`() {
    val woff2 = FormValidators.validateFontFileUpload("font.woff2", 1024L, byteArrayOf(0x77, 0x4F, 0x46, 0x32))
    assertFalse(woff2.isValid)
    assertTrue(woff2.errorMessage!!.contains(".ttf"))

    val exe = FormValidators.validateFontFileUpload("malware.exe", 2048L, byteArrayOf(0x4D, 0x5A, 0x00, 0x00))
    assertFalse(exe.isValid)

    val disguisedExe = FormValidators.validateFontFileUpload("fake.ttf", 2048L, byteArrayOf(0x4D, 0x5A, 0x90.toByte(), 0x00))
    assertFalse(disguisedExe.isValid)
    assertTrue(disguisedExe.errorMessage!!.contains("Executable or corrupted"))

    val huge = FormValidators.validateFontFileUpload("big.ttf", 6L * 1024L * 1024L, byteArrayOf(0x00, 0x01, 0x00, 0x00))
    assertFalse(huge.isValid)
    assertTrue(huge.errorMessage!!.contains("5MB"))

    val validTtf = FormValidators.validateFontFileUpload("clean.ttf", 45_000L, byteArrayOf(0x00, 0x01, 0x00, 0x00))
    assertTrue(validTtf.isValid)

    val validOtf = FormValidators.validateFontFileUpload("clean.otf", 45_000L, "OTTO".toByteArray())
    assertTrue(validOtf.isValid)
  }

  // =========================================================================
  // 2. CONFIRMATION DIALOG UI & DOUBLE-EXECUTION PREVENTION TESTS
  // =========================================================================

  @Test
  fun `confirm action dialog requires explicit confirmation, preserves state on cancel, and prevents double execution`() {
    var confirmedCount = 0
    var cancelledCount = 0

    composeRule.setContent {
      SalarySaathiTheme {
        ConfirmActionDialog(
          title = "Confirm sign-out",
          message = "Are you sure you want to sign out of your account?",
          confirmLabel = "Sign out",
          affectedItemLabel = "owner@company.in",
          onConfirm = { confirmedCount++ },
          onDismiss = { cancelledCount++ },
        )
      }
    }

    composeRule.onNodeWithText("Confirm sign-out").assertIsDisplayed()
    composeRule.onNodeWithText("owner@company.in").assertIsDisplayed()

    // Cancel must not trigger destructive action
    composeRule.onNodeWithTag("cancel_action_button").performClick()
    assertEquals(0, confirmedCount)
    assertEquals(1, cancelledCount)

    // Clicking Confirm twice rapidly must execute action only ONCE
    composeRule.onNodeWithTag("confirm_action_button").performClick()
    composeRule.onNodeWithTag("confirm_action_button").performClick()
    assertEquals(1, confirmedCount)
  }

  // =========================================================================
  // 3. THEMES, CUSTOM THEMES, FONTS, FONT SIZE & PER-USER ISOLATION TESTS
  // =========================================================================

  @Test
  fun `built-in themes and custom theme creation resolve distinct color schemes and wcag contrast`() {
    val lightPaper = resolveColorScheme(
      UserAppearanceConfig(selectedThemeId = BuiltInThemePreset.QUIET_PAPER.id),
      systemDarkTheme = false,
    )
    val darkGraphite = resolveColorScheme(
      UserAppearanceConfig(selectedThemeId = BuiltInThemePreset.MIDNIGHT_GRAPHITE.id),
      systemDarkTheme = false,
    )
    val highContrast = resolveColorScheme(
      UserAppearanceConfig(selectedThemeId = BuiltInThemePreset.HIGH_CONTRAST.id),
      systemDarkTheme = false,
    )
    assertNotEquals(lightPaper.background, darkGraphite.background)
    assertNotEquals(lightPaper.primary, highContrast.primary)

    val custom = CustomThemeDefinition(
      id = "custom_brand",
      name = "Brand Indigo",
      isDark = false,
      primaryHex = "#1E3A8A",
      secondaryHex = "#047857",
      backgroundHex = "#F8FAFC",
      surfaceHex = "#FFFFFF",
      textHex = "#0F172A",
      borderHex = "#CBD5E1",
      accentHex = "#B45309",
    )
    val customConfig = UserAppearanceConfig(
      selectedThemeId = custom.id,
      customThemes = listOf(custom),
    )
    val resolvedCustom = resolveColorScheme(customConfig, systemDarkTheme = false)
    assertEquals(ColorContrastUtils.parseHexOrDefault("#1E3A8A", resolvedCustom.primary), resolvedCustom.primary)
    assertTrue(ColorContrastUtils.contrastRatio("#0F172A", "#FFFFFF") >= 10.0)
    assertTrue(ColorContrastUtils.contrastRatio("#CCCCCC", "#FFFFFF") < 2.0)
  }

  @Test
  fun `font scaling adjusts typography sizes proportionally and clamps extreme values`() {
    val (heading, body) = resolveFontPair(BuiltInFontOption.ROBOTO.id, null)
    val smallType = buildSalarySaathiTypography(heading, body, FontSizePreset.SMALL.scale)
    val defaultType = buildSalarySaathiTypography(heading, body, FontSizePreset.DEFAULT.scale)
    val xlType = buildSalarySaathiTypography(heading, body, FontSizePreset.EXTRA_LARGE.scale)
    val extremeClamped = buildSalarySaathiTypography(heading, body, 5.0f)

    assertTrue(smallType.bodyLarge.fontSize.value < defaultType.bodyLarge.fontSize.value)
    assertTrue(xlType.bodyLarge.fontSize.value > defaultType.bodyLarge.fontSize.value)
    assertTrue(xlType.headlineSmall.fontSize.value > defaultType.headlineSmall.fontSize.value)
    assertEquals(
      buildSalarySaathiTypography(heading, body, FontSizePreset.MAX_SCALE).bodyLarge.fontSize.value,
      extremeClamped.bodyLarge.fontSize.value,
      0.01f,
    )
  }

  @Test
  fun `per-user preferences isolate themes, custom fonts, font sizes, and onboarding across users`() {
    val store = UserPreferencesStore(context)
    val userA = "uid_owner_alpha"
    val userB = "uid_staff_beta"

    val customThemeA = CustomThemeDefinition(
      id = "custom_a1",
      name = "Alpha Gold",
      primaryHex = "#92400E",
      backgroundHex = "#FFFBEB",
    )
    val configA = UserAppearanceConfig(
      selectedThemeId = customThemeA.id,
      customThemes = listOf(customThemeA),
      selectedFontId = BuiltInFontOption.MERRIWEATHER.id,
      fontScale = FontSizePreset.LARGE.scale,
      onboardingCompleted = true,
    )
    store.save(userA, configA)

    // User A reloads persisted settings
    val reloadedA = store.load(userA)
    assertEquals(customThemeA.id, reloadedA.selectedThemeId)
    assertEquals(1, reloadedA.customThemes.size)
    assertEquals("Alpha Gold", reloadedA.customThemes.first().name)
    assertEquals(BuiltInFontOption.MERRIWEATHER.id, reloadedA.selectedFontId)
    assertEquals(FontSizePreset.LARGE.scale, reloadedA.fontScale, 0.001f)
    assertTrue(reloadedA.onboardingCompleted)

    // User B MUST remain completely isolated with clean defaults
    val loadedB = store.load(userB)
    assertEquals(BuiltInThemePreset.FIELD_INK.id, loadedB.selectedThemeId)
    assertTrue(loadedB.customThemes.isEmpty())
    assertEquals(BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id, loadedB.selectedFontId)
    assertEquals(FontSizePreset.DEFAULT.scale, loadedB.fontScale, 0.001f)
    assertFalse(loadedB.onboardingCompleted)

    // Resetting User A restores defaults cleanly without affecting User B
    val resetA = store.resetAppearanceToDefaults(userA)
    assertEquals(BuiltInThemePreset.FIELD_INK.id, resetA.selectedThemeId)
    assertEquals(FontSizePreset.DEFAULT.scale, resetA.fontScale, 0.001f)
  }

  @Test
  fun `custom font upload validates real ttf, rejects invalid files, and falls back gracefully if deleted`() {
    val store = UserPreferencesStore(context)
    val userId = "uid_font_tester"

    // Reject disguised executable bytes
    val badResult = store.importCustomFontFromBytes(
      userId = userId,
      originalFileName = "bad.ttf",
      bytes = byteArrayOf(0x4D, 0x5A, 0x01, 0x02, 0x03),
      verifyTypeface = false,
    )
    assertTrue(badResult.isFailure)

    // Import real TTF font bytes (from bundled roboto.ttf or valid TrueType bytes)
    val bundledFontFile = File("src/main/res/font/roboto.ttf").takeIf { it.exists() }
      ?: File("app/src/main/res/font/roboto.ttf").takeIf { it.exists() }
    val validBytes = bundledFontFile?.readBytes() ?: (byteArrayOf(0x00, 0x01, 0x00, 0x00) + ByteArray(256) { 0x10 })

    val okResult = store.importCustomFontFromBytes(
      userId = userId,
      originalFileName = "My_Brand_Sans.ttf",
      bytes = validBytes,
      verifyTypeface = false,
    )
    assertTrue(okResult.isSuccess)
    val record = okResult.getOrThrow()
    assertEquals("My Brand Sans", record.displayName)
    assertEquals("TTF", record.format)
    assertTrue(store.load(userId).customFonts.any { it.id == record.id })

    // Deleting custom font removes record and resets selectedFontId to default
    store.save(userId, store.load(userId).copy(selectedFontId = record.id))
    val afterDelete = store.deleteCustomFont(userId, record.id)
    assertTrue(afterDelete.customFonts.none { it.id == record.id })
    assertEquals(BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id, afterDelete.selectedFontId)

    // Missing font file must return null safely without throwing
    val missingFamily = store.loadCustomFontFamily(userId, record)
    assertNull(missingFamily)
  }

  // =========================================================================
  // 4. GUIDED ONBOARDING TESTS
  // =========================================================================

  @Test
  fun `onboarding steps tailor to actual workspace roles and dialog supports navigation, skip, and completion`() {
    val ownerSteps = buildOnboardingSteps(WorkspaceRole.OWNER, hasCompany = true)
    val managerSteps = buildOnboardingSteps(WorkspaceRole.MANAGER, hasCompany = true)
    val staffSteps = buildOnboardingSteps(WorkspaceRole.STAFF, hasCompany = true)
    assertTrue(ownerSteps.size == 3)
    assertTrue(managerSteps.size >= 2)
    assertTrue(staffSteps.size >= 2)

    var completed = false
    var skipped = false
    composeRule.setContent {
      SalarySaathiTheme {
        OnboardingTourDialog(
          role = WorkspaceRole.STAFF,
          hasCompany = true,
          onOpenAppearanceSettings = {},
          onComplete = { completed = true },
          onSkip = { skipped = true },
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithText("Step 1 of ${staffSteps.size}").assertIsDisplayed()
    composeRule.onNodeWithTag("onboarding_next_button").performClick()
    composeRule.onNodeWithText("Step 2 of ${staffSteps.size}").assertIsDisplayed()

    // Back returns to Step 1
    composeRule.onNodeWithTag("onboarding_back_button").performClick()
    composeRule.onNodeWithText("Step 1 of ${staffSteps.size}").assertIsDisplayed()

    // Advance to last step and click Get Started
    repeat(staffSteps.size - 1) { composeRule.onNodeWithTag("onboarding_next_button").performClick() }
    composeRule.onNodeWithTag("onboarding_finish_button").performClick()
    assertTrue(completed)
    assertFalse(skipped)
  }

  @Test
  fun `onboarding completion persists per user and can be restarted`() {
    val store = UserPreferencesStore(context)
    val uid = "uid_onboard_check"
    assertFalse(store.load(uid).onboardingCompleted)

    store.setOnboardingCompleted(uid, true)
    assertTrue(store.load(uid).onboardingCompleted)

    // Restarting tour sets flag back to false
    store.setOnboardingCompleted(uid, false)
    assertFalse(store.load(uid).onboardingCompleted)
  }

  // =========================================================================
  // 5. CENTRALIZED ACTIONABLE ERROR HANDLING TESTS
  // =========================================================================

  @Test
  fun `centralized error handler maps backend, network, auth, permission, upload, and unknown errors safely`() {
    val netErr = AppErrorHandler.mapToActionableError("save company", UnknownHostException("firestore.googleapis.com"))
    assertEquals("No internet connection", netErr.title)
    assertEquals(context.getString(R.string.validation_error_no_internet, "save company"), netErr.message)
    assertEquals("No internet connection: ${netErr.message}", netErr.toBannerText())
    assertTrue(netErr.canRetry)
    assertFalse(netErr.message.contains("UnknownHostException"))

    val timeoutErr = AppErrorHandler.mapToActionableError("generate payroll", SocketTimeoutException("read timed out"))
    assertEquals("Connection timed out", timeoutErr.title)
    assertTrue(timeoutErr.canRetry)

    val permErr = AppErrorHandler.mapToActionableError(
      "update payroll",
      FirebaseFirestoreException("PERMISSION_DENIED", FirebaseFirestoreException.Code.PERMISSION_DENIED),
    )
    assertEquals("Access denied", permErr.title)
    assertFalse(permErr.canRetry)

    val unauthErr = AppErrorHandler.mapToActionableError(
      "load workspace",
      FirebaseFirestoreException("UNAUTHENTICATED", FirebaseFirestoreException.Code.UNAUTHENTICATED),
    )
    assertEquals("Session expired", unauthErr.title)

    val notFoundErr = AppErrorHandler.mapToActionableError(
      "open employee",
      FirebaseFirestoreException("NOT_FOUND", FirebaseFirestoreException.Code.NOT_FOUND),
    )
    assertEquals("Record not found", notFoundErr.title)

    val secErr = AppErrorHandler.mapToActionableError("open camera", SecurityException("denied"))
    assertEquals("Permission needed", secErr.title)

    val secretLeakErr = AppErrorHandler.mapToActionableError(
      "sync ledger",
      RuntimeException("java.lang.NullPointerException at com.google.firebase.internal api_key=SECRET123"),
    )
    assertFalse(secretLeakErr.message.contains("SECRET123"))
    assertFalse(secretLeakErr.message.contains("NullPointerException"))
    assertFalse(secretLeakErr.message.contains("com.google"))
    assertTrue(secretLeakErr.message.contains("not lost"))
  }

  private fun com.example.domain.FieldValidation.errorFor(@Suppress("UNUSED_PARAMETER") unused: String): String? = null
}
