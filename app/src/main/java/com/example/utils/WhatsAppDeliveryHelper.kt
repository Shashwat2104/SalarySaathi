package com.example.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.model.Company
import com.example.data.model.PayrollRecord
import com.example.data.model.formatInr
import com.example.data.model.monthLabel

object WhatsAppDeliveryHelper {

  fun buildPayslipMessage(company: Company, record: PayrollRecord): String {
    val totalDed = record.advanceRecovery + record.expenseDeductions + record.loanRecovery + record.epfDeduction + record.otherDeductions
    return buildString {
      appendLine("Namaste ${record.employeeName},")
      appendLine("Your salary payslip for *${monthLabel(record.periodKey)}* from *${company.name}* is ready.")
      appendLine()
      appendLine("• Payable Days: ${record.payableDays}")
      appendLine("• Gross Earnings: ${formatInr(record.grossEarnings)}")
      if (record.reimbursements > 0) {
        appendLine("• Reimbursements: +${formatInr(record.reimbursements)}")
      }
      if (totalDed > 0) {
        appendLine("• Deductions & Advance Recovery: -${formatInr(totalDed)}")
      }
      appendLine("*Net Payable: ${formatInr(record.netPayable)}* (${record.paymentStatus})")
      appendLine()
      append("Please find your official PDF payslip attached.")
    }
  }

  /**
   * Launches WhatsApp (or WhatsApp Business, falling back to system chooser) with the PDF attached.
   * Returns true if a WhatsApp package handled the intent directly, false if system chooser was opened.
   */
  fun sharePayslipViaWhatsApp(
    context: Context,
    pdfUri: Uri,
    message: String,
    whatsappNumber: String?,
  ): Boolean {
    val pm = context.packageManager
    val targetPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
      isPackageInstalled(pm, pkg)
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, pdfUri)
      putExtra(Intent.EXTRA_TEXT, message)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      if (!whatsappNumber.isNullOrBlank()) {
        val cleanPhone = whatsappNumber.filter { it.isDigit() }
        val jid = if (cleanPhone.length == 10) "91$cleanPhone@s.whatsapp.net" else "$cleanPhone@s.whatsapp.net"
        putExtra("jid", jid)
      }
      if (targetPackage != null) {
        setPackage(targetPackage)
      }
    }

    return try {
      if (targetPackage != null) {
        context.startActivity(sendIntent)
        true
      } else {
        val chooser = Intent.createChooser(sendIntent, "Send Payslip PDF via WhatsApp / Share")
        context.startActivity(chooser)
        false
      }
    } catch (_: Exception) {
      val fallback = Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, pdfUri)
          putExtra(Intent.EXTRA_TEXT, message)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
        "Share Payslip PDF"
      )
      context.startActivity(fallback)
      false
    }
  }

  fun openPdfViewer(context: Context, pdfUri: Uri): Boolean {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(pdfUri, "application/pdf")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
      context.startActivity(viewIntent)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
    return try {
      pm.getPackageInfo(packageName, 0)
      true
    } catch (_: Exception) {
      false
    }
  }
}
