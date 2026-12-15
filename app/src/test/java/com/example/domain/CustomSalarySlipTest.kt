package com.example.domain

import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.CustomSalaryField
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollGenerationMode
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.WorkspaceRole
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.buildSalarySlip
import com.example.ui.viewmodel.payrollRunStaff
import com.example.ui.viewmodel.salarySlipStaff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #9: automatic and custom salary slips, and who may approve a draft salary. */
class CustomSalarySlipTest {

  private val month = "2026-11"
  private val company = Company(id = "c1", userId = "owner", name = "Test Co", defaultWorkingDaysPerMonth = 26L, managerUids = listOf("mgr"))
  private val daily = Employee(
    id = "e1", userId = "owner", companyId = "c1", employeeCode = "E1", name = "Shashwat", mobile = "+910000000000",
    employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 1000.0, managerUids = listOf("mgr"),
  )

  // Only 5 approved attendance days are recorded for November.
  private val fiveDays = (1..5).map { d ->
    AttendanceRecord(
      id = "a$d", employeeId = daily.id, date = "2026-11-%02d".format(d), monthKey = month,
      status = AttendanceStatus.PRESENT.name, approvalStatus = AttendanceApprovalStatus.APPROVED.name,
    )
  }

  private fun data(
    employees: List<Employee> = listOf(daily),
    attendance: List<AttendanceRecord> = fiveDays,
    advances: List<Advance> = emptyList(),
    expenses: List<Expense> = emptyList(),
    records: List<PayrollRecord> = emptyList(),
    role: WorkspaceRole = WorkspaceRole.OWNER,
    me: String = "owner",
  ) = CompanyWorkspaceData(
    currentUserId = me, selectedCompany = company, myRole = role, employees = employees, attendance = attendance,
    advances = advances, expenses = expenses, payrollRecords = records, selectedMonthKey = month,
  )

  private fun custom(vararg values: Pair<CustomSalaryField, Double>) = values.toMap()

  @Test
  fun testA_automaticSlip_isTheExistingCalculation() {
    val slip = buildSalarySlip(data(), daily, null)
    val engine = PayrollEngine.calculateEmployeePayroll(company, daily, month, fiveDays, emptyList(), emptyList())
    assertEquals(engine, slip)
    assertEquals(PayrollGenerationMode.AUTO.name, slip.generationMode)
    assertEquals(5.0, slip.payableDays, 0.0)
    assertEquals(5000.0, slip.netPayable, 0.01)
    assertEquals(listOf("mgr"), slip.managerUids)
    assertTrue(slip.customInputs.isEmpty())
  }

  @Test
  fun testC_attendanceOverride_slipUses20Days_recordsStay5() {
    val input = data()
    val slip = buildSalarySlip(input, daily, custom(CustomSalaryField.PAYABLE_DAYS to 20.0))
    assertEquals(PayrollGenerationMode.CUSTOM.name, slip.generationMode)
    assertEquals(20.0, slip.payableDays, 0.0)
    assertEquals(20000.0, slip.baseEarnings, 0.01)
    assertEquals(20000.0, slip.netPayable, 0.01)
    assertEquals(mapOf("PAYABLE_DAYS" to 20.0), slip.customInputs)
    assertEquals(mapOf("PAYABLE_DAYS" to 5.0), slip.systemValues)
    // The attendance counts on the slip and the source records are unchanged.
    assertEquals(5.0, slip.presentDays, 0.0)
    assertEquals(fiveDays, input.attendance)
  }

  @Test
  fun monthlyEmployee_payableDaysOverride_usesSalaryPerWorkingDay() {
    val monthly = daily.copy(employmentType = EmploymentType.MONTHLY.name, monthlySalary = 26000.0, dailyWage = 0.0)
    val slip = buildSalarySlip(data(employees = listOf(monthly)), monthly, custom(CustomSalaryField.PAYABLE_DAYS to 20.0))
    assertEquals(20000.0, slip.baseEarnings, 0.01)
  }

  @Test
  fun monthlyStaffWhoLeft_needsTheLastWorkingDay() {
    val left = daily.copy(employmentType = EmploymentType.MONTHLY.name, monthlySalary = 26000.0, dailyWage = 0.0, status = EmployeeStatus.INACTIVE.name)
    val days = custom(CustomSalaryField.PAYABLE_DAYS to 20.0)
    // No app runs here, so the message text itself cannot be read; only the failure is checked.
    listOf(null, "", " ").forEach { blank ->
      assertTrue(runCatching { buildSalarySlip(data(), left.copy(leavingDate = blank), null) }.isFailure)
      assertTrue(runCatching { buildSalarySlip(data(), left.copy(leavingDate = blank), days) }.isFailure)
    }
    assertEquals(13.0, buildSalarySlip(data(), left.copy(leavingDate = "2026-11-15"), null).payableDays, 0.0)
    assertEquals(20.0, buildSalarySlip(data(), left.copy(leavingDate = "2026-11-15"), days).payableDays, 0.0)
    // Daily staff are paid by attendance, so they do not need the date.
    assertEquals(5.0, buildSalarySlip(data(), daily.copy(status = EmployeeStatus.INACTIVE.name), null).payableDays, 0.0)
  }

  @Test
  fun payrollRunStaff_recalculatesTheAutomaticDraftsOfStaffWhoLeft() {
    val left = daily.copy(status = EmployeeStatus.INACTIVE.name)
    val leftMonthly = left.copy(employmentType = EmploymentType.MONTHLY.name)
    fun record(id: String) = PayrollRecord(id = "${month}_$id", periodKey = month, employeeId = id, paymentStatus = PaymentStatus.PENDING.name)
    val input = data(
      employees = listOf(
        daily.copy(id = "active"), left.copy(id = "daily"), left.copy(id = "noDraft"), left.copy(id = "custom"), left.copy(id = "paid"),
        leftMonthly.copy(id = "monthly", leavingDate = "2026-11-15"), leftMonthly.copy(id = "monthlyNoDate"),
      ),
      records = listOf(
        record("daily"), record("monthly"), record("monthlyNoDate"),
        record("custom").copy(generationMode = PayrollGenerationMode.CUSTOM.name),
        record("paid").copy(paymentStatus = PaymentStatus.PAID.name),
      ),
    )
    assertEquals(listOf("active", "daily", "monthly"), payrollRunStaff(input).map { it.id })
  }

  @Test
  fun salarySlipStaff_listsActiveStaffAndStaffWhoLeftWithPayDue() {
    fun emp(id: String, leavingDate: String? = null, joiningDate: String = "2026-01-01", status: EmployeeStatus = EmployeeStatus.INACTIVE) =
      daily.copy(id = id, status = status.name, joiningDate = joiningDate, leavingDate = leavingDate)
    val employees = listOf(
      emp("active", status = EmployeeStatus.ACTIVE),
      emp("attendance"),
      emp("record"),
      emp("leftThisMonth", "2026-11-01"),
      emp("leftLater", "2026-12-10"),
      emp("leftBefore", "2026-10-31"),
      emp("joinedLater", "2026-12-20", joiningDate = "2026-12-01"),
      emp("noDate"),
    )
    fun record(id: String, period: String) = PayrollRecord(id = "${period}_$id", periodKey = period, employeeId = id)
    val input = data(
      employees = employees,
      attendance = listOf(
        fiveDays.first().copy(employeeId = "attendance"),
        fiveDays.first().copy(employeeId = "noDate", monthKey = "2026-10"),
      ),
      records = listOf(record("record", month), record("leftBefore", "2026-10")),
    )
    assertEquals(listOf("active", "attendance", "record", "leftThisMonth", "leftLater"), salarySlipStaff(input).map { it.id })
    assertTrue(salarySlipStaff(data(employees = listOf(emp("leftBefore", "2026-10-31")), attendance = emptyList())).isEmpty())
  }

  @Test
  fun testD_incentiveBonusExpensesAndRecoveries_changeNetPay() {
    val advance = Advance(
      id = "adv1", employeeId = daily.id, amount = 2000.0, remainingBalance = 2000.0, status = AdvanceStatus.ACTIVE.name,
      recoveryMode = RecoveryMode.MANUAL.name, disbursementDate = "2026-10-01",
    )
    val slip = buildSalarySlip(
      data(advances = listOf(advance)), daily,
      custom(
        CustomSalaryField.PAYABLE_DAYS to 20.0,
        CustomSalaryField.INCENTIVE to 1000.0,
        CustomSalaryField.BONUS to 500.0,
        CustomSalaryField.OTHER_ADDITIONS to 200.0,
        CustomSalaryField.EXPENSES to 300.0,
        CustomSalaryField.ADVANCE_RECOVERY to 700.0,
        CustomSalaryField.LOAN_RECOVERY to 400.0,
        CustomSalaryField.OTHER_DEDUCTIONS to 100.0,
      ),
    )
    assertEquals(21700.0, slip.grossEarnings, 0.01) // 20,000 + 1,000 + 500 + 200
    assertEquals(300.0, slip.reimbursements, 0.01)
    assertEquals(700.0, slip.advanceRecovery, 0.01)
    assertEquals(400.0, slip.loanRecovery, 0.01)
    assertEquals(100.0, slip.otherDeductions, 0.01)
    assertEquals(20800.0, slip.netPayable, 0.01) // 21,700 + 300 - 700 - 400 - 100
  }

  @Test
  fun advanceRecovery_isCappedByTheBalanceDue() {
    val advance = Advance(
      id = "adv1", employeeId = daily.id, amount = 600.0, remainingBalance = 600.0, status = AdvanceStatus.ACTIVE.name,
      recoveryMode = RecoveryMode.MANUAL.name, disbursementDate = "2026-10-01",
    )
    val slip = buildSalarySlip(data(advances = listOf(advance)), daily, custom(CustomSalaryField.ADVANCE_RECOVERY to 5000.0))
    assertEquals(600.0, slip.advanceRecovery, 0.01)
  }

  @Test
  fun testE_noAttendanceExpensesOrAdvances_customSlipStillWorks() {
    val slip = buildSalarySlip(
      data(attendance = emptyList()), daily,
      custom(CustomSalaryField.PAYABLE_DAYS to 10.0, CustomSalaryField.SALARY_RATE to 800.0),
    )
    assertEquals(8000.0, slip.netPayable, 0.01)
    assertEquals(mapOf("PAYABLE_DAYS" to 0.0, "SALARY_RATE" to 1000.0), slip.systemValues)
  }

  @Test
  fun invalidInputs_areRejected() {
    listOf(
      CustomSalaryField.PAYABLE_DAYS to 32.0,
      CustomSalaryField.BONUS to -1.0,
      CustomSalaryField.INCENTIVE to Double.NaN,
      CustomSalaryField.LOAN_RECOVERY to 20_000_000.0,
    ).forEach { bad ->
      val result = runCatching { buildSalarySlip(data(), daily, custom(bad)) }
      assertTrue("$bad must be rejected", result.isFailure)
    }
  }

  @Test
  fun valuesEqualToTheSystemValue_areNotStoredAsOverrides() {
    val slip = buildSalarySlip(data(), daily, custom(CustomSalaryField.PAYABLE_DAYS to 5.0, CustomSalaryField.BONUS to 0.0))
    assertTrue(slip.customInputs.isEmpty())
    assertEquals(5000.0, slip.netPayable, 0.01)
  }

  @Test
  fun expensesSetToZero_leaveClaimsForTheNextPayroll_otherAmountSettlesThem() {
    fun exp(id: String, type: ExpenseSettlementType) = Expense(
      id = id, employeeId = daily.id, category = ExpenseCategory.FUEL.name, description = id, amount = 500.0,
      transactionDate = "2026-11-03", status = ExpenseStatus.APPROVED.name, settlementType = type.name, settlementMonth = month,
    )
    val expenses = listOf(exp("reimb", ExpenseSettlementType.REIMBURSE), exp("deduct", ExpenseSettlementType.DEDUCT))
    val zero = buildSalarySlip(data(expenses = expenses), daily, custom(CustomSalaryField.EXPENSES to 0.0))
    assertEquals(listOf("deduct"), zero.expenseIds)
    assertEquals(0.0, zero.reimbursements, 0.0)
    val more = buildSalarySlip(data(expenses = expenses), daily, custom(CustomSalaryField.EXPENSES to 600.0))
    assertEquals(setOf("reimb", "deduct"), more.expenseIds.toSet())
    // A part payment would mark the whole claim settled, so it is refused.
    assertTrue(runCatching { buildSalarySlip(data(expenses = expenses), daily, custom(CustomSalaryField.EXPENSES to 200.0)) }.isFailure)
  }

  @Test
  fun testF_approvalScope_ownerAll_managerOnlyTeam_staffNone() {
    val unmanaged = daily.copy(id = "e2", employeeCode = "E2", managerUids = emptyList())
    // The manager's own employee lists them as manager; the record itself has no staffUid.
    val managerSelf = daily.copy(id = "e3", employeeCode = "E3", staffUid = "mgr", managerUids = listOf("mgr"))
    val removedManager = daily.copy(id = "e4", employeeCode = "E4", managerUids = listOf("gone"))
    fun draft(e: Employee) = PayrollRecord(
      id = "${month}_${e.id}", periodKey = month, employeeId = e.id, staffUid = e.staffUid,
      managerUids = e.managerUids, paymentStatus = PaymentStatus.PENDING.name,
    )
    val employees = listOf(daily, unmanaged, managerSelf, removedManager)
    val records = employees.map(::draft).map { if (it.employeeId == "e3") it.copy(staffUid = null) else it } +
      draft(unmanaged).copy(id = "approved", paymentStatus = PaymentStatus.APPROVED.name)

    // The owner approves every draft, also when a manager is assigned.
    val owner = data(employees = employees, records = records).salariesAwaitingMyApproval.map { it.employeeId }
    assertEquals(listOf("e1", "e2", "e3", "e4"), owner)
    val manager = data(employees = employees, records = records, role = WorkspaceRole.MANAGER, me = "mgr")
      .salariesAwaitingMyApproval.map { it.employeeId }
    assertEquals(listOf("e1"), manager) // not their own salary (e3), not unassigned staff (e2)
    val otherManager = data(employees = employees, records = records, role = WorkspaceRole.MANAGER, me = "mgr2")
    assertTrue(otherManager.salariesAwaitingMyApproval.isEmpty())
    val staff = data(employees = employees, records = records, role = WorkspaceRole.STAFF, me = "s1")
    assertTrue(staff.salariesAwaitingMyApproval.isEmpty())
  }
}
