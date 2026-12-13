package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ActionExecutionStatus
import com.example.ai.AiBotGateway
import com.example.ai.AiBotSessionState
import com.example.ai.AiChatTurn
import com.example.ai.AiModelSpec
import com.example.ai.BotActionType
import com.example.ai.FreeWebModelCandidate
import com.example.ai.JarvisLanguage
import com.example.ai.JarvisScreenTarget
import com.example.ai.ModelContextSnapshot
import com.example.ai.ModelHandoffEvent
import com.example.ai.ParsedBotAction
import com.example.ai.WebFreeModelDiscovery
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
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
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.RecoveryMode
import com.example.data.model.WhatsAppStatus
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.utils.PayslipPdfGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class JarvisAppBridge(
  val onSelectCompany: (String) -> Unit = {},
  val onSelectMonth: (String) -> Unit = {},
  val onNavigate: (JarvisScreenTarget) -> Unit = {},
  val onLaunchRazorpaySalaryPayout: ((PayrollRecord) -> Unit)? = null,
)

class AiBotViewModel(
  private val repository: SalarySaathiRepository,
  private val gateway: AiBotGateway = AiBotGateway(),
) : ViewModel() {

  private val _botState = MutableStateFlow(AiBotSessionState())
  val botState: StateFlow<AiBotSessionState> = _botState.asStateFlow()

  private val batchMutex = Mutex()
  private var loadedCompanyId: String? = null

  fun loadSessionIfNeeded(companyId: String?) {
    if (companyId.isNullOrBlank() || companyId == loadedCompanyId) return
    loadedCompanyId = companyId
    viewModelScope.launch {
      repository.loadAiSessionCheckpoint(companyId)
        .onSuccess { restored ->
          if (restored != null) {
            _botState.update { current ->
              current.copy(
                activeModel = restored.activeModel,
                requestThreshold = restored.requestThreshold,
                requestsOnActiveModel = restored.requestsOnActiveModel,
                tokensOnActiveModel = restored.tokensOnActiveModel,
                preferWebDiscoveryOnSwitch = restored.preferWebDiscoveryOnSwitch,
                autoSelectBestModel = restored.autoSelectBestModel,
                autoExecuteActions = restored.autoExecuteActions,
                selectedLanguageTag = restored.selectedLanguageTag,
                voiceReplyEnabled = restored.voiceReplyEnabled,
                contextSnapshot = restored.contextSnapshot,
              )
            }
          }
        }
        .onFailure { e ->
          if (e is CancellationException) throw e
          Log.w(TAG, "Unable to restore Jarvis session checkpoint", e)
        }
    }
  }

  fun sendMessage(
    rawPrompt: String,
    attachedPhotoUri: Uri?,
    context: Context,
    workspaceData: CompanyWorkspaceData,
    bridge: JarvisAppBridge = JarvisAppBridge(),
  ) {
    val prompt = rawPrompt.trim().ifBlank {
      if (attachedPhotoUri != null) "Understand this image and add the extracted staff, attendance, or expense to SalarySaathi." else return
    }
    val companyId = workspaceData.selectedCompany?.id

    viewModelScope.launch {
      val bitmap = if (attachedPhotoUri != null) loadScaledBitmap(context, attachedPhotoUri) else null
      val userTurn = AiChatTurn(
        role = "user",
        text = prompt,
        attachedPhotoLabel = if (attachedPhotoUri != null) "Attached Photo" else null,
      )

      _botState.update {
        it.copy(
          isSending = true,
          lastError = null,
          turns = it.turns + userTurn,
        )
      }

      try {
        val snapshotBefore = _botState.value
        val result = gateway.sendMessageWithRouting(
          userPrompt = prompt,
          attachedBitmap = bitmap,
          workspaceData = workspaceData,
          sessionState = snapshotBefore,
        )

        val newTurns = mutableListOf<AiChatTurn>()
        result.handoffEvent?.let { evt ->
          newTurns += AiChatTurn(
            role = "handoff",
            text = "Switched ${evt.fromModelId} -> ${evt.toModelId} (${evt.reason})",
            modelUsed = evt.toModelId,
            handoffEvent = evt,
          )
        }
        newTurns += AiChatTurn(
          role = "assistant",
          text = result.replyText,
          modelUsed = result.activeModel.id,
          parsedActions = result.parsedActions,
        )

        _botState.update { state ->
          state.copy(
            activeModel = result.activeModel,
            requestsOnActiveModel = result.requestsUsedOnActiveModel,
            tokensOnActiveModel = result.tokensUsedOnActiveModel,
            isSending = false,
            turns = state.turns + newTurns,
            handoffHistory = if (result.handoffEvent != null) state.handoffHistory + result.handoffEvent else state.handoffHistory,
            discoveredWebModels = result.discoveredWebModels.ifEmpty { state.discoveredWebModels },
            contextSnapshot = result.updatedContextSnapshot,
            lastDiscoverySource = result.discoverySourceSummary ?: state.lastDiscoverySource,
            bestModelReason = result.bestModelReason ?: state.bestModelReason,
          )
        }

        if (companyId != null) {
          repository.saveAiSessionCheckpoint(companyId, _botState.value)
        }

        if (_botState.value.autoExecuteActions) {
          val readyActions = result.parsedActions.filter { it.missingFields.isEmpty() }
          if (readyActions.isNotEmpty()) {
            executeBatchInternal(readyActions, workspaceData, context, bridge)
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Jarvis request timed out", e)
        val msg = "Jarvis request timed out. Please retry or tap Auto-Best Model."
        _botState.update {
          it.copy(
            isSending = false,
            lastError = msg,
            turns = it.turns + AiChatTurn(role = "assistant", text = msg, isError = true),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Jarvis send failed", e)
        val msg = e.localizedMessage ?: "Jarvis request failed. Check connection and try again."
        _botState.update {
          it.copy(
            isSending = false,
            lastError = msg,
            turns = it.turns + AiChatTurn(role = "assistant", text = msg, isError = true),
          )
        }
      }
    }
  }

  fun executeAction(
    action: ParsedBotAction,
    workspaceData: CompanyWorkspaceData,
    context: Context? = null,
    bridge: JarvisAppBridge = JarvisAppBridge(),
  ) {
    viewModelScope.launch {
      executeBatchInternal(listOf(action), workspaceData, context, bridge)
    }
  }

  fun executeAllPendingInTurn(
    turnId: String,
    workspaceData: CompanyWorkspaceData,
    context: Context? = null,
    bridge: JarvisAppBridge = JarvisAppBridge(),
  ) {
    val turn = _botState.value.turns.firstOrNull { it.id == turnId } ?: return
    val ready = turn.parsedActions.filter {
      it.status != ActionExecutionStatus.APPLIED && it.missingFields.isEmpty()
    }
    if (ready.isEmpty()) return
    viewModelScope.launch {
      executeBatchInternal(ready, workspaceData, context, bridge)
    }
  }

  private suspend fun executeBatchInternal(
    actions: List<ParsedBotAction>,
    workspaceData: CompanyWorkspaceData,
    context: Context?,
    bridge: JarvisAppBridge,
  ) = batchMutex.withLock {
    var workingCompany = workspaceData.selectedCompany
    val workingEmployees = workspaceData.employees.toMutableList()
    val workingAttendance = workspaceData.attendance.toMutableList()
    val workingAdvances = workspaceData.advances.toMutableList()
    val workingExpenses = workspaceData.expenses.toMutableList()
    val workingPayrollRecords = workspaceData.payrollRecords.toMutableList()
    val workingJoinRequests = workspaceData.pendingJoinRequests.toMutableList()

    for (action in actions) {
      val p = action.params
      runCatching {
        when (action.type) {
          BotActionType.REGISTER_COMPANY -> {
            val compName = p["companyName"]?.trim()?.takeIf { it.isNotBlank() }
              ?: error("Company name is required.")
            val bType = p["businessType"]?.trim()?.takeIf { it.isNotBlank() } ?: "General Business"
            val phone = p["mobile"]?.trim()?.takeIf { it.length >= 5 } ?: "+910000000000"
            val workDays = (p["workingDaysPerMonth"]?.toLongOrNull() ?: 26L).coerceIn(1L, 31L)
            val newCompany = Company(
              name = compName,
              businessType = bType,
              phone = phone,
              defaultWorkingDaysPerMonth = workDays,
            )
            val newId = repository.createCompany(newCompany, "Head Office").getOrThrow()
            workingCompany = newCompany.copy(id = newId, userId = workspaceData.currentUserId)
            bridge.onSelectCompany(newId)
            "Registered company '$compName' with Head Office"
          }

          BotActionType.UPDATE_COMPANY_SETTINGS -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can update company settings." }
            val updated = company.copy(
              name = p["companyName"]?.trim()?.takeIf { it.isNotBlank() } ?: company.name,
              businessType = p["businessType"]?.trim()?.takeIf { it.isNotBlank() } ?: company.businessType,
              phone = p["mobile"]?.trim()?.takeIf { it.length >= 5 } ?: company.phone,
              defaultWorkingDaysPerMonth = p["workingDaysPerMonth"]?.toLongOrNull()?.coerceIn(1L, 31L) ?: company.defaultWorkingDaysPerMonth,
              overtimeHourlyMultiplier = p["overtimeHourlyMultiplier"]?.toDoubleOrNull()?.coerceIn(0.5, 5.0) ?: company.overtimeHourlyMultiplier,
              epfEnabled = p["epfEnabled"]?.toBooleanStrictOrNull() ?: company.epfEnabled,
            )
            repository.updateCompany(updated).getOrThrow()
            workingCompany = updated
            "Updated settings for ${updated.name} (${updated.defaultWorkingDaysPerMonth} days/mo, OT ${updated.overtimeHourlyMultiplier}x, EPF ${if (updated.epfEnabled) "ON" else "OFF"})"
          }

          BotActionType.JOIN_COMPANY_BY_CODE -> {
            val code = p["joinCode"]?.trim()?.uppercase()?.takeIf { it.length >= 4 }
              ?: error("Provide a valid Company Invite Code.")
            val entry = repository.lookupCompanyByJoinCode(code).getOrThrow()
              ?: error("No company found for invite code '$code'.")
            val requesterName = p["employeeName"]?.trim()?.takeIf { it.isNotBlank() } ?: "Staff Member"
            val phone = p["mobile"]?.trim()?.takeIf { it.length >= 5 } ?: "+910000000000"
            repository.submitJoinRequest(entry, requesterName, phone, p["description"]).getOrThrow()
            "Sent join request to ${entry.companyName} ($code) for Owner approval"
          }

          BotActionType.APPROVE_JOIN_REQUEST -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can approve join requests." }
            val query = p["employeeName"]?.trim().orEmpty()
            val req = workingJoinRequests.firstOrNull {
              query.isBlank() || it.requesterName.contains(query, ignoreCase = true)
            } ?: error("No matching pending join request found.")
            val role = if (p["assignedRole"].equals("MANAGER", ignoreCase = true)) WorkspaceRole.MANAGER else WorkspaceRole.STAFF
            val daily = p["dailyWage"]?.toDoubleOrNull() ?: 0.0
            val monthly = p["monthlySalary"]?.toDoubleOrNull() ?: 0.0
            val empType = p["employmentType"]?.takeIf { it == EmploymentType.DAILY.name || it == EmploymentType.MONTHLY.name }
              ?: if (daily > 0.0 && monthly <= 0.0) EmploymentType.DAILY.name else EmploymentType.MONTHLY.name
            val wageOrSalary = if (empType == EmploymentType.DAILY.name) daily.coerceAtLeast(500.0) else monthly.coerceAtLeast(12000.0)
            repository.approveJoinRequest(
              company = company,
              request = req,
              assignedRole = role,
              employmentType = empType,
              wageOrSalary = wageOrSalary,
              existingEmployee = null,
              nextEmployeeCount = workingEmployees.size + 1,
            ).getOrThrow()
            workingJoinRequests.removeAll { it.id == req.id }
            "Approved ${req.requesterName} as ${role.label} ($empType ${formatInr(wageOrSalary)})"
          }

          BotActionType.REJECT_JOIN_REQUEST -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can reject join requests." }
            val query = p["employeeName"]?.trim().orEmpty()
            val req = workingJoinRequests.firstOrNull {
              query.isBlank() || it.requesterName.contains(query, ignoreCase = true)
            } ?: error("No matching pending join request found.")
            repository.rejectJoinRequest(company.id, req).getOrThrow()
            workingJoinRequests.removeAll { it.id == req.id }
            "Declined join request from ${req.requesterName}"
          }

          BotActionType.ADD_EMPLOYEE -> {
            val company = workingCompany ?: error("Register or select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can add staff." }
            val name = p["employeeName"]?.trim()?.takeIf { it.isNotBlank() } ?: error("Employee name is required.")
            val cleanedMobile = p["mobile"]?.replace(Regex("[\\s-]+"), "")?.trim()
            val mobile = cleanedMobile?.takeIf { it.length >= 5 } ?: "+910000000000"
            val dailyWage = p["dailyWage"]?.toDoubleOrNull() ?: 0.0
            val monthlySalary = p["monthlySalary"]?.toDoubleOrNull() ?: 0.0
            val empType = p["employmentType"]?.takeIf { it == EmploymentType.DAILY.name || it == EmploymentType.MONTHLY.name }
              ?: if (dailyWage > 0.0 && monthlySalary <= 0.0) EmploymentType.DAILY.name else EmploymentType.MONTHLY.name
            val nextNum = workingEmployees.size + 1
            val code = "EMP-${nextNum.toString().padStart(3, '0')}"
            val emp = Employee(
              employeeCode = code,
              name = name,
              mobile = mobile,
              whatsappNumber = mobile,
              employmentType = empType,
              joiningDate = p["date"]?.takeIf { it.length >= 8 } ?: currentDateIso(),
              dailyWage = if (empType == EmploymentType.DAILY.name) dailyWage else 0.0,
              monthlySalary = if (empType == EmploymentType.MONTHLY.name) monthlySalary else 0.0,
              overtimeHourlyRate = p["overtimeHourlyRate"]?.toDoubleOrNull() ?: 0.0,
              epfApplicable = p["epfApplicable"]?.toBooleanStrictOrNull() ?: false,
              upiId = p["upiId"]?.trim(),
              department = p["department"],
              designation = p["designation"],
            )
            val newEmpId = repository.saveEmployee(company.id, emp, isNew = true, companyManagers = company.managerUids).getOrThrow()
            workingEmployees += emp.copy(id = newEmpId, userId = company.userId.ifBlank { workspaceData.currentUserId }, companyId = company.id)
            val rateText = if (empType == EmploymentType.DAILY.name) "${formatInr(emp.dailyWage)}/day" else "${formatInr(emp.monthlySalary)}/mo"
            "Added $name ($code, $empType • $rateText)"
          }

          BotActionType.UPDATE_EMPLOYEE_SALARY -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can update staff salary." }
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Could not find staff '${p["employeeName"].orEmpty()}'.")
            val newDaily = p["dailyWage"]?.toDoubleOrNull()
            val newMonthly = p["monthlySalary"]?.toDoubleOrNull()
            val newType = p["employmentType"]?.takeIf { it == EmploymentType.DAILY.name || it == EmploymentType.MONTHLY.name }
              ?: when {
                newDaily != null && newDaily > 0.0 -> EmploymentType.DAILY.name
                newMonthly != null && newMonthly > 0.0 -> EmploymentType.MONTHLY.name
                else -> emp.employmentType
              }
            val updated = emp.copy(
              employmentType = newType,
              dailyWage = newDaily ?: emp.dailyWage,
              monthlySalary = newMonthly ?: emp.monthlySalary,
              overtimeHourlyRate = p["overtimeHourlyRate"]?.toDoubleOrNull() ?: emp.overtimeHourlyRate,
              epfApplicable = p["epfApplicable"]?.toBooleanStrictOrNull() ?: emp.epfApplicable,
              upiId = p["upiId"]?.trim() ?: emp.upiId,
              designation = p["designation"] ?: emp.designation,
              department = p["department"] ?: emp.department,
            )
            repository.saveEmployee(company.id, updated, isNew = false, companyManagers = company.managerUids).getOrThrow()
            val idx = workingEmployees.indexOfFirst { it.id == emp.id }
            if (idx >= 0) workingEmployees[idx] = updated
            val rateText = if (updated.employmentType == EmploymentType.DAILY.name) "${formatInr(updated.dailyWage)}/day" else "${formatInr(updated.monthlySalary)}/mo"
            "Updated ${updated.name} salary to $rateText"
          }

          BotActionType.DELETE_EMPLOYEE -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can delete staff." }
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Could not find staff '${p["employeeName"].orEmpty()}'.")
            val keepHistory = p["keepFinancialHistory"]?.toBooleanStrictOrNull() ?: true
            repository.deleteEmployee(company, emp, keepFinancialHistory = keepHistory).getOrThrow()
            if (keepHistory) {
              val idx = workingEmployees.indexOfFirst { it.id == emp.id }
              if (idx >= 0) workingEmployees[idx] = emp.copy(status = EmployeeStatus.INACTIVE.name)
              "Removed ${emp.name} from active staff (kept previous financial history)"
            } else {
              workingEmployees.removeAll { it.id == emp.id }
              "Permanently deleted ${emp.name} and all their financial records"
            }
          }

          BotActionType.MARK_ATTENDANCE -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can mark direct attendance via Jarvis." }
            val status = p["attendanceStatus"]?.takeIf { s -> AttendanceStatus.entries.any { it.name == s } }
              ?: AttendanceStatus.PRESENT.name
            val date = p["date"]?.takeIf { it.length >= 8 } ?: currentDateIso()
            val targetName = p["employeeName"]?.trim().orEmpty()
            val ot = p["overtimeHours"]?.toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0

            if (targetName.equals("ALL", ignoreCase = true)) {
              val active = workingEmployees.filter { it.status == EmployeeStatus.ACTIVE.name }
              require(active.isNotEmpty()) { "No active staff found." }
              repository.bulkMarkAttendance(company.id, active, date, status, ot, company.managerUids).getOrThrow()
              active.forEach { emp ->
                val rec = AttendanceRecord(
                  id = "${emp.id}_$date",
                  employeeId = emp.id,
                  employeeName = emp.name,
                  staffUid = emp.staffUid,
                  managerUids = company.managerUids,
                  date = date,
                  monthKey = date.take(7),
                  status = status,
                  approvalStatus = AttendanceApprovalStatus.APPROVED.name,
                  overtimeHours = ot,
                )
                workingAttendance.removeAll { it.employeeId == emp.id && it.date == date }
                workingAttendance += rec
              }
              "Marked all ${active.size} active staff $status on $date"
            } else {
              val emp = resolveEmployee(workingEmployees, targetName)
                ?: error("Could not find staff '${targetName.ifBlank { "?" }}'.")
              val rec = AttendanceRecord(
                id = "${emp.id}_$date",
                employeeId = emp.id,
                employeeName = emp.name,
                staffUid = emp.staffUid,
                managerUids = emp.managerUids.ifEmpty { company.managerUids },
                date = date,
                monthKey = date.take(7),
                status = status,
                approvalStatus = AttendanceApprovalStatus.APPROVED.name,
                overtimeHours = ot,
                notes = "Automated by SalarySaathi Jarvis",
              )
              repository.recordAttendance(company.id, rec, company.managerUids, emp.staffUid).getOrThrow()
              workingAttendance.removeAll { it.employeeId == emp.id && it.date == date }
              workingAttendance += rec
              "Marked ${emp.name} $status on $date" + if (ot > 0.0) " (OT ${ot}h)" else ""
            }
          }

          BotActionType.REVIEW_ATTENDANCE_REQUEST -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER || workspaceData.myRole == WorkspaceRole.MANAGER) {
              "Only Owner or Manager can review attendance requests."
            }
            val ownerUid = company.userId.ifBlank { workspaceData.currentUserId }
            val query = p["employeeName"]?.trim().orEmpty()
            val approve = p["approve"]?.toBooleanStrictOrNull() ?: true
            val reason = p["description"]?.trim()?.takeIf { it.isNotBlank() } ?: if (!approve) "Rejected via Jarvis" else null
            val pendingList = workspaceData.pendingAttendanceForApproval
            val targetRecs = if (query.equals("ALL", ignoreCase = true) || query.isBlank()) {
              pendingList
            } else {
              pendingList.filter { it.employeeName.contains(query, ignoreCase = true) }
            }
            require(targetRecs.isNotEmpty()) { "No matching pending attendance request found." }
            targetRecs.forEach { rec ->
              repository.approveOrRejectAttendance(
                ownerUid = ownerUid,
                companyId = company.id,
                record = rec,
                approve = approve,
                approverRole = workspaceData.myRole,
                rejectionReason = reason,
              ).getOrThrow()
            }
            val verb = if (approve) "Approved" else "Rejected"
            "$verb ${targetRecs.size} attendance request(s)"
          }

          BotActionType.ADD_EXPENSE -> {
            val company = workingCompany ?: error("Select a company first.")
            val ownerUid = company.userId.ifBlank { workspaceData.currentUserId }
            val amount = p["amount"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: error("Valid expense amount (> ₹0) required.")
            val desc = p["description"]?.trim()?.takeIf { it.isNotBlank() } ?: "Added via Jarvis"
            val category = p["expenseCategory"]?.takeIf { c -> ExpenseCategory.selectable.any { it.name == c } }
              ?: ExpenseCategory.MISCELLANEOUS.name
            val date = p["date"]?.takeIf { it.length >= 8 } ?: currentDateIso()
            val emp = if (workspaceData.myRole == WorkspaceRole.OWNER) {
              resolveEmployee(workingEmployees, p["employeeName"]) ?: workingEmployees.firstOrNull()
            } else {
              workspaceData.myEmployee ?: resolveEmployee(workingEmployees, p["employeeName"])
            } ?: error("Add or select an employee for this expense.")

            val expStatus = if (workspaceData.myRole == WorkspaceRole.OWNER) ExpenseStatus.APPROVED.name else ExpenseStatus.PENDING_MANAGER.name
            val exp = Expense(
              employeeId = emp.id,
              employeeName = emp.name,
              staffUid = emp.staffUid,
              managerUids = company.managerUids,
              category = category,
              description = desc,
              amount = amount,
              transactionDate = date,
              status = expStatus,
            )
            val newId = repository.submitExpense(ownerUid, company.id, exp, workspaceData.myRole, company.managerUids, emp.staffUid).getOrThrow()
            workingExpenses += exp.copy(id = newId)
            "Added ${formatInr(amount)} $category expense for ${emp.name}"
          }

          BotActionType.REVIEW_EXPENSE -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER || workspaceData.myRole == WorkspaceRole.MANAGER) {
              "Only Owner or Manager can review expenses."
            }
            val ownerUid = company.userId.ifBlank { workspaceData.currentUserId }
            val query = p["employeeName"]?.trim().orEmpty()
            val approve = p["approve"]?.toBooleanStrictOrNull() ?: true
            val reason = p["description"]?.trim()?.takeIf { it.isNotBlank() } ?: if (!approve) "Rejected via Jarvis" else null
            val pending = workspaceData.pendingExpensesForMyReview
            val targets = if (query.equals("ALL", ignoreCase = true) || query.isBlank()) {
              pending
            } else {
              pending.filter { it.employeeName.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true) }
            }
            require(targets.isNotEmpty()) { "No matching pending expense found for review." }
            targets.forEach { exp ->
              if (workspaceData.myRole == WorkspaceRole.MANAGER) {
                repository.managerReviewExpense(ownerUid, company.id, exp, approve, reason).getOrThrow()
              } else {
                repository.reviewExpense(company.id, exp, approve, reason).getOrThrow()
              }
            }
            val verb = if (approve) {
              if (workspaceData.myRole == WorkspaceRole.MANAGER) "Forwarded to Owner" else "Approved"
            } else "Rejected"
            "$verb ${targets.size} expense claim(s)"
          }

          BotActionType.ADD_ADVANCE -> {
            val company = workingCompany ?: error("Select a company first.")
            val ownerUid = company.userId.ifBlank { workspaceData.currentUserId }
            val amount = p["amount"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: error("Valid advance amount (> ₹0) required.")
            val recoveryMode = p["recoveryMode"]?.takeIf { m -> RecoveryMode.entries.any { it.name == m } }
              ?: RecoveryMode.FULL_NEXT_PAYROLL.name
            val installment = p["installmentAmount"]?.toDoubleOrNull() ?: amount
            val desc = p["description"]?.trim()?.takeIf { it.isNotBlank() } ?: "Advance via Jarvis"
            val date = p["date"]?.takeIf { it.length >= 8 } ?: currentDateIso()
            val emp = if (workspaceData.myRole == WorkspaceRole.OWNER) {
              resolveEmployee(workingEmployees, p["employeeName"])
            } else {
              workspaceData.myEmployee ?: resolveEmployee(workingEmployees, p["employeeName"])
            } ?: error("Specify an employee name for the advance.")

            val adv = Advance(
              employeeId = emp.id,
              employeeName = emp.name,
              staffUid = emp.staffUid,
              managerUids = company.managerUids,
              amount = amount,
              disbursementDate = date,
              recoveryMode = recoveryMode,
              installmentAmount = installment,
              reason = desc,
            )
            if (workspaceData.myRole == WorkspaceRole.OWNER) {
              val id = repository.disburseAdvance(company.id, adv, company.managerUids, emp.staffUid).getOrThrow()
              workingAdvances += adv.copy(id = id, remainingBalance = amount, status = AdvanceStatus.ACTIVE.name)
              "Disbursed ${formatInr(amount)} advance to ${emp.name}"
            } else {
              repository.requestAdvance(ownerUid, company, adv).getOrThrow()
              "Requested ${formatInr(amount)} advance for ${emp.name} (pending Owner approval)"
            }
          }

          BotActionType.REVIEW_ADVANCE_REQUEST -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can approve or reject advance requests." }
            val query = p["employeeName"]?.trim().orEmpty()
            val approve = p["approve"]?.toBooleanStrictOrNull() ?: true
            val reason = p["description"]?.trim()?.takeIf { it.isNotBlank() } ?: if (!approve) "Declined via Jarvis" else null
            val pending = workspaceData.pendingAdvancesForOwner
            val targets = if (query.equals("ALL", ignoreCase = true) || query.isBlank()) {
              pending
            } else {
              pending.filter { it.employeeName.contains(query, ignoreCase = true) }
            }
            require(targets.isNotEmpty()) { "No matching pending advance request found." }
            targets.forEach { adv ->
              repository.reviewAdvanceRequest(
                companyId = company.id,
                advance = adv,
                approve = approve,
                recoveryMode = p["recoveryMode"] ?: adv.recoveryMode,
                installmentAmount = p["installmentAmount"]?.toDoubleOrNull() ?: adv.installmentAmount,
                rejectionReason = reason,
              ).getOrThrow()
            }
            "${if (approve) "Approved" else "Declined"} ${targets.size} advance request(s)"
          }

          BotActionType.RECORD_ADVANCE_REPAYMENT -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can record advance repayments." }
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Specify the employee name for advance repayment.")
            val activeAdv = workingAdvances.firstOrNull {
              it.employeeId == emp.id && it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0
            } ?: error("No active advance balance found for ${emp.name}.")
            val repayAmt = p["amount"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
              ?: activeAdv.remainingBalance
            val clamped = repayAmt.coerceAtMost(activeAdv.remainingBalance)
            val note = p["description"]?.trim()?.ifBlank { "Repayment via Jarvis" } ?: "Repayment via Jarvis"
            repository.recordManualRepayment(company.id, activeAdv, clamped, note).getOrThrow()
            val idx = workingAdvances.indexOfFirst { it.id == activeAdv.id }
            if (idx >= 0) {
              val rem = (activeAdv.remainingBalance - clamped).coerceAtLeast(0.0)
              workingAdvances[idx] = activeAdv.copy(
                recoveredAmount = activeAdv.recoveredAmount + clamped,
                remainingBalance = rem,
                status = if (rem <= 0.0) AdvanceStatus.SETTLED.name else AdvanceStatus.ACTIVE.name,
              )
            }
            "Recorded ${formatInr(clamped)} advance repayment from ${emp.name}"
          }

          BotActionType.ADD_BRANCH -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can add branches." }
            val name = p["branchName"]?.trim()?.takeIf { it.isNotBlank() }
              ?: p["employeeName"]?.trim()?.takeIf { it.isNotBlank() }
              ?: error("Branch name is required.")
            repository.addBranch(
              company.id,
              Branch(name = name, address = p["branchAddress"], phone = p["branchPhone"], isHeadOffice = false),
            ).getOrThrow()
            "Added branch '$name'"
          }

          BotActionType.CALCULATE_PAYROLL -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can calculate payroll." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val activeStaff = workingEmployees.filter { it.status == EmployeeStatus.ACTIVE.name }
            require(activeStaff.isNotEmpty()) { "Add at least one active employee first." }

            val calculated = activeStaff.map { emp ->
              PayrollEngine.calculateEmployeePayroll(
                company = company,
                employee = emp,
                periodKey = periodKey,
                attendanceRecords = workingAttendance,
                activeAdvances = workingAdvances,
                approvedExpenses = workingExpenses,
                pendingCorrections = workspaceData.payrollAdjustments,
              )
            }
            repository.generateDraftPayroll(company.id, periodKey, calculated).getOrThrow()
            workingPayrollRecords.removeAll { it.periodKey == periodKey && it.paymentStatus == PaymentStatus.PENDING.name }
            calculated.forEach { rec ->
              if (workingPayrollRecords.none { it.id == rec.id }) workingPayrollRecords += rec
            }
            bridge.onSelectMonth(periodKey)
            val totalNet = calculated.sumOf { it.netPayable }
            "Calculated ${monthLabel(periodKey)} payroll for ${calculated.size} staff (Total Net: ${formatInr(totalNet)})"
          }

          BotActionType.ADJUST_PAYROLL -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can adjust payroll." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Specify an employee name to adjust salary.")
            val periodRecs = workingPayrollRecords.filter { it.periodKey == periodKey }
            val targetRec = periodRecs.firstOrNull { it.employeeId == emp.id }
              ?: error("Calculate draft payroll for ${monthLabel(periodKey)} first.")

            val bonus = p["bonusAmount"]?.toDoubleOrNull() ?: p["amount"]?.toDoubleOrNull() ?: targetRec.bonusAmount
            val incentive = p["incentiveAmount"]?.toDoubleOrNull() ?: targetRec.incentiveAmount
            val deductions = p["otherDeductions"]?.toDoubleOrNull() ?: targetRec.otherDeductions
            val totalAdvDue = workingAdvances.filter { it.employeeId == emp.id && it.status == AdvanceStatus.ACTIVE.name }.sumOf { it.remainingBalance }

            val linkedCorrections = PayrollEngine.linkedCorrectionsTotal(targetRec, workspaceData.payrollAdjustments)
            val updated = PayrollEngine.recalculateWithAdjustments(
              existing = targetRec,
              company = company,
              employee = emp,
              totalOutstandingAdvance = totalAdvDue,
              adjustments = PayrollAdjustments(
                bonusAmount = bonus,
                incentiveAmount = incentive,
                otherAdditions = targetRec.otherAdditions,
                loanRecovery = targetRec.loanRecovery,
                otherDeductions = deductions,
                previousPeriodAdjustment = targetRec.previousPeriodAdjustment - linkedCorrections,
                adjustmentReason = p["description"] ?: "Adjusted via SalarySaathi Jarvis",
              ),
              correctionsTotal = linkedCorrections,
            )
            repository.updateDraftPayrollRecord(company.id, periodKey, updated, periodRecs).getOrThrow()
            val idx = workingPayrollRecords.indexOfFirst { it.id == updated.id }
            if (idx >= 0) workingPayrollRecords[idx] = updated
            "Updated ${emp.name} salary in ${monthLabel(periodKey)}: Net ${formatInr(updated.netPayable)}"
          }

          BotActionType.APPROVE_PAYROLL -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can approve payroll." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val periodRecs = workingPayrollRecords.filter { it.periodKey == periodKey }
            require(periodRecs.isNotEmpty()) { "Calculate draft payroll for ${monthLabel(periodKey)} first." }

            // Approval is per employee: approve one named employee, or every draft of the month.
            val approveEmp = resolveEmployee(workingEmployees, p["employeeName"])
            val drafts = periodRecs.filter {
              it.paymentStatus == PaymentStatus.PENDING.name && (approveEmp == null || it.employeeId == approveEmp.id)
            }
            require(drafts.isNotEmpty()) { "No draft salaries to approve in ${monthLabel(periodKey)}." }
            repository.approvePayrollRecords(company.id, drafts).getOrThrow()
            drafts.forEach { rec ->
              val idx = workingPayrollRecords.indexOfFirst { it.id == rec.id }
              if (idx >= 0) workingPayrollRecords[idx] = rec.copy(paymentStatus = PaymentStatus.APPROVED.name)
            }
            bridge.onSelectMonth(periodKey)
            "Approved ${drafts.size} salaries for ${monthLabel(periodKey)} (still unpaid and can be reopened)"
          }

          BotActionType.REVERSE_PAYROLL -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can reverse payroll records." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Specify an employee name to reverse payroll.")
            val rec = workingPayrollRecords.firstOrNull { it.periodKey == periodKey && it.employeeId == emp.id }
              ?: error("No payroll record found for ${emp.name} in ${monthLabel(periodKey)}.")
            val reason = p["description"]?.trim()?.ifBlank { "Correction via Jarvis" } ?: "Correction via Jarvis"
            // Approved salaries are reopened for editing; paid salaries need a correction in the Payroll screen.
            repository.reopenPayrollRecord(company.id, rec, reason).getOrThrow()
            "Reopened ${monthLabel(periodKey)} salary for ${emp.name} ($reason)"
          }

          BotActionType.MARK_SALARY_PAID -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can record salary payouts." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val periodRecs = workingPayrollRecords.filter { it.periodKey == periodKey }
            val method = p["paymentMethod"]?.uppercase()?.takeIf {
              it in setOf("CASH", "UPI", "BANK_TRANSFER", "RAZORPAY")
            } ?: "UPI"

            val emp = resolveEmployee(workingEmployees, p["employeeName"])
            val approvedTargets = if (emp != null) {
              periodRecs.filter { it.employeeId == emp.id }
            } else {
              periodRecs.filter { it.paymentStatus == PaymentStatus.APPROVED.name }
            }
            require(approvedTargets.isNotEmpty()) {
              "No approved salary record found in ${monthLabel(periodKey)}. Approve payroll first."
            }

            val payableTargets = approvedTargets.filter { it.paymentStatus == PaymentStatus.APPROVED.name }
            require(payableTargets.isNotEmpty()) {
              "Salary for ${approvedTargets.first().employeeName} is ${approvedTargets.first().paymentStatus}; approve payroll before paying."
            }

            if (method == "RAZORPAY" && bridge.onLaunchRazorpaySalaryPayout != null) {
              val firstRec = payableTargets.first()
              bridge.onLaunchRazorpaySalaryPayout.invoke(firstRec)
              "Launched Razorpay payout for ${firstRec.employeeName} (${formatInr(firstRec.netPayable)})"
            } else {
              var totalPaid = 0.0
              payableTargets.forEach { rec ->
                repository.markRecordPaid(company.id, rec, method, periodRecs).getOrThrow()
                totalPaid += rec.netPayable
                val idx = workingPayrollRecords.indexOfFirst { it.id == rec.id }
                if (idx >= 0) workingPayrollRecords[idx] = rec.copy(paymentStatus = PaymentStatus.PAID.name, paymentMethod = method)
              }
              "Paid ${payableTargets.size} staff (${formatInr(totalPaid)}) via $method"
            }
          }

          BotActionType.GENERATE_PAYSLIP -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can issue payslips." }
            val periodKey = resolvePeriodKey(p["periodKey"], workspaceData.selectedMonthKey)
            val periodRecs = workingPayrollRecords.filter { it.periodKey == periodKey }
            val emp = resolveEmployee(workingEmployees, p["employeeName"])
              ?: error("Specify an employee name to generate/send payslip.")
            val rec = periodRecs.firstOrNull { it.employeeId == emp.id }
              ?: error("Calculate ${monthLabel(periodKey)} payroll for ${emp.name} first.")

            val fileName = context?.let { ctx ->
              PayslipPdfGenerator.generatePayslipPdf(ctx, company, emp, rec).fileName
            } ?: "Payslip_${rec.employeeCode}_${rec.periodKey}.pdf"

            repository.recordPayslipAndWhatsAppDispatch(
              companyId = company.id,
              record = rec,
              whatsappStatus = WhatsAppStatus.SENT.name,
              pdfFileName = fileName,
              messagePreview = "Salary Slip ${monthLabel(rec.periodKey)}: Net Payable ${formatInr(rec.netPayable)}",
            ).getOrThrow()
            "Generated PDF $fileName & logged WhatsApp payslip for ${rec.employeeName}"
          }

          BotActionType.SWITCH_RAZORPAY_MODE -> {
            val company = workingCompany ?: error("Select a company first.")
            require(workspaceData.myRole == WorkspaceRole.OWNER) { "Only Company Owner can switch Razorpay environment." }
            val env = if (p["razorpayEnvironment"].equals("LIVE", ignoreCase = true)) {
              RazorpayEnvironment.LIVE
            } else {
              RazorpayEnvironment.TEST
            }
            repository.updateRazorpayEnvironment(company, env).getOrThrow()
            workingCompany = company.copy(razorpayEnvironment = env.name)
            "Switched Razorpay billing & payouts to ${env.label}"
          }

          BotActionType.NAVIGATE_SCREEN -> {
            val target = runCatching {
              JarvisScreenTarget.valueOf(p["targetScreen"]?.uppercase().orEmpty())
            }.getOrNull() ?: JarvisScreenTarget.PAYROLL
            bridge.onNavigate(target)
            "Opened ${target.label}"
          }
        }
      }.onSuccess { message ->
        updateActionResult(action.id, ActionExecutionStatus.APPLIED, message)
        _botState.update { state ->
          state.copy(
            contextSnapshot = state.contextSnapshot.copy(
              appliedActions = (state.contextSnapshot.appliedActions + message).takeLast(12),
            ),
          )
        }
        workingCompany?.id?.let { cid ->
          repository.saveAiSessionCheckpoint(cid, _botState.value)
        }
      }.onFailure { e ->
        if (e is CancellationException) throw e
        Log.e(TAG, "Jarvis action failed", e)
        updateActionResult(
          action.id,
          ActionExecutionStatus.FAILED,
          e.localizedMessage ?: "Failed to apply action.",
        )
      }
    }
  }

  fun autoSelectBestModelNow(companyId: String?) {
    viewModelScope.launch {
      _botState.update { it.copy(isDiscoveringWebModels = true, lastError = null) }
      try {
        val transition = gateway.discoverAndSelectBestOverall(_botState.value)
        val switched = transition.nextModel.id != _botState.value.activeModel.id
        _botState.update { state ->
          state.copy(
            isDiscoveringWebModels = false,
            activeModel = transition.nextModel,
            requestsOnActiveModel = if (switched) 0 else state.requestsOnActiveModel,
            tokensOnActiveModel = if (switched) gateway.estimateTokens(transition.preservedSnapshot.rollingSummary) else state.tokensOnActiveModel,
            discoveredWebModels = transition.discoveredWebModels,
            lastDiscoverySource = transition.discoverySummary,
            bestModelReason = transition.bestModelReason,
            contextSnapshot = transition.preservedSnapshot,
            handoffHistory = if (switched) state.handoffHistory + transition.event else state.handoffHistory,
            turns = if (switched) {
              state.turns + AiChatTurn(
                role = "handoff",
                text = "Auto-Best Model: ${transition.nextModel.displayName} (Score ${transition.nextModel.qualityScore}/100)",
                modelUsed = transition.nextModel.id,
                handoffEvent = transition.event,
              )
            } else {
              state.turns
            },
          )
        }
        if (companyId != null) {
          repository.saveAiSessionCheckpoint(companyId, _botState.value)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Auto-Best Model scan failed", e)
        _botState.update {
          it.copy(
            isDiscoveringWebModels = false,
            lastError = e.localizedMessage ?: "Unable to scan best models right now.",
          )
        }
      }
    }
  }

  fun discoverWebFreeModels(switchImmediately: Boolean, companyId: String?) {
    viewModelScope.launch {
      _botState.update { it.copy(isDiscoveringWebModels = true, lastError = null) }
      try {
        if (switchImmediately) {
          val transition = gateway.discoverAndSwitchManually(_botState.value)
          val handoffTurn = AiChatTurn(
            role = "handoff",
            text = "Switched ${transition.event.fromModelId} -> ${transition.event.toModelId} with context carried over",
            modelUsed = transition.nextModel.id,
            handoffEvent = transition.event,
          )
          _botState.update { state ->
            state.copy(
              isDiscoveringWebModels = false,
              activeModel = transition.nextModel,
              requestsOnActiveModel = 0,
              tokensOnActiveModel = gateway.estimateTokens(transition.preservedSnapshot.rollingSummary),
              discoveredWebModels = transition.discoveredWebModels,
              lastDiscoverySource = transition.discoverySummary,
              bestModelReason = transition.bestModelReason,
              contextSnapshot = transition.preservedSnapshot,
              handoffHistory = state.handoffHistory + transition.event,
              turns = state.turns + handoffTurn,
            )
          }
        } else {
          val res = WebFreeModelDiscovery.discoverFreeModels()
          _botState.update {
            it.copy(
              isDiscoveringWebModels = false,
              discoveredWebModels = res.candidates,
              lastDiscoverySource = if (res.sourcesQueried.isNotEmpty()) {
                "Ranked ${res.candidates.size} free web models (${res.sourcesQueried.size} live sources)"
              } else {
                res.warnings.firstOrNull() ?: "No reachable web catalogs"
              },
            )
          }
        }
        if (companyId != null) {
          repository.saveAiSessionCheckpoint(companyId, _botState.value)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Web free model discovery failed", e)
        _botState.update {
          it.copy(
            isDiscoveringWebModels = false,
            lastError = e.localizedMessage ?: "Failed to query free web models.",
          )
        }
      }
    }
  }

  fun switchToCandidate(candidate: FreeWebModelCandidate, companyId: String?) {
    val current = _botState.value
    val nextModel = candidate.toAiModelSpec(current.requestThreshold)
    val preserved = current.contextSnapshot.copy(
      sourceModelId = current.activeModel.id,
      updatedAtMs = System.currentTimeMillis(),
    )
    val evt = ModelHandoffEvent(
      fromModelId = current.activeModel.id,
      toModelId = nextModel.id,
      reason = "Selected ${candidate.displayName} (Score ${candidate.qualityScore}/100)",
      carriedSummary = preserved.rollingSummary.ifBlank { "Context state preserved for ${nextModel.displayName}" },
      carriedTurnCount = preserved.recentTurns.size,
      carriedTokenEstimate = preserved.totalTokenEstimate,
      discoveredFromUrl = candidate.sourceCatalogUrl,
    )
    applyManualModelSwitch(nextModel, preserved, evt, companyId)
  }

  fun switchToBuiltInGemini(model: AiModelSpec, companyId: String?) {
    val current = _botState.value
    val nextModel = model.copy(requestThreshold = current.requestThreshold)
    val preserved = current.contextSnapshot.copy(
      sourceModelId = current.activeModel.id,
      updatedAtMs = System.currentTimeMillis(),
    )
    val evt = ModelHandoffEvent(
      fromModelId = current.activeModel.id,
      toModelId = nextModel.id,
      reason = "Switched model with full context handoff (Score ${nextModel.qualityScore}/100)",
      carriedSummary = preserved.rollingSummary.ifBlank { "Context state preserved for ${nextModel.displayName}" },
      carriedTurnCount = preserved.recentTurns.size,
      carriedTokenEstimate = preserved.totalTokenEstimate,
    )
    applyManualModelSwitch(nextModel, preserved, evt, companyId)
  }

  private fun applyManualModelSwitch(
    nextModel: AiModelSpec,
    preserved: ModelContextSnapshot,
    evt: ModelHandoffEvent,
    companyId: String?,
  ) {
    _botState.update { state ->
      state.copy(
        activeModel = nextModel,
        requestsOnActiveModel = 0,
        tokensOnActiveModel = gateway.estimateTokens(preserved.rollingSummary),
        bestModelReason = "Selected ${nextModel.displayName} (Score ${nextModel.qualityScore}/100)",
        contextSnapshot = preserved,
        handoffHistory = state.handoffHistory + evt,
        turns = state.turns + AiChatTurn(
          role = "handoff",
          text = "Switched ${evt.fromModelId} -> ${evt.toModelId} (${evt.reason})",
          modelUsed = nextModel.id,
          handoffEvent = evt,
        ),
      )
    }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun setLanguage(language: JarvisLanguage, companyId: String?) {
    _botState.update { it.copy(selectedLanguageTag = language.localeTag) }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun toggleVoiceReply(enabled: Boolean, companyId: String?) {
    _botState.update { it.copy(voiceReplyEnabled = enabled) }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun toggleAutoSelectBestModel(enabled: Boolean, companyId: String?) {
    _botState.update { it.copy(autoSelectBestModel = enabled) }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun setThreshold(threshold: Int, companyId: String?) {
    val clamped = threshold.coerceIn(1, 50)
    _botState.update {
      it.copy(
        requestThreshold = clamped,
        activeModel = it.activeModel.copy(requestThreshold = clamped),
      )
    }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun togglePreferWebDiscovery(enabled: Boolean, companyId: String?) {
    _botState.update { it.copy(preferWebDiscoveryOnSwitch = enabled) }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun toggleAutoExecuteActions(enabled: Boolean, companyId: String? = null) {
    _botState.update { it.copy(autoExecuteActions = enabled) }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  fun clearError() {
    _botState.update { it.copy(lastError = null) }
  }

  fun resetConversation(companyId: String?) {
    _botState.update {
      it.copy(
        turns = emptyList(),
        handoffHistory = emptyList(),
        requestsOnActiveModel = 0,
        tokensOnActiveModel = 0,
        contextSnapshot = ModelContextSnapshot(sourceModelId = it.activeModel.id),
        lastError = null,
      )
    }
    if (companyId != null) {
      viewModelScope.launch { repository.saveAiSessionCheckpoint(companyId, _botState.value) }
    }
  }

  private fun updateActionResult(
    actionId: String,
    status: ActionExecutionStatus,
    message: String,
  ) {
    _botState.update { state ->
      state.copy(
        turns = state.turns.map { turn ->
          if (turn.parsedActions.none { it.id == actionId }) turn
          else turn.copy(
            parsedActions = turn.parsedActions.map { act ->
              if (act.id == actionId) act.copy(status = status, resultMessage = message) else act
            },
          )
        },
      )
    }
  }

  private fun resolveEmployee(employees: List<Employee>, nameQuery: String?): Employee? {
    val q = nameQuery?.trim()?.lowercase().orEmpty()
    if (q.isBlank()) return null
    return employees.firstOrNull { it.name.equals(q, ignoreCase = true) || it.employeeCode.equals(q, ignoreCase = true) }
      ?: employees.firstOrNull { it.name.lowercase().contains(q) || q.contains(it.name.lowercase()) }
  }

  private fun resolvePeriodKey(rawPeriod: String?, fallback: String): String {
    val cleaned = rawPeriod?.trim().orEmpty()
    return if (cleaned.matches(Regex("\\d{4}-\\d{2}"))) cleaned else fallback
  }

  private suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val decoded = BitmapFactory.decodeStream(stream) ?: return@use null
        val maxDim = 1024
        val w = decoded.width
        val h = decoded.height
        if (w <= maxDim && h <= maxDim) {
          decoded
        } else {
          val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
          Bitmap.createScaledBitmap(decoded, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
        }
      }
    }.getOrNull()
  }

  private companion object {
    const val TAG = "AiBotViewModel"
  }
}
