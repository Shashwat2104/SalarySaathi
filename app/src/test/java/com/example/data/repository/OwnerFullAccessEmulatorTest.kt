package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Advance
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** Every action that only the owner has, against the emulators with the real security rules. */
class OwnerFullAccessEmulatorTest : FirestoreEmulatorTestBase() {

  private val month = "2026-11"

  private fun doc(path: String) = runBlocking {
    withTimeout(TIMEOUT_MS) { firestore.document(path).get(Source.SERVER).await() }
  }

  private suspend fun newCompany(repo: SalarySaathiRepository): Company {
    val id = repo.createCompany(Company(name = "Owner Co", businessType = "Retail", phone = "+919876500000", defaultWorkingDaysPerMonth = 26)).getOrThrow()
    return withTimeout(TIMEOUT_MS) { repo.observeCompanies().first { l -> l.any { it.id == id } } }.first { it.id == id }
  }

  private fun draft(employeeId: String, managers: List<String> = emptyList(), expenseIds: List<String> = emptyList(), net: Double = 900.0) = PayrollRecord(
    id = "${month}_$employeeId", periodKey = month, employeeId = employeeId, employeeName = "Ravi", employeeCode = "E1",
    managerUids = managers, employmentType = EmploymentType.DAILY.name, grossEarnings = net, baseEarnings = net, netPayable = net,
    expenseIds = expenseIds, paymentStatus = PaymentStatus.PENDING.name,
  )

  @Test
  fun ownerCorrectsRecords_andMoneyStaysLocked() = runBlocking {
    val uid = signInTestUser("owner_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val cid = newCompany(repo).id
    val base = "users/$uid/companies/$cid"
    suspend fun addStaff(code: String, branch: Branch? = null) = repo.saveEmployee(
      cid,
      Employee(employeeCode = code, name = "Ravi", mobile = "+919811111111", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 900.0, branchId = branch?.id, branchName = branch?.name),
      isNew = true,
    ).getOrThrow()

    // Branches: a rename reaches the staff, and a branch with staff cannot be deleted.
    val branchId = repo.addBranch(cid, Branch(name = "Old site", address = "Road 1")).getOrThrow()
    val branch = Branch(id = branchId, name = "Old site", address = "Road 1")
    val emp = addStaff("E1", branch)
    val emp2 = addStaff("E2")
    repo.updateBranch(cid, branch.copy(name = "New site", address = null)).getOrThrow()
    assertEquals("New site", doc("$base/employees/$emp").getString("branchName"))
    assertNull(doc("$base/branches/$branchId").getString("address"))
    assertTrue(repo.deleteBranch(cid, branch).isFailure)
    assertTrue(repo.deleteBranch(cid, branch.copy(isHeadOffice = true)).isFailure)
    val emptyBranch = repo.addBranch(cid, Branch(name = "Empty")).getOrThrow()
    repo.deleteBranch(cid, Branch(id = emptyBranch, name = "Empty")).getOrThrow()
    assertFalse(doc("$base/branches/$emptyBranch").exists())

    // Advance: cancel takes it off the amount due; after a repayment it is refused.
    suspend fun advance(amount: Double) = Advance(
      employeeId = emp, employeeName = "Ravi", amount = amount, disbursementDate = "2026-11-01",
      recoveryMode = RecoveryMode.MANUAL.name, reason = "Test",
    ).let { it.copy(id = repo.disburseAdvance(cid, it).getOrThrow(), remainingBalance = amount) }
    val wrong = advance(500.0)
    val real = advance(300.0)
    repo.cancelAdvance(cid, wrong).getOrThrow()
    assertFalse(doc("$base/advances/${wrong.id}").exists())
    assertEquals(300.0, doc("$base/employees/$emp").getDouble("outstandingAdvance")!!, 0.0)
    val txLeft = firestore.collection("$base/advance_transactions").get(Source.SERVER).await().documents
    assertEquals(listOf(real.id), txLeft.map { it.getString("advanceId") })
    // While an unpaid salary takes back an advance, cancelling would change what that salary means.
    repo.saveSinglePayrollRecord(cid, draft(emp).copy(advanceRecovery = 300.0)).getOrThrow()
    assertTrue(repo.cancelAdvance(cid, real).isFailure)
    repo.deleteDraftPayrollRecord(cid, draft(emp)).getOrThrow()
    repo.recordManualRepayment(cid, real, 100.0, "part").getOrThrow()
    assertTrue(repo.cancelAdvance(cid, real).isFailure)
    assertTrue(doc("$base/advances/${real.id}").exists())

    // Expense: a rejected claim can still be approved, and the old reason goes away.
    suspend fun expense(status: ExpenseStatus) = Expense(
      employeeId = emp, employeeName = "Ravi", category = ExpenseCategory.TRAVEL.name, description = "Auto", amount = 150.0,
      transactionDate = "2026-11-10", status = status.name,
    ).let { it.copy(id = repo.submitExpense(uid, cid, it).getOrThrow()) }
    val claim = expense(ExpenseStatus.PENDING_MANAGER)
    repo.reviewExpense(cid, claim, approve = false, rejectionReason = "No bill").getOrThrow()
    repo.reviewExpense(cid, claim.copy(status = ExpenseStatus.REJECTED.name), approve = true).getOrThrow()
    doc("$base/expenses/${claim.id}").let {
      assertEquals(ExpenseStatus.APPROVED.name, it.getString("status"))
      assertNull(it.getString("rejectionReason"))
    }

    // An expense in a salary is kept until the draft is deleted. The month totals follow.
    repo.saveSinglePayrollRecord(cid, draft(emp, expenseIds = listOf(claim.id))).getOrThrow()
    repo.saveSinglePayrollRecord(cid, draft(emp2, net = 400.0)).getOrThrow()
    assertTrue(repo.deleteExpense(cid, claim).isFailure)
    repo.deleteDraftPayrollRecord(cid, draft(emp)).getOrThrow()
    doc("$base/payroll_periods/$month").let {
      assertEquals(400.0, it.getDouble("totalNetPayable")!!, 0.0)
      assertEquals(1L, it.getLong("totalEmployees"))
    }
    // A run for active staff keeps the salary of someone who left in the month totals.
    repo.saveSinglePayrollRecord(cid, draft(emp)).getOrThrow()
    repo.generateDraftPayroll(cid, month, listOf(draft(emp2, net = 400.0))).getOrThrow()
    assertEquals(1300.0, doc("$base/payroll_periods/$month").getDouble("totalNetPayable")!!, 0.0)
    repo.deleteDraftPayrollRecord(cid, draft(emp)).getOrThrow()
    repo.deleteExpense(cid, claim).getOrThrow()
    assertFalse(doc("$base/expenses/${claim.id}").exists())

    // Attendance clears while the salary is a draft, and not after approval.
    fun day(d: String) = AttendanceRecord(id = "${emp2}_$d", employeeId = emp2, employeeName = "Ravi", date = d, monthKey = month, status = AttendanceStatus.PRESENT.name)
    repo.recordAttendance(cid, day("2026-11-02")).getOrThrow()
    repo.recordAttendance(cid, day("2026-11-03")).getOrThrow()
    repo.deleteAttendance(cid, day("2026-11-02")).getOrThrow()
    assertFalse(doc("$base/attendance/${emp2}_2026-11-02").exists())
    assertEquals(1, repo.approvePayrollRecords(cid, listOf(draft(emp2)), uid).getOrThrow())
    assertTrue(repo.deleteAttendance(cid, day("2026-11-03")).isFailure)
    assertTrue(repo.deleteDraftPayrollRecord(cid, draft(emp2)).isFailure)

    // Deleting the last unpaid draft closes a month whose other salaries are paid.
    repo.saveSinglePayrollRecord(cid, draft(emp)).getOrThrow()
    val approved = draft(emp2, net = 400.0).copy(paymentStatus = PaymentStatus.APPROVED.name)
    repo.markRecordPaid(cid, approved, "CASH", listOf(approved, draft(emp))).getOrThrow()
    assertEquals("DRAFT", doc("$base/payroll_periods/$month").getString("status"))
    repo.deleteDraftPayrollRecord(cid, draft(emp)).getOrThrow()
    assertEquals("PAID", doc("$base/payroll_periods/$month").getString("status"))
    assertTrue(repo.deleteDraftPayrollRecord(cid, draft(emp2)).isFailure)

    // A new draft opens the paid month again, from a single slip and from a full run.
    repo.saveSinglePayrollRecord(cid, draft(emp)).getOrThrow()
    assertEquals("DRAFT", doc("$base/payroll_periods/$month").getString("status"))
    repo.deleteDraftPayrollRecord(cid, draft(emp)).getOrThrow()
    assertEquals("PAID", doc("$base/payroll_periods/$month").getString("status"))
    repo.generateDraftPayroll(cid, month, listOf(draft(emp))).getOrThrow()
    assertEquals("DRAFT", doc("$base/payroll_periods/$month").getString("status"))

    // A full delete of the employee with the only unpaid salary closes the month.
    val company = withTimeout(TIMEOUT_MS) { repo.observeCompanies().first() }.first { it.id == cid }
    repo.deleteEmployee(company, Employee(id = emp, name = "Ravi", employeeCode = "E1"), keepFinancialHistory = false).getOrThrow()
    assertEquals("PAID", doc("$base/payroll_periods/$month").getString("status"))

    // Removal from the roster records the last working day, and does not change it for someone already inactive.
    val left = Employee(id = emp2, name = "Ravi", employeeCode = "E2")
    repo.deleteEmployee(company, left, keepFinancialHistory = true).getOrThrow()
    assertEquals(currentDateIso(), doc("$base/employees/$emp2").getString("leavingDate"))
    firestore.document("$base/employees/$emp2").update("leavingDate", "2026-11-20").await()
    repo.deleteEmployee(company, left.copy(status = EmployeeStatus.INACTIVE.name), keepFinancialHistory = true).getOrThrow()
    assertEquals("2026-11-20", doc("$base/employees/$emp2").getString("leavingDate"))
  }

  @Test
  fun deletingTheOnlyDraft_removesTheEmptyMonth() = runBlocking {
    val uid = signInTestUser("owner_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val cid = newCompany(repo).id
    repo.saveSinglePayrollRecord(cid, draft("emp1")).getOrThrow()
    repo.deleteDraftPayrollRecord(cid, draft("emp1")).getOrThrow()
    assertFalse(doc("users/$uid/companies/$cid/payroll_periods/$month").exists())
  }

  @Test
  fun ownerPromotesDemotesAndRemovesMember_readAccessFollows() = runBlocking {
    val run = UUID.randomUUID().toString().take(8)
    val ownerUid = signInTestUser("owner_$run@test.com")
    val owner = SalarySaathiRepository(firestore)
    val company = newCompany(owner)
    val base = "users/$ownerUid/companies/${company.id}"
    val other = owner.saveEmployee(
      company.id,
      Employee(employeeCode = "E9", name = "Other", mobile = "+919811111119", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 900.0),
      isNew = true,
    ).getOrThrow()
    owner.saveSinglePayrollRecord(company.id, draft(other)).getOrThrow()

    val staffUid = signInTestUser("staff_$run@test.com")
    val staff = SalarySaathiRepository(firestore)
    staff.submitJoinRequest(staff.lookupCompanyByJoinCode(company.joinCode).getOrThrow()!!, "Asha", "+919811110102").getOrThrow()
    signInTestUser("owner_$run@test.com")
    val request = withTimeout(TIMEOUT_MS) { owner.observeJoinRequests(ownerUid, company.id).first { it.isNotEmpty() } }.first()
    val empId = owner.approveJoinRequest(company, request, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 900.0).getOrThrow()
    val member = Employee(id = empId, name = "Asha", employeeCode = "E2", staffUid = staffUid)

    suspend fun memberCanRead(path: String): Boolean {
      signInTestUser("staff_$run@test.com")
      val ok = runCatching { withTimeout(TIMEOUT_MS) { firestore.document(path).get(Source.SERVER).await() } }.isSuccess
      signInTestUser("owner_$run@test.com")
      return ok
    }
    // The December salary is approved while the member is a manager, so its manager list is locked.
    val locked = draft(other).copy(id = "2026-12_$other", periodKey = "2026-12", managerUids = listOf(staffUid))
    owner.saveSinglePayrollRecord(company.id, locked).getOrThrow()
    assertEquals(1, owner.approvePayrollRecords(company.id, listOf(locked), ownerUid).getOrThrow())
    val teamDocs = listOf("$base/employees/$other", "$base/payroll_records/${month}_$other", "$base/payroll_records/2026-12_$other")
    teamDocs.forEach { assertFalse(it, memberCanRead(it)) }

    owner.changeMemberAccess(company, member, WorkspaceRole.MANAGER).getOrThrow()
    teamDocs.forEach { assertTrue(it, memberCanRead(it)) }
    assertEquals("MANAGER", doc("$base/members/$staffUid").getString("role"))
    assertEquals("MANAGER", doc("users/$staffUid/memberships/${company.id}").getString("role"))
    assertEquals("MANAGER", doc("$base/employees/$empId").getString("role"))

    // The company object is the old one on purpose: the phone can hold an older list.
    owner.changeMemberAccess(company, member, WorkspaceRole.STAFF).getOrThrow()
    teamDocs.forEach { assertFalse(it, memberCanRead(it)) }
    assertEquals("STAFF", doc("$base/members/$staffUid").getString("role"))

    owner.changeMemberAccess(company, member, WorkspaceRole.MANAGER).getOrThrow()
    owner.changeMemberAccess(company, member, null).getOrThrow()
    (teamDocs + "$base/employees/$empId" + base).forEach { assertFalse(it, memberCanRead(it)) }
    assertEquals("REMOVED", doc("users/$staffUid/memberships/${company.id}").getString("status"))
    assertNull(doc("$base/employees/$empId").getString("staffUid"))
    assertEquals("ACTIVE", doc("$base/employees/$empId").getString("status"))
    assertEquals(emptyList<String>(), doc(base).get("memberUids"))
  }

  @Test
  fun rejoinWithAnotherAccount_movesOldRecordsToIt() = runBlocking {
    val run = UUID.randomUUID().toString().take(8)
    val ownerUid = signInTestUser("owner_$run@test.com")
    val repo = SalarySaathiRepository(firestore)
    val company = newCompany(repo)
    val base = "users/$ownerUid/companies/${company.id}"

    suspend fun join(email: String, existing: Employee?): Pair<String, String> {
      val uid = signInTestUser(email)
      repo.submitJoinRequest(repo.lookupCompanyByJoinCode(company.joinCode).getOrThrow()!!, "Asha", "+919811110102").getOrThrow()
      signInTestUser("owner_$run@test.com")
      val request = withTimeout(TIMEOUT_MS) {
        repo.observeJoinRequests(ownerUid, company.id).first { l -> l.any { it.requesterUid == uid } }
      }.first { it.requesterUid == uid }
      return uid to repo.approveJoinRequest(company, request, WorkspaceRole.STAFF, EmploymentType.DAILY.name, 900.0, existing).getOrThrow()
    }
    suspend fun canRead(email: String, path: String): Boolean {
      signInTestUser(email)
      val ok = runCatching { withTimeout(TIMEOUT_MS) { firestore.document(path).get(Source.SERVER).await() } }.isSuccess
      signInTestUser("owner_$run@test.com")
      return ok
    }

    val oldEmail = "old_$run@test.com"
    val newEmail = "new_$run@test.com"
    val (oldUid, empId) = join(oldEmail, null)
    val member = Employee(id = empId, name = "Asha", employeeCode = "EMP-001", mobile = "+919811110102", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 900.0, staffUid = oldUid)
    val advanceId = repo.disburseAdvance(
      company.id,
      Advance(employeeId = empId, employeeName = "Asha", staffUid = oldUid, amount = 500.0, disbursementDate = "2026-11-01", recoveryMode = RecoveryMode.MANUAL.name, reason = "Test"),
    ).getOrThrow()
    val salary = draft(empId).copy(staffUid = oldUid)
    repo.saveSinglePayrollRecord(company.id, salary).getOrThrow()
    repo.approvePayrollRecords(company.id, listOf(salary), ownerUid).getOrThrow()
    repo.markRecordPaid(company.id, salary.copy(paymentStatus = PaymentStatus.APPROVED.name), "CASH", listOf(salary)).getOrThrow()
    val txId = firestore.collection("$base/advance_transactions").get(Source.SERVER).await().documents.single().id
    val records = listOf("$base/payroll_records/${salary.id}", "$base/advances/$advanceId", "$base/advance_transactions/$txId")
    records.forEach { assertTrue(it, canRead(oldEmail, it)) }

    repo.changeMemberAccess(company, member, null).getOrThrow()
    records.forEach { assertFalse(it, canRead(oldEmail, it)) }

    val (newUid, sameId) = join(newEmail, member.copy(staffUid = null))
    assertEquals(empId, sameId)
    records.forEach {
      assertTrue(it, canRead(newEmail, it))
      assertFalse(it, canRead(oldEmail, it))
    }
    assertEquals(PaymentStatus.PAID.name, doc(records.first()).getString("paymentStatus"))

    // The link was a mistake: the same account then joins as someone else and must lose Asha's records.
    repo.changeMemberAccess(company, member.copy(staffUid = newUid), null).getOrThrow()
    join(newEmail, null)
    records.forEach { assertFalse(it, canRead(newEmail, it)) }
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
