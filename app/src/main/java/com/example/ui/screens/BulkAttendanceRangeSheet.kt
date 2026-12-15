package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.currentDateIso
import com.example.domain.AttendanceRangePlanner
import com.example.domain.RangeAction
import com.example.domain.RangeDayPlan
import com.example.ui.components.displayLabel
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.FieldValidationText

/** "Sun, 14 Dec" for an ISO date; falls back to the raw text when it cannot parse. */
private fun rangeDayLabel(isoDate: String): String = runCatching {
  java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale.ENGLISH)
    .format(java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(isoDate)!!)
}.getOrDefault(isoDate)

private fun RangeAction.labelRes(): Int = when (this) {
  RangeAction.CREATE -> R.string.people_range_action_new
  RangeAction.UPDATE -> R.string.people_range_action_update
  RangeAction.UNCHANGED -> R.string.people_range_action_unchanged
  RangeAction.CONFLICT -> R.string.people_range_action_conflict
  RangeAction.LOCKED -> R.string.people_range_action_locked
}

private fun RangeAction.countRes(): Int = when (this) {
  RangeAction.CREATE -> R.plurals.people_range_count_new
  RangeAction.UPDATE -> R.plurals.people_range_count_update
  RangeAction.UNCHANGED -> R.plurals.people_range_count_unchanged
  RangeAction.CONFLICT -> R.plurals.people_range_count_conflict
  RangeAction.LOCKED -> R.plurals.people_range_count_locked
}

/** "1 new • 2 conflicts": plain words for the planner's actions, in enum order, zero counts left out. */
@Composable
private fun rangeCountsText(counts: Map<RangeAction, Int>): String =
  RangeAction.entries.filter { (counts[it] ?: 0) > 0 }
    .map { action -> counts.getValue(action).let { n -> pluralStringResource(action.countRes(), n, n) } }
    .joinToString(" • ")

/**
 * Owner enters Present/Absent for one or more employees over a date range. Step 1 picks the
 * employees and range, step 2 reviews every employee/day (new, update, unchanged, conflict, locked)
 * before anything is saved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
  // Preselect only when there is no choice to make (finding B3).
  var selectedIds by remember(employees) {
    mutableStateOf(employees.singleOrNull()?.id?.let { setOf(it) } ?: emptySet())
  }
  val selectedEmployees = remember(employees, selectedIds) {
    employees.filter { it.id in selectedIds }
  }
  var startDate by remember { mutableStateOf(currentDateIso()) }
  var endDate by remember { mutableStateOf(currentDateIso()) }
  var defaultStatus by remember { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var rangeError by remember { mutableStateOf<String?>(null) }
  var overwriteConflicts by remember { mutableStateOf(false) }
  var editingSelection by remember { mutableStateOf(false) } // "Edit selection" returns from the review step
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
      Text(stringResource(R.string.people_range_title), style = MaterialTheme.typography.headlineSmall)

      if (plansByEmployee == null || editingSelection) {
        Text(stringResource(R.string.people_range_employees_selected, selectedEmployees.size), style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val allSelected = employees.isNotEmpty() && selectedIds.size == employees.size
          FilterChip(
            selected = allSelected,
            onClick = {
              selectedIds = if (allSelected) {
                emptySet()
              } else {
                employees.map { it.id }.toSet()
              }
            },
            label = { Text(stringResource(R.string.people_range_all_staff, employees.size)) },
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.testTag("range_select_all_employees"),
          )
          employees.forEach { emp ->
            val isSelected = emp.id in selectedIds
            FilterChip(
              selected = isSelected,
              onClick = {
                selectedIds = if (isSelected) {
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
            label = stringResource(R.string.people_range_start_date),
            testTagName = "range_start_date",
            modifier = Modifier.weight(1f),
          )
          CalendarDatePickerField(
            value = endDate,
            onDateSelected = { endDate = it },
            label = stringResource(R.string.people_range_end_date),
            testTagName = "range_end_date",
            modifier = Modifier.weight(1f),
          )
        }
        Text(stringResource(R.string.people_range_mark_every_day), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT).forEach { st ->
            FilterChip(
              selected = defaultStatus == st.name,
              onClick = { defaultStatus = st.name },
              label = { Text(st.displayLabel()) },
              shape = RoundedCornerShape(999.dp),
            )
          }
        }
        FieldValidationText(rangeError)
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(stringResource(R.string.people_cancel)) }
          Button(
            onClick = {
              if (selectedEmployees.isEmpty()) return@Button
              runCatching { AttendanceRangePlanner.datesBetween(startDate, endDate) }
                .onSuccess { dates ->
                  rangeError = null
                  editingSelection = false
                  overrides.clear()
                  onPreview(selectedEmployees, dates.associateWith { defaultStatus })
                }
                .onFailure { rangeError = it.message }
            },
            enabled = selectedEmployees.isNotEmpty() && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("preview_attendance_range_button"),
          ) { Text(stringResource(R.string.people_range_review)) }
        }
      } else {
        val allPlans = plansByEmployee.values.flatten()
        val samplePlans = plansByEmployee.values.firstOrNull().orEmpty()
        val empHeader = if (selectedEmployees.size == 1) {
          selectedEmployees.first().name
        } else {
          pluralStringResource(R.plurals.people_range_staff_members, selectedEmployees.size, selectedEmployees.size)
        }
        if (samplePlans.isNotEmpty()) {
          Text(
            stringResource(
              R.string.people_range_header,
              empHeader,
              rangeDayLabel(samplePlans.first().date),
              rangeDayLabel(samplePlans.last().date),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val counts = allPlans.groupingBy { it.action }.eachCount()
        Text(
          rangeCountsText(counts),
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
              Text(rangeDayLabel(sample.date), style = MaterialTheme.typography.bodyMedium)
              val stLabel = sample.existingStatus?.let { st -> AttendanceStatus.entries.firstOrNull { it.name == st }?.displayLabel() ?: st }
              val apLabel = AttendanceApprovalStatus.entries.firstOrNull { it.name == sample.existingApproval }?.displayLabel()
              val nowText = when {
                stLabel == null -> stringResource(R.string.people_range_no_record)
                apLabel == null -> stringResource(R.string.people_range_now, stLabel)
                else -> stringResource(R.string.people_range_now_with_approval, stLabel, apLabel)
              }
              val detailText = if (selectedEmployees.size == 1) {
                // The planner note can hold raw codes; nowText already shows the approved status.
                val note = when {
                  sample.action == RangeAction.LOCKED -> stringResource(R.string.people_range_note_locked)
                  sample.action == RangeAction.CONFLICT && sample.existingApproval == AttendanceApprovalStatus.PENDING_APPROVAL.name ->
                    stringResource(R.string.people_range_note_pending)
                  else -> null
                }
                listOfNotNull(nowText, stringResource(sample.action.labelRes()), note).joinToString(" • ")
              } else {
                rangeCountsText(datePlans.groupingBy { it.action }.eachCount())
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
              label = {
                Text(
                  when (sample.desiredStatus) {
                    AttendanceStatus.PRESENT.name -> stringResource(R.string.people_stat_present)
                    AttendanceStatus.HALF_DAY.name -> stringResource(R.string.people_range_half_day)
                    else -> stringResource(R.string.people_stat_absent)
                  },
                )
              },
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
            Text(pluralStringResource(R.plurals.people_range_overwrite, conflictCount, conflictCount), style = MaterialTheme.typography.bodyMedium)
          }
        }
        val writeCount = allPlans.count { AttendanceRangePlanner.shouldWrite(it, overwriteConflicts) }
        // FlowRow moves a whole button to the next line at large font sizes, so no label breaks inside a word.
        FlowRow(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
          TextButton(
            onClick = { editingSelection = true },
            enabled = !isBusy,
            modifier = Modifier.testTag("range_edit_selection_button"),
          ) { Text(stringResource(R.string.people_range_edit_selection)) }
          TextButton(onClick = onDismiss, enabled = !isBusy) { Text(stringResource(R.string.people_cancel)) }
          Button(
            onClick = {
              if (selectedEmployees.isNotEmpty() && samplePlans.isNotEmpty()) {
                onApply(selectedEmployees, samplePlans.associate { p -> p.date to p.desiredStatus }, overwriteConflicts)
              }
            },
            enabled = selectedEmployees.isNotEmpty() && writeCount > 0 && !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("apply_attendance_range_button"),
          ) { Text(pluralStringResource(R.plurals.people_range_save_entries, writeCount, writeCount)) }
        }
      }
    }
  }
}
