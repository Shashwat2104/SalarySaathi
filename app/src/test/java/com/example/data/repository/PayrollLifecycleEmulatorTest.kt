package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.RazorpayEnvironment
import com.example.domain.hasReceivedSalaryPayment
import com.example.data.model.Advance
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollAdjustmentStatus
import com.example.data.model.RecoveryMode
import com.example.data.model.WorkspaceRole
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.domain.RangeAction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** Runs against the Firestore + Auth emulators with the real security rules. */
class PayrollLifecycleEmulatorTest : FirestoreEmulatorTestBase() {

  private val period = "2026-11"

  private suspend fun setup(): Triple<SalarySaathiRepository, String, Company> {
    val uid = signInTestUser("owner_life_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "Life Co", businessType = "Retail", phone = "+919876543210", defaultWorkingDaysPerMonth = 26)).getOrThrow()
    }
    val company = withTimeout(TIMEOUT_MS) { repo.observeCompanies().first { l -> l.any { it.id == companyId } } }.first { it.id == companyId }
    return Triple(repo, uid, company)
  }

  private suspend fun addEmployee(repo: SalarySaathiRepository, uid: String, companyId: String, name: String, code: String): Employee {
    val id = withTimeout(TIMEOUT_MS) {
      repo.saveEmployee(
        companyId,
        Employee(employeeCode = code, name = name, mobile = "+9198000${code.takeLast(5).padStart(5, '0')}", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 1000.0),
        isNew = true,
      ).getOrThrow()
    }
    return withTimeout(TIMEOUT_MS) { repo.observeEmployees(uid, companyId, WorkspaceRole.OWNER).first { l -> l.any { it.id == id } } }.first { it.id == id }
  }

  @Test
  fun perEmployeeApproval_partialAdvance_paymentRetryIsIdempotent_correctionCarriesForward() = runBlocking {
    val (repo, uid, company) = setup()
    val cid = company.id
    val ramesh = addEmployee(repo, uid, cid, "Ramesh", "EMP-00001")
    val sita = addEmployee(repo, uid, cid, "Sita", "EMP-00002")

    for (emp in listOf(ramesh, sita)) {
      withTimeout(TIMEOUT_MS) {
        repo.applyAttendanceRange(cid, emp, (10..19).associate { "2026-11-$it" to AttendanceStatus.PRESENT.name }, false, emptyList()).getOrThrow()
      }
    }
    // ₹10,000 advance for Ramesh; ₹4,000 recovered this month.
    withTimeout(TIMEOUT_MS) {
      repo.disburseAdvance(cid, Advance(employeeId = ramesh.id, employeeName = ramesh.name, amount = 10000.0, disbursementDate = "2026-10-20", recoveryStartMonth = period, recoveryMode = RecoveryMode.MANUAL.name)).getOrThrow()
    }
    // An approved expense Ramesh chose to have deducted.
    val expId = withTimeout(TIMEOUT_MS) {
      repo.submitExpense(
        ownerUid = uid, companyId = cid,
        expense = Expense(employeeId = ramesh.id, employeeName = ramesh.name, category = ExpenseCategory.FUEL.name, description = "Personal fuel", amount = 300.0, transactionDate = "2026-11-12", settlementType = ExpenseSettlementType.DEDUCT.name, settlementMonth = period),
        myRole = WorkspaceRole.OWNER,
      ).getOrThrow()
    }
    val exp = withTimeout(TIMEOUT_MS) { repo.observeExpenses(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.id == expId } } }.first { it.id == expId }
    withTimeout(TIMEOUT_MS) { repo.reviewExpense(cid, exp, approve = true).getOrThrow() }

    val att = withTimeout(TIMEOUT_MS) { repo.observeAttendance(uid, cid, WorkspaceRole.OWNER).first { it.size >= 20 } }
    val advs = withTimeout(TIMEOUT_MS) { repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first { it.isNotEmpty() } }
    val exps = withTimeout(TIMEOUT_MS) { repo.observeExpenses(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.status == ExpenseStatus.APPROVED.name } } }
    val recR = PayrollEngine.calculateEmployeePayroll(company, ramesh, period, att, advs, exps, PayrollAdjustments(advanceRecoveryOverride = 4000.0))
    val recS = PayrollEngine.calculateEmployeePayroll(company, sita, period, att, advs, exps)
    assertEquals(10000.0 - 4000.0 - 300.0, recR.netPayable, 0.01)
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(cid, period, listOf(recR, recS)).getOrThrow() }

    val drafts = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { it.size == 2 } }
    assertTrue("generation must not lock anyone", drafts.all { it.paymentStatus == PaymentStatus.PENDING.name })

    // Approve only Ramesh. Sita stays an editable draft.
    val draftR = drafts.first { it.employeeId == ramesh.id }
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(cid, listOf(draftR)).getOrThrow() }
    val afterApprove = withTimeout(TIMEOUT_MS) {
      repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.first { it.employeeId == ramesh.id }.paymentStatus == PaymentStatus.APPROVED.name }
    }
    assertEquals(PaymentStatus.PENDING.name, afterApprove.first { it.employeeId == sita.id }.paymentStatus)
    // Approval moves no money.
    assertEquals(10000.0, repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first().first().remainingBalance, 0.01)

    val approvedR = afterApprove.first { it.employeeId == ramesh.id }
    // A gateway payment finds its salary by ID, without the screen data.
    val samePeriod = withTimeout(TIMEOUT_MS) { repo.payrollRecordsInPeriodOf(cid, approvedR.id).getOrThrow() }
    assertEquals(afterApprove.map { it.id }.toSet(), samePeriod.map { it.id }.toSet())
    assertTrue(withTimeout(TIMEOUT_MS) { repo.payrollRecordsInPeriodOf(cid, "missing").getOrThrow() }.isEmpty())
    val wrongAmount = withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, approvedR, "RAZORPAY", afterApprove, paidAmountPaise = 100L) }
    assertTrue("A different paid amount must not settle the salary", wrongAmount.isFailure)
    // A received payment stops a second Razorpay payment for this salary only. A repeated save is safe.
    repeat(2) {
      withTimeout(TIMEOUT_MS) {
        repo.recordUnmatchedSalaryPayment(cid, approvedR.id, "Salary", approvedR.netPayable, RazorpayEnvironment.TEST, "pay_1", "order_1", notify = false).getOrThrow()
      }
    }
    val entries = withTimeout(TIMEOUT_MS) { repo.paymentEntriesForSalary(cid, approvedR.id).getOrThrow() }
    assertEquals(listOf("UNMATCHED_pay_1"), entries.map { it.id })
    assertTrue(hasReceivedSalaryPayment(entries, approvedR.id))
    assertTrue(withTimeout(TIMEOUT_MS) { repo.paymentEntriesForSalary(cid, "missing").getOrThrow() }.isEmpty())
    withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, approvedR, "UPI", afterApprove).getOrThrow() }
    // A retry of the same payment must not deduct twice.
    val retry = withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, approvedR, "UPI", afterApprove) }
    assertTrue(retry.isFailure)

    val adv = withTimeout(TIMEOUT_MS) { repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first { it.first().remainingBalance < 10000.0 } }.first()
    assertEquals(4000.0, adv.recoveredAmount, 0.01)
    assertEquals(6000.0, adv.remainingBalance, 0.01)
    val txs = withTimeout(TIMEOUT_MS) { repo.observeAdvanceTransactions(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.type == AdvanceTxType.PAYROLL_RECOVERY.name } } }
    assertEquals(1, txs.count { it.type == AdvanceTxType.PAYROLL_RECOVERY.name })
    assertEquals(6000.0, txs.first { it.type == AdvanceTxType.PAYROLL_RECOVERY.name }.balanceAfter, 0.01)
    val settled = withTimeout(TIMEOUT_MS) { repo.observeExpenses(uid, cid, WorkspaceRole.OWNER).first { l -> l.first { it.id == expId }.status == ExpenseStatus.REIMBURSED.name } }
    assertEquals(draftR.id, settled.first { it.id == expId }.reimbursedPayrollId)

    // Paid salary is locked: reopen is refused; a correction is the only route.
    val paidR = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.first { it.employeeId == ramesh.id }.paymentStatus == PaymentStatus.PAID.name } }.first { it.employeeId == ramesh.id }
    assertTrue(repo.reopenPayrollRecord(cid, paidR, "late fix").isFailure)
    withTimeout(TIMEOUT_MS) { repo.createPayrollCorrection(cid, paidR, -250.0, "Overtime counted twice").getOrThrow() }
    val corrections = withTimeout(TIMEOUT_MS) { repo.observePayrollAdjustments(uid, cid).first { it.isNotEmpty() } }
    assertEquals(PayrollAdjustmentStatus.PENDING.name, corrections.first().status)
    val decRec = PayrollEngine.calculateEmployeePayroll(company, ramesh, "2026-12", att, listOf(adv), emptyList(), pendingCorrections = corrections)
    assertEquals(-250.0, decRec.previousPeriodAdjustment, 0.01)
    // The paid statement itself is unchanged.
    assertEquals(paidR.netPayable, recR.netPayable, 0.01)
  }

  @Test
  fun deductionsLargerThanPay_areCarriedIntoNextPayroll_notLost() = runBlocking {
    val (repo, uid, company) = setup()
    val cid = company.id
    val emp = addEmployee(repo, uid, cid, "Meena", "EMP-00004")
    withTimeout(TIMEOUT_MS) {
      repo.applyAttendanceRange(cid, emp, mapOf("2026-11-02" to AttendanceStatus.PRESENT.name), false, emptyList()).getOrThrow()
    }
    val att = withTimeout(TIMEOUT_MS) { repo.observeAttendance(uid, cid, WorkspaceRole.OWNER).first { it.isNotEmpty() } }
    // Pay 1,000; a 2,500 deduction leaves 1,500 unrecovered.
    val rec = PayrollEngine.calculateEmployeePayroll(company, emp, period, att, emptyList(), emptyList(), PayrollAdjustments(otherDeductions = 2500.0))
    assertEquals(1500.0, rec.carryForwardBalance, 0.01)
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(cid, period, listOf(rec)).getOrThrow() }
    val draft = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { it.isNotEmpty() } }.first()
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(cid, listOf(draft)).getOrThrow() }
    val approved = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { it.first().paymentStatus == PaymentStatus.APPROVED.name } }
    withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, approved.first(), "CASH", approved).getOrThrow() }

    val carry = withTimeout(TIMEOUT_MS) { repo.observePayrollAdjustments(uid, cid).first { it.isNotEmpty() } }.single()
    assertEquals("CARRY_${draft.id}", carry.id)
    assertEquals(-1500.0, carry.amount, 0.01)
    assertEquals(PayrollAdjustmentStatus.PENDING.name, carry.status)
    val period = withTimeout(TIMEOUT_MS) { repo.observePayrollPeriods(uid, cid).first { l -> l.any { it.status == "PAID" } } }
    assertEquals(1, period.size)
  }

  @Test
  fun bulkRange_createsOneRecordPerDay_detectsConflicts_andLocksPaidMonths() = runBlocking {
    val (repo, uid, company) = setup()
    val cid = company.id
    val emp = addEmployee(repo, uid, cid, "Arjun", "EMP-00003")
    withTimeout(TIMEOUT_MS) {
      repo.recordAttendance(cid, AttendanceRecord(employeeId = emp.id, employeeName = emp.name, date = "2026-11-03", monthKey = period, status = AttendanceStatus.ABSENT.name)).getOrThrow()
    }
    val days = (1..5).associate { "2026-11-0$it" to AttendanceStatus.PRESENT.name }

    val preview = withTimeout(TIMEOUT_MS) { repo.previewAttendanceRange(cid, emp, days).getOrThrow() }
    assertEquals(RangeAction.CONFLICT, preview.first { it.date == "2026-11-03" }.action)
    assertEquals(4, preview.count { it.action == RangeAction.CREATE })

    val first = withTimeout(TIMEOUT_MS) { repo.applyAttendanceRange(cid, emp, days, false, emptyList()).getOrThrow() }
    assertEquals(4, first.created)
    assertEquals(1, first.skipped)
    // Same request again: nothing new, no duplicates.
    val again = withTimeout(TIMEOUT_MS) { repo.applyAttendanceRange(cid, emp, days, false, emptyList()).getOrThrow() }
    assertEquals(0, again.created)
    val overwrite = withTimeout(TIMEOUT_MS) { repo.applyAttendanceRange(cid, emp, days, true, emptyList()).getOrThrow() }
    assertEquals(1, overwrite.updated)
    val att = withTimeout(TIMEOUT_MS) { repo.observeAttendance(uid, cid, WorkspaceRole.OWNER).first { l -> l.count { it.employeeId == emp.id } >= 5 && l.all { it.status == AttendanceStatus.PRESENT.name } } }
    assertEquals(5, att.count { it.employeeId == emp.id })
    assertEquals(5, att.map { it.date }.toSet().size)
    val audit = withTimeout(TIMEOUT_MS) { repo.observeAuditLogs(uid, cid).first { l -> l.any { it.action == "BULK_ATTENDANCE_RANGE" } } }
    assertTrue(audit.any { it.action == "BULK_ATTENDANCE_RANGE" && it.entityId == emp.id && it.actorEmail.isNotBlank() })

    // Once the month's salary is approved, the range entry refuses to change it.
    val rec = PayrollEngine.calculateEmployeePayroll(company, emp, period, att, emptyList(), emptyList())
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(cid, period, listOf(rec)).getOrThrow() }
    val draft = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { it.isNotEmpty() } }.first()
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(cid, listOf(draft)).getOrThrow() }
    val locked = withTimeout(TIMEOUT_MS) { repo.previewAttendanceRange(cid, emp, mapOf("2026-11-06" to AttendanceStatus.PRESENT.name)).getOrThrow() }
    assertEquals(RangeAction.LOCKED, locked.single().action)

    // Single-day bulkMarkAttendance also respects salary locks and existing approved attendance.
    val lockedBulk = withTimeout(TIMEOUT_MS) {
      repo.bulkMarkAttendance(cid, listOf(emp), "2026-11-06", AttendanceStatus.PRESENT.name).getOrThrow()
    }
    assertEquals(0, lockedBulk.created)
    assertEquals(1, lockedBulk.skipped)

    // On an unlocked date, bulkMarkAttendance skips already-approved records without overwriting them.
    withTimeout(TIMEOUT_MS) {
      repo.recordAttendance(cid, AttendanceRecord(employeeId = emp.id, employeeName = emp.name, date = "2026-12-02", monthKey = "2026-12", status = AttendanceStatus.ABSENT.name)).getOrThrow()
    }
    val protectedBulk = withTimeout(TIMEOUT_MS) {
      repo.bulkMarkAttendance(cid, listOf(emp), "2026-12-02", AttendanceStatus.PRESENT.name).getOrThrow()
    }
    assertEquals(0, protectedBulk.created)
    assertEquals(0, protectedBulk.updated)
    assertEquals(1, protectedBulk.skipped)
  }

  @Test
  fun twoMonthPartialAdvance_draftExpenseDeductionsTotals_andOtherCategoryBlocked() = runBlocking {
    val (repo, uid, company) = setup()
    val cid = company.id
    val emp = addEmployee(repo, uid, cid, "Kiran", "EMP-00005")

    // Retired OTHER category is rejected by repository AND Firestore rules.
    val otherResult = withTimeout(TIMEOUT_MS) {
      repo.submitExpense(
        ownerUid = uid,
        companyId = cid,
        expense = Expense(employeeId = emp.id, employeeName = emp.name, category = ExpenseCategory.OTHER.name, description = "Legacy", amount = 100.0, transactionDate = "2026-11-05"),
        myRole = WorkspaceRole.OWNER,
      )
    }
    assertTrue("OTHER category must be rejected for new expenses", otherResult.isFailure)

    // Seed attendance for Nov & Dec + ₹10,000 advance + ₹500 expense deduction.
    withTimeout(TIMEOUT_MS) {
      repo.applyAttendanceRange(cid, emp, (1..10).associate { "2026-11-%02d".format(it) to AttendanceStatus.PRESENT.name }, false, emptyList()).getOrThrow()
      repo.applyAttendanceRange(cid, emp, (1..10).associate { "2026-12-%02d".format(it) to AttendanceStatus.PRESENT.name }, false, emptyList()).getOrThrow()
      repo.disburseAdvance(cid, Advance(employeeId = emp.id, employeeName = emp.name, amount = 10000.0, disbursementDate = "2026-10-15", recoveryStartMonth = "2026-11", recoveryMode = RecoveryMode.MANUAL.name)).getOrThrow()
    }
    val expId = withTimeout(TIMEOUT_MS) {
      repo.submitExpense(
        ownerUid = uid, companyId = cid,
        expense = Expense(employeeId = emp.id, employeeName = emp.name, category = ExpenseCategory.TRAVEL.name, description = "Personal cab", amount = 500.0, transactionDate = "2026-11-06", settlementType = ExpenseSettlementType.DEDUCT.name, settlementMonth = "2026-11"),
        myRole = WorkspaceRole.OWNER,
      ).getOrThrow()
    }
    val exp = withTimeout(TIMEOUT_MS) { repo.observeExpenses(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.id == expId } } }.first { it.id == expId }
    withTimeout(TIMEOUT_MS) { repo.reviewExpense(cid, exp, approve = true).getOrThrow() }

    val att = withTimeout(TIMEOUT_MS) { repo.observeAttendance(uid, cid, WorkspaceRole.OWNER).first { it.size >= 20 } }
    val advs1 = withTimeout(TIMEOUT_MS) { repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first { it.isNotEmpty() } }
    val exps1 = withTimeout(TIMEOUT_MS) { repo.observeExpenses(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.status == ExpenseStatus.APPROVED.name } } }

    // Month 1 (Nov): deduct ₹4,000 advance + ₹500 expense deduction.
    val novDraftCalc = PayrollEngine.calculateEmployeePayroll(company, emp, "2026-11", att, advs1, exps1, PayrollAdjustments(advanceRecoveryOverride = 4000.0))
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(cid, "2026-11", listOf(novDraftCalc)).getOrThrow() }
    val novDraft = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { it.any { r -> r.periodKey == "2026-11" } } }.first { it.periodKey == "2026-11" }

    // Editing draft preserves expenseDeductions in payroll_periods.totalDeductions.
    val editedNov = PayrollEngine.recalculateWithAdjustments(novDraft, company, emp, 10000.0, PayrollAdjustments(advanceRecoveryOverride = 4000.0, bonusAmount = 200.0))
    withTimeout(TIMEOUT_MS) { repo.updateDraftPayrollRecord(cid, "2026-11", editedNov, listOf(novDraft)).getOrThrow() }
    val periodNov = withTimeout(TIMEOUT_MS) {
      repo.observePayrollPeriods(uid, cid).first { l -> l.any { p -> p.periodKey == "2026-11" && p.totalDeductions == 4500.0 } }
    }.first { it.periodKey == "2026-11" }
    assertEquals(4500.0, periodNov.totalDeductions, 0.01)

    // Approve & pay Month 1 -> ₹6,000 remaining.
    val novToApprove = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.id == novDraft.id && it.bonusAmount == 200.0 } } }.first { it.id == novDraft.id }
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(cid, listOf(novToApprove)).getOrThrow() }
    val novApproved = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.id == novDraft.id && it.paymentStatus == PaymentStatus.APPROVED.name } } }
    withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, novApproved.first { it.id == novDraft.id }, "UPI", novApproved).getOrThrow() }
    val advAfterNov = withTimeout(TIMEOUT_MS) { repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first { it.first().remainingBalance == 6000.0 } }.first()
    assertEquals(4000.0, advAfterNov.recoveredAmount, 0.01)
    assertEquals(6000.0, advAfterNov.remainingBalance, 0.01)

    // Month 2 (Dec): deduct ₹2,000 -> ₹4,000 remaining.
    val decDraftCalc = PayrollEngine.calculateEmployeePayroll(company, emp, "2026-12", att, listOf(advAfterNov), emptyList(), PayrollAdjustments(advanceRecoveryOverride = 2000.0))
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(cid, "2026-12", listOf(decDraftCalc)).getOrThrow() }
    val decDraft = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.periodKey == "2026-12" } } }.first { it.periodKey == "2026-12" }
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(cid, listOf(decDraft)).getOrThrow() }
    val decApproved = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.id == decDraft.id && it.paymentStatus == PaymentStatus.APPROVED.name } } }
    withTimeout(TIMEOUT_MS) { repo.markRecordPaid(cid, decApproved.first { it.id == decDraft.id }, "UPI", decApproved).getOrThrow() }
    val advAfterDec = withTimeout(TIMEOUT_MS) { repo.observeAdvances(uid, cid, WorkspaceRole.OWNER).first { it.first().remainingBalance == 4000.0 } }.first()
    assertEquals(6000.0, advAfterDec.recoveredAmount, 0.01)
    assertEquals(4000.0, advAfterDec.remainingBalance, 0.01)

    val recoveryTxs = withTimeout(TIMEOUT_MS) {
      repo.observeAdvanceTransactions(uid, cid, WorkspaceRole.OWNER).first { l -> l.count { it.type == AdvanceTxType.PAYROLL_RECOVERY.name } == 2 }
    }.filter { it.type == AdvanceTxType.PAYROLL_RECOVERY.name }.sortedBy { it.payrollPeriodKey }
    assertEquals(2, recoveryTxs.size)
    assertEquals(4000.0, recoveryTxs[0].amount, 0.01)
    assertEquals(6000.0, recoveryTxs[0].balanceAfter, 0.01)
    assertEquals(2000.0, recoveryTxs[1].amount, 0.01)
    assertEquals(4000.0, recoveryTxs[1].balanceAfter, 0.01)
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
