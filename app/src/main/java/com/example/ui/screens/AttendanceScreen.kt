package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceScreen(
  data: CompanyWorkspaceData,
  onSelectDate: (String) -> Unit,
  onMarkAttendance: (AttendanceRecord) -> Unit,
  onApproveStaffAttendance: (AttendanceRecord) -> Unit,
  onRejectStaffAttendance: (AttendanceRecord, String) -> Unit,
  onBulkMark: (String) -> Unit,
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
  val pendingRequests = data.pendingAttendanceForApproval

  val presentCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.PRESENT.name }
  val halfCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.HALF_DAY.name }
  val absentCount = dateAttendanceMap.values.count { it.status == AttendanceStatus.ABSENT.name }
  val unmarkedCount = activeStaff.count { it.id !in dateAttendanceMap }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(12.dp))
    Text("Attendance & Overtime", style = MaterialTheme.typography.headlineSmall)

    // Date Bar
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = selectedDate,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
      IconButton(
        onClick = { onSelectDate(shiftIsoDate(selectedDate, 1)) },
        modifier = Modifier.testTag("next_date_button"),
      ) {
        Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
      }
    }

    // Summary Strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AttStatPill("Present", "$presentCount", MaterialTheme.colorScheme.secondaryContainer)
      AttStatPill("Half", "$halfCount", MaterialTheme.colorScheme.tertiaryContainer)
      AttStatPill("Absent", "$absentCount", MaterialTheme.colorScheme.errorContainer)
      AttStatPill("Pending", "$unmarkedCount", MaterialTheme.colorScheme.surfaceVariant)
    }

    Spacer(Modifier.height(10.dp))

    // Bulk Actions
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = { onBulkMark(AttendanceStatus.PRESENT.name) },
        enabled = activeStaff.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .testTag("bulk_mark_present_button"),
      ) {
        Icon(Icons.Default.DoneAll, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("All Present", maxLines = 1)
      }
      OutlinedButton(
        onClick = { onBulkMark(AttendanceStatus.WEEKLY_OFF.name) },
        enabled = activeStaff.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f),
      ) {
        Text("Weekly Off", maxLines = 1)
      }
    }

    Spacer(Modifier.height(10.dp))

    if (activeStaff.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          "No active staff found. Add employees in the Staff tab to begin marking attendance.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp),
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (pendingRequests.isNotEmpty()) {
          item {
            Text(
              "Selfie & GPS Attendance Requests (${pendingRequests.size})",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          items(pendingRequests, key = { "pending_${it.id}" }) { pendingRec ->
            PendingAttendanceApprovalCard(
              record = pendingRec,
              onApprove = { onApproveStaffAttendance(pendingRec) },
              onReject = { rejectingRecord = pendingRec },
            )
          }
          item {
            Spacer(Modifier.height(4.dp))
            Text("Daily Register ($selectedDate)", style = MaterialTheme.typography.titleMedium)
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

  rejectingRecord?.let { rec ->
    ReasonPromptDialog(
      title = "Reject Attendance",
      subtitle = "${rec.employeeName} (${rec.date})",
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
private fun androidx.compose.foundation.layout.RowScope.AttStatPill(
  label: String,
  count: String,
  containerColor: androidx.compose.ui.graphics.Color,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    modifier = Modifier.weight(1f),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(count, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
      Text(label, style = MaterialTheme.typography.labelSmall)
    }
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
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(employee.name, style = MaterialTheme.typography.titleMedium)
          Text(
            "${employee.employeeCode} • ${if (employee.isDaily) "Daily" else "Monthly"}" +
              if ((record?.overtimeHours ?: 0.0) > 0.0) " • OT ${record!!.overtimeHours}h" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (record != null) {
            Icon(
              Icons.Default.CheckCircle,
              contentDescription = "Marked",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(end = 4.dp),
            )
          }
          OutlinedButton(
            onClick = onOpenOvertime,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.AccessTime, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(if ((record?.overtimeHours ?: 0.0) > 0.0) "${record!!.overtimeHours}h OT" else "OT/Note")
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
            label = { Text(st.label) },
            modifier = Modifier.testTag("att_${employee.employeeCode}_${st.shortCode}_$selectedDate"),
          )
        }
      }
      if (!record?.editedBy.isNullOrBlank()) {
        Text(
          "Last updated by ${record!!.editedBy}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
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
  var otText by remember { mutableStateOf((existing?.overtimeHours ?: 0.0).toString()) }
  var note by remember { mutableStateOf(existing?.notes ?: "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${employee.name} • $selectedDate") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = otText,
          onValueChange = { otText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Overtime Hours") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Correction / Audit Note") },
          placeholder = { Text("Reason for change or overtime note") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val ot = (otText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 24.0)
          onSave(status, ot, note.trim().takeIf { it.isNotEmpty() })
        }
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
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
