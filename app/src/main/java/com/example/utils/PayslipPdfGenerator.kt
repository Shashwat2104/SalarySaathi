package com.example.utils

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.util.Base64
import com.example.R
import com.example.domain.DocumentBranding
import com.example.domain.PayrollEngine
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.Advance
import com.example.data.model.AdvanceTransaction
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.plainNumber
import com.example.ui.screens.legacyBusinessTypes
import java.io.File
import java.io.FileOutputStream

data class GeneratedPayslip(
  val file: File,
  val contentUri: Uri,
  val fileName: String,
)

object PayslipPdfGenerator {

  /** Employee codes can repeat, so the employee ID keeps one person's payslip from replacing another's. */
  internal fun payslipFileName(record: PayrollRecord): String =
    listOf("Payslip", record.employeeCode, record.periodKey, record.employeeId)
      .filter { it.isNotBlank() }
      .joinToString("_") { it.replace(Regex("[^a-zA-Z0-9_-]"), "_") } + ".pdf"

  fun generatePayslipPdf(
    context: Context,
    company: Company,
    employee: Employee?,
    record: PayrollRecord,
    advances: List<Advance> = emptyList(),
    advanceTransactions: List<AdvanceTransaction> = emptyList(),
  ): GeneratedPayslip {
    val dir = File(context.filesDir, "payslips").apply { mkdirs() }
    val fileName = payslipFileName(record)
    val file = File(dir, fileName)

    fun hours(value: Double) =
      context.resources.getQuantityString(R.plurals.payslip_hours, if (value == 1.0) 1 else 2, plainNumber(value))

    val document = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = document.startPage(pageInfo)
    val canvas: Canvas = page.canvas

    val indigo = Color.parseColor("#16335B")
    val emerald = Color.parseColor("#059669")
    val slate = Color.parseColor("#475569")
    val darkText = Color.parseColor("#0F172A")
    val border = Color.parseColor("#CBD5E1")
    val lightBg = Color.parseColor("#F5F7FA")

    val headerBgPaint = Paint().apply { color = indigo }
    val cardBgPaint = Paint().apply { color = lightBg }
    val borderPaint = Paint().apply {
      color = border
      style = Paint.Style.STROKE
      strokeWidth = 1f
    }
    val emeraldBgPaint = Paint().apply { color = Color.parseColor("#ECFDF5") }

    val titlePaint = Paint().apply {
      color = Color.WHITE
      textSize = 20f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      isAntiAlias = true
    }
    val subtitlePaint = Paint().apply {
      color = Color.parseColor("#DCE6F7")
      textSize = 10.5f
      isAntiAlias = true
    }
    val sectionPaint = Paint().apply {
      color = indigo
      textSize = 12f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      isAntiAlias = true
    }
    val labelPaint = Paint().apply {
      color = slate
      textSize = 10.5f
      isAntiAlias = true
    }
    val valuePaint = Paint().apply {
      color = darkText
      textSize = 10.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      isAntiAlias = true
    }
    val amountPaint = Paint().apply {
      color = darkText
      textSize = 10.5f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      textAlign = Paint.Align.RIGHT
      isAntiAlias = true
    }
    val netLabelPaint = Paint().apply {
      color = emerald
      textSize = 13f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      isAntiAlias = true
    }
    val netValuePaint = Paint().apply {
      color = emerald
      textSize = 18f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.RIGHT
      isAntiAlias = true
    }

    // Header Banner (per-business branding: logo, header text, footer)
    val branding = DocumentBranding.forCompany(company)
    canvas.drawRect(0f, 0f, 595f, 108f, headerBgPaint)
    var textX = 36f
    branding.logoBase64?.let { b64 ->
      runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      }.getOrNull()?.let { logo ->
        val h = 64f
        val w = (logo.width * h / logo.height).coerceAtMost(120f)
        canvas.drawBitmap(logo, null, RectF(36f, 22f, 36f + w, 22f + h), Paint(Paint.FILTER_BITMAP_FLAG))
        textX = 36f + w + 12f
      }
    }
    canvas.drawText(branding.headerTitle.take(48), textX, 40f, titlePaint)
    // Old stored keys such as "Construction & Contracting" print as the label the app shows.
    canvas.drawText(legacyBusinessTypes[company.businessType] ?: company.businessType, textX, 60f, subtitlePaint)
    if (branding.headerSubtitle.isNotBlank()) {
      canvas.drawText(branding.headerSubtitle.take(70), textX, 78f, subtitlePaint)
    }
    val rightHeader = Paint(titlePaint).apply {
      textAlign = Paint.Align.RIGHT
      textSize = 14f
    }
    val rightSub = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText(context.getString(R.string.payslip_title), 559f, 40f, rightHeader)
    canvas.drawText(monthLabel(record.periodKey), 559f, 58f, rightSub)
    // Same words as salaryStatusLabel in PayrollScreen: stored PENDING shows as "Draft".
    val statusLabel = when (record.paymentStatus) {
      PaymentStatus.PENDING.name -> context.getString(R.string.payroll_status_draft)
      PaymentStatus.APPROVED.name -> context.getString(R.string.payroll_status_approved)
      PaymentStatus.PAID.name -> context.getString(R.string.payroll_status_paid)
      PaymentStatus.REVERSED.name -> context.getString(R.string.payroll_status_reversed)
      else -> record.paymentStatus.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
    }
    canvas.drawText(context.getString(R.string.payslip_status, statusLabel), 559f, 76f, rightSub)

    var y = 132f

    // Employee Details Box
    canvas.drawRoundRect(36f, y, 559f, y + 106f, 8f, 8f, cardBgPaint)
    canvas.drawRoundRect(36f, y, 559f, y + 106f, 8f, 8f, borderPaint)

    canvas.drawText(context.getString(R.string.payslip_employee_details), 50f, y + 22f, sectionPaint)
    canvas.drawText(context.getString(R.string.payslip_name, record.employeeName), 50f, y + 44f, valuePaint)
    canvas.drawText(context.getString(R.string.payslip_staff_id, record.employeeCode), 320f, y + 44f, labelPaint)
    canvas.drawText(
      context.getString(
        R.string.payslip_role,
        record.designation ?: context.getString(R.string.payslip_role_default),
        record.department ?: context.getString(R.string.payslip_department_default),
      ),
      50f,
      y + 64f,
      labelPaint
    )
    canvas.drawText(
      context.getString(
        R.string.payslip_pay_type,
        context.getString(if (record.employmentType == "DAILY") R.string.payslip_pay_type_daily else R.string.payslip_pay_type_monthly),
      ),
      320f,
      y + 64f,
      labelPaint
    )
    canvas.drawText(
      context.getString(R.string.payslip_joining_date, employee?.joiningDate?.let(::formatIsoDateForDisplay) ?: "-"),
      50f,
      y + 84f,
      labelPaint
    )
    val bankText = employee?.upiId?.takeIf { it.isNotBlank() }?.let { context.getString(R.string.payslip_upi, it) }
      ?: employee?.bankAccountNumber?.takeIf { it.isNotBlank() }?.let { context.getString(R.string.payslip_bank_account, it.takeLast(4)) }
      ?: context.getString(R.string.payslip_whatsapp, record.whatsappNumber ?: "-")
    canvas.drawText(bankText, 320f, y + 84f, labelPaint)

    y += 126f

    // Attendance Strip
    canvas.drawRoundRect(36f, y, 559f, y + 54f, 8f, 8f, borderPaint)
    canvas.drawText(context.getString(R.string.payslip_attendance_summary), 50f, y + 20f, sectionPaint)
    canvas.drawText(
      context.getString(
        R.string.payslip_attendance_line,
        plainNumber(record.payableDays),
        plainNumber(record.presentDays),
        record.halfDays,
        record.absentDays,
        hours(record.overtimeHours),
      ),
      50f,
      y + 40f,
      labelPaint
    )

    y += 74f

    // Earnings & Deductions Table
    canvas.drawText(context.getString(R.string.payslip_earnings), 40f, y, sectionPaint)
    canvas.drawText(context.getString(R.string.payslip_deductions), 315f, y, sectionPaint)
    y += 10f
    canvas.drawLine(36f, y, 559f, y, borderPaint)
    y += 20f

    val earningsRows = listOf(
      context.getString(R.string.payslip_base_salary) to record.baseEarnings,
      context.getString(R.string.payslip_overtime, hours(record.overtimeHours)) to record.overtimeEarnings,
      context.getString(R.string.payslip_bonuses) to record.bonusAmount,
      context.getString(R.string.payslip_incentives) to record.incentiveAmount,
      context.getString(R.string.payslip_other_additions) to record.otherAdditions,
    )
    val deductionRows = listOf(
      context.getString(R.string.payslip_advance_cut) to record.advanceRecovery,
      context.getString(R.string.payslip_loan_repayment) to record.loanRecovery,
      context.getString(R.string.payslip_epf_contribution) to record.epfDeduction,
      context.getString(R.string.payslip_other_deductions) to record.otherDeductions,
      context.getString(R.string.payslip_expense_deductions) to record.expenseDeductions,
    )

    for (i in 0 until maxOf(earningsRows.size, deductionRows.size)) {
      earningsRows.getOrNull(i)?.let { (eLabel, eAmt) ->
        canvas.drawText(eLabel, 40f, y, labelPaint)
        canvas.drawText(formatInr(eAmt), 280f, y, amountPaint)
      }
      deductionRows.getOrNull(i)?.let { (dLabel, dAmt) ->
        canvas.drawText(dLabel, 315f, y, labelPaint)
        canvas.drawText(formatInr(dAmt), 555f, y, amountPaint)
      }
      y += 22f
    }

    y += 6f
    canvas.drawLine(36f, y, 559f, y, borderPaint)
    y += 22f

    val totalDeductions =
      record.expenseDeductions + record.advanceRecovery + record.loanRecovery + record.epfDeduction + record.otherDeductions
    canvas.drawText(context.getString(R.string.payslip_gross_earnings), 40f, y, valuePaint)
    canvas.drawText(formatInr(record.grossEarnings), 280f, y, amountPaint)
    canvas.drawText(context.getString(R.string.payslip_total_deductions), 315f, y, valuePaint)
    canvas.drawText(formatInr(totalDeductions), 555f, y, amountPaint)

    y += 28f

    // Separate Reimbursements & Adjustments Strip
    if (record.reimbursements > 0.0 || record.previousPeriodAdjustment != 0.0) {
      canvas.drawRoundRect(36f, y, 559f, y + 48f, 8f, 8f, cardBgPaint)
      canvas.drawText(context.getString(
          R.string.payslip_bills_repaid,
          // No "+" on a zero amount, same as the in-app salary slip.
          (if (record.reimbursements > 0.0) "+" else "") + formatInr(record.reimbursements),
        ), 50f, y + 20f, valuePaint)
      if (record.previousPeriodAdjustment != 0.0) {
        canvas.drawText(
          context.getString(
            R.string.payslip_earlier_adjustment,
            record.adjustmentReason ?: context.getString(R.string.payslip_adjustment_default),
            formatInr(record.previousPeriodAdjustment),
          ),
          50f,
          y + 38f,
          labelPaint
        )
      }
      y += 66f
    }

    // Net Payable Box
    canvas.drawRoundRect(36f, y, 559f, y + 66f, 10f, 10f, emeraldBgPaint)
    canvas.drawRoundRect(36f, y, 559f, y + 66f, 10f, 10f, borderPaint)
    canvas.drawText(context.getString(R.string.payslip_net_pay), 52f, y + 28f, netLabelPaint)
    val payMeta = if (!record.paymentDate.isNullOrBlank()) {
      context.getString(R.string.payslip_paid_by, record.paymentMethod ?: context.getString(R.string.payslip_method_default), formatIsoDateForDisplay(record.paymentDate.orEmpty()))
    } else {
      context.getString(R.string.payslip_made_on, formatIsoDateForDisplay(currentDateIso()))
    }
    canvas.drawText(payMeta, 52f, y + 48f, labelPaint)
    canvas.drawText(formatInr(record.netPayable), 543f, y + 42f, netValuePaint)

    y += 82f

    // Advance Deduction & Remaining Balance Summary
    val advSummary = DocumentBranding.advanceSummaryForRecord(record, advances, advanceTransactions)
    if (advSummary.hasContent) {
      val detailCount = advSummary.lines.size.coerceAtMost(2)
      val boxHeight = 46f + detailCount * 15f
      canvas.drawRoundRect(36f, y, 559f, y + boxHeight, 8f, 8f, cardBgPaint)
      canvas.drawRoundRect(36f, y, 559f, y + boxHeight, 8f, 8f, borderPaint)
      canvas.drawText(context.getString(R.string.payslip_advance_title), 50f, y + 18f, sectionPaint)
      val datePart = advSummary.deductionDate?.let { context.getString(R.string.payslip_on_date, formatIsoDateForDisplay(it)) } ?: ""
      val remLabel = context.getString(if (advSummary.isProjected) R.string.payslip_expected_balance else R.string.payslip_balance_left)
      canvas.drawText(
        context.getString(
          R.string.payslip_advance_line,
          formatInr(advSummary.deductedInStatement),
          datePart,
          remLabel,
          formatInr(advSummary.remainingBalanceAfter),
        ),
        50f,
        y + 36f,
        valuePaint,
      )
      var ay = y + 52f
      advSummary.lines.take(2).forEach { line ->
        canvas.drawText(
          context.getString(R.string.payslip_advance_detail, formatIsoDateForDisplay(line.deductionDate), formatInr(line.amountDeducted), formatInr(line.remainingAfter)),
          50f,
          ay,
          labelPaint,
        )
        ay += 15f
      }
      y += boxHeight + 14f
    }

    // Calculation Explanation Footer (bounded so it never overlaps the branding footer)
    if (y < 745f) {
      canvas.drawText(context.getString(R.string.payslip_how_calculated), 36f, y, sectionPaint)
      y += 16f
      val maxLines = ((772f - y) / 15f).toInt().coerceIn(1, 5)
      // Every part PayrollEngine uses for net pay, so the printed sum adds up.
      val parts = listOf(
        R.string.payslip_calc_bills to record.reimbursements,
        R.string.payslip_calc_correction to record.previousPeriodAdjustment,
        R.string.payslip_expense_deductions to -record.expenseDeductions,
        R.string.payslip_advance_cut to -record.advanceRecovery,
        R.string.payslip_loan_repayment to -record.loanRecovery,
        R.string.payslip_epf_contribution to -record.epfDeduction,
        R.string.payslip_other_deductions to -record.otherDeductions,
      ).filter { it.second != 0.0 }
      // Gross earnings = base pay + overtime + additions (PayrollEngine), so show those steps when there are any.
      val additions = record.bonusAmount + record.incentiveAmount + record.otherAdditions
      val grossTerms = if (record.overtimeEarnings > 0.0 || additions > 0.0) {
        listOfNotNull(
          context.getString(R.string.payroll_line_base_pay) + " " + formatInr(record.baseEarnings),
          record.overtimeEarnings.takeIf { it > 0.0 }?.let { ot ->
            if (record.overtimeHours > 0.0) {
              context.getString(R.string.payslip_calc_overtime, hours(record.overtimeHours), formatInr(ot / record.overtimeHours), formatInr(ot))
            } else {
              context.getString(R.string.payslip_calc_plus, context.getString(R.string.payroll_line_overtime), formatInr(ot))
            }
          },
          additions.takeIf { it > 0.0 }?.let {
            context.getString(R.string.payslip_calc_plus, context.getString(R.string.payroll_line_additions), formatInr(it))
          },
          context.getString(R.string.payslip_calc_total, context.getString(R.string.payslip_gross_earnings) + " " + formatInr(record.grossEarnings)),
        )
      } else {
        listOf(context.getString(R.string.payslip_gross_earnings) + " " + formatInr(record.grossEarnings))
      }
      val terms = grossTerms +
        parts.map { (label, amount) ->
          context.getString(
            if (amount > 0) R.string.payslip_calc_plus else R.string.payslip_calc_minus,
            context.getString(label),
            formatInr(kotlin.math.abs(amount)),
          )
        } +
        context.getString(R.string.payslip_calc_total, context.getString(R.string.payslip_net_pay) + " " + formatInr(record.netPayable))
      val sumLines = terms.fold(mutableListOf<String>()) { lines, term ->
        if (lines.isNotEmpty() && lines.last().length + 1 + term.length <= 92) lines[lines.lastIndex] += " $term" else lines += term
        lines
      }
      if (record.carryForwardBalance > 0.0) {
        sumLines += context.getString(R.string.payslip_calc_carry_forward, formatInr(record.carryForwardBalance))
      }
      // When lines must be cut, cut middle lines: the net pay line and the carry-forward line always print.
      val tail = sumLines.takeLast(minOf(if (record.carryForwardBalance > 0.0) 2 else 1, maxLines))
      val fittedSum = sumLines.dropLast(tail.size).take(maxLines - tail.size) + tail
      // The pay rule line (days × rate) goes first when there is room.
      val ruleLine = PayrollEngine.readableExplanation(record.explanationSummary ?: "").lines().firstOrNull { it.isNotBlank() }
      val summaryLines = if (ruleLine != null && fittedSum.size < maxLines) listOf(ruleLine) + fittedSum else fittedSum
      for (line in summaryLines) {
        canvas.drawText(line.take(92), 36f, y, labelPaint)
        y += 15f
      }
    }

    canvas.drawLine(36f, 788f, 559f, 788f, borderPaint)
    canvas.drawText(branding.footer.take(110), 36f, 804f, labelPaint)
    canvas.drawText(context.getString(R.string.payslip_generated_with), 36f, 820f, labelPaint)

    document.finishPage(page)
    FileOutputStream(file).use { out ->
      document.writeTo(out)
    }
    document.close()

    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file
    )
    return GeneratedPayslip(file = file, contentUri = uri, fileName = fileName)
  }
}
