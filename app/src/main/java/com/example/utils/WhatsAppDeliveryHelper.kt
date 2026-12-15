package com.example.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.annotation.StringRes
import com.example.R
import com.example.data.model.Company
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.plainNumber
import com.google.firebase.FirebaseApp

object WhatsAppDeliveryHelper {

  // shortcut: the default Context is the Application from FirebaseApp (same as the ViewModel's appText); callers that have a Context should pass it.
  fun buildPayslipMessage(
    company: Company,
    record: PayrollRecord,
    context: Context = FirebaseApp.getInstance().applicationContext,
  ): String {
    val totalDed = record.advanceRecovery + record.expenseDeductions + record.loanRecovery + record.epfDeduction + record.otherDeductions
    val status = PaymentStatus.entries.firstOrNull { it.name == record.paymentStatus }
      ?.let { context.getString(it.labelRes()) } ?: record.paymentStatus
    return buildString {
      appendLine(context.getString(R.string.messages_whatsapp_greeting, record.employeeName))
      appendLine(context.getString(R.string.messages_whatsapp_payslip_ready, monthLabel(record.periodKey), company.name))
      appendLine()
      appendLine(context.getString(R.string.messages_whatsapp_payable_days, plainNumber(record.payableDays)))
      appendLine(context.getString(R.string.messages_whatsapp_gross_earnings, formatInr(record.grossEarnings)))
      if (record.reimbursements > 0) {
        appendLine(context.getString(R.string.messages_whatsapp_reimbursements, formatInr(record.reimbursements)))
      }
      if (totalDed > 0) {
        appendLine(context.getString(R.string.messages_whatsapp_deductions, formatInr(totalDed)))
      }
      appendLine(context.getString(R.string.messages_whatsapp_net_pay, formatInr(record.netPayable), status))
      appendLine()
      append(context.getString(R.string.messages_whatsapp_pdf_attached))
    }
  }

  @StringRes
  private fun PaymentStatus.labelRes(): Int = when (this) {
    PaymentStatus.PENDING -> R.string.common_enum_payment_pending
    PaymentStatus.APPROVED -> R.string.common_enum_payment_approved
    PaymentStatus.PAID -> R.string.common_enum_payment_paid
    PaymentStatus.REVERSED -> R.string.common_enum_payment_reversed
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
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.messages_whatsapp_chooser_send))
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
        context.getString(R.string.messages_whatsapp_chooser_share)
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
