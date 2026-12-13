package com.example.domain

import java.util.Locale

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
      val hint = example?.let { " For example, $it." } ?: ""
      return FieldValidation.invalid("$fieldLabel is required. Please enter a value.$hint")
    }
    if (trimmed.length < minLength) {
      return FieldValidation.invalid(
        "$fieldLabel is too short (minimum $minLength characters). Enter at least $minLength characters."
      )
    }
    if (trimmed.length > maxLength) {
      return FieldValidation.invalid(
        "$fieldLabel exceeds the maximum length of $maxLength characters. Shorten it to $maxLength characters or fewer."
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
        "$fieldLabel is too long (maximum $maxLength characters). Shorten the text and try again."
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
          "$fieldLabel is required. Enter a valid 10-digit mobile number, for example, +91 9876543210."
        )
      } else {
        FieldValidation.Valid
      }
    }
    if (trimmed.any { !it.isDigit() && it != '+' && it != ' ' && it != '-' && it != '(' && it != ')' }) {
      return FieldValidation.invalid(
        "$fieldLabel contains unsupported characters. Use digits and an optional + country code, for example, +91 9876543210."
      )
    }
    val digits = trimmed.filter { it.isDigit() }
    if (digits.length < 10) {
      return FieldValidation.invalid(
        "The number in $fieldLabel is incomplete (${digits.length} digits). Enter a 10-digit mobile number, for example, 9876543210."
      )
    }
    if (digits.length > 15) {
      return FieldValidation.invalid(
        "The number in $fieldLabel has too many digits (${digits.length}). Enter between 10 and 15 digits."
      )
    }
    return FieldValidation.Valid
  }

  fun validateEmail(
    fieldLabel: String = "Email address",
    value: String,
    required: Boolean = true,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid("$fieldLabel is required. Enter an email address, for example, user@example.com.")
      } else {
        FieldValidation.Valid
      }
    }
    if (!EMAIL_REGEX.matches(trimmed)) {
      return FieldValidation.invalid("Enter a valid $fieldLabel, for example, user@example.com.")
    }
    return FieldValidation.Valid
  }

  fun validateUrl(
    fieldLabel: String = "URL",
    value: String,
    required: Boolean = false,
  ): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return if (required) {
        FieldValidation.invalid("$fieldLabel is required. Enter a valid web address, for example, https://example.com.")
      } else {
        FieldValidation.Valid
      }
    }
    if (!URL_REGEX.matches(trimmed)) {
      return FieldValidation.invalid("$fieldLabel must start with https:// or http://, for example, https://example.com.")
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
      return FieldValidation.invalid("$fieldLabel is required. Enter an amount greater than 0, for example, ₹$example.")
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid("$fieldLabel must be a valid number, for example, $example.")
    if (parsed < minValue) {
      return FieldValidation.invalid("$fieldLabel must be at least ₹${minValue.toInt()}. Enter a higher amount.")
    }
    if (parsed > maxValue) {
      return FieldValidation.invalid("$fieldLabel exceeds the supported limit (₹${maxValue.toLong()}). Check the entered digits.")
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
      ?: return FieldValidation.invalid("$fieldLabel must be a valid number, for example, 100.")
    if (parsed < 0.0) {
      return FieldValidation.invalid("$fieldLabel cannot be negative. Enter 0 or a positive value.")
    }
    if (parsed > maxValue) {
      return FieldValidation.invalid("$fieldLabel exceeds the maximum allowed value (${maxValue.toLong()}).")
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
        FieldValidation.invalid("$fieldLabel is required. Enter a whole number between $min and $max.")
      } else {
        FieldValidation.Valid
      }
    }
    val parsed = trimmed.toIntOrNull()
      ?: return FieldValidation.invalid("$fieldLabel must be a whole number between $min and $max.")
    if (parsed !in min..max) {
      return FieldValidation.invalid("$fieldLabel must be between $min and $max (entered $parsed).")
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
        FieldValidation.invalid("$fieldLabel is required. Enter a number between $min and $max.")
      } else {
        FieldValidation.Valid
      }
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid("$fieldLabel must be a valid decimal number, for example, 1.5.")
    if (parsed < min || parsed > max) {
      return FieldValidation.invalid("$fieldLabel must be between $min and $max (entered $trimmed).")
    }
    return FieldValidation.Valid
  }

  fun validateGstin(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!GSTIN_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        "GSTIN must be a valid 15-character code, for example, 27AAPFU0939F1ZV."
      )
    }
    return FieldValidation.Valid
  }

  fun validateIfsc(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!IFSC_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        "IFSC code must be 11 characters (4 letters, 0, then 6 characters), for example, SBIN0001234."
      )
    }
    return FieldValidation.Valid
  }

  fun validateBankAccount(value: String): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!trimmed.all { it.isDigit() } || trimmed.length !in 9..18) {
      return FieldValidation.invalid(
        "Bank account number must contain 9 to 18 digits only, without spaces."
      )
    }
    return FieldValidation.Valid
  }

  fun validateUpiId(value: String): FieldValidation {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return FieldValidation.Valid
    if (!UPI_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        "Enter a valid UPI ID with an @ handle, for example, ramesh@okicici or 9876543210@ybl."
      )
    }
    return FieldValidation.Valid
  }

  fun validateJoinCode(value: String): FieldValidation {
    val trimmed = value.trim().uppercase(Locale.US)
    if (trimmed.isEmpty()) {
      return FieldValidation.invalid("Invite Code is required. Ask your Company Owner for the code, for example, SS48291.")
    }
    if (!JOIN_CODE_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        "Invite Code must be 4 to 16 letters or digits (no spaces), for example, SS48291."
      )
    }
    return FieldValidation.Valid
  }

  fun validateHexColor(fieldLabel: String, value: String): FieldValidation {
    val trimmed = value.trim()
    if (!HEX_COLOR_REGEX.matches(trimmed)) {
      return FieldValidation.invalid(
        "$fieldLabel must be a 6-digit hex color starting with #, for example, #1E3A8A."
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
      return FieldValidation.invalid("Dates must follow YYYY-MM-DD format, for example, 2026-04-01.")
    }
    if (e < s) {
      return FieldValidation.invalid(
        "$endLabel ($e) cannot be earlier than $startLabel ($s). Choose a date on or after $s."
      )
    }
    return FieldValidation.Valid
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
      ?: return FieldValidation.invalid("Monthly Installment must be a valid number, for example, 1000.")
    if (inst <= 0.0) {
      return FieldValidation.invalid("Monthly Installment must be greater than ₹0.")
    }
    if (advanceAmount > 0.0 && inst > advanceAmount) {
      return FieldValidation.invalid(
        "Monthly Installment (₹${inst.toInt()}) cannot exceed the total advance amount (₹${advanceAmount.toInt()})."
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
      return FieldValidation.invalid("Repayment Amount is required. Enter an amount up to ₹${remainingBalance.toInt()}.")
    }
    val parsed = trimmed.toDoubleOrNull()
      ?: return FieldValidation.invalid("Repayment Amount must be a valid number, for example, 500.")
    if (parsed <= 0.0) {
      return FieldValidation.invalid("Repayment Amount must be greater than ₹0.")
    }
    if (parsed > remainingBalance) {
      return FieldValidation.invalid(
        "Repayment Amount (₹${parsed.toInt()}) exceeds the remaining advance balance of ₹${remainingBalance.toInt()}."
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
        "WOFF/WOFF2 web fonts are not natively renderable by Android Typeface. Please upload a TrueType (.ttf) or OpenType (.otf) font file instead."
      )
    }
    if (ext.isNotEmpty() && ext !in setOf("ttf", "otf")) {
      return FieldValidation.invalid(
        "Unsupported file format (.$ext). Please upload a .ttf or .otf font file."
      )
    }
    if (sizeBytes <= 0L) {
      return FieldValidation.invalid("The selected font file is empty. Choose a valid .ttf or .otf font file.")
    }
    if (sizeBytes > maxBytes) {
      val maxMb = maxBytes / (1024 * 1024)
      return FieldValidation.invalid(
        "The selected font file exceeds the maximum supported size of ${maxMb}MB. Choose a smaller font file and try again."
      )
    }
    if (magicHeader != null && magicHeader.size >= 4) {
      val isTtf = magicHeader[0] == 0x00.toByte() && magicHeader[1] == 0x01.toByte() &&
        magicHeader[2] == 0x00.toByte() && magicHeader[3] == 0x00.toByte()
      val tag = String(magicHeader.copyOfRange(0, 4), Charsets.US_ASCII)
      val isOtfOrTrue = tag == "OTTO" || tag == "true" || tag == "ttcf"
      if (!isTtf && !isOtfOrTrue) {
        return FieldValidation.invalid(
          "The selected file is not a valid TrueType (.ttf) or OpenType (.otf) font. Executable or corrupted files are not allowed."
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
      return FieldValidation.invalid("The selected image file is empty. Choose another photo and try again.")
    }
    if (sizeBytes > maxBytes) {
      return FieldValidation.invalid(
        "The selected image exceeds the 10MB limit. Choose a smaller photo and try again."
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
    validateRequiredText("Company Name", name, minLength = 2, maxLength = 120, example = "Sharma Constructions")
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber("Business Phone", phone, required = true)
      .errorMessage?.let { errors["phone"] = it }
    validatePhoneNumber("WhatsApp Business Number", whatsappBusiness, required = false)
      .errorMessage?.let { errors["whatsapp"] = it }
    if (isNewCompany && branchName.isNotBlank()) {
      validateRequiredText("Primary Branch", branchName, minLength = 2, maxLength = 80, example = "Head Office")
        .errorMessage?.let { errors["branch"] = it }
    }
    validateIntRange("Working Days/Month", workingDays, min = 1, max = 31, required = true)
      .errorMessage?.let { errors["workingDays"] = it }
    validateDoubleRange("OT Multiplier", otMultiplier, min = 0.5, max = 5.0, required = true)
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
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText("Full Name", name, minLength = 2, maxLength = 120, example = "Raju Kumar")
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber("Mobile / WhatsApp Number", mobile, required = true)
      .errorMessage?.let { errors["mobile"] = it }
    val rateLabel = if (employmentType == "DAILY") "Daily Wage" else "Monthly Salary"
    val rateExample = if (employmentType == "DAILY") "650" else "18000"
    validatePositiveAmount(rateLabel, wageOrSalary, minValue = 1.0, maxValue = 5_000_000.0, example = rateExample)
      .errorMessage?.let { errors["wageOrSalary"] = it }
    validateRequiredText("Staff ID", employeeCode, minLength = 1, maxLength = 40, example = "EMP-001")
      .errorMessage?.let { errors["employeeCode"] = it }
    validateNonNegativeAmount("OT Hourly Rate", otRate, maxValue = 50_000.0)
      .errorMessage?.let { errors["otRate"] = it }
    validatePhoneNumber("Separate WhatsApp Number", whatsapp, required = false)
      .errorMessage?.let { errors["whatsapp"] = it }
    validateDateOrder("Joining Date", joiningDate, "Salary Effective Date", effectiveDate)
      .errorMessage?.let { errors["effectiveDate"] = it }
    validateUpiId(upiId).errorMessage?.let { errors["upiId"] = it }
    validateBankAccount(bankAccount).errorMessage?.let { errors["bankAccount"] = it }
    validateIfsc(ifsc).errorMessage?.let { errors["ifsc"] = it }
    // Dependent check: if IFSC is entered, bank account should also be entered (and vice versa if both partially given)
    if (ifsc.isNotBlank() && bankAccount.isBlank()) {
      errors["bankAccount"] = "Bank Account Number is required when an IFSC code is provided."
    }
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
      errors["employee"] = "Select a staff member before saving an advance."
    }
    validatePositiveAmount("Advance Amount", amountRaw, minValue = 1.0, maxValue = 10_000_000.0, example = "2000")
      .errorMessage?.let { errors["amount"] = it }
    val parsedAmt = amountRaw.trim().toDoubleOrNull() ?: 0.0
    validateAdvanceInstallment(parsedAmt, recoveryMode, installmentRaw)
      .errorMessage?.let { errors["installment"] = it }
    validateOptionalLength("Note", reason, maxLength = 250)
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
      errors["employee"] = "Select a staff member before saving an expense."
    }
    validateRequiredText("Expense Description", description, minLength = 3, maxLength = 300, example = "Generator diesel")
      .errorMessage?.let { errors["description"] = it }
    validatePositiveAmount("Expense Amount", amountRaw, minValue = 1.0, maxValue = 10_000_000.0, example = "450")
      .errorMessage?.let { errors["amount"] = it }
    return FormValidationResult(errors)
  }

  fun validateJoinCompanyForm(
    fullName: String,
    phone: String,
    note: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText("Full Name", fullName, minLength = 2, maxLength = 120, example = "Suresh Yadav")
      .errorMessage?.let { errors["fullName"] = it }
    validatePhoneNumber("Mobile / WhatsApp Number", phone, required = true)
      .errorMessage?.let { errors["phone"] = it }
    validateOptionalLength("Role / Note", note, maxLength = 120)
      .errorMessage?.let { errors["note"] = it }
    return FormValidationResult(errors)
  }

  fun validateBranchForm(
    name: String,
    phone: String,
  ): FormValidationResult {
    val errors = linkedMapOf<String, String>()
    validateRequiredText("Branch / Site Name", name, minLength = 2, maxLength = 120, example = "Sector 62 Site")
      .errorMessage?.let { errors["name"] = it }
    validatePhoneNumber("Contact Phone", phone, required = false)
      .errorMessage?.let { errors["phone"] = it }
    return FormValidationResult(errors)
  }
}
