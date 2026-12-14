package com.example.ui.viewmodel

import android.app.Activity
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
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.FormValidators
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.payments.PendingRazorpayRequest
import com.example.payments.RazorpayBackendClient
import com.example.payments.RazorpayCheckoutLauncher
import com.example.payments.RazorpayCheckoutResult
import com.example.payments.RazorpayConfig
import com.example.payments.RazorpayPaymentCoordinator
import com.example.utils.AppErrorHandler
import com.example.utils.GeneratedPayslip
import com.example.utils.PayslipPdfGenerator
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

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

  /** Active company managers who may approve this employee's salary: never the employee themself. */
  fun salaryApprovers(employee: Employee): List<String> {
    val active = selectedCompany?.managerUids.orEmpty()
    return employee.managerUids.filter { it in active && it != employee.staffUid }
  }

  /**
   * Draft salaries this user may approve. A manager approves the staff assigned to them, never
   * their own salary. The owner approves the staff that no other manager can approve.
   */
  val salariesAwaitingMyApproval: List<PayrollRecord>
    get() = payrollRecords.filter { rec ->
      val emp = employees.firstOrNull { it.id == rec.employeeId }
      rec.paymentStatus == PaymentStatus.PENDING.name && when (myRole) {
        WorkspaceRole.OWNER -> emp == null || salaryApprovers(emp).isEmpty()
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
 * The salary slip the owner is about to save for the selected month: the automatic calculation,
 * or the automatic calculation with the owner's custom values applied. Pure; saves nothing.
 */
fun buildSalarySlip(
  data: CompanyWorkspaceData,
  employee: Employee,
  customInputs: Map<CustomSalaryField, Double>?,
): PayrollRecord {
  val company = requireNotNull(data.selectedCompany) { "Select a company first." }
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
          val ready = (owned != null && owned.isNotEmpty()) ||
            (joined != null && joined.isNotEmpty()) ||
            (owned != null && memberships != null && joined != null)
          if (!ready) {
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
                repository.observeEmployees(ownerUid, cid, role).resilientSubStream("employees"),
                repository.observeAttendance(ownerUid, cid, role).resilientSubStream("attendance"),
                repository.observeAdvances(ownerUid, cid, role).resilientSubStream("advances"),
                repository.observeAdvanceTransactions(ownerUid, cid, role).resilientSubStream("advance_transactions"),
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
      RazorpayPaymentCoordinator.results.collect { outcome ->
        handleRazorpayOutcome(outcome)
      }
    }
  }

  private suspend fun handleRazorpayOutcome(outcome: RazorpayCheckoutResult) {
    when (outcome) {
      is RazorpayCheckoutResult.Success -> {
        val releaseBusy = acquireBusyToken()
        try {
          val req = outcome.request
          val verification = RazorpayBackendClient.verifyPaymentIfConfigured(
            paymentId = outcome.paymentId,
            orderId = outcome.orderId,
            signature = outcome.signature,
            environment = req.environment,
          )
          if (req.environment == RazorpayEnvironment.LIVE &&
            RazorpayConfig.isBackendConfigured() &&
            verification != "VERIFIED"
          ) {
            _feedbackMessage.value = "Live payment verification failed ($verification). Please check Razorpay Dashboard."
            return
          }
          if (req.purpose == "PLAN_UPGRADE") {
            val tier = PlanTier.entries.firstOrNull { it.name == req.referenceId } ?: PlanTier.STARTER
            repository.recordRazorpayPlanUpgradeSuccess(
              companyId = req.companyId,
              targetTier = tier,
              amountInr = req.amountInr,
              environment = req.environment,
              paymentId = outcome.paymentId,
              orderId = outcome.orderId,
              signature = outcome.signature,
              verificationStatus = verification,
            ).getOrThrow()
            _feedbackMessage.value = "Upgraded to ${tier.label} Plan via Razorpay ${req.environment.name} (${outcome.paymentId})"
          } else if (req.purpose == "SALARY_PAYOUT") {
            val data = (workspaceState.value as? UiState.Success)?.data
            val targetRecord = data?.payrollRecords?.firstOrNull { it.id == req.referenceId }
            val paid = targetRecord != null && runCatching {
              val periodRecords = data.payrollRecords.filter { it.periodKey == targetRecord.periodKey }
              repository.markRecordPaid(
                companyId = req.companyId,
                record = targetRecord,
                paymentMethod = "RAZORPAY",
                allPeriodRecords = periodRecords,
                razorpayPaymentId = outcome.paymentId,
                razorpayOrderId = outcome.orderId,
                razorpaySignature = outcome.signature,
                razorpayEnvironment = req.environment,
                verificationStatus = verification,
              ).getOrThrow()
            }.onFailure { Log.e(TAG, "Captured salary payment could not be recorded", it) }.isSuccess
            if (paid) {
              _feedbackMessage.value = "Paid ${formatInr(targetRecord!!.netPayable)} to ${targetRecord.employeeName} via Razorpay ${req.environment.name}"
            } else {
              // Money was captured: keep a ledger entry so it is never lost or paid a second time.
              repository.recordUnmatchedSalaryPayment(
                companyId = req.companyId,
                recordId = req.referenceId,
                description = req.description,
                amountInr = req.amountInr,
                environment = req.environment,
                paymentId = outcome.paymentId,
                orderId = outcome.orderId,
              ).getOrThrow()
              _feedbackMessage.value = "Razorpay payment ${outcome.paymentId} was received but the salary changed meanwhile. " +
                "It is saved as 'pending verification'. Do not pay this employee again; check the payment ledger."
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
        _feedbackMessage.value = "Razorpay: ${outcome.message}"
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
    launchWork("Company registered successfully", "register company", onResult = onResult) {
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
    launchWork("Company settings saved", "save company settings", onResult = onResult) {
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
          _joinLookupError.value = "No company was found with invite code ${joinCode.trim().uppercase()}. Double-check the code with your Company Owner and try again."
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
    launchWork("Join request sent to ${entry.companyName} Owner", "send join request", onResult = onResult) {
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
    launchWork("${request.requesterName} added as ${assignedRole.label}", onResult = onResult) {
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

  fun rejectJoinRequest(companyId: String, request: JoinRequest, onResult: (String?) -> Unit = {}) {
    launchWork("Join request from ${request.requesterName} declined", onResult = onResult) {
      repository.rejectJoinRequest(companyId, request).getOrThrow()
    }
  }

  fun addBranch(companyId: String, branch: Branch, onResult: (String?) -> Unit = {}) {
    val validation = FormValidators.validateBranchForm(branch.name, branch.phone.orEmpty())
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork("Branch ${branch.name} added", "add branch", onResult = onResult) {
      repository.addBranch(companyId, branch).getOrThrow()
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
    )
    if (!validation.isValid) {
      fail(validation.firstErrorMessage, onResult)
      return
    }
    launchWork(if (isNew) "${employee.name} added to team" else "${employee.name} updated", "save staff member", onResult = onResult) {
      repository.saveEmployee(companyId, employee, isNew, companyManagers).getOrThrow()
    }
  }

  fun deleteEmployee(company: Company, employee: Employee, keepFinancialHistory: Boolean, onResult: (String?) -> Unit = {}) {
    val msg = if (keepFinancialHistory) {
      "${employee.name} removed from active staff (financial history kept)"
    } else {
      "${employee.name} and all records deleted permanently"
    }
    launchWork(msg, onResult = onResult) {
      repository.deleteEmployee(company, employee, keepFinancialHistory).getOrThrow()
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
    onResult: (String?) -> Unit = {},
  ) {
    launchWork("Attendance submitted with Selfie, GPS & Time for approval", onResult = onResult) {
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
    launchWork(if (approve) "Attendance approved for ${record.employeeName}" else "Attendance rejected", onResult = onResult) {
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
        _feedbackMessage.value = buildString {
          append("Attendance ($status): ${r.created} added")
          if (r.updated > 0) append(", ${r.updated} updated")
          if (r.skipped > 0) append(", ${r.skipped} protected/locked skipped")
        }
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
    launchWork("Advance recorded for ${advance.employeeName}", onResult = onResult) {
      repository.disburseAdvance(companyId, advance, companyManagers, staffUid).getOrThrow()
    }
  }

  fun requestAdvance(company: Company, advance: Advance, onResult: (String?) -> Unit = {}) {
    launchWork("Advance request sent to Owner (processed next month after approval)", onResult = onResult) {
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
        !approve -> "Advance request rejected"
        recoverFromCurrentMonth -> "Advance approved (deduction can start this month)"
        else -> "Advance approved (recovery starts next month)"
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
    launchWork("Repayment recorded for ${advance.employeeName}", onResult = onResult) {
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
      WorkspaceRole.OWNER -> "Expense saved"
      else -> "Expense sent for Manager & Owner approval (same-month payroll)"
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
      if (approve) "Forwarded to Owner for final approval" else "Expense rejected by Manager",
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
    launchWork(if (approve) "Expense approved for same-month payroll" else "Expense rejected", onResult = onResult) {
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
    val company = data.selectedCompany ?: return fail("Select a company first.", onResult)
    val employee = data.employees.firstOrNull { it.id == record.employeeId } ?: return fail("This staff member no longer exists.", onResult)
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
    launchWork("Payroll adjustment saved for ${record.employeeName}", onResult = onResult) {
      repository.updateDraftPayrollRecord(company.id, record.periodKey, updated, periodRecords).getOrThrow()
    }
  }

  /** Generates one employee's slip for the selected month: automatic when [customInputs] is null. */
  fun saveSalarySlip(data: CompanyWorkspaceData, employee: Employee, customInputs: Map<CustomSalaryField, Double>?, onResult: (String?) -> Unit = {}) {
    val company = data.selectedCompany ?: return fail("Select a company first.", onResult)
    val slip = runCatching { buildSalarySlip(data, employee, customInputs) }.getOrElse {
      fail(it.message ?: "Check the salary values.", onResult)
      return
    }
    val kind = if (customInputs == null) "Automatic" else "Custom"
    launchWork("$kind salary slip saved for ${employee.name}", "generate salary slip", onResult = onResult) {
      repository.saveSinglePayrollRecord(company.id, slip).getOrThrow()
    }
  }

  /** Approves every draft salary of the selected month that this user may approve. */
  fun approveAllDraftPayroll(data: CompanyWorkspaceData) {
    val company = data.selectedCompany ?: return
    val drafts = data.salariesAwaitingMyApproval.filter { it.periodKey == data.selectedMonthKey }
    if (drafts.isEmpty()) {
      _feedbackMessage.value = "No draft salaries to approve."
      return
    }
    launchWork("Approved ${drafts.size} salaries (still unpaid)") {
      repository.approvePayrollRecords(company.id, drafts, company.userId).getOrThrow()
    }
  }

  fun approvePayrollRecord(data: CompanyWorkspaceData, record: PayrollRecord, onResult: (String?) -> Unit = {}) {
    val company = data.selectedCompany ?: return fail("Select a company first.", onResult)
    launchWork("Salary approved for ${record.employeeName}", "approve salary", onResult = onResult) {
      repository.approvePayrollRecords(company.id, listOf(record), company.userId).getOrThrow()
    }
  }

  fun reopenPayrollRecord(companyId: String, record: PayrollRecord, reason: String, onResult: (String?) -> Unit = {}) {
    launchWork("Salary reopened for ${record.employeeName}", "reopen salary", onResult = onResult) {
      repository.reopenPayrollRecord(companyId, record, reason).getOrThrow()
    }
  }

  fun createPayrollCorrection(companyId: String, record: PayrollRecord, amount: Double, reason: String, onResult: (String?) -> Unit = {}) {
    launchWork("Correction saved; it applies to ${record.employeeName}'s next payroll", "save salary correction", onResult = onResult) {
      repository.createPayrollCorrection(companyId, record, amount, reason).getOrThrow()
    }
  }

  // --- Bulk attendance for one or more employees over a date range ---

  private val _attendanceRangePreview = MutableStateFlow<Map<String, List<RangeDayPlan>>?>(null)
  val attendanceRangePreview: StateFlow<Map<String, List<RangeDayPlan>>?> = _attendanceRangePreview

  fun previewAttendanceRange(companyId: String, employees: List<Employee>, statusByDate: Map<String, String>) {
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
        val label = if (employees.size == 1) employees.first().name else "${employees.size} staff"
        _feedbackMessage.value = "$label: $totalCreated added, $totalUpdated updated, $totalSkipped skipped"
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
    launchWork("Document branding saved", "save branding", onResult = onResult) {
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
    val company = data.selectedCompany ?: return fail("Select a company first.", onResult)
    val periodRecords = data.payrollRecords.filter { it.periodKey == record.periodKey }
    launchWork("Payment recorded for ${record.employeeName}", onResult = onResult) {
      repository.markRecordPaid(company.id, record, method, periodRecords).getOrThrow()
    }
  }

  fun switchRazorpayEnvironment(company: Company, environment: RazorpayEnvironment, onResult: (String?) -> Unit = {}) {
    launchWork("Switched Razorpay gateway to ${environment.label}", onResult = onResult) {
      repository.updateRazorpayEnvironment(company, environment).getOrThrow()
    }
  }

  fun startPlanUpgradeRazorpayCheckout(
    activity: Activity,
    company: Company,
    targetTier: PlanTier,
    userEmail: String,
  ) {
    val env = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    if (targetTier.monthlyPriceInr <= 0.0) {
      _feedbackMessage.value = "Select Starter or Business plan to pay via Razorpay."
      return
    }
    if (!RazorpayConfig.isKeyConfigured(env)) {
      _feedbackMessage.value = if (env == RazorpayEnvironment.TEST) {
        "Online payment is not set up for Test mode yet. Ask your administrator to configure Razorpay."
      } else {
        "Online payment is not set up for Live mode yet. Switch to Test Sandbox or ask your administrator to configure Razorpay."
      }
      return
    }
    viewModelScope.launch {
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
          description = "${company.name} • ${targetTier.label} Monthly Plan",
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

  fun startPayrollRazorpayCheckout(
    activity: Activity,
    company: Company,
    record: PayrollRecord,
    userEmail: String,
  ) {
    val env = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    if (record.netPayable < 1.0) {
      _feedbackMessage.value = "Minimum Razorpay transaction amount is ₹1.00."
      return
    }
    if (!RazorpayConfig.isKeyConfigured(env)) {
      _feedbackMessage.value = if (env == RazorpayEnvironment.TEST) {
        "Online payment is not set up for Test mode yet. You can still record salary as Paid using UPI, Bank, or Cash."
      } else {
        "Online payment is not set up for Live mode yet. Switch to Test Sandbox or record the payout manually."
      }
      return
    }
    viewModelScope.launch {
      val releaseBusy = acquireBusyToken()
      try {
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
    launchWork("Payslip logged ($status) for ${record.employeeName}", "log payslip dispatch") {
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
    launchWork("Resent payslip to ${log.employeeName}", "resend payslip") {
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
        answer(message ?: "Something went wrong. Try again.")
      } finally {
        releaseBusy()
      }
    }
  }

  /** Reports a failure to the snackbar and to the open form, which then stays open with its input. */
  private fun fail(message: String?, onResult: (String?) -> Unit) {
    _feedbackMessage.value = message
    onResult(message ?: "Something went wrong. Try again.")
  }

  internal companion object {
    private const val TAG = "SalarySaathiVM"
    const val SLOW_SAVE_NOTICE_MS = 12_000L
    const val SLOW_SAVE_MESSAGE =
      // Some operations write in several steps; closing the app stops the steps not yet queued.
      "Still saving: the connection is slow or offline. Keep the app open. You will see a message when it is done."
  }
}
