package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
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
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.nextMonthKey
import com.example.domain.PayrollEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
    val company = companies.first { it.id == companyId }
    assertEquals("Bharat Builders", company.name)
    assertTrue(company.joinCode.isNotBlank())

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

    // 4. Disburse Advance (with recoveryStartMonth = "2026-11" so it recovers in 2026-11 test period)
    withTimeout(TIMEOUT_MS) {
      repo.disburseAdvance(
        companyId,
        Advance(
          employeeId = dailyEmpId,
          employeeName = "Suresh Yadav",
          amount = 500.0,
          disbursementDate = "2026-10-25",
          recoveryStartMonth = "2026-11",
          recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
          reason = "Medical",
        )
      ).getOrThrow()
    }

    // 5. Submit and Owner-Approve Expense
    val expenseId = withTimeout(TIMEOUT_MS) {
      repo.submitExpense(
        ownerUid = uid,
        companyId = companyId,
        expense = Expense(
          employeeId = dailyEmpId,
          employeeName = "Suresh Yadav",
          category = ExpenseCategory.TRAVEL.name,
          description = "Site auto fare",
          amount = 150.0,
          transactionDate = "2026-11-10",
          status = ExpenseStatus.PENDING_MANAGER.name,
        ),
        myRole = WorkspaceRole.OWNER,
      ).getOrThrow()
    }
    val submittedExp = withTimeout(TIMEOUT_MS) {
      repo.observeExpenses(uid, companyId, WorkspaceRole.OWNER).first { it.any { e -> e.id == expenseId } }
    }.first { it.id == expenseId }
    withTimeout(TIMEOUT_MS) {
      repo.reviewExpense(companyId, submittedExp, approve = true).getOrThrow()
    }

    // 6. Calculate & Generate Payroll
    val employees = withTimeout(TIMEOUT_MS) {
      repo.observeEmployees(uid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() }
    }
    val attendance = withTimeout(TIMEOUT_MS) {
      repo.observeAttendance(uid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() }
    }
    val advances = withTimeout(TIMEOUT_MS) {
      repo.observeAdvances(uid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() }
    }
    val expenses = withTimeout(TIMEOUT_MS) {
      repo.observeExpenses(uid, companyId, WorkspaceRole.OWNER).first { it.any { e -> e.status == ExpenseStatus.APPROVED.name } }
    }

    val record = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = employees.first(),
      periodKey = "2026-11",
      attendanceRecords = attendance,
      activeAdvances = advances,
      approvedExpenses = expenses,
    )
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

    val updatedEmp = withTimeout(TIMEOUT_MS) {
      repo.observeEmployees(uid, companyId, WorkspaceRole.OWNER).first { it.first().outstandingAdvance == 0.0 }
    }.first()
    assertEquals(0.0, updatedEmp.outstandingAdvance, 0.01)

    // Cross-user isolation check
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
  fun multiUserFullRoleFlow_ownerManagerStaff_verifiedEndToEnd() = runBlocking {
    val ownerEmail = "owner_full_${UUID.randomUUID()}@test.com"
    val mgrEmail = "mgr_full_${UUID.randomUUID()}@test.com"
    val staffEmail = "staff_full_${UUID.randomUUID()}@test.com"

    val ownerUid = signInTestUser(ownerEmail)
    val ownerRepo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      ownerRepo.createCompany(
        Company(
          name = "Apex Contractors",
          businessType = "Construction",
          phone = "+919812345678",
          defaultWorkingDaysPerMonth = 26,
        )
      ).getOrThrow()
    }
    var company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.any { c -> c.id == companyId } }
    }.first { it.id == companyId }

    // Manager & Staff submit join requests
    val mgrUid = signInTestUser(mgrEmail)
    val mgrRepo = SalarySaathiRepository(firestore)
    val dirEntry = withTimeout(TIMEOUT_MS) { mgrRepo.lookupCompanyByJoinCode(company.joinCode).getOrThrow() }!!
    withTimeout(TIMEOUT_MS) { mgrRepo.submitJoinRequest(dirEntry, "Vikram Manager", "+919811110001").getOrThrow() }

    val staffUid = signInTestUser(staffEmail)
    val staffRepo = SalarySaathiRepository(firestore)
    withTimeout(TIMEOUT_MS) { staffRepo.submitJoinRequest(dirEntry, "Ramesh Staff", "+919811110002").getOrThrow() }

    // Owner approves Vikram -> MANAGER and Ramesh -> STAFF
    signInTestUser(ownerEmail)
    val pendingReqs = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeJoinRequests(ownerUid, companyId).first { it.size >= 2 }
    }
    val mgrReq = pendingReqs.first { it.requesterUid == mgrUid }
    val staffReq = pendingReqs.first { it.requesterUid == staffUid }

    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, mgrReq, WorkspaceRole.MANAGER, EmploymentType.MONTHLY.name, 26000.0, null, 1).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { list -> list.first { it.id == companyId }.managerUids.contains(mgrUid) }
    }.first { it.id == companyId }

    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, staffReq, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 900.0, null, 2).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { list -> list.first { it.id == companyId }.memberUids.contains(staffUid) }
    }.first { it.id == companyId }

    // Staff logs in -> applies Selfie+GPS+Time attendance + Misc expense + Advance request
    signInTestUser(staffEmail)
    val staffEmployee = withTimeout(TIMEOUT_MS) {
      staffRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.STAFF).first { it.isNotEmpty() }
    }.first()

    withTimeout(TIMEOUT_MS) {
      staffRepo.applyStaffAttendance(
        ownerUid = ownerUid,
        company = company,
        employee = staffEmployee,
        status = AttendanceStatus.PRESENT.name,
        checkInTime = "09:15 AM",
        latitude = 28.4595,
        longitude = 77.0266,
        locationAddress = "Sector 18, Gurugram",
        selfieBase64 = "ZmFrZV9zZWxmaWVfanBlZw==",
        notes = "Reached site",
        myRole = WorkspaceRole.STAFF,
      ).getOrThrow()
    }

    val thisMonth = currentMonthKey()
    val today = currentDateIso()
    withTimeout(TIMEOUT_MS) {
      staffRepo.submitExpense(
        ownerUid = ownerUid,
        companyId = companyId,
        expense = Expense(
          employeeId = staffEmployee.id,
          employeeName = staffEmployee.name,
          category = ExpenseCategory.MISCELLANEOUS.name,
          description = "Wiring tape & screws",
          amount = 350.0,
          transactionDate = today,
        ),
        myRole = WorkspaceRole.STAFF,
        companyManagers = company.managerUids,
        staffUid = staffUid,
      ).getOrThrow()
    }

    withTimeout(TIMEOUT_MS) {
      staffRepo.requestAdvance(
        ownerUid = ownerUid,
        company = company,
        advance = Advance(
          employeeId = staffEmployee.id,
          employeeName = staffEmployee.name,
          amount = 1500.0,
          recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
          installmentAmount = 1500.0,
          reason = "Family travel",
        ),
      ).getOrThrow()
    }

    // Manager logs in -> approves Staff same-day attendance & Step-1 expense -> also submits own attendance & fails self-approval
    signInTestUser(mgrEmail)
    val mgrEmployees = withTimeout(TIMEOUT_MS) {
      mgrRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.MANAGER).first { it.size >= 2 }
    }
    val mgrSelfEmp = mgrEmployees.first { it.staffUid == mgrUid }

    val pendingAtt = withTimeout(TIMEOUT_MS) {
      mgrRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.MANAGER).first {
        it.any { a -> a.employeeId == staffEmployee.id && a.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name }
      }
    }.first { it.employeeId == staffEmployee.id }

    withTimeout(TIMEOUT_MS) {
      mgrRepo.approveOrRejectAttendance(ownerUid, companyId, pendingAtt, approve = true, approverRole = WorkspaceRole.MANAGER).getOrThrow()
    }

    // Manager Step-1 approves Misc expense -> PENDING_OWNER
    val pendingExp = withTimeout(TIMEOUT_MS) {
      mgrRepo.observeExpenses(ownerUid, companyId, WorkspaceRole.MANAGER).first {
        it.any { e -> e.status == ExpenseStatus.PENDING_MANAGER.name }
      }
    }.first { it.status == ExpenseStatus.PENDING_MANAGER.name }
    withTimeout(TIMEOUT_MS) {
      mgrRepo.managerReviewExpense(ownerUid, companyId, pendingExp, approve = true).getOrThrow()
    }

    // Manager applies their own selfie attendance, then self-approval is blocked
    withTimeout(TIMEOUT_MS) {
      mgrRepo.applyStaffAttendance(
        ownerUid = ownerUid,
        company = company,
        employee = mgrSelfEmp,
        status = AttendanceStatus.PRESENT.name,
        checkInTime = "09:20 AM",
        latitude = 28.4595,
        longitude = 77.0266,
        locationAddress = "Sector 18, Gurugram",
        selfieBase64 = "ZmFrZV9tZ3Jfc2VsZmll",
        notes = null,
        myRole = WorkspaceRole.MANAGER,
      ).getOrThrow()
    }
    val mgrAtt = withTimeout(TIMEOUT_MS) {
      mgrRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.MANAGER).first {
        it.any { a -> a.employeeId == mgrSelfEmp.id }
      }
    }.first { it.employeeId == mgrSelfEmp.id }
    val selfApproveRes = runCatching {
      withTimeout(TIMEOUT_MS) {
        mgrRepo.approveOrRejectAttendance(ownerUid, companyId, mgrAtt, approve = true, approverRole = WorkspaceRole.MANAGER).getOrThrow()
      }
    }
    assertTrue(selfApproveRes.isFailure)

    // Owner logs in -> approves Manager attendance, Step-2 expense (APPROVED), and Staff Advance Request (ACTIVE for next month)
    signInTestUser(ownerEmail)
    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveOrRejectAttendance(ownerUid, companyId, mgrAtt, approve = true, approverRole = WorkspaceRole.OWNER).getOrThrow()
    }
    val ownerExp = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeExpenses(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.any { e -> e.id == pendingExp.id && e.status == ExpenseStatus.PENDING_OWNER.name }
      }
    }.first { it.id == pendingExp.id }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.reviewExpense(companyId, ownerExp, approve = true).getOrThrow()
    }

    val pendingAdv = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeAdvances(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.any { a -> a.status == AdvanceStatus.PENDING_OWNER.name }
      }
    }.first { it.status == AdvanceStatus.PENDING_OWNER.name }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.reviewAdvanceRequest(companyId, pendingAdv, approve = true).getOrThrow()
    }

    // Verify this-month payroll includes approved attendance (900) + approved misc expense (350) and defers advance recovery (0) to next month!
    val finalAtt = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.count { a -> a.approvalStatus == AttendanceApprovalStatus.APPROVED.name } >= 2
      }
    }
    val finalAdvs = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeAdvances(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.any { a -> a.status == AdvanceStatus.ACTIVE.name }
      }
    }
    val finalExps = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeExpenses(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.any { e -> e.status == ExpenseStatus.APPROVED.name }
      }
    }

    val staffRecThisMonth = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = staffEmployee,
      periodKey = thisMonth,
      attendanceRecords = finalAtt,
      activeAdvances = finalAdvs,
      approvedExpenses = finalExps,
    )
    assertEquals(900.0, staffRecThisMonth.grossEarnings, 0.01)
    assertEquals(350.0, staffRecThisMonth.reimbursements, 0.01)
    assertEquals(0.0, staffRecThisMonth.advanceRecovery, 0.01)
    assertEquals(1250.0, staffRecThisMonth.netPayable, 0.01)

    // Verify next-month payroll picks up the advance recovery
    val staffRecNextMonth = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = staffEmployee,
      periodKey = nextMonthKey(thisMonth),
      attendanceRecords = emptyList(),
      activeAdvances = finalAdvs,
      approvedExpenses = finalExps,
    )
    assertEquals(1500.0, staffRecNextMonth.advanceRecovery, 0.01)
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
