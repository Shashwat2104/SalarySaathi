package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.CompanyDirectoryEntry
import com.example.data.model.CompanyMember
import com.example.data.model.CustomSalaryField
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.JoinRequest
import com.example.data.model.PaymentTransaction
import com.example.data.model.AppNotification
import com.example.data.model.PayrollAdjustment
import com.example.domain.RangeDayPlan
import com.example.data.model.PayrollPeriod
import com.example.data.model.PayrollRecord
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.RecoveryMode
import com.example.data.model.UserMembership
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.FormValidators
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.domain.hasReceivedSalaryPayment
import com.example.domain.planStatus
import com.example.domain.receivedSalaryPayments
import com.example.domain.salaryPaymentsToCheck
import com.example.notifications.NotificationWebhookClient
import com.example.payments.PaymentVerification
import com.example.payments.PendingRazorpayRequest
import com.example.payments.RazorpayBackendClient
import com.example.payments.RazorpayCheckoutLauncher
import com.example.payments.RazorpayCheckoutResult
import com.example.payments.RazorpayConfig
import com.example.payments.RazorpayPaymentCoordinator
import com.example.ui.navigation.authStateFlow
import com.example.utils.AppErrorHandler
import com.example.utils.GeneratedPayslip
import com.example.utils.PayslipPdfGenerator
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Mirrors firestore.rules: a manager may review a check-in for 24 hours after it was created. */
const val MANAGER_REVIEW_WINDOW_MS = 24L * 60 * 60 * 1000

// The ViewModel factory (SalarySaathiApp.kt) and the tests pass no Context; FirebaseApp holds the Application in both.
private fun appText(@StringRes id: Int, vararg args: Any): String =
  FirebaseApp.getInstance().applicationContext.getString(id, *args)

/** Lower-case status word for use inside a sentence; EnumLabels.displayLabel() needs a Composable scope. */
@StringRes
private fun WhatsAppStatus.messageWordRes(): Int = when (this) {
  WhatsAppStatus.NOT_SENT -> R.string.messages_whatsapp_status_not_sent
  WhatsAppStatus.QUEUED -> R.string.messages_whatsapp_status_queued
  WhatsAppStatus.SENT -> R.string.messages_whatsapp_status_sent
  WhatsAppStatus.DELIVERED -> R.string.messages_whatsapp_status_delivered
  WhatsAppStatus.FAILED -> R.string.messages_whatsapp_status_failed
}

private fun appPlural(@PluralsRes id: Int, count: Int): String =
  FirebaseApp.getInstance().applicationContext.resources.getQuantityString(id, count, count)

/**
 * True when the company to show is known. A null list is still loading. A user can own one company and work
 * in another, so the wait stops the role of the other company from showing first.
 */
internal fun selectionReady(owned: List<Company>?, joined: List<Company>?, membershipsLoaded: Boolean, pickedId: String?): Boolean =
  (owned != null && joined != null && membershipsLoaded) ||
    if (pickedId == null) !owned.isNullOrEmpty() else (owned.orEmpty() + joined.orEmpty()).any { it.id == pickedId }

/** A record not yet written to the server has no createdAt; it is new, so it is inside the window. */
fun isWithinManagerReviewWindow(createdAtMillis: Long?, nowMillis: Long): Boolean =
  createdAtMillis == null || nowMillis - createdAtMillis <= MANAGER_REVIEW_WINDOW_MS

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
  val paymentTransactions: List<PaymentTransaction> = emptyList(),
  val payrollAdjustments: List<PayrollAdjustment> = emptyList(),
  val selectedMonthKey: String = currentMonthKey(),
  val selectedAttendanceDate: String = currentDateIso(),
  // False while the staff list loads or after it failed. An empty list then says nothing about the plan limit.
  val employeesLoaded: Boolean = true,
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
        val now = System.currentTimeMillis()
        teamPendingAttendance().filter { isWithinManagerReviewWindow(it.createdAt?.toDate()?.time, now) }
      }
      WorkspaceRole.STAFF -> emptyList()
    }

  /** Team check-ins a manager can no longer review: only the owner can, after 24 hours (finding C6). */
  val pendingAttendanceForOwnerOnlyCount: Int
    get() = if (myRole != WorkspaceRole.MANAGER) {
      0
    } else {
      val now = System.currentTimeMillis()
      teamPendingAttendance().count { !isWithinManagerReviewWindow(it.createdAt?.toDate()?.time, now) }
    }

  private fun teamPendingAttendance(): List<AttendanceRecord> = attendance.filter {
    it.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name &&
      it.staffUid != currentUserId &&
      it.submittedByUid != currentUserId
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

  /** Active company managers who may approve this employee's salary: never the employee themself. */
  fun salaryApprovers(employee: Employee): List<String> {
    val active = selectedCompany?.managerUids.orEmpty()
    return employee.managerUids.filter { it in active && it != employee.staffUid }
  }

  /**
   * Draft salaries this user may approve. The owner approves every draft. A manager approves the
   * staff assigned to them, never their own salary.
   */
  val salariesAwaitingMyApproval: List<PayrollRecord>
    get() = payrollRecords.filter { rec ->
      val emp = employees.firstOrNull { it.id == rec.employeeId }
      rec.paymentStatus == PaymentStatus.PENDING.name && when (myRole) {
        WorkspaceRole.OWNER -> true
        WorkspaceRole.MANAGER -> emp != null && currentUserId in salaryApprovers(emp) && rec.staffUid != currentUserId
        WorkspaceRole.STAFF -> false
      }
    }

  val pendingAdvancesForOwner: List<Advance>
    get() = if (myRole == WorkspaceRole.OWNER) {
      advances.filter { it.status == AdvanceStatus.PENDING_OWNER.name }
    } else emptyList()
}

/**
 * Number for the next staff ID: the highest number in use + 1, so live and archived IDs are never repeated.
 * shortcut: a permanently deleted top ID can be issued again; a company-level counter would stop that.
 */
fun nextEmployeeNumber(employees: List<Employee>): Int =
  (employees.mapNotNull { Regex("""\d+$""").find(it.employeeCode)?.value?.toIntOrNull() }.maxOrNull() ?: 0) + 1

/**
 * Staff whose automatic salary Generate and Recalculate work out: active staff, and staff who left but
 * still have an automatic draft, which would keep the pay of a full month. Monthly staff need a last working day.
 */
fun payrollRunStaff(data: CompanyWorkspaceData): List<Employee> {
  val autoDrafts = data.payrollRecords
    .filter { it.periodKey == data.selectedMonthKey && it.paymentStatus == PaymentStatus.PENDING.name && !it.isCustom }
    .map { it.employeeId }.toSet()
  return data.employees.filter {
    it.status == EmployeeStatus.ACTIVE.name || (it.id in autoDrafts && (it.isDaily || !it.leavingDate.isNullOrBlank()))
  }
}

/** Staff who can get a salary slip for the selected month. Staff who left can still be due a salary for it. */
fun salarySlipStaff(data: CompanyWorkspaceData): List<Employee> {
  val month = data.selectedMonthKey
  val withRecords = data.attendance.filter { it.monthKey == month }.map { it.employeeId }.toSet() +
    data.payrollRecords.filter { it.periodKey == month }.map { it.employeeId }
  return data.employees.filter { emp ->
    emp.status == EmployeeStatus.ACTIVE.name ||
      emp.id in withRecords ||
      (emp.status == EmployeeStatus.INACTIVE.name &&
        emp.leavingDate.orEmpty().take(7) >= month &&
        emp.joiningDate.take(7) <= month)
  }
}

/**
 * The salary slip the owner is about to save for the selected month: the automatic calculation,
 * or the automatic calculation with the owner's custom values applied. Pure; saves nothing.
 */
fun buildSalarySlip(
  data: CompanyWorkspaceData,
  employee: Employee,
  customInputs: Map<CustomSalaryField, Double>?,
): PayrollRecord {
  val company = requireNotNull(data.selectedCompany) { appText(R.string.messages_select_company_first) }
  // Without the last working day, a monthly salary would be paid in full after the person left.
  require(employee.isDaily || employee.status != EmployeeStatus.INACTIVE.name || !employee.leavingDate.isNullOrBlank()) {
    appText(R.string.messages_leaving_date_missing, employee.name)
  }
  val auto = PayrollEngine.calculateEmployeePayroll(
    company = company,
    employee = employee,
    periodKey = data.selectedMonthKey,
    attendanceRecords = data.attendance,
    activeAdvances = data.advances,
    approvedExpenses = data.expenses,
    pendingCorrections = data.payrollAdjustments,
  )
  if (customInputs == null) return auto
  val outstanding = data.advances
    .filter { it.employeeId == employee.id && it.status == AdvanceStatus.ACTIVE.name }
    .sumOf { it.remainingBalance }
  return PayrollEngine.applyCustomInputs(
    auto = auto,
    company = company,
    employee = employee,
    totalOutstandingAdvance = outstanding,
    employeeExpenses = data.expenses.filter { it.employeeId == employee.id },
    inputs = customInputs,
  )
}

/** The company matters: the owner can open another one while the payment is checked. */
data class ActivatedPlan(val companyId: String, val tier: PlanTier, val validUntil: Date)

private data class CompanySubCollections(
  val joinRequests: List<JoinRequest> = emptyList(),
  val members: List<CompanyMember> = emptyList(),
  val branches: List<Branch> = emptyList(),
  val employees: List<Employee> = emptyList(),
  val employeesLoaded: Boolean = false,
  val attendance: List<AttendanceRecord> = emptyList(),
  val advances: List<Advance> = emptyList(),
  val advanceTransactions: List<AdvanceTransaction> = emptyList(),
  val expenses: List<Expense> = emptyList(),
  val payrollPeriods: List<PayrollPeriod> = emptyList(),
  val payrollRecords: List<PayrollRecord> = emptyList(),
  val whatsappLogs: List<WhatsAppLog> = emptyList(),
  val auditLogs: List<AuditLog> = emptyList(),
  val paymentTransactions: List<PaymentTransaction> = emptyList(),
  val payrollAdjustments: List<PayrollAdjustment> = emptyList(),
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

  /** The plan just paid for and its end date, until the owner closes the success sheet. */
  private val _planActivated = MutableStateFlow<ActivatedPlan?>(null)
  val planActivated: StateFlow<ActivatedPlan?> = _planActivated

  fun clearPlanActivated() {
    _planActivated.value = null
  }

  /** True after a save stopped because all staff places are in use. The app then shows the plans. */
  private val _planLimitHit = MutableStateFlow(false)
  val planLimitHit: StateFlow<Boolean> = _planLimitHit

  fun setPlanLimitHit(hit: Boolean) {
    _planLimitHit.value = hit
  }

  /** Stops a save that would use one more staff place than the plan has. */
  private fun blockedByPlan(companyId: String, onResult: (String?) -> Unit): Boolean {
    val data = (workspaceState.value as? UiState.Success)?.data ?: return false
    val company = data.selectedCompany?.takeIf { it.id == companyId } ?: return false
    if (!data.employeesLoaded) {
      fail(appText(R.string.messages_staff_still_loading), onResult)
      return true
    }
    val plan = planStatus(company, data.employees)
    if (!plan.isFull) return false
    _planLimitHit.value = true
    onResult(appText(R.string.plan_limit_title, plan.tier.maxEmployees))
    return true
  }

  private val activeWorkCount = AtomicInteger(0)
  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy

  private val _sessionExpired = MutableStateFlow(false)
  val sessionExpired: StateFlow<Boolean> = _sessionExpired

  private val _joinLookupResult = MutableStateFlow<CompanyDirectoryEntry?>(null)
  val joinLookupResult: StateFlow<CompanyDirectoryEntry?> = _joinLookupResult

  private val _joinLookupError = MutableStateFlow<String?>(null)
  val joinLookupError: StateFlow<String?> = _joinLookupError

  private val syncEpoch = MutableStateFlow(0)
  private val notificationsEpoch = MutableStateFlow(0)

  fun retryWorkspaceSync() {
    _sessionExpired.value = false
    syncEpoch.value += 1
  }

  /** Before sign-out: writes made offline are lost if the user signs out before they reach the server (finding A19). */
  suspend fun pendingWritesSent(): Boolean = repository.pendingWritesSent(timeoutMs = 3_000L)

  fun retryNotifications() {
    notificationsEpoch.value += 1
  }

  fun clearSessionExpired() {
    _sessionExpired.value = false
  }

  private fun acquireBusyToken(): () -> Unit {
    val released = AtomicBoolean(false)
    _isBusy.value = activeWorkCount.incrementAndGet() > 0
    return {
      if (released.compareAndSet(false, true)) {
        val remaining = activeWorkCount.decrementAndGet().coerceAtLeast(0)
        if (remaining == 0) activeWorkCount.set(0)
        _isBusy.value = remaining > 0
      }
    }
  }

  private fun inspectAuthExpiry(error: Throwable) {
    val chain = generateSequence(error) { it.cause }
    val isAuthFailure = chain.any { t ->
      (t is FirebaseFirestoreException && t.code == FirebaseFirestoreException.Code.UNAUTHENTICATED) ||
        t is FirebaseAuthException ||
        (t.message?.contains("INVALID_REFRESH_TOKEN", ignoreCase = true) == true) ||
        (t.message?.contains("TOKEN_EXPIRED", ignoreCase = true) == true)
    }
    if (isAuthFailure) {
      _sessionExpired.value = true
    }
  }

  private fun <T> Flow<List<T>>.resilientSubStream(streamName: String): Flow<List<T>> =
    this
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Sub-collection '$streamName' degraded; continuing with empty list", firestoreError ?: error)
        emit(emptyList())
      }
      .onStart { emit(emptyList()) }

  val workspaceState: StateFlow<UiState<CompanyWorkspaceData>> =
    syncEpoch.flatMapLatest {
      val ownedCompaniesResultFlow: Flow<Result<List<Company>>> =
        repository.observeCompanies()
          .map { Result.success(it) }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(Result.failure(firestoreError ?: error))
          }
          .shareIn(viewModelScope, SharingStarted.WhileSubscribed(0L), replay = 1)

      val membershipsFlow: Flow<List<UserMembership>> =
        repository.observeMyMemberships()
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Memberships stream degraded; continuing with empty list", firestoreError ?: error)
            emit(emptyList())
          }
          .shareIn(viewModelScope, SharingStarted.WhileSubscribed(0L), replay = 1)

      val joinedCompaniesFlow: Flow<List<Company>> =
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
                    val firestoreError = generateSequence(e) { it.cause }
                      .filterIsInstance<FirebaseFirestoreException>()
                      .firstOrNull()
                    if (firestoreError == null && e is CancellationException) throw e
                    Log.w(TAG, "Joined company stream error for ${mem.companyId}", firestoreError ?: e)
                    emit(null)
                  }
              }
            ) { arr -> arr.filterNotNull() }
          }
        }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(0L), replay = 1)

      val activeSelectionResultFlow: Flow<Result<ActiveSelectionContext>> =
        combine(
          ownedCompaniesResultFlow.map<Result<List<Company>>, Result<List<Company>>?> { it }.onStart { emit(null) },
          joinedCompaniesFlow.map<List<Company>, List<Company>?> { it }.onStart { emit(null) },
          membershipsFlow.map<List<UserMembership>, List<UserMembership>?> { it }.onStart { emit(null) },
          selectedCompanyId,
        ) { ownedResult, joined, memberships, pickedId ->
          if (ownedResult != null && ownedResult.isFailure) {
            return@combine Result.failure(ownedResult.exceptionOrNull()!!)
          }
          val owned = ownedResult?.getOrNull()
          if (!selectionReady(owned, joined, memberships != null, pickedId)) {
            null
          } else {
            val resolvedOwned = owned.orEmpty()
            val resolvedJoined = joined.orEmpty()
            val resolvedMemberships = memberships.orEmpty()
            val allCompanies = (resolvedOwned + resolvedJoined).distinctBy { it.id }
            val active = allCompanies.firstOrNull { it.id == pickedId } ?: allCompanies.firstOrNull()
            val role = if (active == null) {
              WorkspaceRole.OWNER
            } else if (active.userId == currentUserId || active.userId.isBlank()) {
              WorkspaceRole.OWNER
            } else {
              val memRole = resolvedMemberships.firstOrNull { it.companyId == active.id && it.status == "APPROVED" }?.role
              if (memRole == WorkspaceRole.MANAGER.name || currentUserId in active.managerUids) {
                WorkspaceRole.MANAGER
              } else {
                WorkspaceRole.STAFF
              }
            }
            Result.success(
              ActiveSelectionContext(
                companies = allCompanies,
                memberships = resolvedMemberships,
                selectedCompany = active,
                myRole = role,
              )
            )
          }
        }
          .filterNotNull()
          .shareIn(viewModelScope, SharingStarted.WhileSubscribed(0L), replay = 1)

      val subCollectionsFlow: Flow<CompanySubCollections> =
        activeSelectionResultFlow
          .map { ctxResult ->
            val ctx = ctxResult.getOrNull() ?: return@map null
            ctx.selectedCompany?.let { company ->
              Triple(company.id, company.userId.ifBlank { currentUserId }, ctx.myRole)
            }
          }
          .distinctUntilChanged()
          .flatMapLatest { key ->
            if (key == null) {
              flowOf(CompanySubCollections())
            } else {
              val (cid, ownerUid, role) = key

              val coreFlow = combine(
                if (role == WorkspaceRole.OWNER) repository.observeBranches(ownerUid, cid).resilientSubStream("branches") else flowOf(emptyList()),
                // Wrapped in a list, so "not loaded" (empty) differs from "no staff".
                repository.observeEmployees(ownerUid, cid, role).map { listOf(it) }.resilientSubStream("employees"),
                repository.observeAttendance(ownerUid, cid, role).resilientSubStream("attendance"),
                repository.observeAdvances(ownerUid, cid, role).resilientSubStream("advances"),
                repository.observeAdvanceTransactions(ownerUid, cid, role).resilientSubStream("advance_transactions"),
              ) { branches, employees, attendance, advances, advTx ->
                CompanySubCollections(
                  branches = branches,
                  employees = employees.firstOrNull().orEmpty(),
                  employeesLoaded = employees.isNotEmpty(),
                  attendance = attendance,
                  advances = advances,
                  advanceTransactions = advTx,
                )
              }

              val financeFlow = combine(
                repository.observeExpenses(ownerUid, cid, role).resilientSubStream("expenses"),
                if (role == WorkspaceRole.OWNER) repository.observePayrollPeriods(ownerUid, cid).resilientSubStream("payroll_periods") else flowOf(emptyList()),
                repository.observePayrollRecords(ownerUid, cid, role).resilientSubStream("payroll_records"),
                if (role == WorkspaceRole.OWNER) repository.observeWhatsAppLogs(ownerUid, cid).resilientSubStream("whatsapp_logs") else flowOf(emptyList()),
                if (role == WorkspaceRole.OWNER) repository.observeAuditLogs(ownerUid, cid).resilientSubStream("audit_logs") else flowOf(emptyList()),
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
                if (role == WorkspaceRole.OWNER) repository.observeJoinRequests(ownerUid, cid).resilientSubStream("join_requests") else flowOf(emptyList()),
                if (role == WorkspaceRole.OWNER) repository.observeMembers(ownerUid, cid).resilientSubStream("members") else flowOf(emptyList()),
                if (role == WorkspaceRole.OWNER) repository.observePaymentTransactions(ownerUid, cid).resilientSubStream("payment_transactions") else flowOf(emptyList()),
                repository.observePayrollAdjustments(ownerUid, cid, role).resilientSubStream("payroll_adjustments"),
              ) { reqs, mems, payTxs, corrections ->
                CompanySubCollections(
                  joinRequests = reqs,
                  members = mems,
                  paymentTransactions = payTxs,
                  payrollAdjustments = corrections,
                )
              }

              combine(coreFlow, financeFlow, adminFlow) { core, fin, admin ->
                core.copy(
                  joinRequests = admin.joinRequests,
                  members = admin.members,
                  expenses = fin.expenses,
                  payrollPeriods = fin.payrollPeriods,
                  payrollRecords = fin.payrollRecords,
                  whatsappLogs = fin.whatsappLogs,
                  auditLogs = fin.auditLogs,
                  paymentTransactions = admin.paymentTransactions,
                  payrollAdjustments = admin.payrollAdjustments,
                )
              }
            }
          }

      combine(
        activeSelectionResultFlow,
        subCollectionsFlow,
        selectedMonthKey,
        selectedAttendanceDate,
      ) { ctxResult, subs, monthKey, attDate ->
        val ctx = ctxResult.getOrThrow()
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
          employeesLoaded = subs.employeesLoaded,
          attendance = subs.attendance,
          advances = subs.advances,
          advanceTransactions = subs.advanceTransactions,
          expenses = subs.expenses,
          payrollPeriods = subs.payrollPeriods,
          payrollRecords = subs.payrollRecords,
          whatsappLogs = subs.whatsappLogs,
          auditLogs = subs.auditLogs,
          paymentTransactions = subs.paymentTransactions,
          payrollAdjustments = subs.payrollAdjustments,
          selectedMonthKey = monthKey,
          selectedAttendanceDate = attDate,
        )
      }
        .onEach { applyReceivedSalaries(it) }
        .map<CompanyWorkspaceData, UiState<CompanyWorkspaceData>> { UiState.Success(it) }
        .onStart { emit(UiState.Loading) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          inspectAuthExpiry(rootError)
          val actionable = AppErrorHandler.handle("sync your workspace", rootError, TAG)
          emit(UiState.Error(actionable.message))
        }
    }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  init {
    viewModelScope.launch {
      // Each result goes to one collector only. After a user switch the old view model is still alive, so it must not listen.
      Firebase.auth.authStateFlow()
        .map { it?.uid == currentUserId }
        .distinctUntilChanged()
        .flatMapLatest { signedIn -> if (signedIn) RazorpayPaymentCoordinator.results else emptyFlow() }
        .collect { outcome -> handleRazorpayOutcome(outcome) }
    }
  }

  /** A refusal is final, so the owner needs support. Any other result can still change. */
  private fun planNotActiveMessage(paymentId: String, verification: PaymentVerification): String =
    if (verification.status == "VERIFICATION_FAILED" || verification.status == "UNVERIFIED_MISSING_SIGNATURE") {
      appText(R.string.messages_plan_payment_refused, paymentId)
    } else {
      appText(R.string.messages_plan_still_checking)
    }

  /** Only the server changes the plan; this shows the plan it saved. Returns false when it did not confirm one. */
  private fun activateVerifiedPlan(companyId: String, paymentId: String, verification: PaymentVerification): Boolean {
    val plan = verification.plan?.takeIf { verification.status == "VERIFIED" } ?: return false
    _planActivated.value = ActivatedPlan(companyId, plan.tier, plan.validUntil)
    NotificationWebhookClient.notifyAsync(
      ownerUid = currentUserId,
      companyId = companyId,
      kind = "payment_transactions",
      docId = "PLAN_$paymentId",
      created = true,
    )
    return true
  }

  /** The checkout reply and the server entry can arrive together for one payment. */
  private val salaryPaymentLock = Mutex()

  /** Returns the salary that is now paid, or null when it does not exist. Safe to repeat for the same payment. */
  private suspend fun markSalaryPaid(
    companyId: String,
    recordId: String,
    paymentId: String,
    orderId: String?,
    signature: String?,
    environment: RazorpayEnvironment,
    verificationStatus: String,
    paidAmountPaise: Long,
  ): PayrollRecord? = salaryPaymentLock.withLock {
    // Read by the paid company, not from the screen: after a restart another company can be open.
    val periodRecords = repository.payrollRecordsInPeriodOf(companyId, recordId).getOrThrow()
    val record = periodRecords.firstOrNull { it.id == recordId } ?: return@withLock null
    repository.markRecordPaid(
      companyId = companyId,
      record = record,
      paymentMethod = "RAZORPAY",
      allPeriodRecords = periodRecords,
      razorpayPaymentId = paymentId,
      razorpayOrderId = orderId,
      razorpaySignature = signature,
      razorpayEnvironment = environment,
      verificationStatus = verificationStatus,
      paidAmountPaise = paidAmountPaise,
    ).getOrThrow()
    record
  }

  /** Received salary payments that this app has already handled, by ledger entry. */
  private val handledSalaryPayments = mutableSetOf<String>()
  private val askedSalaryPayments = mutableSetOf<String>()
  private var salaryRetriesLeft = 20

  /** Finishes salary payments that the server received while this app was closed. */
  private fun applyReceivedSalaries(data: CompanyWorkspaceData) {
    // After a sign-out this view model can still be alive.
    if (data.myRole != WorkspaceRole.OWNER || FirebaseAuth.getInstance().currentUser?.uid != currentUserId) return
    salaryPaymentsToCheck(data.paymentTransactions, data.payrollRecords)
      .onEach { handledSalaryPayments.remove(it.id) } // it can fit again, for example after a new approval
      .filter { askedSalaryPayments.add(it.id) }
      .forEach(::askToCheckPayment)
    receivedSalaryPayments(data.paymentTransactions, data.payrollRecords)
      .filter { handledSalaryPayments.add(it.id) }
      .forEach { tx ->
        viewModelScope.launch {
          val environment = RazorpayEnvironment.entries.firstOrNull { it.name == tx.environment } ?: RazorpayEnvironment.TEST
          runCatching {
            markSalaryPaid(tx.companyId, tx.referenceId, tx.razorpayPaymentId.orEmpty(), tx.razorpayOrderId, tx.razorpaySignature, environment, tx.verificationStatus, tx.amountPaise)
          }.onSuccess { record ->
            if (record != null) _feedbackMessage.value = appText(R.string.messages_salary_paid_razorpay, formatInr(record.netPayable), record.employeeName, environment.label.lowercase())
          }.onFailure { error ->
            if (error is CancellationException) throw error // the next start applies it
            Log.e(TAG, "Received salary payment could not be applied", error)
            if (error.isConnectionError()) {
              handledSalaryPayments.remove(tx.id)
              // A phone that comes online with no new data gets no update, so try again here.
              if (salaryRetriesLeft-- > 0) {
                delay(30_000)
                (workspaceState.value as? UiState.Success)?.data?.let(::applyReceivedSalaries)
              }
            } else {
              _feedbackMessage.value = appText(R.string.messages_payment_received_salary_changed)
              askToCheckPayment(tx)
            }
          }
        }
      }
  }

  /** The server sends the 'Check a payment' notice only once for each entry. */
  private fun askToCheckPayment(tx: PaymentTransaction) {
    NotificationWebhookClient.notifyAsync(
      ownerUid = currentUserId,
      companyId = tx.companyId,
      kind = "payment_transactions",
      docId = tx.id,
      created = true,
    )
  }

  /** Temporary: no connection, or a session that must be renewed. */
  private fun Throwable.isConnectionError(): Boolean =
    generateSequence(this) { it.cause }.filterIsInstance<FirebaseFirestoreException>().any {
      it.code == FirebaseFirestoreException.Code.UNAVAILABLE || it.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
        it.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
    }

  private suspend fun handleRazorpayOutcome(outcome: RazorpayCheckoutResult) {
    when (outcome) {
      is RazorpayCheckoutResult.Success -> {
        val releaseBusy = acquireBusyToken()
        try {
          val req = outcome.request
          val isPlan = req.purpose == "PLAN_UPGRADE"
          if (isPlan) {
            // Saved before the check, so a closed app cannot lose the payment. Firestore sends it later when offline.
            viewModelScope.launch {
              repository.recordUnmatchedSalaryPayment(
                companyId = req.companyId,
                recordId = req.referenceId,
                description = req.description,
                amountInr = req.amountInr,
                environment = req.environment,
                paymentId = outcome.paymentId,
                orderId = outcome.orderId,
                purpose = req.purpose,
                verificationStatus = "VERIFYING",
                signature = outcome.signature,
                notify = false,
              ).onFailure { Log.e(TAG, "Plan payment could not be saved as pending", it) }
            }
          }
          val verification = RazorpayBackendClient.verifyPaymentIfConfigured(
            paymentId = outcome.paymentId,
            orderId = outcome.orderId,
            signature = outcome.signature,
            environment = req.environment,
          )
          if (isPlan) {
            if (!activateVerifiedPlan(req.companyId, outcome.paymentId, verification)) {
              _feedbackMessage.value = planNotActiveMessage(outcome.paymentId, verification)
            }
            return
          }
          if (RazorpayConfig.isBackendConfigured() && verification.status != "VERIFIED") {
            // Warn first: the ledger write below waits for the server, so offline it would hide the warning.
            _feedbackMessage.value = appText(R.string.messages_payment_not_confirmed)
            releaseBusy()
            repository.recordUnmatchedSalaryPayment(
              companyId = req.companyId,
              recordId = req.referenceId,
              description = req.description,
              amountInr = req.amountInr,
              environment = req.environment,
              paymentId = outcome.paymentId,
              orderId = outcome.orderId,
              purpose = req.purpose,
              verificationStatus = verification.status,
              signature = outcome.signature,
            ).getOrThrow()
            return
          }
          if (req.purpose == "SALARY_PAYOUT") {
            // The money is taken, so finish the record even when the screen closes now.
            withContext(NonCancellable) {
              val attempt = runCatching {
                markSalaryPaid(
                  req.companyId, req.referenceId, outcome.paymentId, outcome.orderId, outcome.signature, req.environment, verification.status,
                  paidAmountPaise = kotlin.math.round(req.amountInr * 100.0).toLong(),
                )
              }.onFailure { Log.e(TAG, "Captured salary payment could not be recorded", it) }
              val paidRecord = attempt.getOrNull()
              if (paidRecord != null) {
                _feedbackMessage.value = appText(R.string.messages_salary_paid_razorpay, formatInr(paidRecord.netPayable), paidRecord.employeeName, req.environment.label.lowercase())
              } else {
                // A verified payment that only lost the connection is applied later by applyReceivedSalaries.
                val applyLater = verification.status == "VERIFIED" && attempt.exceptionOrNull()?.isConnectionError() == true
                // Warn first: the ledger write waits for the server.
                _feedbackMessage.value = appText(
                  if (applyLater) R.string.messages_payment_received_apply_later else R.string.messages_payment_received_salary_changed
                )
                releaseBusy()
                // Money was captured: keep a ledger entry so it is never lost or paid a second time.
                repository.recordUnmatchedSalaryPayment(
                  companyId = req.companyId,
                  recordId = req.referenceId,
                  description = req.description,
                  amountInr = req.amountInr,
                  environment = req.environment,
                  paymentId = outcome.paymentId,
                  orderId = outcome.orderId,
                  verificationStatus = if (applyLater) verification.status else "UNMATCHED",
                  signature = outcome.signature,
                  notify = !applyLater,
                ).getOrThrow()
              }
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          inspectAuthExpiry(e)
          _feedbackMessage.value = AppErrorHandler.handle("sync your Razorpay payment", e, TAG).toBannerText()
        } finally {
          releaseBusy()
        }
      }

      is RazorpayCheckoutResult.Failure -> {
        val req = outcome.request
        if (req != null) {
          viewModelScope.launch {
            runCatching {
              repository.recordRazorpayFailure(
                companyId = req.companyId,
                purpose = req.purpose,
                referenceId = req.referenceId,
                description = req.description,
                amountInr = req.amountInr,
                environment = req.environment,
                errorCode = outcome.code,
                errorMessage = outcome.message,
                orderId = outcome.orderId,
              )
            }
          }
        }
        _feedbackMessage.value = appText(R.string.messages_payment_not_completed, outcome.message)
      }
    }
  }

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

  fun registerCompany(company: Company, headBranchName: String, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateCompanyForm(
      name = company.name,
      phone = company.phone,
      whatsappBusiness = company.whatsappBusinessNumber.orEmpty(),
      workingDays = company.defaultWorkingDaysPerMonth.toString(),
      otMultiplier = company.overtimeHourlyMultiplier.toString(),
      gstin = company.gstin.orEmpty(),
      branchName = headBranchName,
      isNewCompany = true,
    )
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(appText(R.string.messages_company_registered), "register company", onResult = onResult) {
      val id = repository.createCompany(company, headBranchName).getOrThrow()
      selectedCompanyId.value = id
    }
  }

  fun updateCompany(company: Company, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateCompanyForm(
      name = company.name,
      phone = company.phone,
      whatsappBusiness = company.whatsappBusinessNumber.orEmpty(),
      workingDays = company.defaultWorkingDaysPerMonth.toString(),
      otMultiplier = company.overtimeHourlyMultiplier.toString(),
      gstin = company.gstin.orEmpty(),
      branchName = "",
      isNewCompany = false,
    )
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(appText(R.string.messages_company_saved), "save company settings", onResult = onResult) {
      repository.updateCompany(company).getOrThrow()
    }
  }

  // --- Join Company & Owner Approval Pop-up Actions ---

  fun lookupCompanyCode(joinCode: String) {
    val codeCheck = FormValidators.validateJoinCode(joinCode)
    if (!codeCheck.isValid) {
      _joinLookupError.value = codeCheck.errorMessage
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      _joinLookupError.value = null
      try {
        val found = repository.lookupCompanyByJoinCode(joinCode).getOrThrow()
        _joinLookupResult.value = found
        if (found == null) {
          _joinLookupError.value = appText(R.string.messages_join_code_not_found, joinCode.trim().uppercase())
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _joinLookupError.value = AppErrorHandler.handle("find company", e, TAG).message
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun submitJoinRequest(entry: CompanyDirectoryEntry, name: String, phone: String, note: String?, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateJoinCompanyForm(name, phone, note.orEmpty())
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(appText(R.string.messages_join_request_sent, entry.companyName), "send join request", onResult = onResult) {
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
    onResult: (String?) -> Unit = {},
  ) {
    if (existingEmployee == null && blockedByPlan(company.id, onResult)) return
    launchWork(appText(R.string.messages_join_request_approved, request.requesterName, assignedRole.label), onResult = onResult) {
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

  fun cancelJoinRequest(membership: UserMembership, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_join_request_cancelled, membership.companyName), "cancel join request", onResult = onResult) {
      repository.cancelJoinRequest(membership).getOrThrow()
    }
  }

  fun rejectJoinRequest(companyId: String, request: JoinRequest, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_join_request_declined, request.requesterName), onResult = onResult) {
      repository.rejectJoinRequest(companyId, request).getOrThrow()
    }
  }

  fun addBranch(companyId: String, branch: Branch, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateBranchForm(branch.name, branch.phone.orEmpty())
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(appText(R.string.messages_branch_added, branch.name), "add branch", onResult = onResult) {
      repository.addBranch(companyId, branch).getOrThrow()
    }
  }

  fun updateBranch(companyId: String, branch: Branch, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateBranchForm(branch.name, branch.phone.orEmpty())
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(appText(R.string.messages_branch_updated, branch.name), "save branch", onResult = onResult) {
      repository.updateBranch(companyId, branch).getOrThrow()
    }
  }

  fun deleteBranch(companyId: String, branch: Branch, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_branch_deleted, branch.name), "delete branch", onResult = onResult) {
      repository.deleteBranch(companyId, branch).getOrThrow()
    }
  }

  fun saveEmployee(companyId: String, employee: Employee, isNew: Boolean, companyManagers: List<String> = emptyList(), onResult: (String?) -> Unit = {}) {
    val rate = if (employee.isDaily) employee.dailyWage else employee.monthlySalary
    val validation = FormValidators.validateEmployeeForm(
      name = employee.name,
      mobile = employee.mobile,
      whatsapp = employee.whatsappNumber.orEmpty(),
      employmentType = employee.employmentType,
      wageOrSalary = if (rate > 0.0) rate.toString() else "",
      employeeCode = employee.employeeCode.ifBlank { "EMP" },
      otRate = if (employee.overtimeHourlyRate > 0.0) employee.overtimeHourlyRate.toString() else "",
      joiningDate = employee.joiningDate,
      effectiveDate = employee.salaryEffectiveDate.orEmpty(),
      upiId = employee.upiId.orEmpty(),
      bankAccount = employee.bankAccountNumber.orEmpty(),
      ifsc = employee.ifscCode.orEmpty(),
      dateOfBirth = employee.dateOfBirth.orEmpty(),
      emergencyContactName = employee.emergencyContactName.orEmpty(),
      emergencyContactRelation = employee.emergencyContactRelation.orEmpty(),
      emergencyContactPhone = employee.emergencyContactPhone.orEmpty(),
    )
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    val wasActive = !isNew && (workspaceState.value as? UiState.Success)?.data?.employees
      ?.firstOrNull { it.id == employee.id }?.status == EmployeeStatus.ACTIVE.name
    if (employee.status == EmployeeStatus.ACTIVE.name && !wasActive && blockedByPlan(companyId, onResult)) return
    launchWork(appText(if (isNew) R.string.messages_employee_added else R.string.messages_employee_updated, employee.name), "save staff member", onResult = onResult) {
      repository.saveEmployee(companyId, employee, isNew, companyManagers).getOrThrow()
    }
  }

  fun deleteEmployee(company: Company, employee: Employee, keepFinancialHistory: Boolean, onResult: (String?) -> Unit = {}) {
    val msg = if (keepFinancialHistory) {
      appText(R.string.messages_employee_archived, employee.name)
    } else {
      appText(R.string.messages_employee_deleted, employee.name)
    }
    launchWork(msg, onResult = onResult) {
      repository.deleteEmployee(company, employee, keepFinancialHistory).getOrThrow()
    }
  }

  /** A null [newRole] ends the app access; the employee and all records stay. */
  fun changeMemberAccess(company: Company, employee: Employee, newRole: WorkspaceRole?, onResult: (String?) -> Unit = {}) {
    val saved = if (newRole == null) {
      appText(R.string.messages_access_removed, employee.name)
    } else {
      appText(R.string.messages_role_changed, employee.name, newRole.label)
    }
    launchWork(saved, "change app access", onResult = onResult) {
      repository.changeMemberAccess(company, employee, newRole).getOrThrow()
    }
  }

  fun deleteAttendance(companyId: String, record: AttendanceRecord, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_attendance_cleared, record.employeeName), "clear attendance", onResult = onResult) {
      repository.deleteAttendance(companyId, record).getOrThrow()
    }
  }

  fun cancelAdvance(companyId: String, advance: Advance, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_advance_cancelled, advance.employeeName), "cancel advance", onResult = onResult) {
      repository.cancelAdvance(companyId, advance).getOrThrow()
    }
  }

  fun deleteExpense(companyId: String, expense: Expense, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_expense_deleted, expense.employeeName), "delete expense", onResult = onResult) {
      repository.deleteExpense(companyId, expense).getOrThrow()
    }
  }

  fun deleteDraftSalary(companyId: String, record: PayrollRecord, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_draft_deleted, record.employeeName), "delete draft salary", onResult = onResult) {
      repository.deleteDraftPayrollRecord(companyId, record).getOrThrow()
    }
  }

  fun recordAttendance(
    companyId: String,
    record: AttendanceRecord,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(appText(R.string.messages_attendance_updated, record.employeeName), onResult = onResult) {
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
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(appText(R.string.messages_attendance_sent), onResult = onResult) {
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
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(if (approve) appText(R.string.messages_attendance_approved, record.employeeName) else appText(R.string.messages_attendance_rejected), onResult = onResult) {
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
      _feedbackMessage.value = appText(R.string.messages_no_active_employees)
      return
    }
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        val r = repository.bulkMarkAttendance(
          companyId = companyId,
          employees = activeEmployees,
          date = date,
          status = status,
          companyManagers = companyManagers,
        ).getOrThrow()
        val statusLabel = AttendanceStatus.entries.firstOrNull { it.name == status }?.label ?: appText(R.string.messages_attendance)
        val counts = listOfNotNull(
          appText(R.string.messages_count_added, r.created),
          if (r.updated > 0) appText(R.string.messages_count_updated, r.updated) else null,
          if (r.skipped > 0) appPlural(R.plurals.messages_count_skipped_locked, r.skipped) else null,
        ).joinToString(", ")
        _feedbackMessage.value = appText(R.string.messages_counts_for, statusLabel, counts)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        inspectAuthExpiry(e)
        _feedbackMessage.value = AppErrorHandler.handle("mark bulk attendance", e, TAG).toBannerText()
      } finally {
        releaseBusy()
      }
    }
  }

  fun disburseAdvance(
    companyId: String,
    advance: Advance,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(appText(R.string.messages_advance_recorded, advance.employeeName), onResult = onResult) {
      repository.disburseAdvance(companyId, advance, companyManagers, staffUid).getOrThrow()
    }
  }

  fun requestAdvance(company: Company, advance: Advance, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_advance_requested), onResult = onResult) {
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
    approvedAmount: Double = advance.amount,
    recoverFromCurrentMonth: Boolean = false,
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(
      when {
        !approve -> appText(R.string.messages_advance_rejected)
        recoverFromCurrentMonth -> appText(R.string.messages_advance_approved_this_month)
        else -> appText(R.string.messages_advance_approved_next_month)
      },
      onResult = onResult,
    ) {
      repository.reviewAdvanceRequest(
        companyId = companyId,
        advance = advance,
        approve = approve,
        recoveryMode = recoveryMode,
        installmentAmount = installmentAmount,
        rejectionReason = rejectionReason,
        approvedAmount = approvedAmount,
        recoverFromCurrentMonth = recoverFromCurrentMonth,
      ).getOrThrow()
    }
  }

  fun recordManualRepayment(companyId: String, advance: Advance, amount: Double, note: String, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_repayment_recorded, advance.employeeName), onResult = onResult) {
      repository.recordManualRepayment(companyId, advance, amount, note).getOrThrow()
    }
  }

  fun submitExpense(
    company: Company,
    expense: Expense,
    myRole: WorkspaceRole,
    staffUid: String? = null,
    onResult: (String?) -> Unit = {},
  ) {
    val msg = when (myRole) {
      WorkspaceRole.OWNER -> appText(R.string.messages_expense_saved)
      else -> appText(R.string.messages_expense_sent, monthLabel(expense.effectiveSettlementMonth))
    }
    launchWork(msg, onResult = onResult) {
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
    onResult: (String?) -> Unit = {},
  ) {
    launchWork(
      appText(if (approve) R.string.messages_expense_forwarded else R.string.messages_expense_rejected_by_manager),
      onResult = onResult,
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

  fun reviewExpense(companyId: String, expense: Expense, approve: Boolean, reason: String? = null, onResult: (String?) -> Unit = {}) {
    launchWork(if (approve) appText(R.string.messages_expense_approved, monthLabel(expense.effectiveSettlementMonth)) else appText(R.string.messages_expense_rejected), onResult = onResult) {
      repository.reviewExpense(companyId, expense, approve, reason).getOrThrow()
    }
  }

  fun generatePayroll(data: CompanyWorkspaceData) {
    val company = data.selectedCompany ?: return
    val staff = payrollRunStaff(data)
    if (staff.isEmpty()) {
      _feedbackMessage.value = appText(R.string.messages_payroll_needs_staff)
      return
    }
    val periodKey = data.selectedMonthKey
    launchWork(appPlural(R.plurals.messages_payroll_draft_calculated, staff.size)) {
      val records = staff.map { emp ->
        PayrollEngine.calculateEmployeePayroll(
          company = company,
          employee = emp,
          periodKey = periodKey,
          attendanceRecords = data.attendance,
          activeAdvances = data.advances,
          approvedExpenses = data.expenses,
          pendingCorrections = data.payrollAdjustments,
        )
      }
      repository.generateDraftPayroll(company.id, periodKey, records).getOrThrow()
    }
  }

  fun applyPayrollAdjustment(
    data: CompanyWorkspaceData,
    record: PayrollRecord,
    adjustments: PayrollAdjustments,
    onResult: (String?) -> Unit = {},
  ) {
    val company = data.selectedCompany ?: return fail(appText(R.string.messages_select_company_first), onResult)
    val employee = data.employees.firstOrNull { it.id == record.employeeId } ?: return fail(appText(R.string.messages_staff_missing), onResult)
    val totalOutstandingAdvance = data.advances
      .filter { it.employeeId == employee.id && it.status == "ACTIVE" }
      .sumOf { it.remainingBalance }
    val updated = PayrollEngine.recalculateWithAdjustments(
      existing = record,
      company = company,
      employee = employee,
      totalOutstandingAdvance = totalOutstandingAdvance,
      adjustments = adjustments,
      correctionsTotal = PayrollEngine.linkedCorrectionsTotal(record, data.payrollAdjustments),
    )
    val periodRecords = data.payrollRecords.filter { it.periodKey == record.periodKey }
    launchWork(appText(R.string.messages_payroll_adjustment_saved, record.employeeName), onResult = onResult) {
      repository.updateDraftPayrollRecord(company.id, record.periodKey, updated, periodRecords).getOrThrow()
    }
  }

  /** Generates one employee's slip for the selected month: automatic when [customInputs] is null. */
  fun saveSalarySlip(data: CompanyWorkspaceData, employee: Employee, customInputs: Map<CustomSalaryField, Double>?, onResult: (String?) -> Unit = {}) {
    val company = data.selectedCompany ?: return fail(appText(R.string.messages_select_company_first), onResult)
    val slip = runCatching { buildSalarySlip(data, employee, customInputs) }.getOrElse {
      fail(it.message ?: appText(R.string.messages_check_salary_values), onResult)
      return
    }
    val saved = if (customInputs == null) R.string.messages_slip_saved_automatic else R.string.messages_slip_saved_custom
    launchWork(appText(saved, employee.name), "generate salary slip", onResult = onResult) {
      repository.saveSinglePayrollRecord(company.id, slip).getOrThrow()
    }
  }

  /** Approves every draft salary of the selected month that this user may approve. */
  fun approveAllDraftPayroll(data: CompanyWorkspaceData) {
    val company = data.selectedCompany ?: return
    val drafts = data.salariesAwaitingMyApproval.filter { it.periodKey == data.selectedMonthKey }
    if (drafts.isEmpty()) {
      _feedbackMessage.value = appText(R.string.messages_no_drafts)
      return
    }
    launchWork(appPlural(R.plurals.messages_salaries_approved, drafts.size)) {
      repository.approvePayrollRecords(company.id, drafts, company.userId).getOrThrow()
    }
  }

  fun approvePayrollRecord(data: CompanyWorkspaceData, record: PayrollRecord, onResult: (String?) -> Unit = {}) {
    val company = data.selectedCompany ?: return fail(appText(R.string.messages_select_company_first), onResult)
    launchWork(appText(R.string.messages_salary_approved, record.employeeName), "approve salary", onResult = onResult) {
      repository.approvePayrollRecords(company.id, listOf(record), company.userId).getOrThrow()
    }
  }

  fun reopenPayrollRecord(companyId: String, record: PayrollRecord, reason: String, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_salary_reopened, record.employeeName), "reopen salary", onResult = onResult) {
      repository.reopenPayrollRecord(companyId, record, reason).getOrThrow()
    }
  }

  fun createPayrollCorrection(companyId: String, record: PayrollRecord, amount: Double, reason: String, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_correction_saved, record.employeeName), "save salary correction", onResult = onResult) {
      repository.createPayrollCorrection(companyId, record, amount, reason).getOrThrow()
    }
  }

  // --- Bulk attendance for one or more employees over a date range ---

  private val _attendanceRangePreview = MutableStateFlow<Map<String, List<RangeDayPlan>>?>(null)
  val attendanceRangePreview: StateFlow<Map<String, List<RangeDayPlan>>?> = _attendanceRangePreview

  fun previewAttendanceRange(companyId: String, employees: List<Employee>, statusByDate: Map<String, String>) {
    // Drop the old preview first, so a failed preview can never leave old plans to save.
    _attendanceRangePreview.value = null
    if (employees.isEmpty()) return
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        val resultMap = linkedMapOf<String, List<RangeDayPlan>>()
        for (emp in employees) {
          resultMap[emp.id] = repository.previewAttendanceRange(companyId, emp, statusByDate).getOrThrow()
        }
        _attendanceRangePreview.value = resultMap
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        inspectAuthExpiry(e)
        _feedbackMessage.value = AppErrorHandler.handle("preview attendance", e, TAG).toBannerText()
      } finally {
        releaseBusy()
      }
    }
  }

  fun clearAttendanceRangePreview() {
    _attendanceRangePreview.value = null
  }

  fun applyAttendanceRange(
    company: Company,
    employees: List<Employee>,
    statusByDate: Map<String, String>,
    overwriteConflicts: Boolean,
  ) {
    if (employees.isEmpty()) return
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        var totalCreated = 0
        var totalUpdated = 0
        var totalSkipped = 0
        for (emp in employees) {
          val r = repository.applyAttendanceRange(
            companyId = company.id,
            employee = emp,
            statusByDate = statusByDate,
            overwriteConflicts = overwriteConflicts,
            companyManagers = company.managerUids,
          ).getOrThrow()
          totalCreated += r.created
          totalUpdated += r.updated
          totalSkipped += r.skipped
        }
        _attendanceRangePreview.value = null
        val label = if (employees.size == 1) employees.first().name else appPlural(R.plurals.messages_staff_count, employees.size)
        val counts = listOf(
          appText(R.string.messages_count_added, totalCreated),
          appText(R.string.messages_count_updated, totalUpdated),
          appText(R.string.messages_count_skipped, totalSkipped),
        ).joinToString(", ")
        _feedbackMessage.value = appText(R.string.messages_counts_for, label, counts)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        inspectAuthExpiry(e)
        _feedbackMessage.value = AppErrorHandler.handle("save bulk attendance", e, TAG).toBannerText()
      } finally {
        releaseBusy()
      }
    }
  }

  // --- Branding ---

  fun updateBranding(company: Company, header: String, footer: String, logoBytes: ByteArray?, removeLogo: Boolean, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_branding_saved), "save branding", onResult = onResult) {
      repository.updateBranding(company, header, footer, logoBytes, removeLogo).getOrThrow()
    }
  }

  // --- Notifications (in-app panel with explicit loading/error/retry states) ---

  val notificationsState: StateFlow<UiState<List<AppNotification>>> =
    notificationsEpoch.flatMapLatest {
      repository.observeNotifications()
        .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
        .onStart { emit(UiState.Loading) }
        .catch { e ->
          val firestoreError = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && e is CancellationException) throw e
          val rootError = firestoreError ?: e
          inspectAuthExpiry(rootError)
          val actionable = AppErrorHandler.handle("load notifications", rootError, TAG)
          emit(UiState.Error(actionable.message))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val notifications: StateFlow<List<AppNotification>> =
    notificationsState
      .map { (it as? UiState.Success)?.data.orEmpty() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  fun markNotificationsRead(ids: List<String>) {
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.markNotificationsRead(ids).onFailure {
        inspectAuthExpiry(it)
        Log.w(TAG, "Mark read failed", it)
      }
    }
  }

  fun markRecordPaid(data: CompanyWorkspaceData, record: PayrollRecord, method: String, onResult: (String?) -> Unit = {}) {
    val company = data.selectedCompany ?: return fail(appText(R.string.messages_select_company_first), onResult)
    val periodRecords = data.payrollRecords.filter { it.periodKey == record.periodKey }
    launchWork(appText(R.string.messages_payment_recorded, record.employeeName), onResult = onResult) {
      repository.markRecordPaid(company.id, record, method, periodRecords).getOrThrow()
    }
  }

  fun switchRazorpayEnvironment(company: Company, environment: RazorpayEnvironment, onResult: (String?) -> Unit = {}) {
    launchWork(appText(R.string.messages_razorpay_switched, environment.label), onResult = onResult) {
      repository.updateRazorpayEnvironment(company, environment).getOrThrow()
    }
  }

  private var planCheckoutJob: Job? = null

  fun startPlanUpgradeRazorpayCheckout(
    activity: Activity,
    company: Company,
    targetTier: PlanTier,
    userEmail: String,
  ) {
    val env = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    if (targetTier.monthlyPriceInr <= 0.0) {
      _feedbackMessage.value = appText(R.string.messages_plan_pick_paid)
      return
    }
    if (!RazorpayConfig.isKeyConfigured(env)) {
      _feedbackMessage.value = if (env == RazorpayEnvironment.TEST) {
        appText(R.string.messages_plan_test_not_set_up)
      } else {
        appText(R.string.messages_plan_live_not_set_up)
      }
      return
    }
    if (!RazorpayConfig.isBackendConfigured()) {
      _feedbackMessage.value = appText(R.string.messages_plan_cannot_verify)
      return
    }
    val plan = planStatus(company, emptyList()) // canBuy does not use the staff count
    if (!plan.canBuy(targetTier)) {
      _feedbackMessage.value = appText(R.string.plan_after_business, plan.tier.label)
      return
    }
    if (planCheckoutJob?.isActive == true) return
    planCheckoutJob = viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        val amountPaise = kotlin.math.round(targetTier.monthlyPriceInr * 100.0).toLong()
        val orderId = RazorpayBackendClient.createOrderIfConfigured(
          amountPaise = amountPaise,
          receipt = "plan_${company.id.take(10)}_${targetTier.name}",
          environment = env,
          notes = mapOf("company_id" to company.id, "plan_tier" to targetTier.name),
        ).getOrThrow()

        val req = PendingRazorpayRequest(
          companyId = company.id,
          purpose = "PLAN_UPGRADE",
          referenceId = targetTier.name,
          description = "${company.name} • ${targetTier.label} monthly plan",
          amountInr = targetTier.monthlyPriceInr,
          environment = env,
          createdOrderId = orderId,
        )
        RazorpayCheckoutLauncher.launch(
          activity = activity,
          request = req,
          merchantName = "SalarySaathi",
          customerEmail = userEmail,
          customerPhone = company.phone,
        ).getOrThrow()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        inspectAuthExpiry(e)
        _feedbackMessage.value = AppErrorHandler.handle("start Razorpay plan checkout", e, TAG).toBannerText()
      } finally {
        releaseBusy()
      }
    }
  }

  /** Asks the server again about a plan payment it could not confirm before. [onResult] gets null when the plan is active. */
  fun recheckPlanPayment(companyId: String, tx: PaymentTransaction, onResult: (String?) -> Unit = {}) {
    if (tx.purpose != "PLAN_UPGRADE" || tx.status != "PENDING_VERIFICATION") {
      return fail(appText(R.string.messages_generic_error), onResult)
    }
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        val paymentId = tx.razorpayPaymentId.orEmpty()
        val verification = RazorpayBackendClient.verifyPaymentIfConfigured(
          paymentId = paymentId,
          orderId = tx.razorpayOrderId,
          signature = tx.razorpaySignature,
          environment = RazorpayEnvironment.entries.firstOrNull { it.name == tx.environment } ?: RazorpayEnvironment.TEST,
        )
        if (activateVerifiedPlan(companyId, paymentId, verification)) {
          onResult(null)
        } else {
          fail(planNotActiveMessage(paymentId, verification), onResult)
        }
      } finally {
        releaseBusy()
      }
    }
  }

  fun startPayrollRazorpayCheckout(
    activity: Activity,
    company: Company,
    record: PayrollRecord,
    userEmail: String,
  ) {
    val env = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    if (record.netPayable < 1.0) {
      _feedbackMessage.value = appText(R.string.messages_payout_minimum)
      return
    }
    if (!RazorpayConfig.isKeyConfigured(env)) {
      _feedbackMessage.value = if (env == RazorpayEnvironment.TEST) {
        appText(R.string.messages_payout_test_not_set_up)
      } else {
        appText(R.string.messages_payout_live_not_set_up)
      }
      return
    }
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
        if (hasReceivedSalaryPayment(repository.paymentEntriesForSalary(company.id, record.id).getOrThrow(), record.id)) {
          _feedbackMessage.value = appText(R.string.messages_payout_already_received)
          return@launch
        }
        val amountPaise = kotlin.math.round(record.netPayable * 100.0).toLong()
        val orderId = RazorpayBackendClient.createOrderIfConfigured(
          amountPaise = amountPaise,
          receipt = "pay_${record.id.take(28)}",
          environment = env,
          notes = mapOf("company_id" to company.id, "payroll_id" to record.id),
        ).getOrThrow()

        val req = PendingRazorpayRequest(
          companyId = company.id,
          purpose = "SALARY_PAYOUT",
          referenceId = record.id,
          description = "Salary ${record.periodKey} • ${record.employeeName} (${record.employeeCode})",
          amountInr = record.netPayable,
          environment = env,
          createdOrderId = orderId,
        )
        RazorpayCheckoutLauncher.launch(
          activity = activity,
          request = req,
          merchantName = company.name,
          customerEmail = userEmail,
          customerPhone = record.whatsappNumber ?: company.phone,
        ).getOrThrow()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        inspectAuthExpiry(e)
        _feedbackMessage.value = AppErrorHandler.handle("start Razorpay salary payout", e, TAG).toBannerText()
      } finally {
        releaseBusy()
      }
    }
  }

  fun generatePayslipPdf(
    context: Context,
    company: Company,
    employee: Employee?,
    record: PayrollRecord,
    advances: List<Advance> = emptyList(),
    advanceTransactions: List<AdvanceTransaction> = emptyList(),
  ): GeneratedPayslip {
    return PayslipPdfGenerator.generatePayslipPdf(context, company, employee, record, advances, advanceTransactions)
  }

  fun logPayslipDispatch(
    companyId: String,
    record: PayrollRecord,
    pdfFileName: String,
    messagePreview: String,
    status: String = WhatsAppStatus.SENT.name,
  ) {
    val sentStatus = WhatsAppStatus.entries.firstOrNull { it.name == status }?.let { appText(it.messageWordRes()) }
    val saved = if (sentStatus == null) {
      appText(R.string.messages_payslip_saved, record.employeeName)
    } else {
      appText(R.string.messages_payslip_saved_status, record.employeeName, sentStatus)
    }
    launchWork(saved, "log payslip dispatch") {
      repository.recordPayslipAndWhatsAppDispatch(
        companyId = companyId,
        record = record,
        whatsappStatus = status,
        pdfFileName = pdfFileName,
        messagePreview = messagePreview,
      ).getOrThrow()
    }
  }

  fun retryWhatsAppDelivery(
    companyId: String,
    log: WhatsAppLog,
    newStatus: String = WhatsAppStatus.SENT.name,
  ) {
    launchWork(appText(R.string.messages_payslip_resent, log.employeeName), "resend payslip") {
      repository.retryWhatsAppLog(companyId, log, newStatus).getOrThrow()
    }
  }

  private fun launchWork(
    successMessage: String,
    operationLabel: String = "complete this action",
    onResult: (String?) -> Unit = {},
    block: suspend () -> Unit,
  ) {
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      var answered = false
      val answer: (String?) -> Unit = { if (!answered) { answered = true; onResult(it) } }
      // Firestore keeps the write on the phone and await() waits for the server. With weak or no
      // internet that can take minutes, so release the open form instead of trapping the user.
      val slowNotice = launch {
        delay(SLOW_SAVE_NOTICE_MS)
        _feedbackMessage.value = SLOW_SAVE_MESSAGE
        answer(null)
        // Release this operation's busy token so a pending offline write does not lock other sheets.
        releaseBusy()
      }
      try {
        block()
        slowNotice.cancel()
        _feedbackMessage.value = successMessage
        answer(null)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        slowNotice.cancel()
        inspectAuthExpiry(e)
        val message = AppErrorHandler.handle(operationLabel, e, TAG).toBannerText()
        _feedbackMessage.value = message
        answer(message ?: appText(R.string.messages_generic_error))
      } finally {
        releaseBusy()
      }
    }
  }

  /** Reports a failure to the snackbar and to the open form, which then stays open with its input. */
  private fun fail(message: String?, onResult: (String?) -> Unit) {
    _feedbackMessage.value = message
    onResult(message ?: appText(R.string.messages_generic_error))
  }

  internal companion object {
    private const val TAG = "SalarySaathiVM"
    const val SLOW_SAVE_NOTICE_MS = 12_000L
    // Some operations write in several steps; closing the app stops the steps not yet queued.
    val SLOW_SAVE_MESSAGE: String get() = appText(R.string.messages_slow_save)
  }
}
