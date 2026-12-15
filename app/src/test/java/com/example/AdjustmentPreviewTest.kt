package com.example

import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.PayrollRecord
import com.example.domain.AdjustmentPreviewCalc
import com.example.domain.PayrollAdjustments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** B6: the Adjust dialog shows the new net pay and stops an advance recovery above the maximum. */
class AdjustmentPreviewTest {

  private val company = Company(id = "c1", userId = "o1", name = "Test Co")
  private val emp = Employee(id = "e1", userId = "o1", companyId = "c1", name = "Ramesh")
  private val record = PayrollRecord(id = "p1", employeeId = "e1", periodKey = "2026-11", baseEarnings = 20000.0, grossEarnings = 20000.0, netPayable = 20000.0)

  private fun preview(adj: PayrollAdjustments, outstanding: Double) =
    AdjustmentPreviewCalc.preview(record, company, emp, outstanding, 0.0, adj)

  @Test
  fun normalInputShowsNewNetPay() {
    val p = preview(PayrollAdjustments(bonusAmount = 1000.0, advanceRecoveryOverride = 3000.0), outstanding = 5000.0)
    assertEquals(18000.0, p.netPay, 0.001)
    assertEquals(5000.0, p.maxRecovery, 0.001)
    assertFalse(p.recoveryTooHigh)
  }

  @Test
  fun recoveryAboveOpenBalanceIsAnError() {
    val p = preview(PayrollAdjustments(advanceRecoveryOverride = 4000.0), outstanding = 3000.0)
    assertEquals(3000.0, p.maxRecovery, 0.001)
    assertTrue(p.recoveryTooHigh)
    // The preview takes off the typed 4000, not the capped 3000.
    assertEquals(16000.0, p.netPay, 0.001)
  }

  @Test
  fun recoveryAboveNetPayIsAnError() {
    val p = preview(PayrollAdjustments(otherDeductions = 19000.0, advanceRecoveryOverride = 2000.0), outstanding = 5000.0)
    assertEquals(1000.0, p.maxRecovery, 0.001)
    assertTrue(p.recoveryTooHigh)
    // The typed recovery is more than the pay left, so the preview shows a negative net pay.
    assertEquals(-1000.0, p.netPay, 0.001)
  }

  @Test
  fun emptyInputGivesNoAdjustments() {
    assertNull(AdjustmentPreviewCalc.parse("", "0", "0", "0", "0", "0", "0", false, "Fix"))
    val adj = AdjustmentPreviewCalc.parse("100", "0", "0", "500", "0", "0", "200", true, " Fix ")!!
    assertEquals(100.0, adj.bonusAmount, 0.001)
    assertEquals(500.0, adj.advanceRecoveryOverride!!, 0.001)
    assertEquals(-200.0, adj.previousPeriodAdjustment, 0.001)
    assertEquals("Fix", adj.adjustmentReason)
  }
}
