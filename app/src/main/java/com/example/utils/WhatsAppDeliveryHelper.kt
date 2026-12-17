package com.example.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.annotation.StringRes
import com.example.R
import com.example.data.model.Advance
import com.example.data.model.Company
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.formatIsoDateForDisplay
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
    val targetPackage = installedWhatsApp(pm)

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, pdfUri)
      putExtra(Intent.EXTRA_TEXT, message)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      whatsAppPhone(whatsappNumber)?.let { putExtra("jid", "$it@s.whatsapp.net") }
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

  /** Digits with country code for WhatsApp; a 10-digit local number gets 91. Null when the number cannot be used. */
  internal fun whatsAppPhone(number: String?): String? {
    val raw = number.orEmpty().trim()
    val digits = raw.filter { it.isDigit() }.trimStart('0')
    // A number with its own country code must not get 91, or the chat opens for a stranger.
    if (raw.startsWith("+") || raw.startsWith("00")) return digits.takeIf { it.length in 8..15 }
    return when (digits.length) {
      10 -> "91$digits"
      in 11..15 -> digits
      else -> null
    }
  }

  /**
   * Opens a WhatsApp chat with [message] typed in. The user must still tap Send.
   * Only WhatsApp may open the link: a browser would keep the pay details in its history.
   */
  fun openChat(context: Context, number: String, message: String? = null): Boolean {
    val phone = whatsAppPhone(number) ?: return false
    val whatsApp = installedWhatsApp(context.packageManager) ?: return false
    val query = message?.let { "?text=${Uri.encode(it)}" }.orEmpty()
    return startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone$query")).setPackage(whatsApp))
  }

  /** Opens the phone app with the number filled in. The user starts the call, so no permission is needed. */
  fun dial(context: Context, number: String): Boolean {
    val clean = number.filter { it.isDigit() || it == '+' }
    if (clean.none { it.isDigit() }) return false
    return startSafely(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", clean, null)))
  }

  /** WhatsApp chat of [number], or the share sheet when that number cannot be used. */
  fun shareText(context: Context, number: String?, message: String): Boolean {
    if (openChat(context, number.orEmpty(), message)) return true
    val send = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, message)
    }
    return startSafely(context, Intent.createChooser(send, context.getString(R.string.share_payment_chooser)))
  }

  /** Shares several payslip PDFs to the one app and chat that the user picks. */
  fun sharePayslips(context: Context, pdfUris: List<Uri>): Boolean {
    if (pdfUris.isEmpty()) return false
    val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = "application/pdf"
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(pdfUris))
      // The chooser passes the read permission on only for URIs in the ClipData.
      clipData = ClipData.newRawUri(null, pdfUris.first()).apply {
        pdfUris.drop(1).forEach { addItem(ClipData.Item(it)) }
      }
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return startSafely(context, Intent.createChooser(send, context.getString(R.string.share_slips_chooser)))
  }

  fun buildAdvanceMessage(context: Context, companyName: String, advance: Advance): String = buildString {
    appendLine(context.getString(R.string.messages_whatsapp_greeting, advance.employeeName))
    appendLine(context.getString(R.string.share_advance_title, companyName))
    appendLine()
    appendLine(context.getString(R.string.share_advance_amount, formatInr(advance.amount)))
    appendLine(context.getString(R.string.share_advance_date, formatIsoDateForDisplay(advance.disbursementDate)))
    appendLine(context.getString(R.string.share_advance_recovered, formatInr(advance.recoveredAmount)))
    append(context.getString(R.string.share_advance_remaining, formatInr(advance.remainingBalance)))
  }

  fun buildSalaryPaidMessage(context: Context, companyName: String, record: PayrollRecord, methodLabel: String?): String =
    buildString {
      appendLine(context.getString(R.string.messages_whatsapp_greeting, record.employeeName))
      appendLine(context.getString(R.string.share_salary_title, monthLabel(record.periodKey), companyName))
      appendLine()
      append(context.getString(R.string.share_salary_net_pay, formatInr(record.netPayable)))
      if (!methodLabel.isNullOrBlank()) {
        appendLine()
        append(context.getString(R.string.share_salary_method, methodLabel))
      }
      if (!record.paymentDate.isNullOrBlank()) {
        appendLine()
        append(context.getString(R.string.share_salary_date, formatIsoDateForDisplay(record.paymentDate)))
      }
    }

  private fun startSafely(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
  } catch (_: Exception) {
    false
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

  private fun installedWhatsApp(pm: PackageManager): String? =
    listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { isPackageInstalled(pm, it) }

  private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
    return try {
      pm.getPackageInfo(packageName, 0)
      true
    } catch (_: Exception) {
      false
    }
  }
}
