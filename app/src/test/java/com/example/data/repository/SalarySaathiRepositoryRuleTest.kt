package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Advance
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.RecoveryMode
import com.example.domain.PayrollEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SalarySaathiRepositoryRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun endToEndPayrollWorkflow_authenticatedOwner_succeedsAndEnforcesRules() = runBlocking {
    val uid = signInTestUser("owner_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)

    // 1. Register company
    val companyId = withTimeout(TIMEOUT_MS) {
      repo.createCompany(
        Company(
          name = "Bharat Builders",
          businessType = "Construction",
          phone = "+919876543210",
          defaultWorkingDaysPerMonth = 26,
        )
      ).getOrThrow()
    }
    assertTrue(companyId.isNotBlank())

    val companies = withTimeout(TIMEOUT_MS) {
      repo.observeCompanies().first { list -> list.any { it.id == companyId } }
    }
    assertEquals("Bharat Builders", companies.first { it.id == companyId }.name)

    // 2. Add Daily Wage Employee
    val dailyEmpId = withTimeout(TIMEOUT_MS) {
      repo.saveEmployee(
        companyId,
        Employee(
          employeeCode = "EMP-D01",
          name = "Suresh Yadav",
          mobile = "+919811111111",
          whatsappNumber = "+919811111111",
          employmentType = EmploymentType.DAILY.name,
          joiningDate = "2026-01-01",
          dailyWage = 800.0,
          overtimeHourlyRate = 120.0,
        ),
        isNew = true
      ).getOrThrow()
    }

    // 3. Record Attendance
    withTimeout(TIMEOUT_MS) {
      repo.recordAttendance(
        companyId,
        AttendanceRecord(
          employeeId = dailyEmpId,
          employeeName = "Suresh Yadav",
          date = "2026-11-10",
          monthKey = "2026-11",
          status = AttendanceStatus.PRESENT.name,
          overtimeHours = 2.0,
        )
      ).getOrThrow()
    }

    // 4. Disburse Advance
    withTimeout(TIMEOUT_MS) {
      repo.disburseAdvance(
        companyId,
        Advance(
          employeeId = dailyEmpId,
          employeeName = "Suresh Yadav",
          amount = 500.0,
          disbursementDate = "2026-11-05",
          recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
          reason = "Medical",
        )
      ).getOrThrow()
    }

    // 5. Submit and Approve Expense
    val expenseId = withTimeout(TIMEOUT_MS) {
      repo.submitExpense(
        companyId,
        Expense(
          employeeId = dailyEmpId,
          employeeName = "Suresh Yadav",
          category = ExpenseCategory.TRAVEL.name,
          description = "Site auto fare",
          amount = 150.0,
          transactionDate = "2026-11-10",
        )
      ).getOrThrow()
    }
    val submittedExp = withTimeout(TIMEOUT_MS) {
      repo.observeExpenses(companyId).first { it.any { e -> e.id == expenseId } }
    }.first { it.id == expenseId }
    withTimeout(TIMEOUT_MS) {
      repo.reviewExpense(companyId, submittedExp, approve = true).getOrThrow()
    }

    // 6. Calculate & Generate Payroll
    val company = companies.first { it.id == companyId }
    val employees = withTimeout(TIMEOUT_MS) { repo.observeEmployees(companyId).first { it.isNotEmpty() } }
    val attendance = withTimeout(TIMEOUT_MS) { repo.observeAttendance(companyId).first { it.isNotEmpty() } }
    val advances = withTimeout(TIMEOUT_MS) { repo.observeAdvances(companyId).first { it.isNotEmpty() } }
    val expenses = withTimeout(TIMEOUT_MS) { repo.observeExpenses(companyId).first { it.any { e -> e.status == "APPROVED" } } }

    val record = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = employees.first(),
      periodKey = "2026-11",
      attendanceRecords = attendance,
      activeAdvances = advances,
      approvedExpenses = expenses,
    )
    // 1 day * 800 + 2h * 120 = 1040 gross; + 150 reimb - 500 adv = 690 net
    assertEquals(1040.0, record.grossEarnings, 0.01)
    assertEquals(150.0, record.reimbursements, 0.01)
    assertEquals(500.0, record.advanceRecovery, 0.01)
    assertEquals(690.0, record.netPayable, 0.01)

    withTimeout(TIMEOUT_MS) {
      repo.generateDraftPayroll(companyId, "2026-11", listOf(record)).getOrThrow()
    }

    // 7. Approve Payroll
    withTimeout(TIMEOUT_MS) {
      repo.approvePayrollPeriod(companyId, "2026-11", listOf(record), advances, expenses).getOrThrow()
    }

    // Verify advance settled and employee outstandingAdvance reduced to 0
    val updatedEmp = withTimeout(TIMEOUT_MS) {
      repo.observeEmployees(companyId).first { it.first().outstandingAdvance == 0.0 }
    }.first()
    assertEquals(0.0, updatedEmp.outstandingAdvance, 0.01)

    // Cross-user isolation check: Bob cannot read Alice's company
    signInTestUser("bob_${UUID.randomUUID()}@test.com")
    val ex = runCatching {
      withTimeout(TIMEOUT_MS) {
        firestore.collection("users").document(uid).collection("companies").get().await()
      }
    }.exceptionOrNull()
    val fsEx = ex?.unwrapFirestoreException()
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
  }

  @Test
  fun observeCompanies_unauthenticated_failsWithPermissionDenied() = runBlocking {
    auth.signOut()
    val ex = runCatching {
      withTimeout(FLOW_TIMEOUT_MS) {
        firestore.collection("users").document("some_uid").collection("companies").get().await()
      }
    }.exceptionOrNull()
    val fsEx = ex?.unwrapFirestoreException()
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
    const val FLOW_TIMEOUT_MS = 4000L
  }
}
