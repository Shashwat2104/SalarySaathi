package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.currentDateIso
import com.example.domain.AttendanceRangePlanner
import com.example.domain.RangeAction
import com.example.domain.RangeDayPlan
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.FieldValidationText

/**
 * Owner enters Present/Absent for one or more employees over a date range. Step 1 picks the
 * employees and range, step 2 reviews every employee/day (new, update, unchanged, conflict, locked)
 * before anything is saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkAttendanceRangeSheet(
  employees: List<Employee>,
  preview: Map<String, List<RangeDayPlan>>?,
  isBusy: Boolean,
  onPreview: (List<Employee>, Map<String, String>) -> Unit,
  onApply: (List<Employee>, Map<String, String>, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedIds by remember(employees) {
    mutableStateOf(employees.firstOrNull()?.id?.let { setOf(it) } ?: emptySet())
  }
  val selectedEmployees = remember(employees, selectedIds) {
    employees.filter { it.id in selectedIds }
  }
  var startDate by remember { mutableStateOf(currentDateIso()) }
  var endDate by remember { mutableStateOf(currentDateIso()) }
  var defaultStatus by remember { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var rangeError by remember { mutableStateOf<String?>(null) }
  var overwriteConflicts by remember { mutableStateOf(false) }
  val overrides = remember { mutableStateMapOf<String, String>() }

  // Re-plan locally when the owner flips a day, using what the server returned for every selected employee.
  val plansByEmployee: Map<String, List<RangeDayPlan>>? = preview?.mapValues { (_, list) ->
    list.map { p ->
      val desired = overrides[p.date] ?: p.desiredStatus
      val existing = p.existingStatus?.let { AttendanceRecord(status = it, approvalStatus = p.existingApproval ?: "") }
      AttendanceRangePlanner.plan(p.date, desired, existing, p.action == RangeAction.LOCKED)
    }
  }

  ModalBottomSheet(onDismissRequest = { if (!isBusy) onDismiss() }, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Attendance for a date range", style = MaterialTheme.typography.headlineSmall)

      if (plansByEmployee == null) {
        Text("Employees (${selectedEmployees.size} selected)", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val allSelected = employees.isNotEmpty() && selectedIds.size == employees.size
          FilterChip(
            selected = allSelected,
            onClick = {
              selectedIds = if (allSelected) {
                employees.firstOrNull()?.id?.let { setOf(it) } ?: emptySet()
              } else {
                employees.map { it.id }.toSet()
              }
            },
            label = { Text("All Staff (${employees.size})") },
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.testTag("range_select_all_employees"),
          )
          employees.forEach { emp ->
            val isSelected = emp.id in selectedIds
            FilterChip(
              selected = isSelected,
              onClick = {
                selectedIds = if (isSelected && selectedIds.size > 1) {
                  selectedIds - emp.id
                } else {
                  selectedIds + emp.id
                }
              },
              label = { Text(emp.name, maxLines = 1) },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.testTag("range_employee_${emp.employeeCode}"),
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          CalendarDatePickerField(
            value = startDate,
            onDateSelected = { startDate = it },
            label = "Start date",
            testTagName = "range_start_date",
            modifier = Modifier.weight(1f),
          )
          CalendarDatePickerField(
            value = endDate,
            onDateSelected = { endDate = it },
            label = "End date",
            testTagName = "range_end_date",
            modifier = Modifier.weight(1f),
          )
        }
        Text("Mark every day as", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT).forEach { st ->
            FilterChip(
              selected = defaultStatus == st.name,
              onClick = { defaultStatus = st.name },
              label = { Text(st.label) },
              shape = RoundedCornerShape(999.dp),
            )
          }
        }
        FieldValidationText(rangeError)
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Button(
            onClick = {
              if (selectedEmployees.isEmpty()) return@Button
              runCatching { AttendanceRangePlanner.datesBetween(startDate, endDate) }
                .onSuccess { dates ->
                  rangeError = null
                  overrides.clear()
                  onPreview(selectedEmployees, dates.associateWith { defaultStatus })
                }
                .onFailure { rangeError = it.message }
            },
            enabled = selectedEmployees.isNotEmpty() && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("preview_attendance_range_button"),
          ) { Text("Review changes") }
        }
      } else {
        val allPlans = plansByEmployee.values.flatten()
        val samplePlans = plansByEmployee.values.firstOrNull().orEmpty()
        val empHeader = if (selectedEmployees.size == 1) {
          selectedEmployees.first().name
        } else {
          "${selectedEmployees.size} staff members"
        }
        if (samplePlans.isNotEmpty()) {
          Text(
            "$empHeader • ${samplePlans.first().date} to ${samplePlans.last().date}. Tap a day to switch Present/Absent.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val counts = allPlans.groupingBy { it.action }.eachCount()
        Text(
          RangeAction.entries.filter { (counts[it] ?: 0) > 0 }.joinToString(" • ") { "${counts[it]} ${it.label}" },
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.testTag("range_summary"),
        )
        samplePlans.forEach { sample ->
          val datePlans = plansByEmployee.values.mapNotNull { list -> list.firstOrNull { it.date == sample.date } }
          val hasConflictOrLock = datePlans.any { it.action == RangeAction.CONFLICT || it.action == RangeAction.LOCKED }
          val allLocked = datePlans.isNotEmpty() && datePlans.all { it.action == RangeAction.LOCKED }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(sample.date, style = MaterialTheme.typography.bodyMedium)
              val detailText = if (selectedEmployees.size == 1) {
                buildString {
                  append(sample.existingStatus?.let { "Now: $it (${sample.existingApproval})" } ?: "No record")
                  append(" • ${sample.action.label}")
                  sample.note?.let { append(" • $it") }
                }
              } else {
                val dayCounts = datePlans.groupingBy { it.action }.eachCount()
                RangeAction.entries.filter { (dayCounts[it] ?: 0) > 0 }
                  .joinToString(" • ") { "${dayCounts[it]} ${it.label}" }
              }
              Text(
                detailText,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasConflictOrLock) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
            FilterChip(
              selected = sample.desiredStatus == AttendanceStatus.PRESENT.name,
              enabled = !allLocked,
              onClick = {
                overrides[sample.date] =
                  if (sample.desiredStatus == AttendanceStatus.PRESENT.name) AttendanceStatus.ABSENT.name else AttendanceStatus.PRESENT.name
              },
              label = { Text(if (sample.desiredStatus == AttendanceStatus.PRESENT.name) "P" else "A") },
              modifier = Modifier.testTag("range_day_${sample.date}"),
            )
          }
        }
        val conflictCount = counts[RangeAction.CONFLICT] ?: 0
        if (conflictCount > 0) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = overwriteConflicts,
              onCheckedChange = { overwriteConflicts = it },
              modifier = Modifier.testTag("range_overwrite_conflicts"),
            )
            Text("Overwrite $conflictCount conflicting record(s)", style = MaterialTheme.typography.bodyMedium)
          }
        }
        val writeCount = allPlans.count { AttendanceRangePlanner.shouldWrite(it, overwriteConflicts) }
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
          Button(
            onClick = {
              if (selectedEmployees.isNotEmpty() && samplePlans.isNotEmpty()) {
                onApply(selectedEmployees, samplePlans.associate { p -> p.date to p.desiredStatus }, overwriteConflicts)
              }
            },
            enabled = selectedEmployees.isNotEmpty() && writeCount > 0 && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("apply_attendance_range_button"),
          ) { Text("Save $writeCount entry(s)") }
        }
      }
    }
  }
}
