package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomSalaryField
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.domain.PayrollEngine
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.buildSalarySlip

/**
 * Owner-only: generates one employee's salary slip for the selected month, automatically or with
 * custom values. Custom values apply to this slip only; source records are never changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalarySlipSheet(
  data: CompanyWorkspaceData,
  initialEmployeeId: String?,
  initialCustom: Boolean,
  onSelectMonth: (String) -> Unit,
  onGenerate: (Employee, Map<CustomSalaryField, Double>?) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val monthKey = data.selectedMonthKey
  val employees = remember(data.employees) { data.employees.filter { it.status == EmployeeStatus.ACTIVE.name } }
  var employeeId by remember { mutableStateOf(initialEmployeeId ?: employees.firstOrNull()?.id) }
  var custom by remember { mutableStateOf(initialCustom) }
  var pickerOpen by remember { mutableStateOf(false) }
  val employee = employees.firstOrNull { it.id == employeeId }
  val existing = employee?.let { emp -> data.payrollRecords.firstOrNull { it.id == "${monthKey}_${emp.id}" } }
  val locked = existing != null && existing.paymentStatus != PaymentStatus.PENDING.name

  val autoSlip = remember(employee, data) { employee?.let { runCatching { buildSalarySlip(data, it, null) }.getOrNull() } }
  val systemValues = remember(autoSlip, employee) {
    if (autoSlip != null && employee != null) PayrollEngine.systemValues(autoSlip, employee) else emptyMap()
  }
  // Prefill: the system values, then any values already saved on this employee's custom draft.
  // Refilled when the records behind the system values change, so stale values are never saved as overrides.
  val fields = remember(employeeId, monthKey, systemValues) {
    mutableStateMapOf<CustomSalaryField, String>().apply {
      systemValues.forEach { (f, system) ->
        val saved = existing?.takeIf { it.isCustom }?.customInputs?.get(f.name)
        put(f, plain(saved ?: system))
      }
    }
  }
  val parsed = CustomSalaryField.entries.associateWith { fields[it]?.trim()?.toDoubleOrNull() }
  val inputError = if (custom) parsed.entries.firstOrNull { it.value == null }?.let { "Enter a number for ${it.key.label}." } else null

  val preview = if (employee == null || inputError != null) {
    null
  } else {
    runCatching {
      buildSalarySlip(data, employee, if (custom) parsed.mapValues { it.value!! } else null)
    }
  }
  val previewError = preview?.exceptionOrNull()?.message

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Generate Salary Slip", style = MaterialTheme.typography.headlineSmall)

      // 1. Employee
      Box {
        OutlinedButton(
          onClick = { pickerOpen = true },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("slip_employee_picker"),
        ) {
          Text(employee?.let { "${it.name} (${it.employeeCode})" } ?: "Select employee")
        }
        DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }) {
          employees.forEach { emp ->
            DropdownMenuItem(
              text = { Text("${emp.name} (${emp.employeeCode})") },
              onClick = {
                employeeId = emp.id
                pickerOpen = false
              },
            )
          }
        }
      }

      // 2. Period
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, -1)) }) {
          Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
        }
        Text(monthLabel(monthKey), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, 1)) }) {
          Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
        }
      }

      // 3. Method
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = !custom,
          onClick = { custom = false },
          shape = SegmentedButtonDefaults.itemShape(0, 2),
          modifier = Modifier.testTag("slip_mode_auto"),
        ) { Text("Automatic") }
        SegmentedButton(
          selected = custom,
          onClick = { custom = true },
          shape = SegmentedButtonDefaults.itemShape(1, 2),
          modifier = Modifier.testTag("slip_mode_custom"),
        ) { Text("Custom") }
      }
      Text(
        if (custom) {
          "Values are prefilled from attendance, expenses and advances. Your values apply to this slip only; stored attendance and expense records do not change."
        } else {
          "Calculated from recorded attendance, approved expenses, advances and the salary structure."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (locked) {
        FieldValidationText(
          "This month's salary for ${employee?.name} is already ${existing?.paymentStatus?.lowercase()}. Reopen it on the Payroll screen before you generate a new slip."
        )
      }

      // 4-5. Custom components
      if (custom && employee != null) {
        CustomSalaryField.entries.forEach { f ->
          val changed = parsed[f] != null && systemValues[f] != null && parsed[f] != systemValues[f]
          OutlinedTextField(
            value = fields[f].orEmpty(),
            onValueChange = { fields[f] = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
            label = { Text(f.label) },
            supportingText = {
              Text(
                if (changed) "Changed by you (system: ${plain(systemValues.getValue(f))})" else "From records",
                color = if (changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("slip_field_${f.name}"),
          )
        }
      }

      // 6-7. Review
      FieldValidationText(inputError ?: previewError)
      preview?.getOrNull()?.let { slip ->
        MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("slip_preview")) {
          Text("Net payable: ${formatInr(slip.netPayable)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            slip.explanationSummary.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 8. Generate
      Button(
        onClick = {
          if (employee != null) {
            onGenerate(employee, if (custom) parsed.mapValues { it.value!! } else null)
            onDismiss()
          }
        },
        enabled = employee != null && !locked && preview?.isSuccess == true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("slip_generate_button"),
      ) {
        Text(if (existing == null) "Generate Slip" else "Replace Draft Slip")
      }
    }
  }
}

private fun plain(value: Double): String =
  if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
