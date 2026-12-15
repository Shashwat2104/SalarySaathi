package com.example.domain

import com.example.R
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.Company
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.roundMoney

/** What a generated salary statement shows for a business: header, footer and optional logo. */
data class PayslipBranding(
  val headerTitle: String,
  val headerSubtitle: String,
  val footer: String,
  val logoBase64: String?,
)

/** One advance recovery transaction tied to a salary statement. */
data class AdvanceDeductionLine(
  val advanceId: String,
  val amountDeducted: Double,
  val deductionDate: String,
  val remainingAfter: Double,
)

/** Advance deduction & remaining balance details rendered on both PDF and in-app payslips. */
data class AdvanceStatementSummary(
  val deductedInStatement: Double,
  val deductionDate: String?,
  val remainingBalanceAfter: Double,
  val currentOutstandingBalance: Double,
  val isProjected: Boolean,
  val lines: List<AdvanceDeductionLine>,
) {
  val hasContent: Boolean get() = deductedInStatement > 0.0 || remainingBalanceAfter > 0.0 || currentOutstandingBalance > 0.0
}

object DocumentBranding {
  const val MAX_HEADER = 120
  const val MAX_FOOTER = 300
  const val MAX_LOGO_BYTES = 150 * 1024
  const val DEFAULT_FOOTER = "This is a computer-generated salary statement. No signature required."

  /** Returns "image/png" or "image/jpeg" from the file signature, or null for anything else. */
  fun detectImageMime(bytes: ByteArray): String? = when {
    bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
      byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    ) -> "image/png"
    bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"
    else -> null
  }

  /** Returns an error message, or null when the logo may be saved. */
  fun validateLogo(bytes: ByteArray): String? = when {
    detectImageMime(bytes) == null -> AppStrings.get(R.string.payslip_logo_type_error)
    bytes.size > MAX_LOGO_BYTES -> AppStrings.get(R.string.payslip_logo_size_error, bytes.size / 1024, MAX_LOGO_BYTES / 1024)
    else -> null
  }

  fun validateText(header: String, footer: String): String? = when {
    header.trim().length > MAX_HEADER -> AppStrings.get(R.string.payslip_header_too_long, MAX_HEADER)
    footer.trim().length > MAX_FOOTER -> AppStrings.get(R.string.payslip_footer_too_long, MAX_FOOTER)
    else -> null
  }

  /** Branding of one business. Falls back to the company's own details, so unbranded businesses look as before. */
  fun forCompany(company: Company): PayslipBranding = PayslipBranding(
    headerTitle = company.brandHeader?.trim()?.takeIf { it.isNotEmpty() } ?: company.name,
    headerSubtitle = listOfNotNull(
      company.address?.takeIf { it.isNotBlank() },
      company.phone.takeIf { it.isNotBlank() }?.let { AppStrings.get(R.string.payslip_branding_phone, it) },
      company.gstin?.takeIf { it.isNotBlank() }?.let { AppStrings.get(R.string.payslip_branding_gstin, it) },
    ).joinToString(" • "),
    footer = company.brandFooter?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_FOOTER,
    logoBase64 = company.brandLogoBase64?.takeIf { it.isNotBlank() },
  )

  /**
   * Computes exact advance deduction, deduction date, and remaining balance for a salary statement.
   * For PAID records, prefers immutable PAYROLL_RECOVERY transaction rows so historical statements
   * always preserve the balance as of that deduction date even after later recoveries occur.
   */
  fun advanceSummaryForRecord(
    record: PayrollRecord,
    advances: List<Advance>,
    transactions: List<AdvanceTransaction>,
  ): AdvanceStatementSummary {
    val empAdvances = advances.filter { it.employeeId == record.employeeId }
    val currentOutstanding = roundMoney(
      empAdvances.filter { it.status == AdvanceStatus.ACTIVE.name }.sumOf { it.remainingBalance }
    )
    val idPrefix = "PAYREC_${record.id}_"
    val matchingByPrefix = transactions.filter {
      it.employeeId == record.employeeId &&
        it.type == AdvanceTxType.PAYROLL_RECOVERY.name &&
        it.id.startsWith(idPrefix)
    }
    val matchingTxs = matchingByPrefix.ifEmpty {
      transactions.filter {
        it.employeeId == record.employeeId &&
          it.type == AdvanceTxType.PAYROLL_RECOVERY.name &&
          it.payrollPeriodKey == record.periodKey
      }
    }
    val lines = matchingTxs
      .sortedWith(compareBy({ it.date }, { it.advanceId }))
      .map { tx ->
        AdvanceDeductionLine(
          advanceId = tx.advanceId,
          amountDeducted = roundMoney(tx.amount),
          deductionDate = tx.date,
          remainingAfter = roundMoney(tx.balanceAfter),
        )
      }
    val isPaid = record.paymentStatus == PaymentStatus.PAID.name
    val deductionDate = record.paymentDate?.takeIf { it.isNotBlank() } ?: lines.firstOrNull()?.deductionDate
    val remainingAfter = when {
      isPaid && lines.isNotEmpty() -> {
        val touchedIds = lines.map { it.advanceId }.toSet()
        val untouchedActive = empAdvances
          .filter { it.status == AdvanceStatus.ACTIVE.name && it.id !in touchedIds }
          .sumOf { it.remainingBalance }
        roundMoney(lines.sumOf { it.remainingAfter } + untouchedActive)
      }
      isPaid -> currentOutstanding
      else -> roundMoney((currentOutstanding - record.advanceRecovery).coerceAtLeast(0.0))
    }
    return AdvanceStatementSummary(
      deductedInStatement = roundMoney(record.advanceRecovery),
      deductionDate = deductionDate,
      remainingBalanceAfter = remainingAfter,
      currentOutstandingBalance = currentOutstanding,
      isProjected = !isPaid,
      lines = lines,
    )
  }
}
