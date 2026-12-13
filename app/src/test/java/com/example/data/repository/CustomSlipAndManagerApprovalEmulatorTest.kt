package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.CustomSalaryField
import com.example.data.model.EmploymentType
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollGenerationMode
import com.example.data.model.WorkspaceRole
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.buildSalarySlip
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** Issue #9 against the Firestore + Auth emulators with the real security rules. */
class CustomSlipAndManagerApprovalEmulatorTest : FirestoreEmulatorTestBase() {

  private val period = "2026-11"

  @Test
  fun customSlip_keepsAttendance_preventsDuplicates_andOnlyAssignedManagerApproves() = runBlocking {
    val run = UUID.randomUUID().toString().take(8)
    val ownerEmail = "owner_$run@test.com"
    val mgrEmail = "mgr_$run@test.com"
    val staffEmail = "staff_$run@test.com"

    // Owner, one manager and one staff member join the same company.
    val ownerUid = signInTestUser(ownerEmail)
    val owner = SalarySaathiRepository(firestore)
    val cid = withTimeout(TIMEOUT_MS) {
      owner.createCompany(Company(name = "Slip Co", businessType = "Retail", phone = "+919876500000", defaultWorkingDaysPerMonth = 26)).getOrThrow()
    }
    var company = withTimeout(TIMEOUT_MS) { owner.observeCompanies().first { l -> l.any { it.id == cid } } }.first { it.id == cid }
    val mgrUid = signInTestUser(mgrEmail)
    val mgrRepo = SalarySaathiRepository(firestore)
    val dir = withTimeout(TIMEOUT_MS) { mgrRepo.lookupCompanyByJoinCode(company.joinCode).getOrThrow() }!!
    withTimeout(TIMEOUT_MS) { mgrRepo.submitJoinRequest(dir, "Vikram Manager", "+919811110101").getOrThrow() }
    val staffUid = signInTestUser(staffEmail)
    val staffRepo = SalarySaathiRepository(firestore)
    withTimeout(TIMEOUT_MS) { staffRepo.submitJoinRequest(dir, "Shashwat", "+919811110102").getOrThrow() }

    signInTestUser(ownerEmail)
    val reqs = withTimeout(TIMEOUT_MS) { owner.observeJoinRequests(ownerUid, cid).first { it.size >= 2 } }
    withTimeout(TIMEOUT_MS) {
      owner.approveJoinRequest(company, reqs.first { it.requesterUid == mgrUid }, WorkspaceRole.MANAGER, EmploymentType.MONTHLY.name, 26000.0, null, 1).getOrThrow()
    }
    company = withTimeout(TIMEOUT_MS) { owner.observeCompanies().first { l -> mgrUid in l.first { it.id == cid }.managerUids } }.first { it.id == cid }
    withTimeout(TIMEOUT_MS) {
      owner.approveJoinRequest(company, reqs.first { it.requesterUid == staffUid }, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 1000.0, null, 2).getOrThrow()
    }
    val employees = withTimeout(TIMEOUT_MS) { owner.observeEmployees(ownerUid, cid, WorkspaceRole.OWNER).first { it.size >= 2 } }
    val staffEmp = employees.first { it.staffUid == staffUid }
    val mgrEmp = employees.first { it.staffUid == mgrUid }
    assertTrue(mgrUid in staffEmp.managerUids)

    // The database holds 5 present days for Shashwat.
    withTimeout(TIMEOUT_MS) {
      owner.applyAttendanceRange(cid, staffEmp, (2..6).associate { "2026-11-0$it" to AttendanceStatus.PRESENT.name }, false, company.managerUids).getOrThrow()
    }
    val attendanceBefore = withTimeout(TIMEOUT_MS) {
      owner.observeAttendance(ownerUid, cid, WorkspaceRole.OWNER).first { l -> l.count { it.employeeId == staffEmp.id } == 5 }
    }.filter { it.employeeId == staffEmp.id }.sortedBy { it.id }
    fun workspace() = CompanyWorkspaceData(
      currentUserId = ownerUid, selectedCompany = company, employees = employees, attendance = attendanceBefore, selectedMonthKey = period,
    )

    // Test B + C: a custom slip with 20 payable days.
    val custom = buildSalarySlip(workspace(), staffEmp, mapOf(CustomSalaryField.PAYABLE_DAYS to 20.0, CustomSalaryField.BONUS to 500.0))
    withTimeout(TIMEOUT_MS) { owner.saveSinglePayrollRecord(cid, custom).getOrThrow() }
    val saved = withTimeout(TIMEOUT_MS) {
      owner.observePayrollRecords(ownerUid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.employeeId == staffEmp.id } }
    }.first { it.employeeId == staffEmp.id }
    assertEquals(PayrollGenerationMode.CUSTOM.name, saved.generationMode)
    assertEquals(20.0, saved.payableDays, 0.0)
    assertEquals(20500.0, saved.netPayable, 0.01)
    assertEquals(mapOf("PAYABLE_DAYS" to 20.0, "BONUS" to 500.0), saved.customInputs)
    assertEquals(mapOf("PAYABLE_DAYS" to 5.0, "BONUS" to 0.0), saved.systemValues)
    assertTrue(mgrUid in saved.managerUids)

    // The attendance documents are unchanged: still 5 days, same content.
    val attendanceAfter = withTimeout(TIMEOUT_MS) { owner.observeAttendance(ownerUid, cid, WorkspaceRole.OWNER).first() }
      .filter { it.employeeId == staffEmp.id }.sortedBy { it.id }
    assertEquals(5, attendanceAfter.size)
    assertEquals(attendanceBefore.map { it.id to it.status }, attendanceAfter.map { it.id to it.status })

    // Test A: automatic regeneration of the whole month does not overwrite the custom draft.
    val autoAll = listOf(staffEmp, mgrEmp).map { buildSalarySlip(workspace(), it, null) }
    withTimeout(TIMEOUT_MS) { owner.generateDraftPayroll(cid, period, autoAll).getOrThrow() }
    val afterAuto = withTimeout(TIMEOUT_MS) { owner.observePayrollRecords(ownerUid, cid, WorkspaceRole.OWNER).first { it.size == 2 } }
    assertEquals(20.0, afterAuto.first { it.employeeId == staffEmp.id }.payableDays, 0.0)
    assertEquals(PayrollGenerationMode.AUTO.name, afterAuto.first { it.employeeId == mgrEmp.id }.generationMode)
    val periodDoc = withTimeout(TIMEOUT_MS) { owner.observePayrollPeriods(ownerUid, cid).first { it.isNotEmpty() } }.first()
    assertEquals(afterAuto.sumOf { it.netPayable }, periodDoc.totalNetPayable, 0.01)

    // Test G: saving again replaces the same draft; there is still one record per employee and month.
    val edited = buildSalarySlip(workspace(), staffEmp, mapOf(CustomSalaryField.PAYABLE_DAYS to 18.0))
    withTimeout(TIMEOUT_MS) { owner.saveSinglePayrollRecord(cid, edited).getOrThrow() }
    val afterEdit = withTimeout(TIMEOUT_MS) {
      owner.observePayrollRecords(ownerUid, cid, WorkspaceRole.OWNER).first { l -> l.first { it.employeeId == staffEmp.id }.payableDays == 18.0 }
    }
    assertEquals(1, afterEdit.count { it.employeeId == staffEmp.id && it.periodKey == "2026-11" })

    val ownerPath = "users/$ownerUid/companies/$cid/payroll_records"
    val staffDraftId = "2026-11_${staffEmp.id}"
    val mgrDraftId = "2026-11_${mgrEmp.id}"

    // Test F: staff cannot approve or write a salary slip.
    signInTestUser(staffEmail)
    val staffApprove = runCatching {
      firestore.collection(ownerPath).document(staffDraftId)
        .update(mapOf("paymentStatus" to "APPROVED", "approvedByUid" to staffUid, "updatedAt" to FieldValue.serverTimestamp())).await()
    }
    assertTrue("staff must not approve", staffApprove.isFailure)
    val staffWrite = runCatching {
      firestore.collection(ownerPath).document(staffDraftId)
        .update(mapOf("payableDays" to 31.0, "updatedAt" to FieldValue.serverTimestamp())).await()
    }
    assertTrue("staff must not edit a slip", staffWrite.isFailure)

    // The manager sees the team draft, cannot approve their own salary, cannot change amounts, and can approve Shashwat.
    signInTestUser(mgrEmail)
    val mgrView = withTimeout(TIMEOUT_MS) { mgrRepo.observePayrollRecords(ownerUid, cid, WorkspaceRole.MANAGER).first { it.size == 2 } }
    val ownDraft = mgrView.first { it.id == mgrDraftId }
    assertEquals(0, withTimeout(TIMEOUT_MS) { mgrRepo.approvePayrollRecords(cid, listOf(ownDraft), ownerUid) }.getOrDefault(0))
    val selfApprove = runCatching {
      firestore.collection(ownerPath).document(mgrDraftId)
        .update(mapOf("paymentStatus" to "APPROVED", "approvedByUid" to mgrUid, "updatedAt" to FieldValue.serverTimestamp())).await()
    }
    assertTrue("a manager must not approve their own salary", selfApprove.isFailure)
    val tamper = runCatching {
      firestore.collection(ownerPath).document(staffDraftId)
        .update(mapOf("paymentStatus" to "APPROVED", "approvedByUid" to mgrUid, "netPayable" to 99999.0, "updatedAt" to FieldValue.serverTimestamp())).await()
    }
    assertTrue("approval must not change amounts", tamper.isFailure)
    val approved = withTimeout(TIMEOUT_MS) {
      mgrRepo.approvePayrollRecords(cid, listOf(mgrView.first { it.id == staffDraftId }), ownerUid).getOrThrow()
    }
    assertEquals(1, approved)

    signInTestUser(ownerEmail)
    val finalRecs = withTimeout(TIMEOUT_MS) {
      owner.observePayrollRecords(ownerUid, cid, WorkspaceRole.OWNER).first { l -> l.first { it.id == staffDraftId }.paymentStatus == PaymentStatus.APPROVED.name }
    }
    assertEquals(mgrUid, finalRecs.first { it.id == staffDraftId }.approvedByUid)
    assertEquals(PaymentStatus.PENDING.name, finalRecs.first { it.id == mgrDraftId }.paymentStatus)

    // Test G: an approved salary is never overwritten by a new slip.
    val duplicate = withTimeout(TIMEOUT_MS) { owner.saveSinglePayrollRecord(cid, buildSalarySlip(workspace(), staffEmp, null)) }
    assertTrue(duplicate.isFailure)
    assertEquals(18.0, owner.observePayrollRecords(ownerUid, cid, WorkspaceRole.OWNER).first().first { it.id == staffDraftId }.payableDays, 0.0)
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
