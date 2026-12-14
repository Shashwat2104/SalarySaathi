package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.AttendanceCalendarColors
import com.example.ui.components.AttendanceMonthlyCalendarCard
import com.example.ui.components.CalendarDatePickerDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
  data: CompanyWorkspaceData,
  onSelectDate: (String) -> Unit,
  onMarkAttendance: (AttendanceRecord) -> Unit,
  onApproveStaffAttendance: (AttendanceRecord) -> Unit,
  onRejectStaffAttendance: (AttendanceRecord, String) -> Unit,
  onBulkMark: (String) -> Unit,
  onOpenRangeEntry: () -> Unit = {},
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val activeStaff = remember(data.employees) {
    data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  }
  val selectedDate = data.selectedAttendanceDate
  val dateAttendanceMap = remember(data.attendance, selectedDate) {
    data.attendance.filter { it.date == selectedDate }.associateBy { it.employeeId }
  }

  var editingOtEmployee by remember { mutableStateOf<Pair<Employee, AttendanceRecord?>?>(null) }
  var rejectingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }
  var pendingBulkStatus by remember { mutableStateOf<AttendanceStatus?>(null) }
  var showMonthlyCalendar by remember { mutableStateOf(true) }
  var calendarEmployeeId by remember { mutableStateOf<String?>(null) }
  var calendarMonthKey by remember(selectedDate) { mutableStateOf(selectedDate.take(7)) }
  val pendingRequests = data.pendingAttendanceForApproval

  val calendarRecords = remember(data.attendance, calendarEmployeeId) {
    if (calendarEmployeeId == null) data.attendance
    else data.attendance.filter { it.employeeId == calendarEmployeeId }
  }

  val presentCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.PRESENT.name }
  val halfCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.HALF_DAY.name }
  val absentCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.ABSENT.name }
  val unmarkedCount = activeStaff.count { it.id !in dateAttendanceMap }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Attendance", style = MaterialTheme.typography.headlineSmall)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = showMonthlyCalendar,
          onClick = { showMonthlyCalendar = !showMonthlyCalendar },
          label = { Text(if (showMonthlyCalendar) "Calendar" else "Show Cal") },
          leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.testTag("toggle_attendance_calendar"),
        )
        notificationBell()
      }
    }

    // Minimal Date Switcher with Calendar Picker
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { onSelectDate(shiftIsoDate(selectedDate, -1)) },
        modifier = Modifier.testTag("prev_date_button"),
      ) {
        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
      }
      Surface(
        onClick = { showDatePicker = true },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("open_attendance_date_picker"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
          Icon(
            Icons.Default.CalendarMonth,
            contentDescription = "Pick attendance date",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = formatIsoDateForDisplay(selectedDate),
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      IconButton(
        onClick = { onSelectDate(shiftIsoDate(selectedDate, 1)) },
        modifier = Modifier.testTag("next_date_button"),
      ) {
        Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
      }
    }

    // Calm 4-Dot Color Summary Bar
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        MinimalAttStat("Present", "$presentCount", AttendanceCalendarColors.Present)
        MinimalAttStat("Half", "$halfCount", AttendanceCalendarColors.HalfDay)
        MinimalAttStat("Absent", "$absentCount", AttendanceCalendarColors.Absent)
        MinimalAttStat("Empty", "$unmarkedCount", AttendanceCalendarColors.NotFilled)
      }
    }

    Spacer(Modifier.height(10.dp))

    // Responsive Bulk Action Row: wraps gracefully on small screens and 130%+ font scales
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = { pendingBulkStatus = AttendanceStatus.PRESENT },
        enabled = activeStaff.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("bulk_mark_present_button"),
      ) {
        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text("All Present")
      }
      OutlinedButton(
        onClick = { pendingBulkStatus = AttendanceStatus.WEEKLY_OFF },
        enabled = activeStaff.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Weekly Off")
      }
      OutlinedButton(
        onClick = onOpenRangeEntry,
        enabled = activeStaff.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("open_attendance_range_button"),
      ) {
        Text("Date Range")
      }
    }

    Spacer(Modifier.height(10.dp))

    if (activeStaff.isEmpty()) {
      MinimalEmptyState(
        icon = Icons.Outlined.EventAvailable,
        title = "No active staff yet",
        subtitle = "Add employees in the Staff tab to begin marking daily attendance.",
      )
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (showMonthlyCalendar) {
          item(key = "calendar_filter_chips") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = calendarEmployeeId == null,
                onClick = { calendarEmployeeId = null },
                label = { Text("All Staff") },
                shape = RoundedCornerShape(999.dp),
              )
              activeStaff.forEach { emp ->
                FilterChip(
                  selected = calendarEmployeeId == emp.id,
                  onClick = { calendarEmployeeId = emp.id },
                  label = { Text(emp.name, maxLines = 1) },
                  shape = RoundedCornerShape(999.dp),
                )
              }
            }
          }
          item(key = "monthly_attendance_calendar") {
            AttendanceMonthlyCalendarCard(
              monthKey = calendarMonthKey,
              selectedIsoDate = selectedDate,
              records = calendarRecords,
              totalActiveStaffCount = activeStaff.size,
              singleEmployeeMode = calendarEmployeeId != null,
              onSelectDate = { pickedIso ->
                onSelectDate(pickedIso)
                calendarMonthKey = pickedIso.take(7)
              },
              onChangeMonth = { newMonth ->
                calendarMonthKey = newMonth
              },
            )
          }
        }

        if (pendingRequests.isNotEmpty()) {
          item {
            MinimalSectionHeader("Pending Selfie Approvals (${pendingRequests.size})")
          }
          items(pendingRequests, key = { "pending_${it.id}" }) { pendingRec ->
            PendingAttendanceApprovalCard(
              record = pendingRec,
              onApprove = { onApproveStaffAttendance(pendingRec) },
              onReject = { rejectingRecord = pendingRec },
            )
          }
          item {
            MinimalSectionHeader("Daily Register • ${formatIsoDateForDisplay(selectedDate)}")
          }
        }

        items(activeStaff, key = { it.id }) { emp ->
          val existing = dateAttendanceMap[emp.id]
          AttendanceEmployeeRow(
            employee = emp,
            record = existing,
            selectedDate = selectedDate,
            onSelectStatus = { status ->
              onMarkAttendance(
                AttendanceRecord(
                  id = "${emp.id}_$selectedDate",
                  employeeId = emp.id,
                  employeeName = emp.name,
                  staffUid = emp.staffUid,
                  date = selectedDate,
                  monthKey = selectedDate.take(7),
                  status = status.name,
                  overtimeHours = existing?.overtimeHours ?: 0.0,
                  notes = existing?.notes,
                )
              )
            },
            onOpenOvertime = { editingOtEmployee = emp to existing },
          )
        }
      }
    }
  }

  if (showDatePicker) {
    CalendarDatePickerDialog(
      initialIsoDate = selectedDate,
      onDateSelected = { pickedIso ->
        onSelectDate(pickedIso)
        calendarMonthKey = pickedIso.take(7)
      },
      onDismiss = { showDatePicker = false },
    )
  }

  pendingBulkStatus?.let { status ->
    val markedCount = activeStaff.size - unmarkedCount
    ConfirmActionDialog(
      title = "Mark all ${status.label}?",
      message = "${activeStaff.size} active staff will be marked ${status.label} on ${formatIsoDateForDisplay(selectedDate)}." +
        if (markedCount > 0) " $markedCount already have attendance for this day; it is replaced unless it is approved, waiting for approval, or in a month whose salary is approved." else "",
      confirmLabel = "Mark all ${status.label}",
      isDestructive = markedCount > 0,
      onConfirm = {
        pendingBulkStatus = null
        onBulkMark(status.name)
      },
      onDismiss = { pendingBulkStatus = null },
    )
  }

  rejectingRecord?.let { rec ->
    ReasonPromptDialog(
      title = "Reject Attendance",
      subtitle = "${rec.employeeName} (${formatIsoDateForDisplay(rec.date)})",
      label = "Rejection Reason *",
      onDismiss = { rejectingRecord = null },
      onConfirm = { reason ->
        onRejectStaffAttendance(rec, reason)
        rejectingRecord = null
      },
    )
  }

  editingOtEmployee?.let { (emp, rec) ->
    OvertimeAndNotesDialog(
      employee = emp,
      existing = rec,
      selectedDate = selectedDate,
      onDismiss = { editingOtEmployee = null },
      onSave = { status, otHours, note ->
        onMarkAttendance(
          AttendanceRecord(
            id = "${emp.id}_$selectedDate",
            employeeId = emp.id,
            employeeName = emp.name,
            staffUid = emp.staffUid,
            date = selectedDate,
            monthKey = selectedDate.take(7),
            status = status,
            overtimeHours = otHours,
            notes = note,
          )
        )
        editingOtEmployee = null
      },
    )
  }
}

@Composable
private fun MinimalAttStat(
  label: String,
  count: String,
  dotColor: Color,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Text(
        text = count,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
        fontWeight = FontWeight.SemiBold,
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun AttendanceEmployeeRow(
  employee: Employee,
  record: AttendanceRecord?,
  selectedDate: String,
  onSelectStatus: (AttendanceStatus) -> Unit,
  onOpenOvertime: () -> Unit,
) {
  MinimalCard(contentPadding = 14.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(employee.name, style = MaterialTheme.typography.titleSmall)
        Text(
          "${employee.employeeCode} • ${if (employee.isDaily) "Daily" else "Monthly"}" +
            if ((record?.overtimeHours ?: 0.0) > 0.0) " • OT ${record!!.overtimeHours}h" else "",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (record != null) {
          when (record.approvalStatus) {
            AttendanceApprovalStatus.PENDING_APPROVAL.name -> Icon(
              Icons.Default.Schedule,
              contentDescription = "Pending Approval",
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(18.dp),
            )
            AttendanceApprovalStatus.REJECTED.name -> Icon(
              Icons.Default.Cancel,
              contentDescription = "Rejected",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            else -> Icon(
              Icons.Default.CheckCircle,
              contentDescription = "Approved",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        TextButton(
          onClick = onOpenOvertime,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text(if ((record?.overtimeHours ?: 0.0) > 0.0) "${record!!.overtimeHours}h OT" else "OT")
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AttendanceStatus.entries.forEach { st ->
        FilterChip(
          selected = record?.status == st.name,
          onClick = { onSelectStatus(st) },
          label = { Text(st.label, maxLines = 1) },
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.testTag("att_${employee.employeeCode}_${st.shortCode}_$selectedDate"),
        )
      }
    }
  }
}

@Composable
private fun OvertimeAndNotesDialog(
  employee: Employee,
  existing: AttendanceRecord?,
  selectedDate: String,
  onDismiss: () -> Unit,
  onSave: (String, Double, String?) -> Unit,
) {
  var status by remember { mutableStateOf(existing?.status ?: AttendanceStatus.PRESENT.name) }
  var otText by remember { mutableStateOf(plainAmount(existing?.overtimeHours ?: 0.0)) }
  var note by remember { mutableStateOf(existing?.notes ?: "") }
  val otValue = if (otText.isBlank()) 0.0 else otText.toDoubleOrNull()
  val otError = when {
    otValue == null -> "Enter overtime hours as a number."
    otValue > 24.0 -> "Overtime cannot be more than 24 hours."
    else -> null
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${employee.name} • ${formatIsoDateForDisplay(selectedDate)}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (existing == null) {
          Text(
            "No attendance is marked for this day yet. Saving marks ${employee.name} as Present.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedTextField(
          value = otText,
          onValueChange = { otText = it.filter { c -> c.isDigit() || c == '.' } },
          isError = otError != null,
          supportingText = { FieldValidationText(otError) },
          label = { Text("Overtime Hours") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (Optional)") },
          placeholder = { Text("Reason or overtime note") },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(status, otValue ?: 0.0, note.trim().takeIf { it.isNotEmpty() }) },
        enabled = otError == null,
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

private fun shiftIsoDate(isoDate: String, deltaDays: Int): String {
  return try {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val date = sdf.parse(isoDate) ?: return isoDate
    val cal = Calendar.getInstance().apply {
      time = date
      add(Calendar.DAY_OF_MONTH, deltaDays)
    }
    sdf.format(cal.time)
  } catch (_: Exception) {
    isoDate
  }
}
