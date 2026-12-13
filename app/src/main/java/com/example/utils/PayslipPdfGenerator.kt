package com.example.utils

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.util.Base64
import com.example.domain.DocumentBranding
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
import com.example.data.model.PayrollRecord
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import java.io.File
import java.io.FileOutputStream

data class GeneratedPayslip(
  val file: File,
  val contentUri: Uri,
  val fileName: String,
)

object PayslipPdfGenerator {

  fun generatePayslipPdf(
    context: Context,
    company: Company,
    employee: Employee?,
    record: PayrollRecord,
    advances: List<Advance> = emptyList(),
    advanceTransactions: List<AdvanceTransaction> = emptyList(),
  ): GeneratedPayslip {
    val dir = File(context.filesDir, "payslips").apply { mkdirs() }
    val safeName = record.employeeCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    val fileName = "Payslip_${safeName}_${record.periodKey}.pdf"
    val file = File(dir, fileName)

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
    canvas.drawText(company.businessType, textX, 60f, subtitlePaint)
    if (branding.headerSubtitle.isNotBlank()) {
      canvas.drawText(branding.headerSubtitle.take(70), textX, 78f, subtitlePaint)
    }
    val rightHeader = Paint(titlePaint).apply {
      textAlign = Paint.Align.RIGHT
      textSize = 14f
    }
    val rightSub = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("SALARY PAYSLIP", 559f, 40f, rightHeader)
    canvas.drawText(monthLabel(record.periodKey), 559f, 58f, rightSub)
    canvas.drawText("Status: ${record.paymentStatus}", 559f, 76f, rightSub)

    var y = 132f

    // Employee Details Box
    canvas.drawRoundRect(36f, y, 559f, y + 106f, 8f, 8f, cardBgPaint)
    canvas.drawRoundRect(36f, y, 559f, y + 106f, 8f, 8f, borderPaint)

    canvas.drawText("EMPLOYEE DETAILS", 50f, y + 22f, sectionPaint)
    canvas.drawText("Name: ${record.employeeName}", 50f, y + 44f, valuePaint)
    canvas.drawText("Employee ID: ${record.employeeCode}", 320f, y + 44f, labelPaint)
    canvas.drawText(
      "Role: ${record.designation ?: "Staff"} (${record.department ?: "General"})",
      50f,
      y + 64f,
      labelPaint
    )
    canvas.drawText(
      "Pay Type: ${if (record.employmentType == "DAILY") "Daily Wage" else "Monthly Salary"}",
      320f,
      y + 64f,
      labelPaint
    )
    canvas.drawText(
      "Joining Date: ${employee?.joiningDate ?: "-"}",
      50f,
      y + 84f,
      labelPaint
    )
    val bankText = employee?.upiId?.takeIf { it.isNotBlank() }?.let { "UPI: $it" }
      ?: employee?.bankAccountNumber?.takeIf { it.isNotBlank() }?.let { "A/C: ****${it.takeLast(4)}" }
      ?: "WhatsApp: ${record.whatsappNumber ?: "-"}"
    canvas.drawText(bankText, 320f, y + 84f, labelPaint)

    y += 126f

    // Attendance Strip
    canvas.drawRoundRect(36f, y, 559f, y + 54f, 8f, 8f, borderPaint)
    canvas.drawText("ATTENDANCE SUMMARY", 50f, y + 20f, sectionPaint)
    canvas.drawText(
      "Payable Days: ${record.payableDays}   |   Present: ${record.presentDays}   |   Half-Day: ${record.halfDays}   |   Absent: ${record.absentDays}   |   OT: ${record.overtimeHours} hrs",
      50f,
      y + 40f,
      labelPaint
    )

    y += 74f

    // Earnings & Deductions Table
    canvas.drawText("EARNINGS", 40f, y, sectionPaint)
    canvas.drawText("DEDUCTIONS", 315f, y, sectionPaint)
    y += 10f
    canvas.drawLine(36f, y, 559f, y, borderPaint)
    y += 20f

    val earningsRows = listOf(
      "Base Salary / Wages" to record.baseEarnings,
      "Overtime (${record.overtimeHours}h)" to record.overtimeEarnings,
      "Bonuses" to record.bonusAmount,
      "Incentives" to record.incentiveAmount,
      "Other Additions" to record.otherAdditions,
    )
    val deductionRows = listOf(
      "Advance Recovery" to record.advanceRecovery,
      "Loan Recovery" to record.loanRecovery,
      "EPF Contribution" to record.epfDeduction,
      "Other Deductions" to record.otherDeductions,
      "Expense Deductions" to record.expenseDeductions,
      "Carry Forward Due" to record.carryForwardBalance,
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
    canvas.drawText("Gross Earnings", 40f, y, valuePaint)
    canvas.drawText(formatInr(record.grossEarnings), 280f, y, amountPaint)
    canvas.drawText("Total Deductions", 315f, y, valuePaint)
    canvas.drawText(formatInr(totalDeductions), 555f, y, amountPaint)

    y += 28f

    // Separate Reimbursements & Adjustments Strip
    if (record.reimbursements > 0.0 || record.previousPeriodAdjustment != 0.0) {
      canvas.drawRoundRect(36f, y, 559f, y + 48f, 8f, 8f, cardBgPaint)
      canvas.drawText("Expense Reimbursements (Non-Salary): +${formatInr(record.reimbursements)}", 50f, y + 20f, valuePaint)
      if (record.previousPeriodAdjustment != 0.0) {
        canvas.drawText(
          "Prior Adjustment (${record.adjustmentReason ?: "Adjustment"}): ${formatInr(record.previousPeriodAdjustment)}",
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
    canvas.drawText("NET PAYABLE", 52f, y + 28f, netLabelPaint)
    val payMeta = if (!record.paymentDate.isNullOrBlank()) {
      "Paid via ${record.paymentMethod ?: "Bank/UPI"} on ${record.paymentDate}"
    } else {
      "Generated on ${currentDateIso()} via SalarySaathi"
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
      canvas.drawText("ADVANCE DEDUCTION & BALANCE", 50f, y + 18f, sectionPaint)
      val datePart = advSummary.deductionDate?.let { " on $it" } ?: ""
      val remLabel = if (advSummary.isProjected) "Projected Remaining" else "Remaining Balance"
      canvas.drawText(
        "Deducted: ${formatInr(advSummary.deductedInStatement)}$datePart   |   $remLabel: ${formatInr(advSummary.remainingBalanceAfter)}",
        50f,
        y + 36f,
        valuePaint,
      )
      var ay = y + 52f
      advSummary.lines.take(2).forEach { line ->
        canvas.drawText(
          "• ${line.deductionDate}: Deducted ${formatInr(line.amountDeducted)} → Remaining ${formatInr(line.remainingAfter)}",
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
      canvas.drawText("TRANSPARENT CALCULATION NOTE", 36f, y, sectionPaint)
      y += 16f
      val maxLines = ((772f - y) / 15f).toInt().coerceIn(1, 5)
      val summaryLines = (record.explanationSummary ?: "").lines().take(maxLines)
      for (line in summaryLines) {
        canvas.drawText(line.take(92), 36f, y, labelPaint)
        y += 15f
      }
    }

    canvas.drawLine(36f, 788f, 559f, 788f, borderPaint)
    canvas.drawText(branding.footer.take(110), 36f, 804f, labelPaint)
    canvas.drawText("Generated with SalarySaathi", 36f, 820f, labelPaint)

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
