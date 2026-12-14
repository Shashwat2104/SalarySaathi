package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.UserRole
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.domain.FormValidators
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.CollapsibleOptionalSection
import com.example.ui.components.FieldValidationText
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.nextEmployeeNumber

@Composable
fun EmployeesScreen(
  data: CompanyWorkspaceData,
  onSaveEmployee: (Employee, Boolean, (String?) -> Unit) -> Unit,
  onDeleteEmployee: (Employee, Boolean) -> Unit,
  onOpenEmployeeLedger: (Employee) -> Unit,
  externalTriggerAdd: Boolean,
  onResetExternalTriggerAdd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var filterType by remember { mutableStateOf("ALL") }
  var editingEmployee by remember { mutableStateOf<Employee?>(null) }
  var showAddSheet by remember { mutableStateOf(false) }
  var deletingEmployee by remember { mutableStateOf<Employee?>(null) }

  if (externalTriggerAdd && !showAddSheet) {
    showAddSheet = true
    onResetExternalTriggerAdd()
  }

  val filteredEmployees = remember(data.employees, searchQuery, filterType) {
    data.employees.filter { emp ->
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
    floatingActionButton = {
      if (data.selectedCompany != null) {
        FloatingActionButton(
          onClick = {
            editingEmployee = null
            showAddSheet = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.testTag("add_employee_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Add employee")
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
      Spacer(Modifier.height(6.dp))
      Text("Staff", style = MaterialTheme.typography.headlineSmall)
      Text(
        "${data.employees.count { it.status == EmployeeStatus.ACTIVE.name }} active • ${data.employees.size} total",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(12.dp))

      // Clean Minimal Search Bar
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
          if (searchQuery.isNotBlank()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
            }
          }
        },
        placeholder = { Text("Search staff by name or ID") },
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
          "ALL" to "All",
          "ACTIVE" to "Active",
          "DAILY" to "Daily",
          "MONTHLY" to "Monthly",
          "INACTIVE" to "Inactive",
        ).forEach { (key, label) ->
          FilterChip(
            selected = filterType == key,
            onClick = { filterType = key },
            label = { Text(label, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }
      Spacer(Modifier.height(10.dp))

      if (filteredEmployees.isEmpty()) {
        MinimalEmptyState(
          icon = Icons.Outlined.Groups,
          title = if (data.employees.isEmpty()) "No staff added yet" else "No matching staff",
          subtitle = if (data.employees.isEmpty()) {
            "Add your daily-wage or monthly team members to track attendance and salary."
          } else {
            "Try clearing your search or switching the filter."
          },
          actionLabel = if (data.employees.isEmpty() && data.selectedCompany != null) "Add First Staff" else null,
          onAction = if (data.employees.isEmpty() && data.selectedCompany != null) {
            {
              editingEmployee = null
              showAddSheet = true
            }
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
                editingEmployee = emp
                showAddSheet = true
              },
              onDelete = { deletingEmployee = emp },
            )
          }
        }
      }
    }
  }

  if (showAddSheet) {
    EmployeeFormSheet(
      existing = editingEmployee,
      branches = data.branches,
      nextEmployeeNumber = nextEmployeeNumber(data.employees),
      onDismiss = { showAddSheet = false },
      onRequestDelete = { emp ->
        showAddSheet = false
        deletingEmployee = emp
      },
      onSave = { emp, onResult -> onSaveEmployee(emp, editingEmployee == null, onResult) },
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
      onConfirm = { keepFinancialHistory ->
        onDeleteEmployee(emp, keepFinancialHistory)
        deletingEmployee = null
      },
    )
  }
}

@Composable
private fun EmployeeRowCard(
  employee: Employee,
  onOpenLedger: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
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
            StatusPill(text = "Inactive", tone = PillTone.NEUTRAL)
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

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val rateText = if (employee.isDaily) {
            "${formatInr(employee.dailyWage)}/day"
          } else {
            "${formatInr(employee.monthlySalary)}/mo"
          }
          Text(
            text = rateText,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (employee.outstandingAdvance > 0.0) {
            Text(
              text = "Adv ${formatInr(employee.outstandingAdvance)}",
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
            contentDescription = "Edit ${employee.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_employee_${employee.employeeCode}")) {
          Icon(
            Icons.Default.DeleteOutline,
            contentDescription = "Delete ${employee.name}",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeFormSheet(
  existing: Employee?,
  branches: List<Branch>,
  nextEmployeeNumber: Int,
  onDismiss: () -> Unit,
  onRequestDelete: (Employee) -> Unit = {},
  onSave: (Employee, (String?) -> Unit) -> Unit,
) {
  var isSubmitting by remember(existing?.id) { mutableStateOf(false) }
  // Swiping the sheet away during a save would hide its result.
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
  )
  var employeeCode by remember(existing) {
    mutableStateOf(existing?.employeeCode ?: "EMP-${nextEmployeeNumber.toString().padStart(3, '0')}")
  }
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var mobile by remember(existing) { mutableStateOf(existing?.mobile ?: "") }
  var whatsapp by remember(existing) { mutableStateOf(existing?.whatsappNumber ?: "") }
  var department by remember(existing) { mutableStateOf(existing?.department ?: "") }
  var designation by remember(existing) { mutableStateOf(existing?.designation ?: "") }
  var employmentType by remember(existing) { mutableStateOf(existing?.employmentType ?: EmploymentType.DAILY.name) }
  var role by remember(existing) { mutableStateOf(existing?.role ?: UserRole.EMPLOYEE.name) }
  var joiningDate by remember(existing) { mutableStateOf(existing?.joiningDate ?: currentDateIso()) }
  var effectiveDate by remember(existing) { mutableStateOf(existing?.salaryEffectiveDate ?: currentDateIso()) }
  var wageOrSalary by remember(existing) {
    val amt = if (existing?.employmentType == EmploymentType.DAILY.name) existing.dailyWage else existing?.monthlySalary ?: 0.0
    mutableStateOf(if (amt > 0.0) plainAmount(amt) else "")
  }
  var otRate by remember(existing) {
    mutableStateOf(if ((existing?.overtimeHourlyRate ?: 0.0) > 0.0) plainAmount(existing!!.overtimeHourlyRate) else "")
  }
  var saveError by remember(existing) { mutableStateOf<String?>(null) }
  var epfApplicable by remember(existing) { mutableStateOf(existing?.epfApplicable ?: false) }
  var bankAcc by remember(existing) { mutableStateOf(existing?.bankAccountNumber ?: "") }
  var ifsc by remember(existing) { mutableStateOf(existing?.ifscCode ?: "") }
  var upiId by remember(existing) { mutableStateOf(existing?.upiId ?: "") }
  var selectedBranchId by remember(existing, branches) {
    mutableStateOf(existing?.branchId ?: branches.firstOrNull()?.id ?: "")
  }
  var activeStatus by remember(existing) { mutableStateOf(existing?.status ?: EmployeeStatus.ACTIVE.name) }
  var showMoreDetails by remember(existing) { mutableStateOf(existing != null) }
  var fieldErrors by remember(existing) { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by remember(existing) { mutableStateOf(false) }

  val nameFocus = remember { FocusRequester() }
  val mobileFocus = remember { FocusRequester() }
  val salaryFocus = remember { FocusRequester() }
  val codeFocus = remember { FocusRequester() }
  val otFocus = remember { FocusRequester() }
  val whatsappFocus = remember { FocusRequester() }
  val upiFocus = remember { FocusRequester() }
  val bankFocus = remember { FocusRequester() }
  val ifscFocus = remember { FocusRequester() }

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
  ) = FormValidators.validateEmployeeForm(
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
  )

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (existing == null) "Add Staff" else "Edit Staff",
        style = MaterialTheme.typography.headlineSmall,
      )
      Text(
        text = "Enter name, phone, and salary to get started. Other details are optional.",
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
        label = { Text("Full Name *") },
        placeholder = { Text("e.g. Raju Kumar") },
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
        label = { Text("Mobile / WhatsApp Number *") },
        placeholder = { Text("+91 9876543210") },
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

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FilterChip(
          selected = employmentType == EmploymentType.DAILY.name,
          onClick = {
            employmentType = EmploymentType.DAILY.name
            if (hasSubmitted) fieldErrors = revalidate(curType = EmploymentType.DAILY.name).fieldErrors
          },
          label = { Text("Daily Wage") },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("chip_daily_wage"),
        )
        FilterChip(
          selected = employmentType == EmploymentType.MONTHLY.name,
          onClick = {
            employmentType = EmploymentType.MONTHLY.name
            if (hasSubmitted) fieldErrors = revalidate(curType = EmploymentType.MONTHLY.name).fieldErrors
          },
          label = { Text("Monthly Salary") },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("chip_monthly_salary"),
        )
      }

      OutlinedTextField(
        value = wageOrSalary,
        onValueChange = {
          val filtered = it.filter { ch -> ch.isDigit() || ch == '.' }
          wageOrSalary = filtered
          if (hasSubmitted) fieldErrors = revalidate(curSalary = filtered).fieldErrors
        },
        label = { Text(if (employmentType == EmploymentType.DAILY.name) "Daily Wage (₹) *" else "Monthly Salary (₹) *") },
        isError = fieldErrors.containsKey("wageOrSalary"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["wageOrSalary"],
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
        title = "More Details (Role, Dates, OT, EPF, Bank/UPI)",
        expanded = showMoreDetails,
        onToggle = { showMoreDetails = !showMoreDetails },
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = employeeCode,
            onValueChange = {
              employeeCode = it
              if (hasSubmitted) fieldErrors = revalidate(curCode = it).fieldErrors
            },
            label = { Text("Staff ID") },
            isError = fieldErrors.containsKey("employeeCode"),
            supportingText = { FieldValidationText(fieldErrors["employeeCode"]) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(0.45f)
              .focusRequester(codeFocus),
          )
          OutlinedTextField(
            value = otRate,
            onValueChange = {
              val filtered = it.filter { ch -> ch.isDigit() || ch == '.' }
              otRate = filtered
              if (hasSubmitted) fieldErrors = revalidate(curOt = filtered).fieldErrors
            },
            label = { Text("OT ₹/hr") },
            isError = fieldErrors.containsKey("otRate"),
            supportingText = { FieldValidationText(fieldErrors["otRate"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(0.55f)
              .focusRequester(otFocus),
          )
        }

        OutlinedTextField(
          value = whatsapp,
          onValueChange = {
            whatsapp = it
            if (hasSubmitted) fieldErrors = revalidate(curWhatsapp = it).fieldErrors
          },
          label = { Text("Separate WhatsApp (Optional)") },
          placeholder = { Text("Defaults to mobile number") },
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
            label = { Text("Department") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = designation,
            onValueChange = { designation = it },
            label = { Text("Designation") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
        }

        if (branches.isNotEmpty()) {
          Text("Branch / Site", style = MaterialTheme.typography.labelLarge)
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            branches.forEach { branch ->
              FilterChip(
                selected = selectedBranchId == branch.id,
                onClick = { selectedBranchId = branch.id },
                label = { Text(branch.name, maxLines = 1) },
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          CalendarDatePickerField(
            value = joiningDate,
            onDateSelected = {
              joiningDate = it
              if (hasSubmitted) fieldErrors = revalidate(curJoining = it).fieldErrors
            },
            label = "Joining Date",
            testTagName = "employee_joining_date_picker",
            modifier = Modifier.weight(1f),
          )
          CalendarDatePickerField(
            value = effectiveDate,
            onDateSelected = {
              effectiveDate = it
              if (hasSubmitted) fieldErrors = revalidate(curEffective = it).fieldErrors
            },
            label = "Salary Effective",
            testTagName = "employee_effective_date_picker",
            modifier = Modifier.weight(1f),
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
          Text("EPF Applicable (12%)", style = MaterialTheme.typography.titleSmall)
          Switch(checked = epfApplicable, onCheckedChange = null)
        }

        OutlinedTextField(
          value = upiId,
          onValueChange = {
            upiId = it
            if (hasSubmitted) fieldErrors = revalidate(curUpi = it).fieldErrors
          },
          label = { Text("UPI ID (Optional)") },
          placeholder = { Text("e.g. raju@okicici") },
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
            label = { Text("Bank A/C") },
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
            label = { Text("IFSC") },
            placeholder = { Text("SBIN0001234") },
            isError = fieldErrors.containsKey("ifsc"),
            supportingText = { FieldValidationText(fieldErrors["ifsc"]) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .focusRequester(ifscFocus),
          )
        }

        if (existing != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
              selected = activeStatus == EmployeeStatus.ACTIVE.name,
              onClick = { activeStatus = EmployeeStatus.ACTIVE.name },
              label = { Text("Active") },
            )
            FilterChip(
              selected = activeStatus == EmployeeStatus.INACTIVE.name,
              onClick = { activeStatus = EmployeeStatus.INACTIVE.name },
              label = { Text("Inactive") },
            )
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
          OutlinedButton(
            onClick = { onRequestDelete(existing) },
            enabled = !isSubmitting,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("sheet_delete_employee_button"),
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Delete")
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
          Button(
            onClick = {
              if (isSubmitting) return@Button
              hasSubmitted = true
              val result = revalidate()
              fieldErrors = result.fieldErrors
              if (!result.isValid) {
                val optionalKeys = setOf("employeeCode", "otRate", "whatsapp", "effectiveDate", "upiId", "bankAccount", "ifsc")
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
              )
              saveError = null
              onSave(model) { err ->
                isSubmitting = false
                if (err == null) onDismiss() else saveError = err
              }
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("save_employee_button"),
          ) {
            Text(if (isSubmitting) "Saving..." else if (existing == null) "Save Staff" else "Update")
          }
        }
      }
      FieldValidationText(errorMessage = saveError)
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun DeleteEmployeeDialog(
  employee: Employee,
  payrollCount: Int,
  onDismiss: () -> Unit,
  onConfirm: (keepFinancialHistory: Boolean) -> Unit,
) {
  val alreadyArchived = employee.status == EmployeeStatus.INACTIVE.name && employee.staffUid.isNullOrBlank()
  var keepFinancialHistory by remember(employee.id) { mutableStateOf(!alreadyArchived) }
  var isSubmitting by remember(employee.id) { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Remove ${employee.name}?") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          buildString {
            append("${employee.employeeCode} • ")
            if (payrollCount > 0) append("$payrollCount payslip(s)") else append("No payslips yet")
            if (employee.outstandingAdvance > 0.0) append(" • Adv ${formatInr(employee.outstandingAdvance)}")
          },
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
              Text("Keep payment history", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                "Removes staff from active payroll & login while keeping past salaries, advances, and expenses.",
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
              Text("Delete everything permanently", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                "Deletes ${employee.name} and all attendance, payslips, advances, and expenses. Cannot be undone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          isSubmitting = true
          onConfirm(keepFinancialHistory)
        },
        enabled = !isSubmitting,
        colors = if (keepFinancialHistory) {
          ButtonDefaults.buttonColors()
        } else {
          ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        },
        modifier = Modifier.testTag("confirm_delete_employee_button"),
      ) {
        Text(if (keepFinancialHistory) "Archive & Keep" else "Delete Fully")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}
