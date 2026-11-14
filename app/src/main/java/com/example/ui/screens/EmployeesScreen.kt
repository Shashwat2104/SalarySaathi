package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.UserRole
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData

@Composable
fun EmployeesScreen(
  data: CompanyWorkspaceData,
  onSaveEmployee: (Employee, Boolean) -> Unit,
  onOpenEmployeeLedger: (Employee) -> Unit,
  externalTriggerAdd: Boolean,
  onResetExternalTriggerAdd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var filterType by remember { mutableStateOf("ALL") }
  var editingEmployee by remember { mutableStateOf<Employee?>(null) }
  var showAddSheet by remember { mutableStateOf(false) }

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
        else -> true
      }
      matchesSearch && matchesType
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      if (data.selectedCompany != null) {
        FloatingActionButton(
          onClick = {
            editingEmployee = null
            showAddSheet = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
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
      Spacer(Modifier.height(12.dp))
      Text("Staff Directory", style = MaterialTheme.typography.headlineSmall)
      Text(
        "${data.employees.size} total employees (${data.employees.count { it.isDaily }} daily • ${data.employees.count { !it.isDaily }} monthly)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(12.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text("Search name, ID, or department") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("search_employees_input"),
      )

      Spacer(Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf("ALL" to "All", "DAILY" to "Daily Wage", "MONTHLY" to "Monthly", "ACTIVE" to "Active").forEach { (key, label) ->
          FilterChip(
            selected = filterType == key,
            onClick = { filterType = key },
            label = { Text(label, maxLines = 1) },
          )
        }
      }
      Spacer(Modifier.height(8.dp))

      if (filteredEmployees.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 24.dp),
          contentAlignment = Alignment.Center,
        ) {
          ElevatedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Image(
                painter = painterResource(id = R.drawable.img_empty_staff_1794677919230),
                contentDescription = "No employees yet",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(170.dp),
              )
              Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text("Add Daily & Monthly Workers", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                  "Add employees with wage/salary profiles, WhatsApp numbers, and optional bank/UPI details.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredEmployees, key = { it.id }) { emp ->
            EmployeeCard(
              employee = emp,
              onOpenLedger = { onOpenEmployeeLedger(emp) },
              onEdit = {
                editingEmployee = emp
                showAddSheet = true
              },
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
      nextEmployeeNumber = data.employees.size + 1,
      onDismiss = { showAddSheet = false },
      onSave = { emp ->
        onSaveEmployee(emp, editingEmployee == null)
        showAddSheet = false
      },
    )
  }
}

@Composable
private fun EmployeeCard(
  employee: Employee,
  onOpenLedger: () -> Unit,
  onEdit: () -> Unit,
) {
  Card(
    onClick = onOpenLedger,
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("employee_card_${employee.employeeCode}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = employee.employeeCode,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (employee.isDaily) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = if (employee.isDaily) "Daily Wage" else "Monthly",
              style = MaterialTheme.typography.labelMedium,
              color = if (employee.isDaily) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }

        Text(employee.name, style = MaterialTheme.typography.titleMedium)
        Text(
          listOfNotNull(
            employee.designation?.takeIf { it.isNotBlank() },
            employee.department?.takeIf { it.isNotBlank() },
            employee.branchName?.takeIf { it.isNotBlank() },
          ).joinToString(" • ").ifBlank { employee.mobile },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          val rateText = if (employee.isDaily) "${formatInr(employee.dailyWage)}/day" else "${formatInr(employee.monthlySalary)}/mo"
          Text(
            text = rateText,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
          )
          if (employee.outstandingAdvance > 0.0) {
            Text(
              text = "Advance Due: ${formatInr(employee.outstandingAdvance)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }

      IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_employee_${employee.employeeCode}")) {
        Icon(Icons.Default.Edit, contentDescription = "Edit ${employee.name}")
      }
      Icon(
        Icons.Default.ChevronRight,
        contentDescription = "Open financial ledger",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
  onSave: (Employee) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
    mutableStateOf(if (amt > 0.0) amt.toInt().toString() else "")
  }
  var otRate by remember(existing) {
    mutableStateOf(if ((existing?.overtimeHourlyRate ?: 0.0) > 0.0) existing!!.overtimeHourlyRate.toInt().toString() else "")
  }
  var epfApplicable by remember(existing) { mutableStateOf(existing?.epfApplicable ?: false) }
  var bankAcc by remember(existing) { mutableStateOf(existing?.bankAccountNumber ?: "") }
  var ifsc by remember(existing) { mutableStateOf(existing?.ifscCode ?: "") }
  var upiId by remember(existing) { mutableStateOf(existing?.upiId ?: "") }
  var selectedBranchId by remember(existing, branches) {
    mutableStateOf(existing?.branchId ?: branches.firstOrNull()?.id ?: "")
  }
  var activeStatus by remember(existing) { mutableStateOf(existing?.status ?: EmployeeStatus.ACTIVE.name) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (existing == null) "Add Employee" else "Edit Employee & Salary Profile",
        style = MaterialTheme.typography.headlineSmall,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = employeeCode,
          onValueChange = { employeeCode = it },
          label = { Text("Employee ID *") },
          singleLine = true,
          modifier = Modifier.weight(0.42f),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Full Name *") },
          singleLine = true,
          modifier = Modifier
            .weight(0.58f)
            .testTag("employee_name_input"),
        )
      }

      Text("Employment Type", style = MaterialTheme.typography.labelLarge)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FilterChip(
          selected = employmentType == EmploymentType.DAILY.name,
          onClick = { employmentType = EmploymentType.DAILY.name },
          label = { Text("Daily Wage") },
          modifier = Modifier
            .weight(1f)
            .testTag("chip_daily_wage"),
        )
        FilterChip(
          selected = employmentType == EmploymentType.MONTHLY.name,
          onClick = { employmentType = EmploymentType.MONTHLY.name },
          label = { Text("Monthly Salary") },
          modifier = Modifier
            .weight(1f)
            .testTag("chip_monthly_salary"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = wageOrSalary,
          onValueChange = { wageOrSalary = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text(if (employmentType == EmploymentType.DAILY.name) "Daily Wage (₹) *" else "Monthly Salary (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .testTag("employee_salary_input"),
        )
        OutlinedTextField(
          value = otRate,
          onValueChange = { otRate = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text("OT ₹/hr (Optional)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = mobile,
          onValueChange = { mobile = it },
          label = { Text("Mobile Number *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .testTag("employee_mobile_input"),
        )
        OutlinedTextField(
          value = whatsapp,
          onValueChange = { whatsapp = it },
          label = { Text("WhatsApp Number") },
          placeholder = { Text("Same as mobile if blank") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = department,
          onValueChange = { department = it },
          label = { Text("Department") },
          placeholder = { Text("e.g. Site / Sales") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = designation,
          onValueChange = { designation = it },
          label = { Text("Designation") },
          placeholder = { Text("e.g. Mason / Cashier") },
          singleLine = true,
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
        OutlinedTextField(
          value = joiningDate,
          onValueChange = { joiningDate = it },
          label = { Text("Joining Date (YYYY-MM-DD)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = effectiveDate,
          onValueChange = { effectiveDate = it },
          label = { Text("Salary Effective Date") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("EPF Applicable (Statutory)", style = MaterialTheme.typography.titleSmall)
        Switch(checked = epfApplicable, onCheckedChange = { epfApplicable = it })
      }

      OutlinedTextField(
        value = upiId,
        onValueChange = { upiId = it },
        label = { Text("UPI ID (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = bankAcc,
          onValueChange = { bankAcc = it },
          label = { Text("Bank A/C (Optional)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = ifsc,
          onValueChange = { ifsc = it.uppercase() },
          label = { Text("IFSC (Optional)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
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
            label = { Text("Inactive / Left") },
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Button(
          onClick = {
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
            onSave(model)
          },
          enabled = name.isNotBlank() && mobile.trim().length >= 5 && (wageOrSalary.toDoubleOrNull() ?: 0.0) > 0.0,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("save_employee_button"),
        ) {
          Text(if (existing == null) "Save Employee" else "Update Employee")
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}
