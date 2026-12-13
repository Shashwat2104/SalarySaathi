package com.example.domain

import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollAdjustment
import com.example.data.model.PayrollAdjustmentStatus
import com.example.data.model.RecoveryMode
import com.example.notifications.NotificationWebhookClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expense settlement, partial advance recovery, salary corrections, bulk range planning and branding. */
class SalarySettlementTest {

  private val company = Company(id = "c1", userId = "o1", name = "Test Co", defaultWorkingDaysPerMonth = 26L)
  private val emp = Employee(
    id = "e1", userId = "o1", companyId = "c1", employeeCode = "E1", name = "Ramesh", mobile = "+910000000000",
    employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 1000.0, overtimeHourlyRate = 100.0,
  )

  // 20 approved present days in Nov 2026 = ₹20,000 gross.
  private val attendance = (1..20).map { d ->
    val date = "2026-11-%02d".format(d)
    AttendanceRecord(
      id = "a$d", employeeId = emp.id, date = date, monthKey = "2026-11",
      status = AttendanceStatus.PRESENT.name, approvalStatus = AttendanceApprovalStatus.APPROVED.name,
    )
  }

  private fun expense(id: String, amount: Double, type: ExpenseSettlementType, month: String?, status: ExpenseStatus = ExpenseStatus.APPROVED, date: String = "2026-11-05") =
    Expense(
      id = id, employeeId = emp.id, category = ExpenseCategory.FUEL.name, description = id, amount = amount,
      transactionDate = date, status = status.name, settlementType = type.name, settlementMonth = month,
    )

  private fun payroll(expenses: List<Expense> = emptyList(), advances: List<Advance> = emptyList(), adj: PayrollAdjustments = PayrollAdjustments(), corrections: List<PayrollAdjustment> = emptyList()) =
    PayrollEngine.calculateEmployeePayroll(company, emp, "2026-11", attendance, advances, expenses, adj, corrections)

  @Test
  fun reimbursementAddsAndDeductionSubtracts() {
    val rec = payroll(
      listOf(
        expense("r1", 500.0, ExpenseSettlementType.REIMBURSE, "2026-11"),
        expense("d1", 300.0, ExpenseSettlementType.DEDUCT, "2026-11"),
      )
    )
    assertEquals(20000.0, rec.grossEarnings, 0.01)
    assertEquals(500.0, rec.reimbursements, 0.01)
    assertEquals(300.0, rec.expenseDeductions, 0.01)
    assertEquals(20200.0, rec.netPayable, 0.01)
    assertEquals(setOf("r1", "d1"), rec.expenseIds.toSet())
  }

  @Test
  fun laterSettlementMonthIsDeferred_pastUnsettledRollsForward_settledNeverCountedTwice() {
    val rec = payroll(
      listOf(
        expense("later", 700.0, ExpenseSettlementType.REIMBURSE, "2026-12"),
        expense("rolled", 200.0, ExpenseSettlementType.REIMBURSE, "2026-10"),
        expense("settled", 900.0, ExpenseSettlementType.REIMBURSE, "2026-11", status = ExpenseStatus.REIMBURSED),
        expense("pending", 400.0, ExpenseSettlementType.DEDUCT, "2026-11", status = ExpenseStatus.PENDING_OWNER),
      )
    )
    assertEquals(200.0, rec.reimbursements, 0.01)
    assertEquals(0.0, rec.expenseDeductions, 0.01)
    assertEquals(listOf("rolled"), rec.expenseIds)
  }

  @Test
  fun legacyExpenseWithoutMonthUsesTransactionMonth() {
    val legacy = Expense(id = "old", employeeId = emp.id, category = ExpenseCategory.OTHER.name, amount = 150.0, transactionDate = "2026-11-02", status = ExpenseStatus.APPROVED.name)
    assertEquals("2026-11", legacy.effectiveSettlementMonth)
    assertFalse(legacy.isDeduction)
    assertEquals(150.0, payroll(listOf(legacy)).reimbursements, 0.01)
  }

  @Test
  fun otherCategoryIsHiddenForNewEntriesButStillExists() {
    assertFalse(ExpenseCategory.OTHER in ExpenseCategory.selectable)
    assertEquals(ExpenseCategory.entries.size - 1, ExpenseCategory.selectable.size)
    assertEquals(ExpenseCategory.OTHER, ExpenseCategory.valueOf("OTHER"))
  }

  private fun advance(id: String, remaining: Double, date: String, amount: Double = remaining) = Advance(
    id = id, employeeId = emp.id, amount = amount, recoveredAmount = amount - remaining, remainingBalance = remaining,
    disbursementDate = date, recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name, status = AdvanceStatus.ACTIVE.name,
  )

  @Test
  fun partialAdvanceRecovery_10000Advance4000Deducted6000Left() {
    val adv = advance("adv1", 10000.0, "2026-10-20")
    val rec = payroll(advances = listOf(adv), adj = PayrollAdjustments(advanceRecoveryOverride = 4000.0))
    assertEquals(4000.0, rec.advanceRecovery, 0.01)
    assertEquals(16000.0, rec.netPayable, 0.01)

    val allocation = PayrollEngine.allocateAdvanceRecovery(listOf(adv), rec.advanceRecovery)
    assertEquals(mapOf("adv1" to 4000.0), allocation)
    assertEquals(6000.0, adv.remainingBalance - allocation.getValue("adv1"), 0.01)
  }

  @Test
  fun twoStepPartialAdvance_10000_minus4000_thenMinus2000_leaves4000_andPreservesHistoricalStatements() {
    val advInitial = advance("adv1", 10000.0, "2026-10-20", amount = 10000.0)

    // Statement 1 (Nov 2026): deduct ₹4,000 -> ₹6,000 left
    val novRec = payroll(advances = listOf(advInitial), adj = PayrollAdjustments(advanceRecoveryOverride = 4000.0))
      .copy(id = "2026-11_e1", paymentStatus = PaymentStatus.PAID.name)
    assertEquals(4000.0, novRec.advanceRecovery, 0.01)
    val novAlloc = PayrollEngine.allocateAdvanceRecovery(listOf(advInitial), novRec.advanceRecovery)
    assertEquals(4000.0, novAlloc.getValue("adv1"), 0.01)
    val advAfterNov = advInitial.copy(recoveredAmount = 4000.0, remainingBalance = 6000.0)
    val txNov = AdvanceTransaction(
      id = "PAYREC_2026-11_e1_adv1",
      advanceId = "adv1",
      employeeId = emp.id,
      type = AdvanceTxType.PAYROLL_RECOVERY.name,
      amount = 4000.0,
      balanceAfter = 6000.0,
      date = "2026-11-30",
      payrollPeriodKey = "2026-11",
    )

    // Statement 2 (Dec 2026): deduct ₹2,000 -> ₹4,000 left
    val decAttendance = (1..20).map { d ->
      AttendanceRecord(
        id = "d$d", employeeId = emp.id, date = "2026-12-%02d".format(d), monthKey = "2026-12",
        status = AttendanceStatus.PRESENT.name, approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      )
    }
    val decRec = PayrollEngine.calculateEmployeePayroll(
      company, emp, "2026-12", decAttendance, listOf(advAfterNov), emptyList(),
      PayrollAdjustments(advanceRecoveryOverride = 2000.0),
    ).copy(id = "2026-12_e1", paymentStatus = PaymentStatus.PAID.name)
    assertEquals(2000.0, decRec.advanceRecovery, 0.01)
    val decAlloc = PayrollEngine.allocateAdvanceRecovery(listOf(advAfterNov), decRec.advanceRecovery)
    assertEquals(2000.0, decAlloc.getValue("adv1"), 0.01)
    val advAfterDec = advAfterNov.copy(recoveredAmount = 6000.0, remainingBalance = 4000.0)
    val txDec = AdvanceTransaction(
      id = "PAYREC_2026-12_e1_adv1",
      advanceId = "adv1",
      employeeId = emp.id,
      type = AdvanceTxType.PAYROLL_RECOVERY.name,
      amount = 2000.0,
      balanceAfter = 4000.0,
      date = "2026-12-31",
      payrollPeriodKey = "2026-12",
    )

    // Verify both historical statements preserve their exact deduction, date, and balance as of that statement.
    val novSummary = DocumentBranding.advanceSummaryForRecord(novRec, listOf(advAfterDec), listOf(txNov, txDec))
    assertTrue(novSummary.hasContent)
    assertEquals(4000.0, novSummary.deductedInStatement, 0.01)
    assertEquals("2026-11-30", novSummary.deductionDate)
    assertEquals(6000.0, novSummary.remainingBalanceAfter, 0.01)

    val decSummary = DocumentBranding.advanceSummaryForRecord(decRec, listOf(advAfterDec), listOf(txNov, txDec))
    assertTrue(decSummary.hasContent)
    assertEquals(2000.0, decSummary.deductedInStatement, 0.01)
    assertEquals("2026-12-31", decSummary.deductionDate)
    assertEquals(4000.0, decSummary.remainingBalanceAfter, 0.01)
  }

  @Test
  fun allocationIsOldestFirstAndSkipsSettled() {
    val older = advance("a_old", 3000.0, "2026-09-01")
    val newer = advance("a_new", 5000.0, "2026-10-01")
    val settled = advance("a_done", 0.0, "2026-08-01", amount = 2000.0).copy(status = AdvanceStatus.SETTLED.name)
    val allocation = PayrollEngine.allocateAdvanceRecovery(listOf(newer, settled, older), 4500.0)
    assertEquals(listOf("a_old" to 3000.0, "a_new" to 1500.0), allocation.toList())
    assertTrue(PayrollEngine.allocateAdvanceRecovery(listOf(older), 0.0).isEmpty())
  }

  @Test(expected = IllegalArgumentException::class)
  fun allocationRefusesMoreThanOutstanding() {
    PayrollEngine.allocateAdvanceRecovery(listOf(advance("a1", 1000.0, "2026-10-01")), 1500.0)
  }

  @Test
  fun pendingCorrectionsFlowIntoNextPayroll_appliedOnesDoNot() {
    fun corr(id: String, amount: Double, status: PayrollAdjustmentStatus) = PayrollAdjustment(
      id = id, employeeId = emp.id, sourceRecordId = "2026-10_e1", sourcePeriodKey = "2026-10",
      amount = amount, reason = "Fix $id", status = status.name,
    )
    val rec = payroll(corrections = listOf(corr("p1", -250.0, PayrollAdjustmentStatus.PENDING), corr("x", 999.0, PayrollAdjustmentStatus.APPLIED)))
    assertEquals(-250.0, rec.previousPeriodAdjustment, 0.01)
    assertEquals(19750.0, rec.netPayable, 0.01)
    assertEquals(listOf("p1"), rec.adjustmentIds)
  }

  @Test
  fun advanceRecoveryNeverExceedsThePayActuallyWithheld() {
    // Gross 20,000; a 30,000 advance due in full: only 20,000 can be withheld, 10,000 stays due.
    val adv = advance("big", 30000.0, "2026-10-01")
    val rec = payroll(advances = listOf(adv))
    assertEquals(20000.0, rec.advanceRecovery, 0.01)
    assertEquals(0.0, rec.netPayable, 0.01)
    assertEquals(0.0, rec.carryForwardBalance, 0.01)
    assertEquals(0.0, PayrollEngine.capAdvanceRecovery(5000.0, 5000.0, -100.0), 0.01)
  }

  @Test
  fun editingADraftKeepsItsLinkedCorrections() {
    val corr = PayrollAdjustment(id = "c1", employeeId = emp.id, amount = 1500.75, status = PayrollAdjustmentStatus.PENDING.name)
    val rec = payroll(corrections = listOf(corr))
    assertEquals(1500.75, rec.previousPeriodAdjustment, 0.001)
    val linked = PayrollEngine.linkedCorrectionsTotal(rec, listOf(corr))
    val edited = PayrollEngine.recalculateWithAdjustments(
      rec, company, emp, 0.0,
      PayrollAdjustments(bonusAmount = 100.0, previousPeriodAdjustment = 0.0),
      correctionsTotal = linked,
    )
    assertEquals(1500.75, edited.previousPeriodAdjustment, 0.001)
    assertEquals(rec.netPayable + 100.0, edited.netPayable, 0.01)
  }

  // --- Bulk attendance range ---

  @Test
  fun rangeDatesAreInclusiveAndCrossMonths() {
    assertEquals(listOf("2026-11-29", "2026-11-30", "2026-12-01"), AttendanceRangePlanner.datesBetween("2026-11-29", "2026-12-01"))
    assertEquals(listOf("2026-11-05"), AttendanceRangePlanner.datesBetween("2026-11-05", "2026-11-05"))
  }

  @Test(expected = IllegalArgumentException::class)
  fun rangeRejectsReversedDates() {
    AttendanceRangePlanner.datesBetween("2026-11-10", "2026-11-01")
  }

  @Test(expected = IllegalArgumentException::class)
  fun rangeRejectsTooManyDays() {
    AttendanceRangePlanner.datesBetween("2026-01-01", "2026-12-31")
  }

  @Test
  fun rangePlanDetectsConflictsAndNeverDuplicates() {
    val p = AttendanceStatus.PRESENT.name
    val a = AttendanceStatus.ABSENT.name
    fun existing(status: String, approval: AttendanceApprovalStatus) =
      AttendanceRecord(id = "e1_2026-11-03", employeeId = emp.id, date = "2026-11-03", monthKey = "2026-11", status = status, approvalStatus = approval.name)

    assertEquals(RangeAction.CREATE, AttendanceRangePlanner.plan("2026-11-03", p, null, false).action)
    assertEquals(RangeAction.UNCHANGED, AttendanceRangePlanner.plan("2026-11-03", p, existing(p, AttendanceApprovalStatus.APPROVED), false).action)
    assertEquals(RangeAction.CONFLICT, AttendanceRangePlanner.plan("2026-11-03", a, existing(p, AttendanceApprovalStatus.APPROVED), false).action)
    assertEquals(RangeAction.CONFLICT, AttendanceRangePlanner.plan("2026-11-03", p, existing(p, AttendanceApprovalStatus.PENDING_APPROVAL), false).action)
    assertEquals(RangeAction.UPDATE, AttendanceRangePlanner.plan("2026-11-03", p, existing(a, AttendanceApprovalStatus.REJECTED), false).action)
    assertEquals(RangeAction.LOCKED, AttendanceRangePlanner.plan("2026-11-03", p, null, true).action)

    val conflict = AttendanceRangePlanner.plan("2026-11-03", a, existing(p, AttendanceApprovalStatus.APPROVED), false)
    assertFalse(AttendanceRangePlanner.shouldWrite(conflict, overwriteConflicts = false))
    assertTrue(AttendanceRangePlanner.shouldWrite(conflict, overwriteConflicts = true))
    val locked = AttendanceRangePlanner.plan("2026-11-03", p, null, true)
    assertFalse(AttendanceRangePlanner.shouldWrite(locked, overwriteConflicts = true))
  }

  // --- Branding ---

  private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0)
  private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

  @Test
  fun logoValidationAcceptsPngJpegOnlyWithinSize() {
    assertEquals("image/png", DocumentBranding.detectImageMime(png))
    assertEquals("image/jpeg", DocumentBranding.detectImageMime(jpeg))
    assertNull(DocumentBranding.validateLogo(png))
    assertNotNull(DocumentBranding.validateLogo("<svg></svg>".toByteArray()))
    assertNotNull(DocumentBranding.validateLogo(png + ByteArray(DocumentBranding.MAX_LOGO_BYTES)))
    assertNotNull(DocumentBranding.validateText("H".repeat(DocumentBranding.MAX_HEADER + 1), ""))
    assertNull(DocumentBranding.validateText("Header", "Footer"))
  }

  @Test
  fun eachBusinessUsesOnlyItsOwnBranding() {
    val branded = company.copy(id = "c1", brandHeader = "Sharma Builders", brandFooter = "Thanks, Sharma", brandLogoBase64 = "AAA")
    val plain = company.copy(id = "c2", name = "Verma Traders")
    val a = DocumentBranding.forCompany(branded)
    val b = DocumentBranding.forCompany(plain)
    assertEquals("Sharma Builders", a.headerTitle)
    assertEquals("Thanks, Sharma", a.footer)
    assertEquals("AAA", a.logoBase64)
    assertEquals("Verma Traders", b.headerTitle)
    assertEquals(DocumentBranding.DEFAULT_FOOTER, b.footer)
    assertNull(b.logoBase64)
  }

  @Test
  fun notificationWebhookUrlSanitizer_acceptsHttpsOnlyAndRejectsPlaceholders() {
    assertNull(NotificationWebhookClient.sanitizeUrl(""))
    assertNull(NotificationWebhookClient.sanitizeUrl("MY_NOTIFICATION_WEBHOOK_URL"))
    assertNull(NotificationWebhookClient.sanitizeUrl("http://insecure.example.com"))
    assertEquals(
      "https://salarysaathi-notifications.onrender.com",
      NotificationWebhookClient.sanitizeUrl("  https://salarysaathi-notifications.onrender.com/  "),
    )
  }
}
