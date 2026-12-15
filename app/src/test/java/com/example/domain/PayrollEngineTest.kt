package com.example.domain

import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.RecoveryMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayrollEngineTest {

  private val company = Company(
    id = "comp_1",
    userId = "owner_1",
    name = "Test Co",
    defaultWorkingDaysPerMonth = 26L,
    overtimeHourlyMultiplier = 1.5,
  )

  private val dailyEmployee = Employee(
    id = "emp_1",
    userId = "owner_1",
    companyId = "comp_1",
    employeeCode = "EMP-001",
    name = "Ramesh",
    mobile = "+919800000000",
    employmentType = EmploymentType.DAILY.name,
    joiningDate = "2026-01-01",
    dailyWage = 1000.0,
    overtimeHourlyRate = 150.0,
  )

  private fun mark(date: String, status: AttendanceStatus) = AttendanceRecord(
    id = "a$date", employeeId = dailyEmployee.id, date = date, monthKey = date.take(7),
    status = status.name, approvalStatus = AttendanceApprovalStatus.APPROVED.name,
  )

  private fun monthlyPay(
    period: String,
    leavingDate: String?,
    vararg marks: AttendanceRecord,
    joiningDate: String = "2026-01-01",
    status: EmployeeStatus = EmployeeStatus.INACTIVE,
  ) = PayrollEngine.calculateEmployeePayroll(
    company,
    dailyEmployee.copy(
      employmentType = EmploymentType.MONTHLY.name, dailyWage = 0.0, monthlySalary = 26000.0,
      status = status.name, joiningDate = joiningDate, leavingDate = leavingDate,
    ),
    period, marks.toList(), emptyList(), emptyList(),
  )

  @Test
  fun monthlyStaffWhoLeft_fullMonthBeforeLeaving_losesOnlyTheAbsentDay() {
    val pay = monthlyPay("2026-10", "2026-11-15", mark("2026-10-07", AttendanceStatus.ABSENT))
    assertEquals(25.0, pay.payableDays, 0.0)
    assertEquals(25000.0, pay.baseEarnings, 0.01)
    assertFalse(pay.explanationSummary.orEmpty().contains("last working day"))
  }

  @Test
  fun monthlyStaffWhoLeft_isPaidUpToTheLastWorkingDay() {
    val pay = monthlyPay("2026-11", "2026-11-15")
    assertEquals(13.0, pay.payableDays, 0.0)
    assertTrue(pay.explanationSummary.orEmpty().contains("last working day: 15 Nov 2026"))
    // Weekly offs do not change the pay. Days after the last working day are not deducted again.
    val marked = monthlyPay(
      "2026-11", "2026-11-15",
      mark("2026-11-01", AttendanceStatus.WEEKLY_OFF), mark("2026-11-08", AttendanceStatus.WEEKLY_OFF),
      mark("2026-11-16", AttendanceStatus.ABSENT), mark("2026-11-17", AttendanceStatus.UNPAID_LEAVE),
      mark("2026-11-18", AttendanceStatus.HALF_DAY),
    )
    assertEquals(13.0, marked.payableDays, 0.0)
    assertEquals(1L, marked.absentDays)
    // An absence on the last working day itself is still deducted.
    assertEquals(12.0, monthlyPay("2026-11", "2026-11-15", mark("2026-11-15", AttendanceStatus.ABSENT)).payableDays, 0.0)
  }

  @Test
  fun monthlyStaffWhoLeft_monthAfterLeaving_isZero() {
    assertEquals(0.0, monthlyPay("2026-12", "2026-11-15", mark("2026-12-01", AttendanceStatus.ABSENT)).payableDays, 0.0)
    assertEquals(0.0, monthlyPay("2027-01", "2026-12-31").netPayable, 0.0)
  }

  @Test
  fun monthlyStaffWhoLeft_onTheRealLastDay_getsTheFullMonth() {
    listOf("2026-02-28", "2028-02-29", "2026-11-30", "2026-12-31").forEach { last ->
      assertEquals(last, 26.0, monthlyPay(last.take(7), last).payableDays, 0.0)
    }
    assertEquals(24.27, monthlyPay("2028-02", "2028-02-28").payableDays, 0.0) // 28 of 30
  }

  @Test
  fun monthlyStaff_joinedAndLeftInOneMonth_isPaidForTheDaysBetween() {
    assertEquals(8.67, monthlyPay("2026-11", "2026-11-20", joiningDate = "2026-11-11").payableDays, 0.0) // 10 of 30
    // Joining only: the same result as for active staff.
    assertEquals(17.33, monthlyPay("2026-11", null, joiningDate = "2026-11-11", status = EmployeeStatus.ACTIVE).payableDays, 0.0)
    assertEquals(17.33, monthlyPay("2026-11", "2026-12-05", joiningDate = "2026-11-11").payableDays, 0.0)
    assertEquals(1.0, monthlyPay("2026-12", null, joiningDate = "2026-12-31", status = EmployeeStatus.ACTIVE).payableDays, 0.0)
  }

  @Test
  fun monthlyStaffWhoCameBack_isNotPaidForTheDaysAway() {
    fun days(period: String, joined: String, vararg marks: AttendanceRecord) =
      monthlyPay(period, "2026-11-15", *marks, joiningDate = joined, status = EmployeeStatus.ACTIVE).payableDays
    assertEquals(26.0, days("2026-10", "2027-01-16"), 0.0)
    assertEquals(13.0, days("2026-11", "2027-01-16", mark("2026-11-20", AttendanceStatus.ABSENT)), 0.0)
    assertEquals(0.0, days("2026-12", "2027-01-16"), 0.0)
    assertEquals(13.0, days("2027-01", "2027-01-16"), 0.0)
    assertEquals(26.0, days("2027-02", "2027-01-16"), 0.0)
    // Left and came back in one month: 15 + 5 of 30 days, less the absence after the return.
    assertEquals(16.33, days("2026-11", "2026-11-26", mark("2026-11-20", AttendanceStatus.ABSENT), mark("2026-11-27", AttendanceStatus.ABSENT)), 0.0)
  }

  @Test
  fun leavingDate_isIgnoredForActiveStaff() {
    assertEquals(26.0, monthlyPay("2026-11", "2026-11-15", status = EmployeeStatus.ACTIVE).payableDays, 0.0)
  }

  @Test
  fun excludesPendingAndRejectedAttendance_includesOnlyApprovedAttendance() {
    val attendance = listOf(
      AttendanceRecord(
        id = "a1",
        employeeId = dailyEmployee.id,
        date = "2026-11-10",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      ),
      AttendanceRecord(
        id = "a2",
        employeeId = dailyEmployee.id,
        date = "2026-11-11",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
      ),
      AttendanceRecord(
        id = "a3",
        employeeId = dailyEmployee.id,
        date = "2026-11-12",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.REJECTED.name,
      ),
    )

    val record = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = dailyEmployee,
      periodKey = "2026-11",
      attendanceRecords = attendance,
      activeAdvances = emptyList(),
      approvedExpenses = emptyList(),
    )

    assertEquals(1.0, record.payableDays, 0.01)
    assertEquals(1000.0, record.grossEarnings, 0.01)
  }

  @Test
  fun addsOwnerApprovedMiscExpenseInSameMonth_excludesManagerPendingExpenses() {
    val attendance = listOf(
      AttendanceRecord(
        id = "a1",
        employeeId = dailyEmployee.id,
        date = "2026-11-10",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      )
    )
    val expenses = listOf(
      Expense(
        id = "e1",
        employeeId = dailyEmployee.id,
        category = ExpenseCategory.MISCELLANEOUS.name,
        description = "Approved same month",
        amount = 400.0,
        transactionDate = "2026-11-10",
        status = ExpenseStatus.APPROVED.name,
      ),
      Expense(
        id = "e2",
        employeeId = dailyEmployee.id,
        category = ExpenseCategory.MISCELLANEOUS.name,
        description = "Waiting owner approval",
        amount = 900.0,
        transactionDate = "2026-11-12",
        status = ExpenseStatus.PENDING_OWNER.name,
      ),
      Expense(
        id = "e3",
        employeeId = dailyEmployee.id,
        category = ExpenseCategory.MISCELLANEOUS.name,
        description = "Different month",
        amount = 600.0,
        transactionDate = "2026-12-01",
        status = ExpenseStatus.APPROVED.name,
      ),
    )

    val record = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = dailyEmployee,
      periodKey = "2026-11",
      attendanceRecords = attendance,
      activeAdvances = emptyList(),
      approvedExpenses = expenses,
    )

    assertEquals(400.0, record.reimbursements, 0.01)
    assertEquals(1400.0, record.netPayable, 0.01)
  }

  @Test
  fun defersAdvanceRecoveryToRecoveryStartMonth_processesInNextMonth() {
    val attendanceNov = listOf(
      AttendanceRecord(
        id = "a1",
        employeeId = dailyEmployee.id,
        date = "2026-11-15",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      ),
      AttendanceRecord(
        id = "a2",
        employeeId = dailyEmployee.id,
        date = "2026-11-16",
        monthKey = "2026-11",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      ),
    )
    val attendanceDec = listOf(
      AttendanceRecord(
        id = "a3",
        employeeId = dailyEmployee.id,
        date = "2026-12-05",
        monthKey = "2026-12",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      ),
      AttendanceRecord(
        id = "a4",
        employeeId = dailyEmployee.id,
        date = "2026-12-06",
        monthKey = "2026-12",
        status = AttendanceStatus.PRESENT.name,
        approvalStatus = AttendanceApprovalStatus.APPROVED.name,
      ),
    )

    val adv = Advance(
      id = "adv_1",
      employeeId = dailyEmployee.id,
      amount = 1500.0,
      recoveredAmount = 0.0,
      remainingBalance = 1500.0,
      disbursementDate = "2026-11-15",
      recoveryStartMonth = "2026-12",
      recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
      status = AdvanceStatus.ACTIVE.name,
    )

    val novPayroll = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = dailyEmployee,
      periodKey = "2026-11",
      attendanceRecords = attendanceNov,
      activeAdvances = listOf(adv),
      approvedExpenses = emptyList(),
    )
    assertEquals(0.0, novPayroll.advanceRecovery, 0.01)
    assertEquals(2000.0, novPayroll.netPayable, 0.01)

    val decPayroll = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = dailyEmployee,
      periodKey = "2026-12",
      attendanceRecords = attendanceDec,
      activeAdvances = listOf(adv),
      approvedExpenses = emptyList(),
    )
    assertEquals(1500.0, decPayroll.advanceRecovery, 0.01)
    assertEquals(500.0, decPayroll.netPayable, 0.01)
  }

  @Test
  fun dayNumber_dropsTrailingZero() {
    assertEquals("26", PayrollEngine.dayNumber(26.0))
    assertEquals("1.5", PayrollEngine.dayNumber(1.5))
  }

  @Test
  fun claimCount_usesSingularForOne() {
    assertEquals("1 claim", PayrollEngine.claimCount(1))
    assertEquals("2 claims", PayrollEngine.claimCount(2))
  }

  @Test
  fun readableExplanation_rewritesOldDraftText() {
    val old = "Monthly: 14.73/26.0 payable days (deducted 0.0 unpaid/half days) × ₹576.92/day = ₹8,498.08\n" +
      "Gross Earnings: ₹8,498.08\n" +
      "Expense Reimbursements (1 claims, non-salary): +₹100\n" +
      "Net Payable: ₹8,598.08"
    assertEquals(
      "Monthly pay: 14.73 of 26 days to pay × ₹576.92 a day = ₹8,498.08\n" +
        "Gross earnings: ₹8,498.08\n" +
        "Expense reimbursements (1 claim, not salary): +₹100\n" +
        "Net pay: ₹8,598.08",
      PayrollEngine.readableExplanation(old),
    )
  }

  @Test
  fun readableExplanation_keepsCurrentText() {
    val current = "Daily pay: 2 days to pay (2 present) × ₹500 a day = ₹1,000\nGross earnings: ₹1,000\nNet pay: ₹1,000"
    assertEquals(current, PayrollEngine.readableExplanation(current))
  }

  @Test
  fun readableExplanation_showsPaiseWithTwoDigits() {
    val raw = "Overtime: 3.5 hours × ₹108.17 an hour = ₹378.6\nGross earnings: ₹1,234.5\nNet pay: ₹600"
    assertEquals(
      "Overtime: 3.5 hours × ₹108.17 an hour = ₹378.60\nGross earnings: ₹1,234.50\nNet pay: ₹600",
      PayrollEngine.readableExplanation(raw),
    )
  }

  @Test
  fun readableExplanation_zeroAmountsHaveNoSign() {
    assertEquals(
      "Reimbursements ₹0\nDeductions ₹0\nNet pay: ₹600",
      PayrollEngine.readableExplanation("Reimbursements +₹0\nDeductions -₹0\nNet pay: ₹600"),
    )
    assertEquals(
      "Reimbursements +₹0.50\nDeductions −₹0.50\nNet pay: ₹600",
      PayrollEngine.readableExplanation("Reimbursements +₹0.50\nDeductions -₹0.50\nNet pay: ₹600"),
    )
  }

  @Test
  fun formatInr_showsTwoPaiseDigitsOrNone() {
    assertEquals("₹378.60", com.example.data.model.formatInr(378.6))
    assertEquals("₹600", com.example.data.model.formatInr(600.0))
    assertEquals("₹1", com.example.data.model.formatInr(0.7 + 0.1 + 0.2))
  }

  @Test
  fun readableExplanation_overtimeHoursWithoutTrailingZero() {
    assertEquals("Overtime: 2 hours × ₹108.17 an hour = ₹216.34", PayrollEngine.readableExplanation("Overtime: 2.0 hours × ₹108.17 an hour = ₹216.34"))
    assertEquals("Overtime: 1 hour × ₹108.17 an hour = ₹108.17", PayrollEngine.readableExplanation("Overtime: 1.0h × ₹108.17/h = ₹108.17"))
  }
}
