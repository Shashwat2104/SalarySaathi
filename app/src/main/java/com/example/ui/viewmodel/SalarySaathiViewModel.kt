package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Advance
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.PayrollPeriod
import com.example.data.model.PayrollRecord
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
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
  val companies: List<Company> = emptyList(),
  val selectedCompany: Company? = null,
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
)

private data class CompanySubCollections(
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

  private val companiesFlow: Flow<List<Company>> = repository.observeCompanies()

  private val activeCompanyFlow: Flow<Pair<List<Company>, Company?>> =
    combine(companiesFlow, selectedCompanyId) { companies, pickedId ->
      val active = companies.firstOrNull { it.id == pickedId } ?: companies.firstOrNull()
      companies to active
    }

  private val subCollectionsFlow: Flow<CompanySubCollections> =
    activeCompanyFlow.flatMapLatest { (_, company) ->
      if (company == null) {
        flowOf(CompanySubCollections())
      } else {
        val cid = company.id
        val coreFlow = combine(
          repository.observeBranches(cid),
          repository.observeEmployees(cid),
          repository.observeAttendance(cid),
          repository.observeAdvances(cid),
          repository.observeAdvanceTransactions(cid),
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
          repository.observeExpenses(cid),
          repository.observePayrollPeriods(cid),
          repository.observePayrollRecords(cid),
          repository.observeWhatsAppLogs(cid),
          repository.observeAuditLogs(cid),
        ) { expenses, periods, records, waLogs, auditLogs ->
          CompanySubCollections(
            expenses = expenses,
            payrollPeriods = periods,
            payrollRecords = records,
            whatsappLogs = waLogs,
            auditLogs = auditLogs,
          )
        }
        combine(coreFlow, financeFlow) { core, fin ->
          core.copy(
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
      activeCompanyFlow,
      subCollectionsFlow,
      selectedMonthKey,
      selectedAttendanceDate,
    ) { (companies, activeCompany), subs, monthKey, attDate ->
      CompanyWorkspaceData(
        companies = companies,
        selectedCompany = activeCompany,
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

  fun selectCompany(companyId: String) {
    selectedCompanyId.value = companyId
  }

  fun selectMonthKey(monthKey: String) {
    selectedMonthKey.value = monthKey
  }

  fun selectAttendanceDate(date: String) {
    selectedAttendanceDate.value = date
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

  fun addBranch(companyId: String, branch: Branch) {
    launchWork("Branch ${branch.name} added") {
      repository.addBranch(companyId, branch).getOrThrow()
    }
  }

  fun saveEmployee(companyId: String, employee: Employee, isNew: Boolean) {
    launchWork(if (isNew) "${employee.name} added to team" else "${employee.name} updated") {
      repository.saveEmployee(companyId, employee, isNew).getOrThrow()
    }
  }

  fun recordAttendance(companyId: String, record: AttendanceRecord) {
    launchWork("Attendance updated for ${record.employeeName}") {
      repository.recordAttendance(companyId, record).getOrThrow()
    }
  }

  fun bulkMarkAttendance(companyId: String, employees: List<Employee>, date: String, status: String) {
    val activeEmployees = employees.filter { it.status == EmployeeStatus.ACTIVE.name }
    if (activeEmployees.isEmpty()) {
      _feedbackMessage.value = "No active employees to mark."
      return
    }
    launchWork("Marked ${activeEmployees.size} staff as $status") {
      repository.bulkMarkAttendance(companyId, activeEmployees, date, status).getOrThrow()
    }
  }

  fun disburseAdvance(companyId: String, advance: Advance) {
    launchWork("Advance recorded for ${advance.employeeName}") {
      repository.disburseAdvance(companyId, advance).getOrThrow()
    }
  }

  fun recordManualRepayment(companyId: String, advance: Advance, amount: Double, note: String) {
    launchWork("Repayment recorded for ${advance.employeeName}") {
      repository.recordManualRepayment(companyId, advance, amount, note).getOrThrow()
    }
  }

  fun submitExpense(companyId: String, expense: Expense) {
    launchWork("Expense submitted for approval") {
      repository.submitExpense(companyId, expense).getOrThrow()
    }
  }

  fun reviewExpense(companyId: String, expense: Expense, approve: Boolean, reason: String? = null) {
    launchWork(if (approve) "Expense approved for next payroll" else "Expense rejected") {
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
