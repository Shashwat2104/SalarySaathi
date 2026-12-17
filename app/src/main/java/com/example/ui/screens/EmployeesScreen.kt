package com.example.ui.screens

import androidx.compose.foundation.layout.heightIn
import com.example.data.model.WorkspaceRole
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.activity.compose.BackHandler
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.UserRole
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.domain.FormValidationResult
import com.example.domain.FormValidators
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.CollapsibleOptionalSection
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ConfirmAndWaitDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.ScreenTopHeader
import com.example.ui.components.StatusPill
import com.example.domain.planStatus
import com.example.ui.components.PlanStaffLine
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.nextEmployeeNumber

// These texts are stored as they are shown.
private val GENDER_OPTIONS = listOf("Male", "Female", "Other")
private val MARITAL_STATUS_OPTIONS = listOf("Single", "Married", "Divorced", "Widowed")
private val BLOOD_GROUP_OPTIONS = listOf("O+", "A+", "B+", "AB+", "O-", "A-", "B-", "AB-")

/** Staff list filter value for staff with no branch, or with a branch that was deleted. */
internal const val STAFF_NO_BRANCH = "NO_BRANCH"

/** A null [branchFilter] keeps all staff. */
internal fun filterStaffByBranch(employees: List<Employee>, branchIds: Set<String>, branchFilter: String?): List<Employee> =
  when (branchFilter) {
    null -> employees
    STAFF_NO_BRANCH -> employees.filter { it.branchId !in branchIds }
    else -> employees.filter { it.branchId == branchFilter }
  }

@Composable
fun EmployeesScreen(
  data: CompanyWorkspaceData,
  onSaveEmployee: (Employee, Boolean, (String?) -> Unit) -> Unit,
  onDeleteEmployee: (Employee, Boolean, (String?) -> Unit) -> Unit,
  onOpenEmployeeLedger: (Employee) -> Unit,
  externalTriggerAdd: Boolean,
  onResetExternalTriggerAdd: () -> Unit,
  onChangeAccess: (Employee, WorkspaceRole?, (String?) -> Unit) -> Unit = { _, _, _ -> },
  notificationBell: @Composable () -> Unit = {},
  onOpenPlans: () -> Unit = {},
  // Called instead of the Add form when all staff places are in use.
  onPlanLimit: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val plan = data.selectedCompany?.takeIf { data.employeesLoaded }?.let { planStatus(it, data.employees) }
  var searchQuery by remember { mutableStateOf("") }
  var filterType by remember { mutableStateOf("ALL") }
  var pickedBranchFilter by remember { mutableStateOf<String?>(null) }
  val branchIds = remember(data.branches) { data.branches.map { it.id }.toSet() }
  val showBranchFilter = data.branches.size > 1
  val hasStaffWithoutBranch = data.employees.any { it.branchId !in branchIds }
  // A branch that is deleted, or belongs to another company, must not leave an empty list.
  val branchFilter = pickedBranchFilter?.takeIf {
    showBranchFilter && (it in branchIds || (it == STAFF_NO_BRANCH && hasStaffWithoutBranch))
  }
  // Saved by id so the open form survives a rotation or a font-size change.
  var editingEmployeeId by rememberSaveable { mutableStateOf<String?>(null) }
  val editingEmployee = editingEmployeeId?.let { id -> data.employees.firstOrNull { it.id == id } }
  var showAddSheet by rememberSaveable { mutableStateOf(false) }
  var deletingEmployee by remember { mutableStateOf<Employee?>(null) }
  var accessEmployee by remember { mutableStateOf<Employee?>(null) }

  fun openAddForm() {
    if (plan?.isFull == true) {
      onPlanLimit()
    } else {
      editingEmployeeId = null
      showAddSheet = true
    }
  }

  if (externalTriggerAdd) {
    if (!showAddSheet) openAddForm()
    onResetExternalTriggerAdd()
  }

  val filteredEmployees = remember(data.employees, searchQuery, filterType, branchIds, branchFilter) {
    filterStaffByBranch(data.employees, branchIds, branchFilter).filter { emp ->
      val matchesSearch =
        searchQuery.isBlank() ||
          emp.name.contains(searchQuery, ignoreCase = true) ||
          emp.employeeCode.contains(searchQuery, ignoreCase = true) ||
          (emp.department ?: "").contains(searchQuery, ignoreCase = true)
      val matchesType = when (filterType) {
        "DAILY" -> emp.employmentType == EmploymentType.DAILY.name
        "MONTHLY" -> emp.employmentType == EmploymentType.MONTHLY.name
        "ACTIVE" -> emp.status == EmployeeStatus.ACTIVE.name
        "INACTIVE" -> emp.status == EmployeeStatus.INACTIVE.name
        else -> true
      }
      matchesSearch && matchesType
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    // Same insets as the other tabs, so the title does not sit lower here.
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
      if (data.selectedCompany != null) {
        FloatingActionButton(
          onClick = { openAddForm() },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.testTag("add_employee_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = stringResource(R.string.people_add_employee_cd))
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
    ) {
      ScreenTopHeader(
        title = stringResource(R.string.people_staff_title),
        subtitle = stringResource(
          R.string.people_staff_subtitle,
          data.employees.count { it.status == EmployeeStatus.ACTIVE.name },
          data.employees.size,
        ),
        trailing = { notificationBell() },
      )
      if (plan != null) PlanStaffLine(plan = plan, onAction = onOpenPlans)
      Spacer(Modifier.height(10.dp))

      // Clean Minimal Search Bar
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
          if (searchQuery.isNotBlank()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = stringResource(R.string.people_clear_search_cd), modifier = Modifier.size(18.dp))
            }
          }
        },
        placeholder = { Text(stringResource(R.string.people_search_placeholder)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("search_employees_input"),
      )

      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          "ALL" to R.string.people_filter_all,
          "ACTIVE" to R.string.people_status_active,
          "DAILY" to R.string.people_filter_daily,
          "MONTHLY" to R.string.people_filter_monthly,
          "INACTIVE" to R.string.people_status_inactive,
        ).forEach { (key, labelRes) ->
          FilterChip(
            selected = filterType == key,
            onClick = { filterType = key },
            label = { Text(stringResource(labelRes), maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }
      if (showBranchFilter) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          buildList<Pair<String?, String>> {
            add(null to stringResource(R.string.staff_details_all_branches))
            data.branches.forEach { add(it.id to it.name) }
            if (hasStaffWithoutBranch) add(STAFF_NO_BRANCH to stringResource(R.string.staff_details_no_branch))
          }.forEach { (key, label) ->
            FilterChip(
              selected = branchFilter == key,
              onClick = { pickedBranchFilter = key },
              label = { Text(label, maxLines = 1) },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.testTag("staff_branch_filter_${key ?: "all"}"),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))

      if (filteredEmployees.isEmpty()) {
        MinimalEmptyState(
          icon = Icons.Outlined.Groups,
          title = stringResource(if (data.employees.isEmpty()) R.string.people_empty_title else R.string.people_no_match_title),
          subtitle = stringResource(
            if (data.employees.isEmpty()) R.string.people_empty_subtitle else R.string.people_no_match_subtitle,
          ),
          actionLabel = if (data.employees.isEmpty() && data.selectedCompany != null) stringResource(R.string.people_add_first_staff) else null,
          onAction = if (data.employees.isEmpty() && data.selectedCompany != null) {
            { openAddForm() }
          } else {
            null
          },
          modifier = Modifier.padding(top = 12.dp),
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredEmployees, key = { it.id }) { emp ->
            EmployeeRowCard(
              employee = emp,
              onOpenLedger = { onOpenEmployeeLedger(emp) },
              onEdit = {
                editingEmployeeId = emp.id
                showAddSheet = true
              },
            )
          }
        }
      }
    }
  }

  // An edit whose staff member is gone must not reopen as an empty Add form.
  if (showAddSheet && (editingEmployeeId == null || editingEmployee != null)) {
    EmployeeFormSheet(
      existing = editingEmployee,
      branches = data.branches,
      nextEmployeeNumber = nextEmployeeNumber(data.employees),
      workingDaysPerMonth = data.selectedCompany?.defaultWorkingDaysPerMonth?.takeIf { it > 0 } ?: 26L,
      onDismiss = { showAddSheet = false },
      onRequestDelete = { emp ->
        showAddSheet = false
        deletingEmployee = emp
      },
      // A separate dialog, because the open form would save the old role over the new one.
      onRequestAccess = { emp ->
        showAddSheet = false
        accessEmployee = emp
      },
      onSave = { emp, onResult -> onSaveEmployee(emp, editingEmployee == null, onResult) },
    )
  }

  accessEmployee?.let { emp ->
    AppAccessDialog(
      employee = emp,
      isManager = emp.staffUid in data.selectedCompany?.managerUids.orEmpty(),
      onChange = { newRole, done -> onChangeAccess(emp, newRole, done) },
      onDismiss = { accessEmployee = null },
    )
  }

  deletingEmployee?.let { emp ->
    val paymentCount = remember(data.payrollRecords, emp.id) {
      data.payrollRecords.count { it.employeeId == emp.id }
    }
    DeleteEmployeeDialog(
      employee = emp,
      payrollCount = paymentCount,
      onDismiss = { deletingEmployee = null },
      onConfirm = { keepFinancialHistory, done ->
        onDeleteEmployee(emp, keepFinancialHistory) { err ->
          if (err == null) deletingEmployee = null
          done(err)
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeeRowCard(
  employee: Employee,
  onOpenLedger: () -> Unit,
  onEdit: () -> Unit,
) {
  MinimalCard(
    onClick = onOpenLedger,
    contentPadding = 14.dp,
    modifier = Modifier.testTag("employee_card_${employee.employeeCode}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      InitialsAvatar(name = employee.name)

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = employee.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (employee.status == EmployeeStatus.INACTIVE.name) {
            StatusPill(text = stringResource(R.string.people_status_inactive), tone = PillTone.NEUTRAL)
          }
        }

        val subtitle = listOfNotNull(
          employee.designation?.takeIf { it.isNotBlank() },
          employee.branchName?.takeIf { it.isNotBlank() },
          employee.employeeCode.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        // FlowRow puts the advance on its own line when both do not fit (360 dp, large text).
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val rateText = if (employee.isDaily) {
            stringResource(R.string.people_rate_per_day, formatInr(employee.dailyWage))
          } else {
            stringResource(R.string.people_rate_per_month, formatInr(employee.monthlySalary))
          }
          Text(
            text = rateText,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (employee.outstandingAdvance > 0.0) {
            Text(
              text = stringResource(R.string.people_advance_short, formatInr(employee.outstandingAdvance)),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_employee_${employee.employeeCode}")) {
          Icon(
            Icons.Outlined.Edit,
            contentDescription = stringResource(R.string.people_edit_employee_cd, employee.name),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}

/** One optional choice. A tap on the selected chip clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionalChoiceChips(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
  Text(label, style = MaterialTheme.typography.labelLarge)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    options.forEach { option ->
      FilterChip(
        selected = selected == option,
        onClick = { onSelect(if (selected == option) "" else option) },
        label = { Text(option, maxLines = 1) },
        modifier = Modifier.testTag("employee_choice_$option"),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmployeeFormSheet(
  existing: Employee?,
  branches: List<Branch>,
  nextEmployeeNumber: Int,
  onDismiss: () -> Unit,
  onRequestDelete: (Employee) -> Unit = {},
  onRequestAccess: (Employee) -> Unit = {},
  workingDaysPerMonth: Long = 26L,
  onSave: (Employee, (String?) -> Unit) -> Unit,
) {
  // Read once: repeating existing?.id as a key in each field makes the Kotlin compiler run out of memory.
  val existingId = existing?.id
  var isSubmitting by remember(existingId) { mutableStateOf(false) }
  var employeeCode by rememberSaveable(existingId) {
    mutableStateOf(existing?.employeeCode ?: "EMP-${nextEmployeeNumber.toString().padStart(3, '0')}")
  }
  var name by rememberSaveable(existingId) { mutableStateOf(existing?.name ?: "") }
  var mobile by rememberSaveable(existingId) { mutableStateOf(existing?.mobile ?: "") }
  var whatsapp by rememberSaveable(existingId) { mutableStateOf(existing?.whatsappNumber ?: "") }
  var department by rememberSaveable(existingId) { mutableStateOf(existing?.department ?: "") }
  var designation by rememberSaveable(existingId) { mutableStateOf(existing?.designation ?: "") }
  var employmentType by rememberSaveable(existingId) { mutableStateOf(existing?.employmentType ?: "") }
  var role by rememberSaveable(existingId) { mutableStateOf(existing?.role ?: UserRole.EMPLOYEE.name) }
  var joiningDate by rememberSaveable(existingId) { mutableStateOf(existing?.joiningDate ?: currentDateIso()) }
  var effectiveDate by rememberSaveable(existingId) { mutableStateOf(existing?.salaryEffectiveDate ?: currentDateIso()) }
  var wageOrSalary by rememberSaveable(existingId) {
    val amt = if (existing?.employmentType == EmploymentType.DAILY.name) existing.dailyWage else existing?.monthlySalary ?: 0.0
    mutableStateOf(if (amt > 0.0) plainAmount(amt) else "")
  }
  var otRate by rememberSaveable(existingId) {
    mutableStateOf(if ((existing?.overtimeHourlyRate ?: 0.0) > 0.0) plainAmount(existing!!.overtimeHourlyRate) else "")
  }
  var saveError by remember(existingId) { mutableStateOf<String?>(null) }
  var epfApplicable by rememberSaveable(existingId) { mutableStateOf(existing?.epfApplicable ?: false) }
  var bankAcc by rememberSaveable(existingId) { mutableStateOf(existing?.bankAccountNumber ?: "") }
  var ifsc by rememberSaveable(existingId) { mutableStateOf(existing?.ifscCode ?: "") }
  var upiId by rememberSaveable(existingId) { mutableStateOf(existing?.upiId ?: "") }
  var dateOfBirth by rememberSaveable(existingId) { mutableStateOf(existing?.dateOfBirth ?: "") }
  var gender by rememberSaveable(existingId) { mutableStateOf(existing?.gender ?: "") }
  var maritalStatus by rememberSaveable(existingId) { mutableStateOf(existing?.maritalStatus ?: "") }
  var bloodGroup by rememberSaveable(existingId) { mutableStateOf(existing?.bloodGroup ?: "") }
  var emergencyName by rememberSaveable(existingId) { mutableStateOf(existing?.emergencyContactName ?: "") }
  var emergencyRelation by rememberSaveable(existingId) { mutableStateOf(existing?.emergencyContactRelation ?: "") }
  var emergencyPhone by rememberSaveable(existingId) { mutableStateOf(existing?.emergencyContactPhone ?: "") }
  var selectedBranchId by rememberSaveable(existingId, branches) {
    // Auto-pick only when there is exactly one branch; with several the owner must choose.
    mutableStateOf(existing?.branchId ?: branches.singleOrNull()?.id ?: "")
  }
  var activeStatus by rememberSaveable(existingId) { mutableStateOf(existing?.status ?: EmployeeStatus.ACTIVE.name) }
  var leavingDate by rememberSaveable(existingId) { mutableStateOf(existing?.leavingDate ?: "") }
  var showMoreDetails by rememberSaveable(existingId) { mutableStateOf(existing != null) }
  var fieldErrors by remember(existingId) { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by rememberSaveable(existingId) { mutableStateOf(false) }

  // Back, Cancel, a scrim tap or a swipe must not drop typed data without a question.
  fun formValues() = listOf(
    employeeCode, name, mobile, whatsapp, department, designation, employmentType, role,
    joiningDate, effectiveDate, wageOrSalary, otRate, epfApplicable, bankAcc, ifsc, upiId, activeStatus, selectedBranchId,
    dateOfBirth, gender, maritalStatus, bloodGroup, emergencyName, emergencyRelation, emergencyPhone,
    // Only saved when inactive, so Inactive and back to Active is not a change.
    if (activeStatus == EmployeeStatus.INACTIVE.name) leavingDate else "",
  )
  // Saved too, so a rotation does not make the restored typed values the new baseline.
  // Keyed by branches too, as selectedBranchId is, so a late branch load does not count as a change.
  val initialValues = rememberSaveable(existingId, branches) { ArrayList<Any>(formValues()) }
  var showDiscardConfirm by rememberSaveable(existingId) { mutableStateOf(false) }
  var openAccessAfterDiscard by rememberSaveable(existingId) { mutableStateOf(false) }
  fun requestClose() {
    when {
      isSubmitting -> Unit
      formValues() != initialValues -> showDiscardConfirm = true
      else -> onDismiss()
    }
  }
  // Swiping the sheet away during a save would hide its result.
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { target ->
      when {
        target != SheetValue.Hidden -> true
        isSubmitting -> false
        formValues() != initialValues -> {
          showDiscardConfirm = true
          false
        }
        else -> true
      }
    },
  )

  if (showDiscardConfirm) {
    ConfirmActionDialog(
      title = stringResource(if (existing == null) R.string.people_discard_new_title else R.string.people_discard_edit_title),
      message = stringResource(R.string.people_discard_message),
      confirmLabel = stringResource(R.string.people_discard_confirm),
      cancelLabel = stringResource(R.string.people_keep_editing),
      confirmTestTag = "employee_form_discard_confirm",
      cancelTestTag = "employee_form_keep_editing",
      onConfirm = {
        showDiscardConfirm = false
        if (openAccessAfterDiscard) existing?.let(onRequestAccess) else onDismiss()
      },
      onDismiss = {
        showDiscardConfirm = false
        openAccessAfterDiscard = false
      },
    )
  }

  // revalidate() is not composable, so it reads the text from here.
  val branchRequiredMessage = stringResource(R.string.people_branch_required)
  val leavingRequiredMessage = stringResource(R.string.people_leaving_date_required)
  val leavingBeforeJoiningMessage = stringResource(R.string.people_leaving_date_before_joining)
  val nameFocus = remember { FocusRequester() }
  val mobileFocus = remember { FocusRequester() }
  val salaryFocus = remember { FocusRequester() }
  val codeFocus = remember { FocusRequester() }
  val otFocus = remember { FocusRequester() }
  val whatsappFocus = remember { FocusRequester() }
  val upiFocus = remember { FocusRequester() }
  val bankFocus = remember { FocusRequester() }
  val ifscFocus = remember { FocusRequester() }
  val emergencyPhoneFocus = remember { FocusRequester() }

  fun revalidate(
    curName: String = name,
    curMobile: String = mobile,
    curWhatsapp: String = whatsapp,
    curType: String = employmentType,
    curSalary: String = wageOrSalary,
    curCode: String = employeeCode,
    curOt: String = otRate,
    curJoining: String = joiningDate,
    curEffective: String = effectiveDate,
    curUpi: String = upiId,
    curBank: String = bankAcc,
    curIfsc: String = ifsc,
    curBranchId: String = selectedBranchId,
    curStatus: String = activeStatus,
    curLeaving: String = leavingDate,
    curBirth: String = dateOfBirth,
    curEmergencyName: String = emergencyName,
    curEmergencyRelation: String = emergencyRelation,
    curEmergencyPhone: String = emergencyPhone,
  ): FormValidationResult {
    val base = FormValidators.validateEmployeeForm(
      name = curName,
      mobile = curMobile,
      whatsapp = curWhatsapp,
      employmentType = curType,
      wageOrSalary = curSalary,
      employeeCode = curCode,
      otRate = curOt,
      joiningDate = curJoining,
      effectiveDate = curEffective,
      upiId = curUpi,
      bankAccount = curBank,
      ifsc = curIfsc,
      dateOfBirth = curBirth,
      emergencyContactName = curEmergencyName,
      emergencyContactRelation = curEmergencyRelation,
      emergencyContactPhone = curEmergencyPhone,
    )
    val inactive = curStatus == EmployeeStatus.INACTIVE.name
    return when {
      // With several branches a new staff member must get one on purpose (finding B19).
      existing == null && branches.size > 1 && curBranchId.isBlank() ->
        FormValidationResult(base.fieldErrors + ("branch" to branchRequiredMessage))
      inactive && curLeaving.isBlank() ->
        FormValidationResult(base.fieldErrors + ("leavingDate" to leavingRequiredMessage))
      inactive && curLeaving < curJoining ->
        FormValidationResult(base.fieldErrors + ("leavingDate" to leavingBeforeJoiningMessage))
      else -> base
    }
  }

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    // Material 3 1.3.0 hides the sheet on Back without asking confirmValueChange,
    // so Back is handled by the BackHandler below.
    properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
  ) {
    BackHandler { requestClose() }
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(if (existing == null) R.string.people_form_title_add else R.string.people_form_title_edit),
        style = MaterialTheme.typography.headlineSmall,
      )
      Text(
        text = stringResource(R.string.people_form_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Essential 4 fields first — quick & friendly!
      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          if (hasSubmitted) fieldErrors = revalidate(curName = it).fieldErrors
        },
        label = { Text(stringResource(R.string.people_full_name_label)) },
        placeholder = { Text(stringResource(R.string.people_full_name_placeholder)) },
        isError = fieldErrors.containsKey("name"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["name"],
            testTagName = "employee_name_error",
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(nameFocus)
          .testTag("employee_name_input"),
      )

      OutlinedTextField(
        value = mobile,
        onValueChange = {
          mobile = it
          if (hasSubmitted) fieldErrors = revalidate(curMobile = it).fieldErrors
        },
        label = { Text(stringResource(R.string.people_mobile_label)) },
        placeholder = { Text(stringResource(R.string.people_mobile_placeholder)) },
        isError = fieldErrors.containsKey("mobile"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["mobile"],
            testTagName = "employee_mobile_error",
          )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(mobileFocus)
          .testTag("employee_mobile_input"),
      )

      Text(stringResource(R.string.people_pay_type_label), style = MaterialTheme.typography.labelLarge)
      // Chips take their own width and wrap, so large text does not touch the chip border.
      FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FilterChip(
          selected = employmentType == EmploymentType.DAILY.name,
          onClick = {
            employmentType = EmploymentType.DAILY.name
            if (hasSubmitted) fieldErrors = revalidate(curType = EmploymentType.DAILY.name).fieldErrors
          },
          label = { Text(stringResource(R.string.people_daily_wage)) },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("chip_daily_wage"),
        )
        FilterChip(
          selected = employmentType == EmploymentType.MONTHLY.name,
          onClick = {
            employmentType = EmploymentType.MONTHLY.name
            if (hasSubmitted) fieldErrors = revalidate(curType = EmploymentType.MONTHLY.name).fieldErrors
          },
          label = { Text(stringResource(R.string.people_monthly_salary)) },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("chip_monthly_salary"),
        )
      }
      fieldErrors["employmentType"]?.let {
        FieldValidationText(errorMessage = it, testTagName = "employee_pay_type_error")
      }

      // Shows the other unit, so a monthly figure typed as a daily wage is easy to see (finding B2).
      val rateValue = wageOrSalary.toDoubleOrNull()
      val rateHint = when {
        rateValue == null || rateValue <= 0.0 -> null
        employmentType == EmploymentType.DAILY.name ->
          pluralStringResource(
            R.plurals.people_rate_hint_month,
            workingDaysPerMonth.toInt(),
            workingDaysPerMonth.toInt(),
            formatInr(rateValue * workingDaysPerMonth),
          )
        employmentType == EmploymentType.MONTHLY.name ->
          pluralStringResource(
            R.plurals.people_rate_hint_day,
            workingDaysPerMonth.toInt(),
            workingDaysPerMonth.toInt(),
            formatInr(rateValue / workingDaysPerMonth),
          )
        else -> null
      }
      OutlinedTextField(
        value = wageOrSalary,
        onValueChange = {
          val filtered = it.filter { ch -> ch.isDigit() || ch == '.' }
          wageOrSalary = filtered
          if (hasSubmitted) fieldErrors = revalidate(curSalary = filtered).fieldErrors
        },
        label = {
          Text(
            stringResource(
              when (employmentType) {
                EmploymentType.DAILY.name -> R.string.people_daily_wage_label
                EmploymentType.MONTHLY.name -> R.string.people_monthly_salary_label
                else -> R.string.people_pay_amount_label
              },
            ),
          )
        },
        isError = fieldErrors.containsKey("wageOrSalary"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["wageOrSalary"],
            helperText = rateHint,
            testTagName = "employee_salary_error",
          )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(salaryFocus)
          .testTag("employee_salary_input"),
      )

      // Progressive Disclosure for all optional details
      CollapsibleOptionalSection(
        title = stringResource(R.string.people_more_details),
        expanded = showMoreDetails,
        onToggle = { showMoreDetails = !showMoreDetails },
      ) {
        // Stacked, not side by side: the overtime label does not fit a half-width field at 360 dp.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = employeeCode,
            onValueChange = {
              employeeCode = it
              if (hasSubmitted) fieldErrors = revalidate(curCode = it).fieldErrors
            },
            label = { Text(stringResource(R.string.people_staff_id_label)) },
            isError = fieldErrors.containsKey("employeeCode"),
            supportingText = { FieldValidationText(fieldErrors["employeeCode"]) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .focusRequester(codeFocus),
          )
          OutlinedTextField(
            value = otRate,
            onValueChange = {
              val filtered = it.filter { ch -> ch.isDigit() || ch == '.' }
              otRate = filtered
              if (hasSubmitted) fieldErrors = revalidate(curOt = filtered).fieldErrors
            },
            label = { Text(stringResource(R.string.people_ot_rate_label)) },
            isError = fieldErrors.containsKey("otRate"),
            supportingText = { FieldValidationText(fieldErrors["otRate"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .focusRequester(otFocus),
          )
        }

        OutlinedTextField(
          value = whatsapp,
          onValueChange = {
            whatsapp = it
            if (hasSubmitted) fieldErrors = revalidate(curWhatsapp = it).fieldErrors
          },
          label = { Text(stringResource(R.string.people_other_whatsapp_label)) },
          placeholder = { Text(stringResource(R.string.people_other_whatsapp_placeholder)) },
          isError = fieldErrors.containsKey("whatsapp"),
          supportingText = { FieldValidationText(fieldErrors["whatsapp"]) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(whatsappFocus),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = department,
            onValueChange = { department = it },
            label = { Text(stringResource(R.string.people_department_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = designation,
            onValueChange = { designation = it },
            label = { Text(stringResource(R.string.people_designation_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
        }

        if (branches.isNotEmpty()) {
          Text(
            stringResource(
              if (existing == null && branches.size > 1) R.string.people_branch_label_required else R.string.people_branch_label,
            ),
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            branches.forEach { branch ->
              FilterChip(
                selected = selectedBranchId == branch.id,
                onClick = {
                  selectedBranchId = branch.id
                  if (hasSubmitted) fieldErrors = revalidate(curBranchId = branch.id).fieldErrors
                },
                label = { Text(branch.name, maxLines = 1) },
              )
            }
          }
          fieldErrors["branch"]?.let {
            FieldValidationText(errorMessage = it, testTagName = "employee_branch_error")
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          CalendarDatePickerField(
            value = joiningDate,
            onDateSelected = {
              joiningDate = it
              if (hasSubmitted) fieldErrors = revalidate(curJoining = it).fieldErrors
            },
            label = stringResource(R.string.people_joining_date_label),
            testTagName = "employee_joining_date_picker",
            modifier = Modifier.fillMaxWidth(),
          )
          CalendarDatePickerField(
            value = effectiveDate,
            onDateSelected = {
              effectiveDate = it
              if (hasSubmitted) fieldErrors = revalidate(curEffective = it).fieldErrors
            },
            label = stringResource(R.string.people_salary_starts_label),
            testTagName = "employee_effective_date_picker",
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (fieldErrors.containsKey("effectiveDate")) {
          FieldValidationText(errorMessage = fieldErrors["effectiveDate"])
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = epfApplicable, role = Role.Switch, onValueChange = { epfApplicable = it }),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(R.string.people_epf_label), style = MaterialTheme.typography.titleSmall)
          Switch(checked = epfApplicable, onCheckedChange = null)
        }

        OutlinedTextField(
          value = upiId,
          onValueChange = {
            upiId = it
            if (hasSubmitted) fieldErrors = revalidate(curUpi = it).fieldErrors
          },
          label = { Text(stringResource(R.string.people_upi_label)) },
          placeholder = { Text(stringResource(R.string.people_upi_placeholder)) },
          isError = fieldErrors.containsKey("upiId"),
          supportingText = { FieldValidationText(fieldErrors["upiId"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(upiFocus),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = bankAcc,
            onValueChange = {
              bankAcc = it
              if (hasSubmitted) fieldErrors = revalidate(curBank = it).fieldErrors
            },
            label = { Text(stringResource(R.string.people_bank_account_label)) },
            isError = fieldErrors.containsKey("bankAccount"),
            supportingText = { FieldValidationText(fieldErrors["bankAccount"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .focusRequester(bankFocus),
          )
          OutlinedTextField(
            value = ifsc,
            onValueChange = {
              val upper = it.uppercase()
              ifsc = upper
              if (hasSubmitted) fieldErrors = revalidate(curIfsc = upper).fieldErrors
            },
            label = { Text(stringResource(R.string.people_ifsc_label)) },
            placeholder = { Text(stringResource(R.string.people_ifsc_placeholder)) },
            isError = fieldErrors.containsKey("ifsc"),
            supportingText = { FieldValidationText(fieldErrors["ifsc"]) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .focusRequester(ifscFocus),
          )
        }

        Text(stringResource(R.string.staff_details_title), style = MaterialTheme.typography.titleSmall)
        Text(
          stringResource(R.string.staff_details_privacy),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CalendarDatePickerField(
          value = dateOfBirth,
          onDateSelected = {
            dateOfBirth = it
            if (hasSubmitted) fieldErrors = revalidate(curBirth = it).fieldErrors
          },
          label = stringResource(R.string.staff_details_dob),
          testTagName = "employee_dob_picker",
          modifier = Modifier.fillMaxWidth(),
        )
        if (dateOfBirth.isNotEmpty()) {
          TextButton(
            onClick = {
              dateOfBirth = ""
              if (hasSubmitted) fieldErrors = revalidate(curBirth = "").fieldErrors
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("employee_dob_clear"),
          ) {
            Text(stringResource(R.string.staff_details_dob_clear))
          }
        }
        fieldErrors["dateOfBirth"]?.let {
          FieldValidationText(errorMessage = it, testTagName = "employee_dob_error")
        }
        OptionalChoiceChips(stringResource(R.string.staff_details_gender), GENDER_OPTIONS, gender) { gender = it }
        OptionalChoiceChips(stringResource(R.string.staff_details_marital_status), MARITAL_STATUS_OPTIONS, maritalStatus) { maritalStatus = it }
        OptionalChoiceChips(stringResource(R.string.staff_details_blood_group), BLOOD_GROUP_OPTIONS, bloodGroup) { bloodGroup = it }

        Text(stringResource(R.string.staff_details_emergency_title), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
          value = emergencyName,
          onValueChange = {
            emergencyName = it
            if (hasSubmitted) fieldErrors = revalidate(curEmergencyName = it).fieldErrors
          },
          label = { Text(stringResource(R.string.staff_details_emergency_name)) },
          isError = fieldErrors.containsKey("emergencyContactName"),
          supportingText = { FieldValidationText(fieldErrors["emergencyContactName"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_emergency_name_input"),
        )
        OutlinedTextField(
          value = emergencyRelation,
          onValueChange = {
            emergencyRelation = it
            if (hasSubmitted) fieldErrors = revalidate(curEmergencyRelation = it).fieldErrors
          },
          label = { Text(stringResource(R.string.staff_details_emergency_relation)) },
          isError = fieldErrors.containsKey("emergencyContactRelation"),
          supportingText = { FieldValidationText(fieldErrors["emergencyContactRelation"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_emergency_relation_input"),
        )
        OutlinedTextField(
          value = emergencyPhone,
          onValueChange = {
            emergencyPhone = it
            if (hasSubmitted) fieldErrors = revalidate(curEmergencyPhone = it).fieldErrors
          },
          label = { Text(stringResource(R.string.staff_details_emergency_phone)) },
          isError = fieldErrors.containsKey("emergencyContactPhone"),
          supportingText = { FieldValidationText(fieldErrors["emergencyContactPhone"]) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(emergencyPhoneFocus)
            .testTag("employee_emergency_phone_input"),
        )

        if (existing != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
              selected = activeStatus == EmployeeStatus.ACTIVE.name,
              onClick = {
                activeStatus = EmployeeStatus.ACTIVE.name
                if (hasSubmitted) fieldErrors = revalidate(curStatus = EmployeeStatus.ACTIVE.name).fieldErrors
              },
              label = { Text(stringResource(R.string.people_status_active)) },
            )
            FilterChip(
              selected = activeStatus == EmployeeStatus.INACTIVE.name,
              onClick = {
                // A date from before a return is from the last time this person left.
                val lastDay = leavingDate.takeIf { it.isNotBlank() && it >= joiningDate } ?: currentDateIso()
                activeStatus = EmployeeStatus.INACTIVE.name
                leavingDate = lastDay
                if (hasSubmitted) {
                  fieldErrors = revalidate(curStatus = EmployeeStatus.INACTIVE.name, curLeaving = lastDay).fieldErrors
                }
              },
              label = { Text(stringResource(R.string.people_status_inactive)) },
            )
          }
          if (activeStatus == EmployeeStatus.ACTIVE.name && existing.status == EmployeeStatus.INACTIVE.name) {
            Text(
              stringResource(R.string.people_rejoin_helper),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (activeStatus == EmployeeStatus.INACTIVE.name) {
            CalendarDatePickerField(
              value = leavingDate,
              onDateSelected = {
                leavingDate = it
                if (hasSubmitted) fieldErrors = revalidate(curLeaving = it).fieldErrors
              },
              label = stringResource(R.string.people_leaving_date_label),
              testTagName = "employee_leaving_date_picker",
              modifier = Modifier.fillMaxWidth(),
            )
            FieldValidationText(
              errorMessage = fieldErrors["leavingDate"],
              helperText = stringResource(R.string.people_leaving_date_helper),
              testTagName = "employee_leaving_date_error",
            )
            if (!existing.staffUid.isNullOrBlank()) {
              Text(
                stringResource(R.string.people_inactive_access_warning, existing.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("employee_inactive_access_warning"),
              )
            }
          }
        }
        if (!existing?.staffUid.isNullOrBlank()) {
          OutlinedButton(
            onClick = {
              if (formValues() != initialValues) {
                openAccessAfterDiscard = true
                showDiscardConfirm = true
              } else {
                existing?.let(onRequestAccess)
              }
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("employee_app_access_button"),
          ) {
            Text(stringResource(R.string.people_access_button))
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (existing != null) {
          // Keeps the old per-row tag; one tag per node.
          Box(Modifier.testTag("delete_employee_${existing.employeeCode}")) {
            OutlinedButton(
              onClick = { onRequestDelete(existing) },
              enabled = !isSubmitting,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("sheet_delete_employee_button"),
            ) {
              Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.people_delete))
            }
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(onClick = { requestClose() }, enabled = !isSubmitting) { Text(stringResource(R.string.people_cancel)) }
          Button(
            onClick = {
              if (isSubmitting) return@Button
              hasSubmitted = true
              val result = revalidate()
              fieldErrors = result.fieldErrors
              if (!result.isValid) {
                val optionalKeys = setOf(
                  "employeeCode", "otRate", "whatsapp", "effectiveDate", "upiId", "bankAccount", "ifsc", "branch", "leavingDate",
                  "dateOfBirth", "emergencyContactName", "emergencyContactRelation", "emergencyContactPhone",
                )
                if (result.fieldErrors.keys.any { it in optionalKeys }) {
                  showMoreDetails = true
                }
                when (result.firstErrorField) {
                  "name" -> runCatching { nameFocus.requestFocus() }
                  "mobile" -> runCatching { mobileFocus.requestFocus() }
                  "wageOrSalary" -> runCatching { salaryFocus.requestFocus() }
                  "employeeCode" -> runCatching { codeFocus.requestFocus() }
                  "otRate" -> runCatching { otFocus.requestFocus() }
                  "whatsapp" -> runCatching { whatsappFocus.requestFocus() }
                  "upiId" -> runCatching { upiFocus.requestFocus() }
                  "bankAccount" -> runCatching { bankFocus.requestFocus() }
                  "ifsc" -> runCatching { ifscFocus.requestFocus() }
                  "emergencyContactPhone" -> runCatching { emergencyPhoneFocus.requestFocus() }
                }
                return@Button
              }
              isSubmitting = true
              val rate = wageOrSalary.toDoubleOrNull() ?: 0.0
              val branch = branches.firstOrNull { it.id == selectedBranchId }
              val model = (existing ?: Employee()).copy(
                employeeCode = employeeCode.trim(),
                name = name.trim(),
                mobile = mobile.trim(),
                whatsappNumber = whatsapp.trim().ifBlank { mobile.trim() },
                department = department.trim().takeIf { it.isNotEmpty() },
                designation = designation.trim().takeIf { it.isNotEmpty() },
                role = role,
                employmentType = employmentType,
                status = activeStatus,
                // Kept after a return, so the month this person left is not paid in full.
                leavingDate = if (activeStatus == EmployeeStatus.INACTIVE.name) leavingDate else existing?.leavingDate?.takeIf { joiningDate > it },
                branchId = branch?.id,
                branchName = branch?.name,
                joiningDate = joiningDate.trim().ifBlank { currentDateIso() },
                salaryEffectiveDate = effectiveDate.trim().ifBlank { currentDateIso() },
                dailyWage = if (employmentType == EmploymentType.DAILY.name) rate else 0.0,
                monthlySalary = if (employmentType == EmploymentType.MONTHLY.name) rate else 0.0,
                overtimeHourlyRate = otRate.toDoubleOrNull() ?: 0.0,
                epfApplicable = epfApplicable,
                bankAccountNumber = bankAcc.trim().takeIf { it.isNotEmpty() },
                ifscCode = ifsc.trim().takeIf { it.isNotEmpty() },
                upiId = upiId.trim().takeIf { it.isNotEmpty() },
                dateOfBirth = dateOfBirth.trim().takeIf { it.isNotEmpty() },
                gender = gender.trim().takeIf { it.isNotEmpty() },
                maritalStatus = maritalStatus.trim().takeIf { it.isNotEmpty() },
                bloodGroup = bloodGroup.trim().takeIf { it.isNotEmpty() },
                emergencyContactName = emergencyName.trim().takeIf { it.isNotEmpty() },
                emergencyContactRelation = emergencyRelation.trim().takeIf { it.isNotEmpty() },
                emergencyContactPhone = emergencyPhone.trim().takeIf { it.isNotEmpty() },
              )
              saveError = null
              onSave(model) { err ->
                isSubmitting = false
                when {
                  err != null -> saveError = err
                  // Inactive does not end app access, so the owner gets the choice now.
                  model.status == EmployeeStatus.INACTIVE.name && !model.staffUid.isNullOrBlank() -> onRequestAccess(model)
                  else -> onDismiss()
                }
              }
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("save_employee_button"),
          ) {
            Text(
              stringResource(
                when {
                  isSubmitting -> R.string.people_saving
                  existing == null -> R.string.people_save_staff
                  else -> R.string.people_update
                },
              ),
            )
          }
        }
      }
      // These fields can be off screen when Save is tapped, so their error also shows here.
      val hiddenFieldError = listOf("dateOfBirth", "emergencyContactName", "emergencyContactRelation").firstNotNullOfOrNull { fieldErrors[it] }
      FieldValidationText(errorMessage = saveError ?: hiddenFieldError)
      Spacer(Modifier.height(12.dp))
    }
  }
}

/** The owner changes a member between Staff and Manager, or ends the app access. Each change asks first. */
@Composable
private fun AppAccessDialog(
  employee: Employee,
  isManager: Boolean,
  onChange: (WorkspaceRole?, (String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  // Fixed while the dialog is open: the live list changes during the save, before the dialog closes.
  val wasManager = remember { isManager }
  val otherRole = if (wasManager) WorkspaceRole.STAFF else WorkspaceRole.MANAGER
  val otherRoleLabel = stringResource(if (wasManager) R.string.people_access_make_staff else R.string.people_access_make_manager)
  var confirmRole by remember { mutableStateOf(false) }
  var confirmRemove by remember { mutableStateOf(false) }
  when {
    confirmRole -> ConfirmAndWaitDialog(
      title = "$otherRoleLabel?",
      message = stringResource(if (wasManager) R.string.people_access_staff_message else R.string.people_access_manager_message, employee.name),
      confirmLabel = otherRoleLabel,
      confirmTestTag = "confirm_change_role",
      isDestructive = false,
      onConfirm = { done -> onChange(otherRole, done) },
      onDismiss = onDismiss,
    )
    confirmRemove -> ConfirmAndWaitDialog(
      title = stringResource(R.string.people_access_remove) + "?",
      message = stringResource(R.string.people_access_remove_message, employee.name),
      confirmLabel = stringResource(R.string.people_access_remove),
      confirmTestTag = "confirm_remove_access",
      onConfirm = { done -> onChange(null, done) },
      onDismiss = onDismiss,
    )
    else -> AlertDialog(
      onDismissRequest = onDismiss,
      title = { Text(stringResource(R.string.people_access_title, employee.name)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            stringResource(if (wasManager) R.string.people_access_now_manager else R.string.people_access_now_staff),
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedButton(
            onClick = { confirmRole = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("access_change_role"),
          ) { Text(otherRoleLabel) }
          OutlinedButton(
            onClick = { confirmRemove = true },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("access_remove"),
          ) { Text(stringResource(R.string.people_access_remove)) }
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.people_cancel)) } },
    )
  }
}

@Composable
private fun DeleteEmployeeDialog(
  employee: Employee,
  payrollCount: Int,
  onDismiss: () -> Unit,
  onConfirm: (keepFinancialHistory: Boolean, done: (String?) -> Unit) -> Unit,
) {
  // Always start on the reversible choice; permanent delete must be chosen on purpose (finding B1).
  var keepFinancialHistory by remember(employee.id) { mutableStateOf(true) }
  var isSubmitting by remember(employee.id) { mutableStateOf(false) }
  var saveError by remember(employee.id) { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.people_remove_title, employee.name)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          listOfNotNull(
            employee.employeeCode,
            if (payrollCount > 0) {
              pluralStringResource(R.plurals.people_payslip_count, payrollCount, payrollCount)
            } else {
              stringResource(R.string.people_no_payslips)
            },
            if (employee.outstandingAdvance > 0.0) {
              stringResource(R.string.people_advance_short, formatInr(employee.outstandingAdvance))
            } else {
              null
            },
          ).joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (keepFinancialHistory) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            1.dp,
            if (keepFinancialHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = keepFinancialHistory, enabled = !isSubmitting, role = Role.RadioButton) { keepFinancialHistory = true }
            .testTag("delete_option_keep_finance"),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            RadioButton(selected = keepFinancialHistory, onClick = null)
            Column(modifier = Modifier.padding(start = 6.dp)) {
              Text(stringResource(R.string.people_keep_history_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                stringResource(R.string.people_keep_history_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (!keepFinancialHistory) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            1.dp,
            if (!keepFinancialHistory) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = !keepFinancialHistory, enabled = !isSubmitting, role = Role.RadioButton) { keepFinancialHistory = false }
            .testTag("delete_option_full"),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            RadioButton(selected = !keepFinancialHistory, onClick = null)
            Column(modifier = Modifier.padding(start = 6.dp)) {
              Text(stringResource(R.string.people_delete_all_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                stringResource(R.string.people_delete_all_body, employee.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        saveError?.let { FieldValidationText(it) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          isSubmitting = true
          saveError = null
          onConfirm(keepFinancialHistory) { err ->
            isSubmitting = false
            saveError = err
          }
        },
        enabled = !isSubmitting,
        colors = if (keepFinancialHistory) {
          ButtonDefaults.buttonColors()
        } else {
          ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        },
        modifier = Modifier.testTag("confirm_delete_employee_button"),
      ) {
        Text(stringResource(if (keepFinancialHistory) R.string.people_archive_and_keep else R.string.people_delete_fully))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.people_cancel)) } },
  )
}
