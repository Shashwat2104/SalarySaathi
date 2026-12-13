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
 * Owner enters Present/Absent for one employee over a date range. Step 1 picks the range,
 * step 2 reviews every day (new, update, unchanged, conflict, locked) before anything is saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkAttendanceRangeSheet(
  employees: List<Employee>,
  preview: List<RangeDayPlan>?,
  isBusy: Boolean,
  onPreview: (Employee, Map<String, String>) -> Unit,
  onApply: (Employee, Map<String, String>, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var employee by remember { mutableStateOf(employees.firstOrNull()) }
  var startDate by remember { mutableStateOf(currentDateIso()) }
  var endDate by remember { mutableStateOf(currentDateIso()) }
  var defaultStatus by remember { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var rangeError by remember { mutableStateOf<String?>(null) }
  var overwriteConflicts by remember { mutableStateOf(false) }
  val overrides = remember { mutableStateMapOf<String, String>() }

  // Re-plan locally when the owner flips a day, using what the server returned for that day.
  val plans = preview?.map { p ->
    val desired = overrides[p.date] ?: p.desiredStatus
    val existing = p.existingStatus?.let { AttendanceRecord(status = it, approvalStatus = p.existingApproval ?: "") }
    AttendanceRangePlanner.plan(p.date, desired, existing, p.action == RangeAction.LOCKED)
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

      if (plans == null) {
        Text("Employee", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          employees.forEach { emp ->
            FilterChip(
              selected = employee?.id == emp.id,
              onClick = { employee = emp },
              label = { Text(emp.name, maxLines = 1) },
              shape = RoundedCornerShape(999.dp),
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
              val emp = employee ?: return@Button
              runCatching { AttendanceRangePlanner.datesBetween(startDate, endDate) }
                .onSuccess { dates ->
                  rangeError = null
                  overrides.clear()
                  onPreview(emp, dates.associateWith { defaultStatus })
                }
                .onFailure { rangeError = it.message }
            },
            enabled = employee != null && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("preview_attendance_range_button"),
          ) { Text("Review changes") }
        }
      } else {
        val emp = employee
        Text(
          "${emp?.name} • ${plans.first().date} to ${plans.last().date}. Tap a day to switch Present/Absent.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val counts = plans.groupingBy { it.action }.eachCount()
        Text(
          RangeAction.entries.filter { (counts[it] ?: 0) > 0 }.joinToString(" • ") { "${counts[it]} ${it.label}" },
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.testTag("range_summary"),
        )
        plans.forEach { p ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(p.date, style = MaterialTheme.typography.bodyMedium)
              Text(
                buildString {
                  append(p.existingStatus?.let { "Now: $it (${p.existingApproval})" } ?: "No record")
                  append(" • ${p.action.label}")
                  p.note?.let { append(" • $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (p.action == RangeAction.CONFLICT || p.action == RangeAction.LOCKED) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
            FilterChip(
              selected = p.desiredStatus == AttendanceStatus.PRESENT.name,
              enabled = p.action != RangeAction.LOCKED,
              onClick = {
                overrides[p.date] =
                  if (p.desiredStatus == AttendanceStatus.PRESENT.name) AttendanceStatus.ABSENT.name else AttendanceStatus.PRESENT.name
              },
              label = { Text(if (p.desiredStatus == AttendanceStatus.PRESENT.name) "P" else "A") },
              modifier = Modifier.testTag("range_day_${p.date}"),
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
        val writeCount = plans.count { AttendanceRangePlanner.shouldWrite(it, overwriteConflicts) }
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
          Button(
            onClick = { emp?.let { onApply(it, plans.associate { p -> p.date to p.desiredStatus }, overwriteConflicts) } },
            enabled = emp != null && writeCount > 0 && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("apply_attendance_range_button"),
          ) { Text("Save $writeCount day(s)") }
        }
      }
    }
  }
}
