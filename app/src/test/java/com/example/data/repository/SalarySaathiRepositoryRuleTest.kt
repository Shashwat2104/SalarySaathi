package com.example.data.repository

import com.example.ai.ActionExecutionStatus
import com.example.ai.AiBotGateway
import com.example.ai.AiBotSessionState
import com.example.ai.AiModelSpec
import com.example.ai.BotActionType
import com.example.ai.ModelBackendType
import com.example.ai.ModelContextSnapshot
import com.example.ai.ParsedBotAction
import com.example.base.FirestoreEmulatorTestBase
import com.example.ui.viewmodel.AiBotViewModel
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.JarvisAppBridge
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
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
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

    // 7. Approve, then pay. Money moves (advance, expense) only at payment.
    val draft = withTimeout(TIMEOUT_MS) {
      repo.observePayrollRecords(uid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() }
    }.first()
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(companyId, listOf(draft)).getOrThrow() }
    val approved = withTimeout(TIMEOUT_MS) {
      repo.observePayrollRecords(uid, companyId, WorkspaceRole.OWNER).first { it.first().paymentStatus == PaymentStatus.APPROVED.name }
    }.first()
    assertEquals(500.0, repo.observeAdvances(uid, companyId, WorkspaceRole.OWNER).first().first().remainingBalance, 0.01)
    withTimeout(TIMEOUT_MS) { repo.markRecordPaid(companyId, approved, "UPI", listOf(approved)).getOrThrow() }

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

    // Verify Staff/Manager membership deserialization (@DocumentId fix on UserMembership) & Owner member deserialization (@DocumentId fix on CompanyMember)
    val ownerMembers = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeMembers(ownerUid, companyId).first { it.size >= 2 }
    }
    assertTrue(ownerMembers.any { it.memberUid == mgrUid && it.id == mgrUid && it.role == WorkspaceRole.MANAGER.name })
    assertTrue(ownerMembers.any { it.memberUid == staffUid && it.id == staffUid && it.role == WorkspaceRole.STAFF.name })

    // Staff logs in -> verifies membership & joined company deserialization -> applies Selfie+GPS+Time attendance + Misc expense + Advance request
    signInTestUser(staffEmail)
    val staffMemberships = withTimeout(TIMEOUT_MS) {
      staffRepo.observeMyMemberships().first { list -> list.any { it.companyId == companyId && it.status == "APPROVED" } }
    }
    val staffMembership = staffMemberships.first { it.companyId == companyId }
    assertEquals(companyId, staffMembership.id)
    assertEquals(companyId, staffMembership.companyId)
    assertEquals(WorkspaceRole.STAFF.name, staffMembership.role)
    val joinedCompany = withTimeout(TIMEOUT_MS) {
      staffRepo.observeJoinedCompany(ownerUid, companyId).first { it != null }
    }
    assertEquals(companyId, joinedCompany?.id)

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
    assertEquals(staffUid, staffRecThisMonth.staffUid)
    assertEquals(900.0, staffRecThisMonth.grossEarnings, 0.01)
    assertEquals(350.0, staffRecThisMonth.reimbursements, 0.01)
    assertEquals(0.0, staffRecThisMonth.advanceRecovery, 0.01)
    assertEquals(1250.0, staffRecThisMonth.netPayable, 0.01)

    // Verify Draft payroll generation + payslip/WhatsApp dispatch on Draft record + promotion of 2nd Manager when existing expenses exist
    withTimeout(TIMEOUT_MS) {
      ownerRepo.generateDraftPayroll(companyId, thisMonth, listOf(staffRecThisMonth)).getOrThrow()
    }
    val savedDraft = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first {
        it.any { rec -> rec.employeeId == staffEmployee.id && rec.periodKey == thisMonth }
      }
    }.first { it.employeeId == staffEmployee.id && it.periodKey == thisMonth }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.recordPayslipAndWhatsAppDispatch(
        companyId = companyId,
        record = savedDraft,
        whatsappStatus = "SENT",
        pdfFileName = "payslip_${staffEmployee.employeeCode}.pdf",
        messagePreview = "Salary slip for $thisMonth",
      ).getOrThrow()
    }

    // Verify next-month payroll picks up the advance recovery
    val staffRecNextMonth = PayrollEngine.calculateEmployeePayroll(
      company = company,
      employee = staffEmployee,
      periodKey = nextMonthKey(thisMonth),
      attendanceRecords = emptyList(),
      activeAdvances = finalAdvs,
      approvedExpenses = finalExps,
    )
    // Recovery starts next month but is limited to the pay available (only the 350 reimbursement,
    // no attendance yet). The other 1,150 stays due instead of being marked recovered without being withheld.
    assertEquals(350.0, staffRecNextMonth.advanceRecovery, 0.01)
    assertEquals(0.0, staffRecNextMonth.netPayable, 0.01)

    // Promote a 2nd Manager even when existing expenses exist (verifies expenses managerUids sync rule)
    val mgr2Email = "mgr2_full_${UUID.randomUUID()}@test.com"
    val mgr2Uid = signInTestUser(mgr2Email)
    val mgr2Repo = SalarySaathiRepository(firestore)
    withTimeout(TIMEOUT_MS) { mgr2Repo.submitJoinRequest(dirEntry, "Neha SecondMgr", "+919811110003").getOrThrow() }
    signInTestUser(ownerEmail)
    val mgr2Req = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeJoinRequests(ownerUid, companyId).first { list -> list.any { it.requesterUid == mgr2Uid && it.status == "PENDING" } }
    }.first { it.requesterUid == mgr2Uid }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, mgr2Req, WorkspaceRole.MANAGER, EmploymentType.MONTHLY.name, 28000.0, null, 3).getOrThrow()
    }

    // Verify Staff can see their own generated payslip & re-apply if attendance was rejected
    signInTestUser(staffEmail)
    val staffPayslips = withTimeout(TIMEOUT_MS) {
      staffRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.STAFF).first { it.isNotEmpty() }
    }
    assertEquals(staffUid, staffPayslips.first().staffUid)
    assertEquals("SENT", staffPayslips.first().whatsappStatus)
  }

  @Test
  fun staffRejectedAttendance_canBeReappliedSuccessfully() = runBlocking {
    val ownerEmail = "owner_rej_${UUID.randomUUID()}@test.com"
    val staffEmail = "staff_rej_${UUID.randomUUID()}@test.com"
    val ownerUid = signInTestUser(ownerEmail)
    val ownerRepo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      ownerRepo.createCompany(Company(name = "Reapply Co", businessType = "Retail", phone = "+919800001111")).getOrThrow()
    }
    var company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.any { c -> c.id == companyId } }
    }.first { it.id == companyId }

    val staffUid = signInTestUser(staffEmail)
    val staffRepo = SalarySaathiRepository(firestore)
    val dirEntry = withTimeout(TIMEOUT_MS) { staffRepo.lookupCompanyByJoinCode(company.joinCode).getOrThrow() }!!
    withTimeout(TIMEOUT_MS) { staffRepo.submitJoinRequest(dirEntry, "Amit Worker", "+919800002222").getOrThrow() }

    signInTestUser(ownerEmail)
    val req = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeJoinRequests(ownerUid, companyId).first { it.any { r -> r.requesterUid == staffUid } }
    }.first { it.requesterUid == staffUid }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, req, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 700.0, null, 1).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.first { c -> c.id == companyId }.memberUids.contains(staffUid) }
    }.first { it.id == companyId }

    signInTestUser(staffEmail)
    val emp = withTimeout(TIMEOUT_MS) {
      staffRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.STAFF).first { it.isNotEmpty() }
    }.first()
    withTimeout(TIMEOUT_MS) {
      staffRepo.applyStaffAttendance(ownerUid, company, emp, AttendanceStatus.PRESENT.name, "09:00 AM", 28.5, 77.1, "Old Spot", "ZmFrZTE=", null, WorkspaceRole.STAFF).getOrThrow()
    }

    // Owner rejects it
    signInTestUser(ownerEmail)
    val submitted = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.OWNER).first { it.any { a -> a.employeeId == emp.id } }
    }.first { it.employeeId == emp.id }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.approveOrRejectAttendance(ownerUid, companyId, submitted, approve = false, approverRole = WorkspaceRole.OWNER, rejectionReason = "Photo unclear").getOrThrow()
    }

    // Staff re-applies cleanly
    signInTestUser(staffEmail)
    withTimeout(TIMEOUT_MS) {
      staffRepo.applyStaffAttendance(ownerUid, company, emp, AttendanceStatus.PRESENT.name, "09:10 AM", 28.5, 77.1, "Main Gate", "ZmFrZTI=", "Clear photo", WorkspaceRole.STAFF).getOrThrow()
    }
    val updated = withTimeout(TIMEOUT_MS) {
      staffRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.STAFF).first {
        it.any { a -> a.employeeId == emp.id && a.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name }
      }
    }.first { it.employeeId == emp.id }
    assertEquals("Main Gate", updated.locationAddress)
  }

  @Test
  fun deleteEmployee_keepFinancialHistoryVsDeleteFully_andResendCurrentMonthPayslip() = runBlocking {
    val ownerEmail = "owner_del_${UUID.randomUUID()}@test.com"
    val staff1Email = "staff_keep_${UUID.randomUUID()}@test.com"
    val staff2Email = "staff_full_${UUID.randomUUID()}@test.com"

    val ownerUid = signInTestUser(ownerEmail)
    val ownerRepo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      ownerRepo.createCompany(Company(name = "Delete Test Co", businessType = "Retail", phone = "+919800003333")).getOrThrow()
    }
    var company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.any { c -> c.id == companyId } }
    }.first { it.id == companyId }

    // Two staff members join and get approved
    val staff1Uid = signInTestUser(staff1Email)
    val staff1Repo = SalarySaathiRepository(firestore)
    val dirEntry = withTimeout(TIMEOUT_MS) { staff1Repo.lookupCompanyByJoinCode(company.joinCode).getOrThrow() }!!
    withTimeout(TIMEOUT_MS) { staff1Repo.submitJoinRequest(dirEntry, "Suresh KeepFinance", "+919800004444").getOrThrow() }

    val staff2Uid = signInTestUser(staff2Email)
    val staff2Repo = SalarySaathiRepository(firestore)
    withTimeout(TIMEOUT_MS) { staff2Repo.submitJoinRequest(dirEntry, "Mahesh DeleteFull", "+919800005555").getOrThrow() }

    signInTestUser(ownerEmail)
    val reqs = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeJoinRequests(ownerUid, companyId).first { it.size >= 2 }
    }
    val req1 = reqs.first { it.requesterUid == staff1Uid }
    val req2 = reqs.first { it.requesterUid == staff2Uid }

    val emp1Id = withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, req1, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 800.0, null, 1).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.first { c -> c.id == companyId }.memberUids.contains(staff1Uid) }
    }.first { it.id == companyId }
    val emp2Id = withTimeout(TIMEOUT_MS) {
      ownerRepo.approveJoinRequest(company, req2, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 900.0, null, 2).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { it.first { c -> c.id == companyId }.memberUids.contains(staff2Uid) }
    }.first { it.id == companyId }

    val employees = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.OWNER).first { it.size >= 2 }
    }
    val emp1 = employees.first { it.id == emp1Id }
    val emp2 = employees.first { it.id == emp2Id }

    // Create attendance, advance, expense, current-month payroll, and WhatsApp payslip dispatch for both
    val thisMonth = currentMonthKey()
    val today = currentDateIso()
    listOf(emp1, emp2).forEach { e ->
      withTimeout(TIMEOUT_MS) {
        ownerRepo.recordAttendance(
          companyId,
          AttendanceRecord(
            employeeId = e.id,
            employeeName = e.name,
            date = today,
            monthKey = thisMonth,
            status = AttendanceStatus.PRESENT.name,
          ),
          staffUid = e.staffUid,
        ).getOrThrow()
        ownerRepo.disburseAdvance(
          companyId,
          Advance(
            employeeId = e.id,
            employeeName = e.name,
            amount = 500.0,
            disbursementDate = today,
            recoveryStartMonth = thisMonth,
            recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
          ),
          staffUid = e.staffUid,
        ).getOrThrow()
      }
    }

    val allAtt = withTimeout(TIMEOUT_MS) { ownerRepo.observeAttendance(ownerUid, companyId, WorkspaceRole.OWNER).first { it.size >= 2 } }
    val allAdv = withTimeout(TIMEOUT_MS) { ownerRepo.observeAdvances(ownerUid, companyId, WorkspaceRole.OWNER).first { it.size >= 2 } }
    val rec1 = PayrollEngine.calculateEmployeePayroll(company, emp1, thisMonth, allAtt, allAdv, emptyList())
    val rec2 = PayrollEngine.calculateEmployeePayroll(company, emp2, thisMonth, allAtt, allAdv, emptyList())
    withTimeout(TIMEOUT_MS) {
      ownerRepo.generateDraftPayroll(companyId, thisMonth, listOf(rec1, rec2)).getOrThrow()
    }
    val draftRecords = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { it.size >= 2 }
    }
    val savedRec1 = draftRecords.first { it.employeeId == emp1.id }
    val savedRec2 = draftRecords.first { it.employeeId == emp2.id }

    // Send payslip + resend payslip again in current month for emp1
    val logId1 = withTimeout(TIMEOUT_MS) {
      ownerRepo.recordPayslipAndWhatsAppDispatch(companyId, savedRec1, "SENT", "p1.pdf", "Slip 1").getOrThrow()
    }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.recordPayslipAndWhatsAppDispatch(companyId, savedRec2, "SENT", "p2.pdf", "Slip 2").getOrThrow()
    }
    val refreshedRec1 = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { list ->
        list.first { it.id == savedRec1.id }.whatsappStatus == "SENT"
      }
    }.first { it.id == savedRec1.id }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.recordPayslipAndWhatsAppDispatch(companyId, refreshedRec1, "SENT", "p1_v2.pdf", "Slip 1 resent").getOrThrow()
    }
    val firstLog = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeWhatsAppLogs(ownerUid, companyId).first { list -> list.any { it.id == logId1 } }
    }.first { it.id == logId1 }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.retryWhatsAppLog(companyId, firstLog, "SENT").getOrThrow()
    }
    val waLogsEmp1 = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeWhatsAppLogs(ownerUid, companyId).first { list ->
        list.count { it.employeeId == emp1.id } >= 2 && list.first { it.id == logId1 }.attemptCount == 2L
      }
    }.filter { it.employeeId == emp1.id }
    assertEquals(2, waLogsEmp1.size)

    // Approve payroll so records are locked before testing Keep vs Full Delete
    withTimeout(TIMEOUT_MS) {
      ownerRepo.approvePayrollRecords(companyId, listOf(savedRec1, savedRec2)).getOrThrow()
    }

    // 1. Delete emp1 with KEEP FINANCIAL HISTORY = true
    withTimeout(TIMEOUT_MS) {
      ownerRepo.deleteEmployee(company, emp1, keepFinancialHistory = true).getOrThrow()
    }
    val postKeepEmps = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.OWNER).first { list ->
        list.firstOrNull { it.id == emp1.id }?.status == EmployeeStatus.INACTIVE.name
      }
    }
    val keptEmp1 = postKeepEmps.first { it.id == emp1.id }
    assertEquals(EmployeeStatus.INACTIVE.name, keptEmp1.status)
    assertEquals(null, keptEmp1.staffUid)
    val postKeepPay = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first()
    }
    assertTrue(postKeepPay.any { it.employeeId == emp1.id })

    // Verify staff1's membership status was updated to REMOVED
    signInTestUser(staff1Email)
    val mem1 = withTimeout(TIMEOUT_MS) {
      staff1Repo.observeMyMemberships().first { list -> list.any { it.companyId == companyId && it.status == "REMOVED" } }
    }.first { it.companyId == companyId }
    assertEquals("REMOVED", mem1.status)

    // 2. Delete emp2 with KEEP FINANCIAL HISTORY = false (Delete Fully)
    signInTestUser(ownerEmail)
    company = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeCompanies().first { list -> !list.first { it.id == companyId }.memberUids.contains(staff1Uid) }
    }.first { it.id == companyId }
    withTimeout(TIMEOUT_MS) {
      ownerRepo.deleteEmployee(company, emp2, keepFinancialHistory = false).getOrThrow()
    }
    val postFullEmps = withTimeout(TIMEOUT_MS) {
      ownerRepo.observeEmployees(ownerUid, companyId, WorkspaceRole.OWNER).first { list ->
        list.none { it.id == emp2.id }
      }
    }
    assertTrue(postFullEmps.none { it.id == emp2.id })
    val postFullPay = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { list ->
        list.none { it.employeeId == emp2.id }
      }
    }
    assertTrue(postFullPay.none { it.employeeId == emp2.id })
    assertTrue(postFullPay.any { it.employeeId == emp1.id })

    val updatedPeriod = withTimeout(TIMEOUT_MS) {
      ownerRepo.observePayrollPeriods(ownerUid, companyId).first { list ->
        list.firstOrNull { it.periodKey == thisMonth }?.totalEmployees == 1L
      }
    }.first { it.periodKey == thisMonth }
    assertEquals(1L, updatedPeriod.totalEmployees)
  }

  @Test
  fun razorpayEnvironmentSwitch_planUpgrade_salaryPayout_andFailureLedger_verified() = runBlocking {
    val ownerUid = signInTestUser("owner_rzp_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "Rzp Builders", businessType = "Construction", phone = "+919876543210")).getOrThrow()
    }
    val company = withTimeout(TIMEOUT_MS) {
      repo.observeCompanies().first { it.any { c -> c.id == companyId } }
    }.first { it.id == companyId }
    assertEquals(RazorpayEnvironment.TEST.name, company.razorpayEnvironment)

    // Switch to LIVE and back to TEST
    withTimeout(TIMEOUT_MS) {
      repo.updateRazorpayEnvironment(company, RazorpayEnvironment.LIVE).getOrThrow()
    }
    val liveComp = withTimeout(TIMEOUT_MS) {
      repo.observeCompanies().first { list -> list.first { it.id == companyId }.razorpayEnvironment == RazorpayEnvironment.LIVE.name }
    }.first { it.id == companyId }
    assertEquals(RazorpayEnvironment.LIVE.name, liveComp.razorpayEnvironment)

    withTimeout(TIMEOUT_MS) {
      repo.updateRazorpayEnvironment(liveComp, RazorpayEnvironment.TEST).getOrThrow()
    }

    // Record Test Plan Upgrade via Razorpay
    withTimeout(TIMEOUT_MS) {
      repo.recordRazorpayPlanUpgradeSuccess(
        companyId = companyId,
        targetTier = PlanTier.STARTER,
        amountInr = PlanTier.STARTER.monthlyPriceInr,
        environment = RazorpayEnvironment.TEST,
        paymentId = "pay_TestPlan001",
        orderId = null,
        signature = null,
        verificationStatus = "TEST_SANDBOX",
      ).getOrThrow()
    }
    val upgraded = withTimeout(TIMEOUT_MS) {
      repo.observeCompanies().first { list -> list.first { it.id == companyId }.planTier == PlanTier.STARTER.name }
    }.first { it.id == companyId }
    assertEquals(PlanTier.STARTER.name, upgraded.planTier)

    // Create & approve employee payroll, then mark PAID via Razorpay
    val empId = withTimeout(TIMEOUT_MS) {
      repo.saveEmployee(
        companyId,
        Employee(
          employeeCode = "EMP-01",
          name = "Karan",
          mobile = "+919800001122",
          employmentType = EmploymentType.DAILY.name,
          joiningDate = "2026-01-01",
          dailyWage = 600.0,
        ),
        isNew = true,
      ).getOrThrow()
    }
    val emp = withTimeout(TIMEOUT_MS) { repo.observeEmployees(ownerUid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() } }.first()
    val thisMonth = currentMonthKey()
    withTimeout(TIMEOUT_MS) {
      repo.recordAttendance(companyId, AttendanceRecord(employeeId = empId, employeeName = emp.name, date = currentDateIso(), monthKey = thisMonth, status = AttendanceStatus.PRESENT.name)).getOrThrow()
    }
    val att = withTimeout(TIMEOUT_MS) { repo.observeAttendance(ownerUid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() } }
    val draftRec = PayrollEngine.calculateEmployeePayroll(upgraded, emp, thisMonth, att, emptyList(), emptyList())
    withTimeout(TIMEOUT_MS) { repo.generateDraftPayroll(companyId, thisMonth, listOf(draftRec)).getOrThrow() }
    val savedRec = withTimeout(TIMEOUT_MS) { repo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { it.isNotEmpty() } }.first()
    withTimeout(TIMEOUT_MS) { repo.approvePayrollRecords(companyId, listOf(savedRec)).getOrThrow() }
    val approvedRec = withTimeout(TIMEOUT_MS) {
      repo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { it.first().paymentStatus == PaymentStatus.APPROVED.name }
    }.first()

    withTimeout(TIMEOUT_MS) {
      repo.markRecordPaid(
        companyId = companyId,
        record = approvedRec,
        paymentMethod = "RAZORPAY",
        allPeriodRecords = listOf(approvedRec),
        razorpayPaymentId = "pay_TestSalary002",
        razorpayOrderId = null,
        razorpaySignature = null,
        razorpayEnvironment = RazorpayEnvironment.TEST,
        verificationStatus = "TEST_SANDBOX",
      ).getOrThrow()
    }

    // Also record a failed payment transaction attempt
    withTimeout(TIMEOUT_MS) {
      repo.recordRazorpayFailure(
        companyId = companyId,
        purpose = "PLAN_UPGRADE",
        referenceId = PlanTier.BUSINESS.name,
        description = "Business plan test failure",
        amountInr = PlanTier.BUSINESS.monthlyPriceInr,
        environment = RazorpayEnvironment.TEST,
        errorCode = 2,
        errorMessage = "Payment cancelled by user",
        orderId = null,
      ).getOrThrow()
    }

    val txs = withTimeout(TIMEOUT_MS) {
      repo.observePaymentTransactions(ownerUid, companyId).first { it.size >= 3 }
    }
    assertTrue(txs.any { it.purpose == "PLAN_UPGRADE" && it.status == "SUCCESS" && it.razorpayPaymentId == "pay_TestPlan001" })
    assertTrue(txs.any { it.purpose == "SALARY_PAYOUT" && it.status == "SUCCESS" && it.razorpayPaymentId == "pay_TestSalary002" })
    assertTrue(txs.any { it.purpose == "PLAN_UPGRADE" && it.status == "FAILED" && it.failureReason == "Payment cancelled by user" })
  }

  @Test
  fun aiSessionCheckpoint_saveAndLoad_preservesModelAndCarriedContext() = runBlocking {
    signInTestUser("owner_ai_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "AI Ledger Co", businessType = "Retail", phone = "+919800007777")).getOrThrow()
    }

    val switchedModel = AiModelSpec(
      id = "openai-free-web",
      displayName = "OpenAI Free Web",
      backendType = ModelBackendType.WEB_FREE_ENDPOINT,
      providerName = "Pollinations Web (Free Web)",
      requestThreshold = 6,
      endpointUrl = "https://text.pollinations.ai/openai",
      isFreeWebModel = true,
    )
    val snapshot = ModelContextSnapshot(
      sourceModelId = AiModelSpec.GEMINI_PRIMARY.id,
      rollingSummary = "Added Raju Kumar daily ₹750 and marked today present.",
      appliedActions = listOf("Added Raju Kumar (EMP-001, DAILY)"),
      recentTurns = listOf("user" to "Add Raju", "assistant" to "Added Raju Kumar"),
      totalTokenEstimate = 420,
    )
    val state = AiBotSessionState(
      activeModel = switchedModel,
      requestThreshold = 6,
      requestsOnActiveModel = 2,
      tokensOnActiveModel = 420,
      preferWebDiscoveryOnSwitch = true,
      contextSnapshot = snapshot,
    )

    withTimeout(TIMEOUT_MS) {
      repo.saveAiSessionCheckpoint(companyId, state).getOrThrow()
    }
    val loaded = withTimeout(TIMEOUT_MS) {
      repo.loadAiSessionCheckpoint(companyId).getOrThrow()
    }
    assertNotNull(loaded)
    assertEquals("openai-free-web", loaded!!.activeModel.id)
    assertEquals(ModelBackendType.WEB_FREE_ENDPOINT, loaded.activeModel.backendType)
    assertEquals(6, loaded.requestThreshold)
    assertEquals(2, loaded.requestsOnActiveModel)
    assertEquals(AiModelSpec.GEMINI_PRIMARY.id, loaded.contextSnapshot.sourceModelId)
    assertEquals("Added Raju Kumar daily ₹750 and marked today present.", loaded.contextSnapshot.rollingSummary)
    assertEquals(listOf("Added Raju Kumar (EMP-001, DAILY)"), loaded.contextSnapshot.appliedActions)
  }

  @Test
  fun jarvisSequentialAutomation_addsStaffMarksAttendanceAndCalculatesSalary() = runBlocking {
    val ownerUid = signInTestUser("owner_jarvis_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val companyId = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "Jarvis Builders", businessType = "Construction", phone = "+919800008888")).getOrThrow()
    }
    val company = withTimeout(TIMEOUT_MS) {
      repo.observeCompanies().first { it.any { c -> c.id == companyId } }
    }.first { it.id == companyId }

    val thisMonth = currentMonthKey()
    val today = currentDateIso()
    val batchTurnId = "turn_jarvis_1"
    val actions = listOf(
      ParsedBotAction(
        id = "act_1",
        type = BotActionType.ADD_EMPLOYEE,
        title = "Add Raju Kumar",
        summary = "DAILY • ₹800/day",
        params = mapOf(
          "employeeName" to "Raju Kumar",
          "employmentType" to EmploymentType.DAILY.name,
          "dailyWage" to "800.0",
          "mobile" to "+919877776666",
        ),
      ),
      ParsedBotAction(
        id = "act_2",
        type = BotActionType.MARK_ATTENDANCE,
        title = "Mark Raju Present",
        summary = "PRESENT today",
        params = mapOf(
          "employeeName" to "Raju Kumar",
          "attendanceStatus" to AttendanceStatus.PRESENT.name,
          "date" to today,
        ),
      ),
      ParsedBotAction(
        id = "act_3",
        type = BotActionType.CALCULATE_PAYROLL,
        title = "Calculate Salary",
        summary = "Generate draft payroll",
        params = mapOf("periodKey" to thisMonth),
      ),
      ParsedBotAction(
        id = "act_4",
        type = BotActionType.ADJUST_PAYROLL,
        title = "Add ₹500 Bonus",
        summary = "Bonus for Raju",
        params = mapOf(
          "employeeName" to "Raju Kumar",
          "periodKey" to thisMonth,
          "bonusAmount" to "500.0",
          "description" to "Joining bonus",
        ),
      ),
    )

    val gateway = AiBotGateway()
    val botVm = AiBotViewModel(repo, gateway)
    val workspace = CompanyWorkspaceData(
      currentUserId = ownerUid,
      selectedCompany = company,
      myRole = WorkspaceRole.OWNER,
      selectedMonthKey = thisMonth,
    )

    // Pre-populate state turn via direct action batch invocation
    val field = AiBotViewModel::class.java.getDeclaredField("_botState")
    field.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    val stateFlow = field.get(botVm) as kotlinx.coroutines.flow.MutableStateFlow<AiBotSessionState>
    stateFlow.value = AiBotSessionState(
      turns = listOf(
        com.example.ai.AiChatTurn(
          id = batchTurnId,
          role = "assistant",
          text = "Adding Raju, marking attendance, calculating payroll, and adding ₹500 bonus.",
          parsedActions = actions,
        ),
      ),
    )

    botVm.executeAllPendingInTurn(batchTurnId, workspace, bridge = JarvisAppBridge())

    // Wait until all 4 actions transition to APPLIED
    val completedState = withTimeout(TIMEOUT_MS) {
      botVm.botState.first { st ->
        val turnActions = st.turns.firstOrNull { it.id == batchTurnId }?.parsedActions.orEmpty()
        turnActions.size == 4 && turnActions.all { it.status == ActionExecutionStatus.APPLIED }
      }
    }
    val appliedMessages = completedState.turns.first().parsedActions.map { it.resultMessage.orEmpty() }
    assertTrue(appliedMessages[0].contains("Added Raju Kumar"))
    assertTrue(appliedMessages[1].contains("Marked Raju Kumar PRESENT"))
    assertTrue(appliedMessages[2].contains("Calculated"))
    assertTrue(appliedMessages[3].contains("Updated Raju Kumar salary"))

    // Verify calculated & adjusted payroll persisted in Firestore: ₹800 base + ₹500 bonus = ₹1,300
    val savedPayroll = withTimeout(TIMEOUT_MS) {
      repo.observePayrollRecords(ownerUid, companyId, WorkspaceRole.OWNER).first { recs ->
        recs.any { it.employeeName == "Raju Kumar" && it.netPayable == 1300.0 }
      }
    }.first { it.employeeName == "Raju Kumar" }
    assertEquals(800.0, savedPayroll.baseEarnings, 0.01)
    assertEquals(500.0, savedPayroll.bonusAmount, 0.01)
    assertEquals(1300.0, savedPayroll.netPayable, 0.01)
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
