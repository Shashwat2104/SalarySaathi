package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.CompanyDirectoryEntry
import com.example.data.model.CompanyMember
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.JoinRequest
import com.example.data.model.PayrollPeriod
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.UserMembership
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.utils.GeneratedPayslip
import com.example.utils.PayslipPdfGenerator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class CompanyWorkspaceData(
  val currentUserId: String = "",
  val companies: List<Company> = emptyList(),
  val selectedCompany: Company? = null,
  val myRole: WorkspaceRole = WorkspaceRole.OWNER,
  val myMemberships: List<UserMembership> = emptyList(),
  val joinRequests: List<JoinRequest> = emptyList(),
  val members: List<CompanyMember> = emptyList(),
  val branches: List<Branch> = emptyList(),
  val employees: List<Employee> = emptyList(),
  val attendance: List<AttendanceRecord> = emptyList(),
  val advances: List<Advance> = emptyList(),
  val advanceTransactions: List<AdvanceTransaction> = emptyList(),
  val expenses: List<Expense> = emptyList(),
  val payrollPeriods: List<PayrollPeriod> = emptyList(),
  val payrollRecords: List<PayrollRecord> = emptyList(),
  val whatsappLogs: List<WhatsAppLog> = emptyList(),
  val auditLogs: List<AuditLog> = emptyList(),
  val selectedMonthKey: String = currentMonthKey(),
  val selectedAttendanceDate: String = currentDateIso(),
) {
  val myEmployee: Employee?
    get() = employees.firstOrNull { it.staffUid == currentUserId }

  val pendingJoinRequests: List<JoinRequest>
    get() = if (myRole == WorkspaceRole.OWNER) joinRequests.filter { it.status == "PENDING" } else emptyList()

  val pendingAttendanceForApproval: List<AttendanceRecord>
    get() = when (myRole) {
      WorkspaceRole.OWNER ->
        attendance.filter { it.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name }
      WorkspaceRole.MANAGER -> {
        val today = currentDateIso()
        attendance.filter {
          it.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name &&
            it.date == today &&
            it.staffUid != currentUserId &&
            it.submittedByUid != currentUserId
        }
      }
      WorkspaceRole.STAFF -> emptyList()
    }

  val pendingExpensesForMyReview: List<Expense>
    get() = when (myRole) {
      WorkspaceRole.OWNER ->
        expenses.filter {
          it.status == ExpenseStatus.PENDING_OWNER.name || it.status == ExpenseStatus.PENDING_MANAGER.name
        }
      WorkspaceRole.MANAGER ->
        expenses.filter { it.status == ExpenseStatus.PENDING_MANAGER.name && it.staffUid != currentUserId }
      WorkspaceRole.STAFF -> emptyList()
    }

  val pendingAdvancesForOwner: List<Advance>
    get() = if (myRole == WorkspaceRole.OWNER) {
      advances.filter { it.status == AdvanceStatus.PENDING_OWNER.name }
    } else emptyList()
}

private data class CompanySubCollections(
  val joinRequests: List<JoinRequest> = emptyList(),
  val members: List<CompanyMember> = emptyList(),
  val branches: List<Branch> = emptyList(),
  val employees: List<Employee> = emptyList(),
  val attendance: List<AttendanceRecord> = emptyList(),
  val advances: List<Advance> = emptyList(),
  val advanceTransactions: List<AdvanceTransaction> = emptyList(),
  val expenses: List<Expense> = emptyList(),
  val payrollPeriods: List<PayrollPeriod> = emptyList(),
  val payrollRecords: List<PayrollRecord> = emptyList(),
  val whatsappLogs: List<WhatsAppLog> = emptyList(),
  val auditLogs: List<AuditLog> = emptyList(),
)

private data class ActiveSelectionContext(
  val companies: List<Company>,
  val memberships: List<UserMembership>,
  val selectedCompany: Company?,
  val myRole: WorkspaceRole,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalarySaathiViewModel(
  private val repository: SalarySaathiRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val selectedCompanyId = MutableStateFlow<String?>(null)
  private val selectedMonthKey = MutableStateFlow(currentMonthKey())
  private val selectedAttendanceDate = MutableStateFlow(currentDateIso())

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy

  private val _joinLookupResult = MutableStateFlow<CompanyDirectoryEntry?>(null)
  val joinLookupResult: StateFlow<CompanyDirectoryEntry?> = _joinLookupResult

  private val _joinLookupError = MutableStateFlow<String?>(null)
  val joinLookupError: StateFlow<String?> = _joinLookupError

  private val ownedCompaniesFlow: Flow<List<Company>> = repository.observeCompanies()
  private val membershipsFlow: Flow<List<UserMembership>> = repository.observeMyMemberships()

  private val joinedCompaniesFlow: Flow<List<Company>> =
    membershipsFlow.flatMapLatest { memberships ->
      val approved = memberships.filter {
        it.status == "APPROVED" && it.ownerUid.isNotBlank() && it.companyId.isNotBlank() && it.ownerUid != currentUserId
      }
      if (approved.isEmpty()) {
        flowOf(emptyList())
      } else {
        combine(
          approved.map { mem ->
            repository.observeJoinedCompany(mem.ownerUid, mem.companyId)
              .catch { e ->
                Log.w(TAG, "Joined company stream error for ${mem.companyId}", e)
                emit(null)
              }
          }
        ) { arr -> arr.filterNotNull() }
      }
    }

  private val activeSelectionFlow: Flow<ActiveSelectionContext> =
    combine(ownedCompaniesFlow, joinedCompaniesFlow, membershipsFlow, selectedCompanyId) { owned, joined, memberships, pickedId ->
      val allCompanies = (owned + joined).distinctBy { it.id }
      val active = allCompanies.firstOrNull { it.id == pickedId } ?: allCompanies.firstOrNull()
      val role = if (active == null) {
        WorkspaceRole.OWNER
      } else if (active.userId == currentUserId || active.userId.isBlank()) {
        WorkspaceRole.OWNER
      } else {
        val memRole = memberships.firstOrNull { it.companyId == active.id && it.status == "APPROVED" }?.role
        if (memRole == WorkspaceRole.MANAGER.name || currentUserId in active.managerUids) {
          WorkspaceRole.MANAGER
        } else {
          WorkspaceRole.STAFF
        }
      }
      ActiveSelectionContext(
        companies = allCompanies,
        memberships = memberships,
        selectedCompany = active,
        myRole = role,
      )
    }

  private val subCollectionsFlow: Flow<CompanySubCollections> =
    activeSelectionFlow.flatMapLatest { ctx ->
      val company = ctx.selectedCompany
      if (company == null) {
        flowOf(CompanySubCollections())
      } else {
        val cid = company.id
        val ownerUid = company.userId.ifBlank { currentUserId }
        val role = ctx.myRole

        val coreFlow = combine(
          if (role == WorkspaceRole.OWNER) repository.observeBranches(ownerUid, cid) else flowOf(emptyList()),
          repository.observeEmployees(ownerUid, cid, role),
          repository.observeAttendance(ownerUid, cid, role),
          repository.observeAdvances(ownerUid, cid, role),
          repository.observeAdvanceTransactions(ownerUid, cid, role),
        ) { branches, employees, attendance, advances, advTx ->
          CompanySubCollections(
            branches = branches,
            employees = employees,
            attendance = attendance,
            advances = advances,
            advanceTransactions = advTx,
          )
        }

        val financeFlow = combine(
          repository.observeExpenses(ownerUid, cid, role),
          if (role == WorkspaceRole.OWNER) repository.observePayrollPeriods(ownerUid, cid) else flowOf(emptyList()),
          repository.observePayrollRecords(ownerUid, cid, role),
          if (role == WorkspaceRole.OWNER) repository.observeWhatsAppLogs(ownerUid, cid) else flowOf(emptyList()),
          if (role == WorkspaceRole.OWNER) repository.observeAuditLogs(ownerUid, cid) else flowOf(emptyList()),
        ) { expenses, periods, records, waLogs, auditLogs ->
          CompanySubCollections(
            expenses = expenses,
            payrollPeriods = periods,
            payrollRecords = records,
            whatsappLogs = waLogs,
            auditLogs = auditLogs,
          )
        }

        val adminFlow = combine(
          if (role == WorkspaceRole.OWNER) repository.observeJoinRequests(ownerUid, cid) else flowOf(emptyList()),
          if (role == WorkspaceRole.OWNER) repository.observeMembers(ownerUid, cid) else flowOf(emptyList()),
        ) { reqs, mems ->
          reqs to mems
        }

        combine(coreFlow, financeFlow, adminFlow) { core, fin, (reqs, mems) ->
          core.copy(
            joinRequests = reqs,
            members = mems,
            expenses = fin.expenses,
            payrollPeriods = fin.payrollPeriods,
            payrollRecords = fin.payrollRecords,
            whatsappLogs = fin.whatsappLogs,
            auditLogs = fin.auditLogs,
          )
        }
      }
    }

  val workspaceState: StateFlow<UiState<CompanyWorkspaceData>> =
    combine(
      activeSelectionFlow,
      subCollectionsFlow,
      selectedMonthKey,
      selectedAttendanceDate,
    ) { ctx, subs, monthKey, attDate ->
      CompanyWorkspaceData(
        currentUserId = currentUserId,
        companies = ctx.companies,
        selectedCompany = ctx.selectedCompany,
        myRole = ctx.myRole,
        myMemberships = ctx.memberships,
        joinRequests = subs.joinRequests,
        members = subs.members,
        branches = subs.branches,
        employees = subs.employees,
        attendance = subs.attendance,
        advances = subs.advances,
        advanceTransactions = subs.advanceTransactions,
        expenses = subs.expenses,
        payrollPeriods = subs.payrollPeriods,
        payrollRecords = subs.payrollRecords,
        whatsappLogs = subs.whatsappLogs,
        auditLogs = subs.auditLogs,
        selectedMonthKey = monthKey,
        selectedAttendanceDate = attDate,
      )
    }
      .map<CompanyWorkspaceData, UiState<CompanyWorkspaceData>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing workspace for $currentUserId", rootError)
        emit(UiState.Error(rootError.message ?: "Unable to sync SalarySaathi workspace"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun clearJoinLookup() {
    _joinLookupResult.value = null
    _joinLookupError.value = null
  }

  fun selectCompany(companyId: String) {
    selectedCompanyId.value = companyId
  }

  fun selectMonthKey(monthKey: String) {
    selectedMonthKey.value = monthKey
  }

  fun selectAttendanceDate(date: String) {
    selectedAttendanceDate.value = date
  }

  fun ensureCompanyJoinCode(company: Company) {
    if (company.userId == currentUserId && company.joinCode.isBlank()) {
      viewModelScope.launch {
        repository.ensureCompanyDirectoryRegistered(company)
      }
    }
  }

  fun registerCompany(company: Company, headBranchName: String) {
    launchWork("Company registered successfully") {
      val id = repository.createCompany(company, headBranchName).getOrThrow()
      selectedCompanyId.value = id
    }
  }

  fun updateCompany(company: Company) {
    launchWork("Company settings saved") {
      repository.updateCompany(company).getOrThrow()
    }
  }

  // --- Join Company & Owner Approval Pop-up Actions ---

  fun lookupCompanyCode(joinCode: String) {
    viewModelScope.launch {
      _isBusy.value = true
      _joinLookupError.value = null
      try {
        val found = repository.lookupCompanyByJoinCode(joinCode).getOrThrow()
        _joinLookupResult.value = found
        if (found == null) {
          _joinLookupError.value = "No company found with code ${joinCode.trim().uppercase()}. Check with the Owner."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _joinLookupError.value = e.localizedMessage ?: "Lookup failed."
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun submitJoinRequest(entry: CompanyDirectoryEntry, name: String, phone: String, note: String?) {
    launchWork("Join request sent to ${entry.companyName} Owner") {
      repository.submitJoinRequest(entry, name, phone, note).getOrThrow()
      _joinLookupResult.value = null
      _joinLookupError.value = null
    }
  }

  fun approveJoinRequest(
    company: Company,
    request: JoinRequest,
    assignedRole: WorkspaceRole,
    employmentType: String,
    wageOrSalary: Double,
    existingEmployee: Employee?,
    nextEmployeeCount: Int,
  ) {
    launchWork("${request.requesterName} added as ${assignedRole.label}") {
      repository.approveJoinRequest(
        company = company,
        request = request,
        assignedRole = assignedRole,
        employmentType = employmentType,
        wageOrSalary = wageOrSalary,
        existingEmployee = existingEmployee,
        nextEmployeeCount = nextEmployeeCount,
      ).getOrThrow()
    }
  }

  fun rejectJoinRequest(companyId: String, request: JoinRequest) {
    launchWork("Join request from ${request.requesterName} declined") {
      repository.rejectJoinRequest(companyId, request).getOrThrow()
    }
  }

  fun addBranch(companyId: String, branch: Branch) {
    launchWork("Branch ${branch.name} added") {
      repository.addBranch(companyId, branch).getOrThrow()
    }
  }

  fun saveEmployee(companyId: String, employee: Employee, isNew: Boolean, companyManagers: List<String> = emptyList()) {
    launchWork(if (isNew) "${employee.name} added to team" else "${employee.name} updated") {
      repository.saveEmployee(companyId, employee, isNew, companyManagers).getOrThrow()
    }
  }

  fun recordAttendance(
    companyId: String,
    record: AttendanceRecord,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
  ) {
    launchWork("Attendance updated for ${record.employeeName}") {
      repository.recordAttendance(companyId, record, companyManagers, staffUid).getOrThrow()
    }
  }

  fun applyStaffAttendance(
    company: Company,
    employee: Employee,
    status: String,
    checkInTime: String,
    latitude: Double,
    longitude: Double,
    locationAddress: String,
    selfieBase64: String,
    notes: String?,
    myRole: WorkspaceRole,
  ) {
    launchWork("Attendance submitted with Selfie, GPS & Time for approval") {
      repository.applyStaffAttendance(
        ownerUid = company.userId.ifBlank { currentUserId },
        company = company,
        employee = employee,
        status = status,
        checkInTime = checkInTime,
        latitude = latitude,
        longitude = longitude,
        locationAddress = locationAddress,
        selfieBase64 = selfieBase64,
        notes = notes,
        myRole = myRole,
      ).getOrThrow()
    }
  }

  fun approveOrRejectAttendance(
    company: Company,
    record: AttendanceRecord,
    approve: Boolean,
    approverRole: WorkspaceRole,
    rejectionReason: String? = null,
  ) {
    launchWork(if (approve) "Attendance approved for ${record.employeeName}" else "Attendance rejected") {
      repository.approveOrRejectAttendance(
        ownerUid = company.userId.ifBlank { currentUserId },
        companyId = company.id,
        record = record,
        approve = approve,
        approverRole = approverRole,
        rejectionReason = rejectionReason,
      ).getOrThrow()
    }
  }

  fun bulkMarkAttendance(
    companyId: String,
    employees: List<Employee>,
    date: String,
    status: String,
    companyManagers: List<String> = emptyList(),
  ) {
    val activeEmployees = employees.filter { it.status == EmployeeStatus.ACTIVE.name }
    if (activeEmployees.isEmpty()) {
      _feedbackMessage.value = "No active employees to mark."
      return
    }
    launchWork("Marked ${activeEmployees.size} staff as $status") {
      repository.bulkMarkAttendance(companyId, activeEmployees, date, status, companyManagers = companyManagers).getOrThrow()
    }
  }

  fun disburseAdvance(
    companyId: String,
    advance: Advance,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
  ) {
    launchWork("Advance recorded for ${advance.employeeName}") {
      repository.disburseAdvance(companyId, advance, companyManagers, staffUid).getOrThrow()
    }
  }

  fun requestAdvance(company: Company, advance: Advance) {
    launchWork("Advance request sent to Owner (processed next month after approval)") {
      repository.requestAdvance(company.userId.ifBlank { currentUserId }, company, advance).getOrThrow()
    }
  }

  fun reviewAdvanceRequest(
    companyId: String,
    advance: Advance,
    approve: Boolean,
    recoveryMode: String = RecoveryMode.FULL_NEXT_PAYROLL.name,
    installmentAmount: Double = advance.amount,
    rejectionReason: String? = null,
  ) {
    launchWork(
      if (approve) "Advance approved (recovery starts next month)" else "Advance request rejected"
    ) {
      repository.reviewAdvanceRequest(
        companyId = companyId,
        advance = advance,
        approve = approve,
        recoveryMode = recoveryMode,
        installmentAmount = installmentAmount,
        rejectionReason = rejectionReason,
      ).getOrThrow()
    }
  }

  fun recordManualRepayment(companyId: String, advance: Advance, amount: Double, note: String) {
    launchWork("Repayment recorded for ${advance.employeeName}") {
      repository.recordManualRepayment(companyId, advance, amount, note).getOrThrow()
    }
  }

  fun submitExpense(
    company: Company,
    expense: Expense,
    myRole: WorkspaceRole,
    staffUid: String? = null,
  ) {
    val msg = when (myRole) {
      WorkspaceRole.OWNER -> "Expense saved"
      else -> "Expense sent for Manager & Owner approval (same-month payroll)"
    }
    launchWork(msg) {
      repository.submitExpense(
        ownerUid = company.userId.ifBlank { currentUserId },
        companyId = company.id,
        expense = expense,
        myRole = myRole,
        companyManagers = company.managerUids,
        staffUid = staffUid,
      ).getOrThrow()
    }
  }

  fun managerReviewExpense(
    company: Company,
    expense: Expense,
    approve: Boolean,
    reason: String? = null,
  ) {
    launchWork(
      if (approve) "Forwarded to Owner for final approval" else "Expense rejected by Manager"
    ) {
      repository.managerReviewExpense(
        ownerUid = company.userId.ifBlank { currentUserId },
        companyId = company.id,
        expense = expense,
        approve = approve,
        rejectionReason = reason,
      ).getOrThrow()
    }
  }

  fun reviewExpense(companyId: String, expense: Expense, approve: Boolean, reason: String? = null) {
    launchWork(if (approve) "Expense approved for same-month payroll" else "Expense rejected") {
      repository.reviewExpense(companyId, expense, approve, reason).getOrThrow()
    }
  }

  fun generatePayroll(data: CompanyWorkspaceData) {
    val company = data.selectedCompany ?: return
    val activeStaff = data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
    if (activeStaff.isEmpty()) {
      _feedbackMessage.value = "Add at least one active employee before generating payroll."
      return
    }
    val periodKey = data.selectedMonthKey
    launchWork("Draft payroll calculated for ${activeStaff.size} staff") {
      val records = activeStaff.map { emp ->
        PayrollEngine.calculateEmployeePayroll(
          company = company,
          employee = emp,
          periodKey = periodKey,
          attendanceRecords = data.attendance,
          activeAdvances = data.advances,
          approvedExpenses = data.expenses,
        )
      }
      repository.generateDraftPayroll(company.id, periodKey, records).getOrThrow()
    }
  }

  fun applyPayrollAdjustment(
    data: CompanyWorkspaceData,
    record: PayrollRecord,
    adjustments: PayrollAdjustments,
  ) {
    val company = data.selectedCompany ?: return
    val employee = data.employees.firstOrNull { it.id == record.employeeId } ?: return
    val totalOutstandingAdvance = data.advances
      .filter { it.employeeId == employee.id && it.status == "ACTIVE" }
      .sumOf { it.remainingBalance }
    val updated = PayrollEngine.recalculateWithAdjustments(
      existing = record,
      company = company,
      employee = employee,
      totalOutstandingAdvance = totalOutstandingAdvance,
      adjustments = adjustments,
    )
    val periodRecords = data.payrollRecords.filter { it.periodKey == record.periodKey }
    launchWork("Payroll adjustment saved for ${record.employeeName}") {
      repository.updateDraftPayrollRecord(company.id, record.periodKey, updated, periodRecords).getOrThrow()
    }
  }

  fun approvePayroll(data: CompanyWorkspaceData) {
    val company = data.selectedCompany ?: return
    val periodKey = data.selectedMonthKey
    val periodRecords = data.payrollRecords.filter { it.periodKey == periodKey }
    if (periodRecords.isEmpty()) {
      _feedbackMessage.value = "Generate draft payroll first."
      return
    }
    launchWork("Payroll approved & locked") {
      repository.approvePayrollPeriod(
        companyId = company.id,
        periodKey = periodKey,
        records = periodRecords,
        activeAdvances = data.advances,
        approvedExpenses = data.expenses,
      ).getOrThrow()
    }
  }

  fun markRecordPaid(data: CompanyWorkspaceData, record: PayrollRecord, method: String) {
    val company = data.selectedCompany ?: return
    val periodRecords = data.payrollRecords.filter { it.periodKey == record.periodKey }
    launchWork("Payment recorded for ${record.employeeName}") {
      repository.markRecordPaid(company.id, record, method, periodRecords).getOrThrow()
    }
  }

  fun reversePayrollRecord(companyId: String, record: PayrollRecord, reason: String) {
    launchWork("Payroll reversed for ${record.employeeName}") {
      repository.reversePayrollRecord(companyId, record, reason).getOrThrow()
    }
  }

  fun generatePayslipPdf(
    context: Context,
    company: Company,
    employee: Employee?,
    record: PayrollRecord,
  ): GeneratedPayslip {
    return PayslipPdfGenerator.generatePayslipPdf(context, company, employee, record)
  }

  fun logPayslipDispatch(
    companyId: String,
    record: PayrollRecord,
    pdfFileName: String,
    messagePreview: String,
    status: String = WhatsAppStatus.SENT.name,
  ) {
    launchWork("Payslip logged ($status) for ${record.employeeName}") {
      repository.recordPayslipAndWhatsAppDispatch(
        companyId = companyId,
        record = record,
        whatsappStatus = status,
        pdfFileName = pdfFileName,
        messagePreview = messagePreview,
      ).getOrThrow()
    }
  }

  fun retryWhatsAppDelivery(companyId: String, log: WhatsAppLog) {
    launchWork("Resent payslip to ${log.employeeName}") {
      repository.retryWhatsAppLog(companyId, log, WhatsAppStatus.DELIVERED.name).getOrThrow()
    }
  }

  private fun launchWork(successMessage: String, block: suspend () -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        block()
        _feedbackMessage.value = successMessage
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Action failed", e)
        _feedbackMessage.value = e.localizedMessage ?: "Operation failed. Please retry."
      } finally {
        _isBusy.value = false
      }
    }
  }

  private companion object {
    const val TAG = "SalarySaathiVM"
  }
}
