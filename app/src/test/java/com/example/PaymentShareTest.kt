package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Advance
import com.example.data.model.PayrollRecord
import com.example.data.model.formatInr
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaymentShareTest {
  private val started = mutableListOf<Intent>()
  private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
    override fun startActivity(intent: Intent) {
      started += intent
    }
  }

  @Test
  fun whatsAppPhoneAddsTheCountryCodeAndRejectsUnusableNumbers() {
    assertEquals("919876543210", WhatsAppDeliveryHelper.whatsAppPhone("98765 43210"))
    assertEquals("919876543210", WhatsAppDeliveryHelper.whatsAppPhone("+91 98765-43210"))
    assertEquals("919876543210", WhatsAppDeliveryHelper.whatsAppPhone("09876543210"))
    assertEquals("6591234567", WhatsAppDeliveryHelper.whatsAppPhone("+65 9123 4567"))
    assertNull(WhatsAppDeliveryHelper.whatsAppPhone("12345"))
    assertNull(WhatsAppDeliveryHelper.whatsAppPhone(null))
  }

  @Test
  fun openChatUsesTheNumberAndTheTypedMessage() {
    shadowOf(context.packageManager).installPackage(PackageInfo().apply { packageName = "com.whatsapp" })
    assertTrue(WhatsAppDeliveryHelper.openChat(context, "9876543210", "Net pay & more"))
    assertEquals("com.whatsapp", started.single().`package`)
    val uri = started.single().data!!
    assertEquals("wa.me", uri.host)
    assertEquals("919876543210", uri.lastPathSegment)
    assertEquals("Net pay & more", uri.getQueryParameter("text"))
    assertFalse(WhatsAppDeliveryHelper.openChat(context, "123"))
  }

  @Test
  fun payDetailsNeverOpenInABrowserWithoutWhatsApp() {
    assertFalse(WhatsAppDeliveryHelper.openChat(context, "9876543210", "Net pay"))
    assertTrue(started.isEmpty())
    assertTrue(WhatsAppDeliveryHelper.shareText(context, "9876543210", "Net pay"))
    assertEquals(Intent.ACTION_CHOOSER, started.single().action)
  }

  @Test
  fun shareTextUsesTheShareSheetWithoutAUsableNumber() {
    assertTrue(WhatsAppDeliveryHelper.shareText(context, null, "Hello"))
    assertEquals(Intent.ACTION_CHOOSER, started.single().action)
  }

  @Test
  fun manyPayslipsGoInOneIntentWithReadAccess() {
    val uris = listOf(Uri.parse("content://a/1"), Uri.parse("content://a/2"))
    assertTrue(WhatsAppDeliveryHelper.sharePayslips(context, uris))
    @Suppress("DEPRECATION")
    val send = started.single().getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
    assertEquals(Intent.ACTION_SEND_MULTIPLE, send.action)
    assertEquals(2, send.clipData!!.itemCount)
    assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    assertFalse(WhatsAppDeliveryHelper.sharePayslips(context, emptyList()))
  }

  @Test
  fun messagesHoldTheAmounts() {
    val advance = Advance(
      employeeName = "Ravi",
      amount = 5000.0,
      recoveredAmount = 2000.0,
      remainingBalance = 3000.0,
      disbursementDate = "2026-12-01",
    )
    val advanceText = WhatsAppDeliveryHelper.buildAdvanceMessage(context, "Test Co", advance)
    listOf(5000.0, 2000.0, 3000.0).forEach { assertTrue(formatInr(it) in advanceText) }

    val salary = PayrollRecord(employeeName = "Ravi", periodKey = "2026-11", netPayable = 12345.0)
    val salaryText = WhatsAppDeliveryHelper.buildSalaryPaidMessage(context, "Test Co", salary, "UPI")
    assertTrue(formatInr(12345.0) in salaryText)
    assertTrue("UPI" in salaryText)
    assertFalse("Payment method" in WhatsAppDeliveryHelper.buildSalaryPaidMessage(context, "Test Co", salary, null))
  }

  @Test
  fun staffWithTheSameCodeGetDifferentPayslipFiles() {
    val first = PayrollRecord(employeeId = "e1", employeeCode = "EMP/001", periodKey = "2026-11")
    assertEquals("Payslip_EMP_001_2026-11_e1.pdf", PayslipPdfGenerator.payslipFileName(first))
    assertNotEquals(
      PayslipPdfGenerator.payslipFileName(first),
      PayslipPdfGenerator.payslipFileName(first.copy(employeeId = "e2")),
    )
  }
}
