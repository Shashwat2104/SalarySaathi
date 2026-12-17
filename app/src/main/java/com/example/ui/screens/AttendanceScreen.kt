package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.R
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.ui.components.displayLabel
import com.example.ui.components.plainNumber
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.AttendanceCalendarColors
import com.example.ui.components.AttendanceMonthlyCalendarCard
import com.example.ui.components.CalendarDatePickerDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ConfirmAndWaitDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.viewmodel.CompanyWorkspaceData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceScreen(
  data: CompanyWorkspaceData,
  onSelectDate: (String) -> Unit,
  onMarkAttendance: (AttendanceRecord, (String?) -> Unit) -> Unit,
  onApproveStaffAttendance: (AttendanceRecord) -> Unit,
  onRejectStaffAttendance: (AttendanceRecord, String, (String?) -> Unit) -> Unit,
  onBulkMark: (String, List<Employee>) -> Unit,
  // Staff ids of the chosen branch, or null for all staff.
  onOpenRangeEntry: (List<String>?) -> Unit = {},
  onClearAttendance: (AttendanceRecord, (String?) -> Unit) -> Unit = { _, _ -> },
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val activeStaff = remember(data.employees) {
    data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var pickedBranchId by rememberSaveable { mutableStateOf<String?>(null) }
  val hasNoBranchStaff = activeStaff.inBranch(NO_BRANCH_ID, data.branches).isNotEmpty()
  // A picked branch that was deleted falls back to all branches.
  val branchId = pickedBranchId?.takeIf { id ->
    data.branches.size > 1 && if (id == NO_BRANCH_ID) hasNoBranchStaff else data.branches.any { it.id == id }
  }
  val branchStaff = remember(activeStaff, data.branches, branchId) { activeStaff.inBranch(branchId, data.branches) }
  val selectedDate = data.selectedAttendanceDate
  val dateAttendanceMap = remember(data.attendance, selectedDate) {
    data.attendance.filter { it.date == selectedDate }.associateBy { it.employeeId }
  }

  var editingOtEmployee by remember { mutableStateOf<Pair<Employee, AttendanceRecord?>?>(null) }
  var rejectingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
  var clearingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }
  // Keyed by branch, so an open confirmation cannot change to other staff.
  var pendingBulkStatus by remember(branchId) { mutableStateOf<AttendanceStatus?>(null) }
  // Off by default: the daily job is marking today, the month view is for checking.
  var showMonthlyCalendar by remember { mutableStateOf(false) }
  var calendarEmployeeId by remember(branchId) { mutableStateOf<String?>(null) }
  var calendarMonthKey by remember(selectedDate) { mutableStateOf(selectedDate.take(7)) }
  val searching = searchQuery.isNotBlank()
  val searchMatches = remember(branchStaff, searchQuery) {
    val q = searchQuery.trim()
    branchStaff.filter { it.name.contains(q, ignoreCase = true) || it.employeeCode.contains(q, ignoreCase = true) }
  }
  val allPendingRequests = data.pendingAttendanceForApproval
  val pendingRequests = if (branchId == null && !searching) {
    allPendingRequests
  } else {
    val shownIds = searchMatches.map { it.id }.toSet()
    allPendingRequests.filter { it.employeeId in shownIds }
  }
  val hiddenPendingCount = allPendingRequests.size - pendingRequests.size

  val calendarRecords = remember(data.attendance, calendarEmployeeId, branchId, branchStaff) {
    if (calendarEmployeeId != null) {
      data.attendance.filter { it.employeeId == calendarEmployeeId }
    } else if (branchId != null) {
      val ids = branchStaff.map { it.id }.toSet()
      data.attendance.filter { it.employeeId in ids }
    } else {
      data.attendance
    }
  }

  // Count active staff only, so records of inactive staff do not skew the chips.
  val filterCounts = RegisterFilter.entries.associateWith { f ->
    branchStaff.count { f.matches(dateAttendanceMap[it.id]?.status) }
  }
  val markedCount = branchStaff.size - (filterCounts[RegisterFilter.NOT_MARKED] ?: 0)
  // Bulk marking writes only staff with no record or a rejected one (AttendanceRangePlanner).
  val bulkFillableStaff = branchStaff.filter {
    dateAttendanceMap[it.id]?.approvalStatus.let { s -> s == null || s == AttendanceApprovalStatus.REJECTED.name }
  }
  var filter by remember(selectedDate) { mutableStateOf(RegisterFilter.ALL) }
  val visibleStaff = remember(searchMatches, dateAttendanceMap, filter) {
    searchMatches.filter { filter.matches(dateAttendanceMap[it.id]?.status) }
  }
  val haptics = LocalHapticFeedback.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Calendar is an icon button so the title shows in full at 360 dp and 130 % text.
      Text(
        stringResource(R.string.people_attendance_title),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.weight(1f),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconToggleButton(
          checked = showMonthlyCalendar,
          onCheckedChange = { showMonthlyCalendar = it },
          modifier = Modifier.testTag("toggle_attendance_calendar"),
        ) {
          Icon(
            Icons.Default.CalendarViewMonth,
            contentDescription = stringResource(R.string.people_month_view_cd),
            tint = if (showMonthlyCalendar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        notificationBell()
      }
    }

    // Date switcher stays fixed: every number below it belongs to this day.
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { onSelectDate(shiftIsoDate(selectedDate, -1)) },
        modifier = Modifier.testTag("prev_date_button"),
      ) {
        Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.people_previous_day_cd))
      }
      Surface(
        onClick = { showDatePicker = true },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("open_attendance_date_picker"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
          Icon(
            Icons.Default.CalendarMonth,
            contentDescription = stringResource(R.string.people_pick_date_cd),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          relativeDayLabel(selectedDate)?.let { rel ->
            Text(
              text = rel,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text = formatIsoDateForDisplay(selectedDate),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      IconButton(
        onClick = { onSelectDate(shiftIsoDate(selectedDate, 1)) },
        modifier = Modifier.testTag("next_date_button"),
      ) {
        Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.people_next_day_cd))
      }
    }

    if (activeStaff.isEmpty()) {
      Spacer(Modifier.height(10.dp))
      MinimalEmptyState(
        icon = Icons.Outlined.EventAvailable,
        title = stringResource(R.string.people_no_active_staff_title),
        subtitle = stringResource(R.string.people_no_active_staff_subtitle),
      )
    } else {
      // One scroll for the whole page, so the staff list gets the screen, not the controls.
      LazyColumn(
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (data.branches.size > 1) {
          item(key = "branch_filters") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("branch_chip_row")
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              BranchChip(stringResource(R.string.people_all_branches), branchId == null, "attendance_branch_all") { pickedBranchId = null }
              data.branches.forEach { branch ->
                BranchChip(branch.name, branchId == branch.id, "attendance_branch_${branch.id}") { pickedBranchId = branch.id }
              }
              if (hasNoBranchStaff) {
                BranchChip(stringResource(R.string.people_no_branch), branchId == NO_BRANCH_ID, "attendance_branch_none") {
                  pickedBranchId = NO_BRANCH_ID
                }
              }
            }
          }
        }

        item(key = "day_progress") {
          DayProgressCard(
            markedCount = markedCount,
            totalCount = branchStaff.size,
            bulkFillableCount = bulkFillableStaff.size,
            searching = searching,
            onMarkRestPresent = { pendingBulkStatus = AttendanceStatus.PRESENT },
            onWeeklyOff = { pendingBulkStatus = AttendanceStatus.WEEKLY_OFF },
            onHoliday = { pendingBulkStatus = AttendanceStatus.HOLIDAY },
            onOpenRangeEntry = {
              // Inactive staff stay in the range list, so past days can still be corrected.
              onOpenRangeEntry(branchId?.let { id -> data.employees.inBranch(id, data.branches).map { it.id } })
            },
          )
        }

        item(key = "register_search") {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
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
              .testTag("search_attendance_input"),
          )
        }

        item(key = "register_filters") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            RegisterFilter.entries.forEach { f ->
              val count = filterCounts[f] ?: 0
              // Hide empty groups, but keep the selected one so the user can clear it.
              if (count > 0 || f == RegisterFilter.ALL || f == filter) {
                FilterChip(
                  selected = filter == f,
                  onClick = { filter = if (filter == f) RegisterFilter.ALL else f },
                  label = { Text(stringResource(f.labelRes, count), maxLines = 1) },
                  leadingIcon = f.dotColor()?.let { c ->
                    { Box(Modifier.size(8.dp).clip(CircleShape).background(c)) }
                  },
                  shape = RoundedCornerShape(999.dp),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("register_filter_${f.name.lowercase()}"),
                )
              }
            }
          }
        }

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
                label = { Text(stringResource(R.string.people_all_staff)) },
                shape = RoundedCornerShape(999.dp),
              )
              branchStaff.forEach { emp ->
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
              totalActiveStaffCount = branchStaff.size,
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

        if (hiddenPendingCount > 0) {
          item(key = "pending_hidden") {
            Text(
              pluralStringResource(R.plurals.people_pending_hidden, hiddenPendingCount, hiddenPendingCount),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("pending_hidden_note"),
            )
          }
        }

        if (pendingRequests.isNotEmpty()) {
          item {
            MinimalSectionHeader(stringResource(R.string.people_pending_approvals_header, pendingRequests.size))
          }
          items(pendingRequests, key = { "pending_${it.id}" }) { pendingRec ->
            PendingAttendanceApprovalCard(
              record = pendingRec,
              onApprove = { onApproveStaffAttendance(pendingRec) },
              onReject = { rejectingRecord = pendingRec },
            )
          }
          item {
            MinimalSectionHeader(stringResource(R.string.people_daily_register_header, formatIsoDateForDisplay(selectedDate)))
          }
        }

        if (visibleStaff.isEmpty()) {
          item(key = "filter_empty") {
            MinimalCard {
              Text(
                if (searching) stringResource(R.string.people_no_match_title)
                else stringResource(R.string.people_filter_empty, formatIsoDateForDisplay(selectedDate)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(
                onClick = {
                  filter = RegisterFilter.ALL
                  searchQuery = ""
                  pickedBranchId = null
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Text(stringResource(R.string.people_show_all))
              }
            }
          }
        }

        items(visibleStaff, key = { it.id }) { emp ->
          val existing = dateAttendanceMap[emp.id]
          AttendanceEmployeeRow(
            employee = emp,
            record = existing,
            selectedDate = selectedDate,
            onSelectStatus = onSelect@{ status ->
              // Same status is a no-op, except on a rejected record: re-marking approves it again.
              val unchanged = existing?.status == status.name &&
                existing.approvalStatus != AttendanceApprovalStatus.REJECTED.name
              if (unchanged) return@onSelect
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                ),
                {},
              )
            },
            onOpenOvertime = { editingOtEmployee = emp to existing },
            onClear = existing?.let { { clearingRecord = it } },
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
    val keptCount = branchStaff.size - bulkFillableStaff.size
    val statusLabel = status.displayLabel().lowercase()
    val baseMessage = stringResource(R.string.people_bulk_message, bulkFillableStaff.size, statusLabel, formatIsoDateForDisplay(selectedDate))
    val keptMessage = stringResource(R.string.people_bulk_message_replaced, keptCount)
    val branchMessage = branchId?.let { id ->
      val name = data.branches.firstOrNull { it.id == id }?.name ?: stringResource(R.string.people_no_branch)
      stringResource(R.string.people_bulk_message_branch, name)
    }
    // PayrollEngine counts a holiday and a weekly off as payable days for daily-wage staff.
    val paidDayMessage = if (status != AttendanceStatus.PRESENT && bulkFillableStaff.any { it.isDaily }) {
      stringResource(R.string.people_bulk_message_paid_day, status.displayLabel())
    } else {
      null
    }
    ConfirmActionDialog(
      title = stringResource(R.string.people_bulk_title, statusLabel),
      message = listOfNotNull(branchMessage, baseMessage, keptMessage.takeIf { keptCount > 0 }, paidDayMessage).joinToString(" "),
      confirmLabel = stringResource(R.string.people_bulk_confirm, statusLabel),
      // Nothing is overwritten, so this is not a destructive action.
      isDestructive = false,
      onConfirm = {
        pendingBulkStatus = null
        onBulkMark(status.name, bulkFillableStaff)
      },
      onDismiss = { pendingBulkStatus = null },
    )
  }

  clearingRecord?.let { rec ->
    ConfirmAndWaitDialog(
      title = stringResource(R.string.people_clear_mark_title),
      message = stringResource(R.string.people_clear_mark_message, rec.employeeName, formatIsoDateForDisplay(rec.date)),
      confirmLabel = stringResource(R.string.people_clear_mark),
      confirmTestTag = "confirm_clear_attendance",
      onConfirm = { done -> onClearAttendance(rec, done) },
      onDismiss = { clearingRecord = null },
    )
  }

  rejectingRecord?.let { rec ->
    ReasonPromptDialog(
      title = stringResource(R.string.people_reject_title),
      subtitle = stringResource(R.string.people_reject_subtitle, rec.employeeName, formatIsoDateForDisplay(rec.date)),
      label = stringResource(R.string.people_reject_reason_label),
      onDismiss = { rejectingRecord = null },
      onConfirm = { reason, done ->
        onRejectStaffAttendance(rec, reason) { err ->
          if (err == null) rejectingRecord = null
          done(err)
        }
      },
    )
  }

  editingOtEmployee?.let { (emp, rec) ->
    OvertimeAndNotesDialog(
      employee = emp,
      existing = rec,
      selectedDate = selectedDate,
      onDismiss = { editingOtEmployee = null },
      onSave = { status, otHours, note, done ->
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
          ),
        ) { err ->
          if (err == null) editingOtEmployee = null
          done(err)
        }
      },
    )
  }
}

// Filter value for staff whose branch is empty or was deleted.
private const val NO_BRANCH_ID = ""

/** Staff of one branch. A null [branchId] means all branches. */
private fun List<Employee>.inBranch(branchId: String?, branches: List<Branch>): List<Employee> = when (branchId) {
  null -> this
  NO_BRANCH_ID -> filter { emp -> branches.none { it.id == emp.branchId } }
  else -> filter { it.branchId == branchId }
}

@Composable
private fun BranchChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label, maxLines = 1) },
    shape = RoundedCornerShape(999.dp),
    modifier = Modifier
      .heightIn(min = 48.dp)
      .testTag(tag),
  )
}

private enum class RegisterFilter(val labelRes: Int) {
  ALL(R.string.people_register_filter_all),
  NOT_MARKED(R.string.people_filter_not_marked),
  PRESENT(R.string.people_filter_present),
  HALF_DAY(R.string.people_filter_half),
  ABSENT(R.string.people_filter_absent),
  OFF(R.string.people_filter_off);

  fun matches(status: String?): Boolean = when (this) {
    ALL -> true
    NOT_MARKED -> status == null
    PRESENT -> status == AttendanceStatus.PRESENT.name
    HALF_DAY -> status == AttendanceStatus.HALF_DAY.name
    ABSENT -> status == AttendanceStatus.ABSENT.name
    OFF -> status != null && status !in QUICK_STATUS_NAMES
  }
}

@Composable
private fun RegisterFilter.dotColor(): Color? = when (this) {
  RegisterFilter.ALL -> null
  RegisterFilter.NOT_MARKED -> AttendanceCalendarColors.NotFilled
  RegisterFilter.PRESENT -> AttendanceCalendarColors.Present
  RegisterFilter.HALF_DAY -> AttendanceCalendarColors.HalfDay
  RegisterFilter.ABSENT -> AttendanceCalendarColors.Absent
  RegisterFilter.OFF -> AttendanceCalendarColors.Off
}

// The three daily statuses get one-tap buttons; the rest sit in the row's menu.
private val QUICK_STATUSES = listOf(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT, AttendanceStatus.HALF_DAY)
private val QUICK_STATUS_NAMES = QUICK_STATUSES.map { it.name }.toSet()

@Composable
private fun DayProgressCard(
  markedCount: Int,
  totalCount: Int,
  bulkFillableCount: Int,
  searching: Boolean,
  onMarkRestPresent: () -> Unit,
  onWeeklyOff: () -> Unit,
  onHoliday: () -> Unit,
  onOpenRangeEntry: () -> Unit,
) {
  val done = totalCount > 0 && markedCount >= totalCount
  MinimalCard(contentPadding = 14.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (done) {
        Icon(
          Icons.Default.CheckCircle,
          contentDescription = null,
          tint = AttendanceCalendarColors.Present,
          modifier = Modifier.size(20.dp),
        )
      }
      Text(
        stringResource(if (done) R.string.people_all_marked else R.string.people_marked_progress, markedCount, totalCount),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
      )
    }
    LinearProgressIndicator(
      progress = { if (totalCount == 0) 0f else markedCount.toFloat() / totalCount },
      color = AttendanceCalendarColors.Present,
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
      strokeCap = StrokeCap.Round,
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp),
    )
    if (bulkFillableCount > 0) {
      Button(
        onClick = onMarkRestPresent,
        enabled = !searching,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("bulk_mark_present_button"),
      ) {
        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.people_mark_rest_present, bulkFillableCount))
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = onWeeklyOff,
        enabled = bulkFillableCount > 0 && !searching,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .testTag("bulk_weekly_off_button"),
      ) {
        Text(stringResource(R.string.people_weekly_off), textAlign = TextAlign.Center)
      }
      OutlinedButton(
        onClick = onHoliday,
        enabled = bulkFillableCount > 0 && !searching,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .testTag("bulk_holiday_button"),
      ) {
        Text(stringResource(R.string.people_holiday), textAlign = TextAlign.Center)
      }
    }
    // Own row: three buttons do not fit side by side at 360 dp.
    OutlinedButton(
      onClick = onOpenRangeEntry,
      enabled = !searching,
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag("open_attendance_range_button"),
    ) {
      Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(stringResource(R.string.people_date_range), maxLines = 1)
    }
    // Bulk actions ignore the search text, so they stay off until it is cleared.
    if (searching) {
      Text(
        stringResource(R.string.people_bulk_search_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("bulk_search_note"),
      )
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
  onClear: (() -> Unit)?,
) {
  // Marking a row saves it as approved, which would skip the selfie and GPS review (finding B11).
  val awaitingReview = record?.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name
  val currentStatus = AttendanceStatus.entries.firstOrNull { it.name == record?.status }
  val otherStatus = currentStatus?.takeIf { it !in QUICK_STATUSES }
  var menuOpen by remember { mutableStateOf(false) }
  val overtimeText = record?.overtimeHours?.takeIf { it > 0.0 }?.let {
    pluralStringResource(R.plurals.payroll_overtime_hours, if (it == 1.0) 1 else 2, plainNumber(it))
  }

  MinimalCard(contentPadding = 12.dp, cornerRadius = 14.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StatusAvatar(name = employee.name, status = currentStatus)
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            employee.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          when (record?.approvalStatus) {
            AttendanceApprovalStatus.PENDING_APPROVAL.name -> Icon(
              Icons.Default.Schedule,
              contentDescription = stringResource(R.string.people_pending_approval_cd),
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(16.dp),
            )
            AttendanceApprovalStatus.REJECTED.name -> Icon(
              Icons.Default.Cancel,
              contentDescription = stringResource(R.string.people_rejected_cd),
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(16.dp),
            )
            else -> Unit
          }
        }
        val payType = stringResource(if (employee.isDaily) R.string.people_filter_daily else R.string.people_filter_monthly)
        Text(
          when {
            otherStatus != null -> stringResource(R.string.people_row_subtitle_status, otherStatus.displayLabel(), employee.employeeCode)
            overtimeText != null -> stringResource(R.string.people_row_subtitle_ot, employee.employeeCode, payType, overtimeText)
            else -> stringResource(R.string.people_row_subtitle, employee.employeeCode, payType)
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (otherStatus != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box {
        IconButton(
          onClick = { menuOpen = true },
          enabled = !awaitingReview,
          modifier = Modifier.testTag("att_more_${employee.employeeCode}"),
        ) {
          Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.people_more_cd, employee.name))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          AttendanceStatus.entries.filter { it !in QUICK_STATUSES }.forEach { st ->
            DropdownMenuItem(
              text = { Text(st.displayLabel()) },
              onClick = {
                menuOpen = false
                onSelectStatus(st)
              },
              trailingIcon = if (currentStatus == st) {
                { Icon(Icons.Default.Check, contentDescription = null) }
              } else null,
              modifier = Modifier.testTag("att_${employee.employeeCode}_${st.shortCode}_$selectedDate"),
            )
          }
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(overtimeText ?: stringResource(R.string.people_more_overtime)) },
            leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
            onClick = {
              menuOpen = false
              onOpenOvertime()
            },
          )
          if (onClear != null) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.people_clear_mark), color = MaterialTheme.colorScheme.error) },
              onClick = {
                menuOpen = false
                onClear()
              },
              modifier = Modifier.testTag("att_${employee.employeeCode}_clear_$selectedDate"),
            )
          }
        }
      }
    }

    // Three one-tap buttons cover almost every day; equal widths keep them in the same place on every row.
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      QUICK_STATUSES.forEach { st ->
        QuickStatusButton(
          status = st,
          selected = currentStatus == st,
          enabled = !awaitingReview,
          contentDescription = stringResource(R.string.people_mark_status_cd, employee.name, st.displayLabel()),
          onClick = { onSelectStatus(st) },
          modifier = Modifier
            .weight(1f)
            .testTag("att_${employee.employeeCode}_${st.shortCode}_$selectedDate"),
        )
      }
    }
    if (awaitingReview) {
      Text(
        stringResource(R.string.people_awaiting_review),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StatusAvatar(name: String, status: AttendanceStatus?) {
  val (bg, fg) = statusColors(status)
  val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
    .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(40.dp)
      .clip(CircleShape)
      .background(bg)
      .clearAndSetSemantics {},
  ) {
    Text(initials, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun statusColors(status: AttendanceStatus?): Pair<Color, Color> = when (status) {
  null -> AttendanceCalendarColors.NotFilledBg to MaterialTheme.colorScheme.onSurfaceVariant
  AttendanceStatus.PRESENT -> AttendanceCalendarColors.PresentBg to MaterialTheme.colorScheme.onSecondaryContainer
  AttendanceStatus.HALF_DAY -> AttendanceCalendarColors.HalfDayBg to AttendanceCalendarColors.HalfDay
  AttendanceStatus.ABSENT -> AttendanceCalendarColors.AbsentBg to MaterialTheme.colorScheme.onErrorContainer
  else -> AttendanceCalendarColors.OffBg to AttendanceCalendarColors.Off
}

@Composable
private fun QuickStatusButton(
  status: AttendanceStatus,
  selected: Boolean,
  enabled: Boolean,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (selectedBg, selectedFg) = statusColors(status)
  Surface(
    selected = selected,
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) selectedBg else MaterialTheme.colorScheme.surface,
    contentColor = if (selected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant,
    border = BorderStroke(1.dp, if (selected) selectedFg.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .heightIn(min = 48.dp)
      .alpha(if (enabled) 1f else 0.5f)
      .semantics {
        this.contentDescription = contentDescription
        role = Role.RadioButton
      },
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
      if (selected) {
        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
      }
      Text(
        status.displayLabel(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun relativeDayLabel(isoDate: String): String? {
  val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
  return when (isoDate) {
    today -> stringResource(R.string.people_today)
    shiftIsoDate(today, -1) -> stringResource(R.string.people_yesterday)
    shiftIsoDate(today, 1) -> stringResource(R.string.people_tomorrow)
    else -> null
  }
}

@Composable
private fun OvertimeAndNotesDialog(
  employee: Employee,
  existing: AttendanceRecord?,
  selectedDate: String,
  onDismiss: () -> Unit,
  onSave: (String, Double, String?, (String?) -> Unit) -> Unit,
) {
  var isSubmitting by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  var status by remember { mutableStateOf(existing?.status ?: AttendanceStatus.PRESENT.name) }
  var otText by remember { mutableStateOf(plainAmount(existing?.overtimeHours ?: 0.0)) }
  var note by remember { mutableStateOf(existing?.notes ?: "") }
  val otValue = if (otText.isBlank()) 0.0 else otText.toDoubleOrNull()
  val otError = when {
    otValue == null -> stringResource(R.string.people_ot_error_number)
    otValue > 24.0 -> stringResource(R.string.people_ot_error_max)
    else -> null
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.people_ot_dialog_title, employee.name, formatIsoDateForDisplay(selectedDate))) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (existing == null) {
          Text(
            stringResource(R.string.people_ot_no_record, employee.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedTextField(
          value = otText,
          onValueChange = { otText = it.filter { c -> c.isDigit() || c == '.' } },
          isError = otError != null,
          supportingText = { FieldValidationText(otError) },
          label = { Text(stringResource(R.string.people_ot_hours_label)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text(stringResource(R.string.people_note_label)) },
          placeholder = { Text(stringResource(R.string.people_note_placeholder)) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        if (!saveError.isNullOrBlank()) {
          FieldValidationText(errorMessage = saveError, testTagName = "overtime_save_error")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          isSubmitting = true
          saveError = null
          onSave(status, otValue ?: 0.0, note.trim().takeIf { it.isNotEmpty() }) { err ->
            isSubmitting = false
            if (err != null) saveError = err
          }
        },
        enabled = otError == null && !isSubmitting,
      ) {
        Text(stringResource(if (isSubmitting) R.string.people_saving else R.string.people_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.people_cancel)) } },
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
