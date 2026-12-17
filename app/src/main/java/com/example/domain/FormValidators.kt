package com.example.domain

import android.annotation.SuppressLint
import android.app.Application
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.example.R
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.ui.components.formatIsoDateForDisplay
import java.util.Locale

/** Reads app strings for domain code, which has no Context. Gives "" when no app runs (plain JVM tests). */
internal object AppStrings {
  // shortcut: finds the app through the hidden ActivityThread.currentApplication(); if Android blocks it, pass a Context from MainActivity instead.
  @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
  private fun resources(): Resources? = runCatching {
    (Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as? Application)?.resources
  }.getOrNull()

  fun get(@StringRes id: Int, vararg args: Any): String =
    runCatching { resources()?.getString(id, *args) }.getOrNull().orEmpty()

  fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
    runCatching { resources()?.getQuantityString(id, count, *args) }.getOrNull().orEmpty()
}

data class FieldValidation(
  val isValid: Boolean,
  val errorMessage: String? = null,
) {
  companion object {
    val Valid = FieldValidation(true, null)
    fun invalid(message: String) = FieldValidation(false, message)
  }
}

data class FormValidationResult(
  val fieldErrors: Map<String, String> = emptyMap(),
) {
  val isValid: Boolean get() = fieldErrors.isEmpty()
  val firstErrorField: String? get() = fieldErrors.keys.firstOrNull()
  val firstErrorMessage: String? get() = fieldErrors.values.firstOrNull()
  fun errorFor(fieldKey: String): String? = fieldErrors[fieldKey]
}

object FormValidators {

  private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
  private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")
  private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
  private val UPI_REGEX = Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9.-]{2,64}$")
  private val JOIN_CODE_REGEX = Regex("^[A-Z0-9_-]{4,16}$")
  private val URL_REGEX = Regex("^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/.*)?$")
  private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
  private val HEX_COLOR_REGEX = Regex("^#([0-9A-Fa-f]{6})$")

  fun validateRequiredText(
    fieldLabel: String,
    value: String,
    minLength: Int = 2,
    maxLength: Int = 120,
    example: String? = null,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return FieldValidation.invalid(
        if (example == null) AppStrings.get(R.string.validation_required, fieldLabel)
        else AppStrings.get(R.string.validation_required_example, fieldLabel, example)
      )
    }
    if (trimmed.length < minLength) {
      return FieldValidation.invalid(
        AppStrings.plural(R.plurals.validation_too_short, minLength, fieldLabel, minLength)
      )
    }
    if (trimmed.length > maxLength) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_too_long, fieldLabel, maxLength)
      )
    }
    return FieldValidation.Valid
  }

  fun validateOptionalLength(
    fieldLabel: String,
    value: String,
    maxLength: Int = 200,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (trimmed.length > maxLength) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_optional_too_long, fieldLabel, maxLength)
      )
    }
    return FieldValidation.Valid
  }

  fun validatePhoneNumber(
    fieldLabel: String,
    value: String,
    required: Boolean = true,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid(
          AppStrings.get(R.string.validation_phone_required, fieldLabel)
        )
      } else {
        FieldValidation.Valid
      }
    }
    if (trimmed.any { !it.isDigit() && it != '+' && it != ' ' && it != '-' && it != '(' && it != ')' }) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_phone_bad_characters, fieldLabel)
      )
    }
    val digits = trimmed.filter { it.isDigit() }
    if (digits.length < 10) {
      return FieldValidation.invalid(
        AppStrings.plural(R.plurals.validation_phone_incomplete, digits.length, fieldLabel, digits.length)
      )
    }
    if (digits.length > 15) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_phone_too_long, fieldLabel, digits.length)
      )
    }
    return FieldValidation.Valid
  }

  fun validateEmail(
    fieldLabel: String = AppStrings.get(R.string.validation_label_email),
    value: String,
    required: Boolean = true,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid(AppStrings.get(R.string.validation_email_required, fieldLabel))
      } else {
        FieldValidation.Valid
      }
    }
    if (!EMAIL_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_email_invalid, fieldLabel))
    }
    return FieldValidation.Valid
  }

  fun validateUrl(
    fieldLabel: String = AppStrings.get(R.string.validation_label_url),
    value: String,
    required: Boolean = false,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid(AppStrings.get(R.string.validation_url_required, fieldLabel))
      } else {
        FieldValidation.Valid
      }
    }
    if (!URL_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_url_invalid, fieldLabel))
    }
    return FieldValidation.Valid
  }

  fun validatePositiveAmount(
    fieldLabel: String,
    rawValue: String,
    minValue: Double = 1.0,
    maxValue: Double = 10_000_000.0,
    example: String = "650",
  ): FieldValidation {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_amount_required, fieldLabel, example.toDoubleOrNull()?.let { formatInr(it) } ?: example))
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_not_a_number, fieldLabel, example))
    if (parsed < minValue) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_amount_too_low, fieldLabel, formatInr(minValue)))
    }
    if (parsed > maxValue) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_amount_too_high, fieldLabel, formatInr(maxValue)))
    }
    return FieldValidation.Valid
  }

  fun validateNonNegativeAmount(
    fieldLabel: String,
    rawValue: String,
    maxValue: Double = 1_000_000.0,
  ): FieldValidation {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_not_a_number, fieldLabel, "100"))
    if (parsed < 0.0) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_negative, fieldLabel))
    }
    if (parsed > maxValue) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_value_too_high, fieldLabel, formatInr(maxValue)))
    }
    return FieldValidation.Valid
  }

  fun validateIntRange(
    fieldLabel: String,
    rawValue: String,
    min: Int,
    max: Int,
    required: Boolean = true,
  ): FieldValidation {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid(AppStrings.get(R.string.validation_whole_number_required, fieldLabel, min, max))
      } else {
        FieldValidation.Valid
      }
    }
    val parsed = trimmed.toIntOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_whole_number_invalid, fieldLabel, min, max))
    if (parsed !in min..max) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_whole_number_out_of_range, fieldLabel, min, max, parsed))
    }
    return FieldValidation.Valid
  }

  fun validateDoubleRange(
    fieldLabel: String,
    rawValue: String,
    min: Double,
    max: Double,
    required: Boolean = true,
  ): FieldValidation {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid(AppStrings.get(R.string.validation_decimal_required, fieldLabel, min.toString(), max.toString()))
      } else {
        FieldValidation.Valid
      }
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_decimal_invalid, fieldLabel))
    if (parsed < min || parsed > max) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_decimal_out_of_range, fieldLabel, min.toString(), max.toString(), trimmed))
    }
    return FieldValidation.Valid
  }

  fun validateGstin(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!GSTIN_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_gstin_invalid)
      )
    }
    return FieldValidation.Valid
  }

  fun validateIfsc(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!IFSC_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_ifsc_invalid)
      )
    }
    return FieldValidation.Valid
  }

  fun validateBankAccount(value: String): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!trimmed.all { it.isDigit() } || trimmed.length !in 9..18) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_bank_account_invalid)
      )
    }
    return FieldValidation.Valid
  }

  fun validateUpiId(value: String): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!UPI_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_upi_invalid)
      )
    }
    return FieldValidation.Valid
  }

  fun validateJoinCode(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_join_code_required))
    }
    if (!JOIN_CODE_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_join_code_invalid)
      )
    }
    return FieldValidation.Valid
  }

  fun validateHexColor(fieldLabel: String, value: String): FieldValidation {
    val trimmed = value.trim()
    if (!HEX_COLOR_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_hex_color_invalid, fieldLabel)
      )
    }
    return FieldValidation.Valid
  }

  fun validateDateOrder(
    startLabel: String,
    startIso: String,
    endLabel: String,
    endIso: String,
  ): FieldValidation {
    val s = startIso.trim()
    val e = endIso.trim()
    if (s.isEmpty() || e.isEmpty()) return FieldValidation.Valid
    if (!ISO_DATE_REGEX.matches(s) || !ISO_DATE_REGEX.matches(e)) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_date_format))
    }
    if (e < s) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_date_order, endLabel, startLabel.replaceFirstChar { it.lowercase() }, formatIsoDateForDisplay(s))
      )
    }
    return FieldValidation.Valid
  }

  fun validateDateOfBirth(value: String): FieldValidation {
    val trimmed = value.trim()
    return when {
      trimmed.isEmpty() -> FieldValidation.Valid
      !ISO_DATE_REGEX.matches(trimmed) -> FieldValidation.invalid(AppStrings.get(R.string.validation_date_format))
      trimmed > currentDateIso() -> FieldValidation.invalid(AppStrings.get(R.string.staff_details_dob_future))
      else -> FieldValidation.Valid
    }
  }

  fun validateAdvanceInstallment(
    advanceAmount: Double,
    recoveryMode: String,
    installmentRaw: String,
  ): FieldValidation {
    if (recoveryMode != "FIXED_INSTALLMENT") return FieldValidation.Valid
    val trimmed = installmentRaw.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid // defaults to full advance if omitted
    val inst = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_installment_invalid))
    if (inst <= 0.0) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_installment_not_positive))
    }
    if (advanceAmount > 0.0 && inst > advanceAmount) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_installment_too_high, formatInr(inst), formatInr(advanceAmount))
      )
    }
    return FieldValidation.Valid
  }

  fun validateRepaymentAmount(
    rawValue: String,
    remainingBalance: Double,
  ): FieldValidation {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_repayment_required, formatInr(remainingBalance)))
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid(AppStrings.get(R.string.validation_repayment_invalid))
    if (parsed <= 0.0) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_repayment_not_positive))
    }
    if (parsed > remainingBalance) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_repayment_too_high, formatInr(parsed), formatInr(remainingBalance))
      )
    }
    return FieldValidation.Valid
  }

  fun validateFontFileUpload(
    fileName: String?,
    sizeBytes: Long,
    magicHeader: ByteArray?,
    maxBytes: Long = 5L * 1024L * 1024L,
  ): FieldValidation {
    val cleanName = fileName?.trim().orEmpty()
    val ext = cleanName.substringAfterLast('.', "").lowercase(Locale.US)
    if (ext == "woff" || ext == "woff2") {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_font_web)
      )
    }
    if (ext.isNotEmpty() && ext !in setOf("ttf", "otf")) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_font_unsupported, ext)
      )
    }
    if (sizeBytes <= 0L) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_font_empty))
    }
    if (sizeBytes > maxBytes) {
      val maxMb = maxBytes / (1024 * 1024)
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_font_too_large, maxMb)
      )
    }
    if (magicHeader != null && magicHeader.size >= 4) {
      val isTtf = magicHeader[0] == 0x00.toByte() && magicHeader[1] == 0x01.toByte() &&
        magicHeader[2] == 0x00.toByte() && magicHeader[3] == 0x00.toByte()
      val tag = String(magicHeader.copyOfRange(0, 4), Charsets.US_ASCII)
      val isOtfOrTrue = tag == "OTTO" || tag == "true" || tag == "ttcf"
      if (!isTtf && !isOtfOrTrue) {
        return FieldValidation.invalid(
          AppStrings.get(R.string.validation_font_invalid)
        )
      }
    }
    return FieldValidation.Valid
  }

  fun validateImageUploadSize(
    sizeBytes: Long,
    maxBytes: Long = 10L * 1024L * 1024L,
  ): FieldValidation {
    if (sizeBytes <= 0L) {
      return FieldValidation.invalid(AppStrings.get(R.string.validation_image_empty))
    }
    if (sizeBytes > maxBytes) {
      return FieldValidation.invalid(
        AppStrings.get(R.string.validation_image_too_large)
      )
    }
    return FieldValidation.Valid
  }

  // --- Composite Form Validators ---

  fun validateCompanyForm(
    name: String,
    phone: String,
    whatsappBusiness: String,
    workingDays: String,
    otMultiplier: String,
    gstin: String,
    branchName: String,
    isNewCompany: Boolean,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText(AppStrings.get(R.string.validation_label_company_name), name, minLength = 2, maxLength = 120, example = AppStrings.get(R.string.validation_example_company_name))
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_business_phone), phone, required = true)
      .errorMessage?.let { errors["phone"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_whatsapp_business), whatsappBusiness, required = false)
      .errorMessage?.let { errors["whatsapp"] = it }
    if (isNewCompany && branchName.isNotBlank()) {
      validateRequiredText(AppStrings.get(R.string.validation_label_primary_branch), branchName, minLength = 2, maxLength = 80, example = AppStrings.get(R.string.validation_example_branch))
        .errorMessage?.let { errors["branch"] = it }
    }
    validateIntRange(AppStrings.get(R.string.validation_label_working_days), workingDays, min = 1, max = 31, required = true)
      .errorMessage?.let { errors["workingDays"] = it }
    // Same words as the field label in CompanyFormSheet.
    validateDoubleRange(AppStrings.get(R.string.home_ot_multiplier), otMultiplier, min = 0.5, max = 5.0, required = true)
      .errorMessage?.let { errors["otMultiplier"] = it }
    validateGstin(gstin).errorMessage?.let { errors["gstin"] = it }
    return FormValidationResult(errors)
  }

  fun validateEmployeeForm(
    name: String,
    mobile: String,
    whatsapp: String,
    employmentType: String,
    wageOrSalary: String,
    employeeCode: String,
    otRate: String,
    joiningDate: String,
    effectiveDate: String,
    upiId: String,
    bankAccount: String,
    ifsc: String,
    dateOfBirth: String = "",
    emergencyContactName: String = "",
    emergencyContactRelation: String = "",
    emergencyContactPhone: String = "",
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText(AppStrings.get(R.string.validation_label_full_name), name, minLength = 2, maxLength = 120, example = AppStrings.get(R.string.validation_example_staff_name))
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_mobile), mobile, required = true)
      .errorMessage?.let { errors["mobile"] = it }
    // No default pay type: a monthly salary saved as a daily wage pays about 26 times too much.
    if (employmentType != "DAILY" && employmentType != "MONTHLY") {
      errors["employmentType"] = AppStrings.get(R.string.validation_pay_type_required)
    }
    val rateLabel = AppStrings.get(if (employmentType == "DAILY") R.string.validation_label_daily_wage else R.string.validation_label_monthly_salary)
    // Plain digits, as the user types them; validatePositiveAmount shows them as "₹650" or "₹18,000" when the field is empty.
    val rateExample = if (employmentType == "DAILY") "650" else "18000"
    validatePositiveAmount(rateLabel, wageOrSalary, minValue = 1.0, maxValue = 5_000_000.0, example = rateExample)
      .errorMessage?.let { errors["wageOrSalary"] = it }
    validateRequiredText(AppStrings.get(R.string.validation_label_staff_id), employeeCode, minLength = 1, maxLength = 40, example = AppStrings.get(R.string.validation_example_staff_id))
      .errorMessage?.let { errors["employeeCode"] = it }
    // Same words as the field label in the Add staff form.
    validateNonNegativeAmount(AppStrings.get(R.string.people_ot_rate_label), otRate, maxValue = 50_000.0)
      .errorMessage?.let { errors["otRate"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_separate_whatsapp), whatsapp, required = false)
      .errorMessage?.let { errors["whatsapp"] = it }
    validateDateOrder(AppStrings.get(R.string.validation_label_joining_date), joiningDate, AppStrings.get(R.string.validation_label_salary_start_date), effectiveDate)
      .errorMessage?.let { errors["effectiveDate"] = it }
    validateUpiId(upiId).errorMessage?.let { errors["upiId"] = it }
    validateBankAccount(bankAccount).errorMessage?.let { errors["bankAccount"] = it }
    validateIfsc(ifsc).errorMessage?.let { errors["ifsc"] = it }
    // Dependent check: if IFSC is entered, bank account should also be entered (and vice versa if both partially given)
    if (ifsc.isNotBlank() && bankAccount.isBlank()) {
      errors["bankAccount"] = AppStrings.get(R.string.validation_bank_account_needed)
    }
    validateDateOfBirth(dateOfBirth).errorMessage?.let { errors["dateOfBirth"] = it }
    validateOptionalLength(AppStrings.get(R.string.staff_details_emergency_name), emergencyContactName, maxLength = 120)
      .errorMessage?.let { errors["emergencyContactName"] = it }
    validateOptionalLength(AppStrings.get(R.string.staff_details_emergency_relation), emergencyContactRelation, maxLength = 60)
      .errorMessage?.let { errors["emergencyContactRelation"] = it }
    validatePhoneNumber(AppStrings.get(R.string.staff_details_emergency_phone), emergencyContactPhone, required = false)
      .errorMessage?.let { errors["emergencyContactPhone"] = it }
    return FormValidationResult(errors)
  }

  fun validateAdvanceForm(
    hasSelectedEmployee: Boolean,
    amountRaw: String,
    recoveryMode: String,
    installmentRaw: String,
    reason: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    if (!hasSelectedEmployee) {
      errors["employee"] = AppStrings.get(R.string.validation_select_staff_advance)
    }
    validatePositiveAmount(AppStrings.get(R.string.validation_label_advance_amount), amountRaw, minValue = 1.0, maxValue = 10_000_000.0, example = "2000")
      .errorMessage?.let { errors["amount"] = it }
    val parsedAmt = amountRaw.trim().toDoubleOrNull() ?: 0.0
    validateAdvanceInstallment(parsedAmt, recoveryMode, installmentRaw)
      .errorMessage?.let { errors["installment"] = it }
    validateOptionalLength(AppStrings.get(R.string.validation_label_note), reason, maxLength = 250)
      .errorMessage?.let { errors["reason"] = it }
    return FormValidationResult(errors)
  }

  fun validateExpenseForm(
    hasSelectedEmployee: Boolean,
    description: String,
    amountRaw: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    if (!hasSelectedEmployee) {
      errors["employee"] = AppStrings.get(R.string.validation_select_staff_expense)
    }
    validateRequiredText(AppStrings.get(R.string.validation_label_expense_description), description, minLength = 3, maxLength = 300, example = AppStrings.get(R.string.validation_example_expense))
      .errorMessage?.let { errors["description"] = it }
    validatePositiveAmount(AppStrings.get(R.string.validation_label_expense_amount), amountRaw, minValue = 1.0, maxValue = 10_000_000.0, example = "450")
      .errorMessage?.let { errors["amount"] = it }
    return FormValidationResult(errors)
  }

  fun validateJoinCompanyForm(
    fullName: String,
    phone: String,
    note: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText(AppStrings.get(R.string.validation_label_full_name), fullName, minLength = 2, maxLength = 120, example = AppStrings.get(R.string.validation_example_join_name))
      .errorMessage?.let { errors["fullName"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_mobile), phone, required = true)
      .errorMessage?.let { errors["phone"] = it }
    validateOptionalLength(AppStrings.get(R.string.validation_label_role_note), note, maxLength = 120)
      .errorMessage?.let { errors["note"] = it }
    return FormValidationResult(errors)
  }

  fun validateBranchForm(
    name: String,
    phone: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText(AppStrings.get(R.string.validation_label_branch_name), name, minLength = 2, maxLength = 120, example = AppStrings.get(R.string.validation_example_site_name))
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber(AppStrings.get(R.string.validation_label_contact_phone), phone, required = false)
      .errorMessage?.let { errors["phone"] = it }
    return FormValidationResult(errors)
  }
}
