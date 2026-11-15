package com.example.domain

import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.RecoveryMode
import org.junit.Assert.assertEquals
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
}
