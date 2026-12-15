package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.currentDateIso
import com.example.data.model.monthLabel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Green = Present, Blue = Half Day, Red = Absent, Grey = Not Filled.
// Read from the colour roles so the calendar follows dark mode and every theme (design system 2.1).
object AttendanceCalendarColors {
  val Present: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondary
  val PresentBg: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondaryContainer
  val HalfDay: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimaryContainer
  val HalfDayBg: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
  val Absent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
  val AbsentBg: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.errorContainer
  val NotFilled: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline
  val NotFilledBg: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
  val PendingRing: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.tertiary
  // Weekly off and holiday: neutral, not a work status.
  val Off: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
  val OffBg: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHigh
}

enum class CalendarDayTone {
  PRESENT,
  HALF_DAY,
  ABSENT,
  NOT_FILLED,
  WEEKLY_OFF,
  HOLIDAY,
}

fun isoDateToUtcMillis(isoDate: String): Long? = runCatching {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }
  fmt.parse(isoDate)?.time
}.getOrNull()

fun utcMillisToIsoDate(utcMillis: Long): String {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }
  return fmt.format(utcMillis)
}

fun parseDisplayTimeToHourMinute(timeDisplay: String): Pair<Int, Int> {
  val parsed = runCatching {
    val fmt = SimpleDateFormat("hh:mm a", Locale.US)
    val date = fmt.parse(timeDisplay.trim())
    if (date != null) {
      val cal = Calendar.getInstance().apply { time = date }
      cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    } else null
  }.getOrNull()
  if (parsed != null) return parsed
  val now = Calendar.getInstance()
  return now.get(Calendar.HOUR_OF_DAY) to now.get(Calendar.MINUTE)
}

fun formatHourMinuteToDisplay(hour24: Int, minute: Int): String {
  val cal = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, hour24)
    set(Calendar.MINUTE, minute)
  }
  return SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDatePickerDialog(
  initialIsoDate: String,
  onDateSelected: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialMillis = remember(initialIsoDate) {
    isoDateToUtcMillis(initialIsoDate) ?: isoDateToUtcMillis(currentDateIso())
  }
  val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          state.selectedDateMillis?.let { millis ->
            onDateSelected(utcMillisToIsoDate(millis))
          }
          onDismiss()
        },
        modifier = Modifier.testTag("calendar_date_confirm"),
      ) {
        Text(stringResource(R.string.common_select))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
    },
  ) {
    DatePicker(state = state)
  }
}

@Composable
private fun ReadOnlyPickerField(
  value: String,
  label: String,
  icon: ImageVector,
  iconDescription: String,
  clickLabel: String,
  onOpen: () -> Unit,
  modifier: Modifier,
  testTagName: String,
) {
  val interactionSource = remember { MutableInteractionSource() }
  // A read-only (but enabled) field keeps TalkBack from announcing "disabled"; the tap is read from press events.
  val currentOnOpen by rememberUpdatedState(onOpen)
  LaunchedEffect(interactionSource) {
    interactionSource.interactions.collect { if (it is PressInteraction.Release) currentOnOpen() }
  }
  OutlinedTextField(
    value = value,
    onValueChange = {},
    readOnly = true,
    label = { Text(label, maxLines = 1) },
    trailingIcon = {
      Icon(icon, contentDescription = iconDescription, tint = MaterialTheme.colorScheme.primary)
    },
    // Two lines, so a long date in a half-width field at a large font size wraps and is not cut.
    maxLines = 2,
    interactionSource = interactionSource,
    modifier = modifier
      .fillMaxWidth()
      .semantics {
        role = Role.Button
        onClick(label = clickLabel) {
          onOpen()
          true
        }
      }
      .testTag(testTagName),
  )
}

/** "2026-12-14" -> "14 Dec 2026" for display; returns the input when it does not parse. Stored values stay ISO. */
fun formatIsoDateForDisplay(isoDate: String): String = runCatching {
  SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)!!)
}.getOrDefault(isoDate)

@Composable
fun CalendarDatePickerField(
  value: String,
  onDateSelected: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  testTagName: String = "calendar_date_field",
) {
  var showDialog by remember { mutableStateOf(false) }

  ReadOnlyPickerField(
    value = formatIsoDateForDisplay(value),
    label = label,
    icon = Icons.Default.CalendarMonth,
    iconDescription = stringResource(R.string.common_open_calendar_picker_for, label),
    clickLabel = stringResource(R.string.common_choose_field, label),
    onOpen = { showDialog = true },
    modifier = modifier,
    testTagName = testTagName,
  )

  if (showDialog) {
    CalendarDatePickerDialog(
      initialIsoDate = value.ifBlank { currentDateIso() },
      onDateSelected = onDateSelected,
      onDismiss = { showDialog = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockTimePickerDialog(
  initialTimeDisplay: String,
  onTimeSelected: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val (initHour, initMin) = remember(initialTimeDisplay) {
    parseDisplayTimeToHourMinute(initialTimeDisplay)
  }
  val state = rememberTimePickerState(
    initialHour = initHour,
    initialMinute = initMin,
    is24Hour = false,
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.common_select_time)) },
    text = {
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        TimePicker(state = state)
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onTimeSelected(formatHourMinuteToDisplay(state.hour, state.minute))
          onDismiss()
        },
        modifier = Modifier.testTag("clock_time_confirm"),
      ) {
        Text(stringResource(R.string.common_set_time))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
    },
  )
}

@Composable
fun ClockTimePickerField(
  value: String,
  onTimeSelected: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  testTagName: String = "clock_time_field",
) {
  var showDialog by remember { mutableStateOf(false) }

  ReadOnlyPickerField(
    value = value,
    label = label,
    icon = Icons.Default.Schedule,
    iconDescription = stringResource(R.string.common_open_time_picker_for, label),
    clickLabel = stringResource(R.string.common_choose_field, label),
    onOpen = { showDialog = true },
    modifier = modifier,
    testTagName = testTagName,
  )

  if (showDialog) {
    ClockTimePickerDialog(
      initialTimeDisplay = value,
      onTimeSelected = onTimeSelected,
      onDismiss = { showDialog = false },
    )
  }
}

@Composable
fun MonthPickerDialog(
  initialMonthKey: String,
  onMonthSelected: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val parts = initialMonthKey.split("-")
  var year by remember { mutableIntStateOf(parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)) }
  val selectedYearInit = parts.getOrNull(0)?.toIntOrNull() ?: year
  val selectedMonthInit = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
  val monthNames = stringArrayResource(R.array.common_month_short_names).toList()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.common_select_payroll_month)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { year -= 1 }) {
            Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.common_previous_year))
          }
          Text(year.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          IconButton(onClick = { year += 1 }) {
            Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.common_next_year))
          }
        }
        monthNames.chunked(3).forEachIndexed { rowIdx, rowMonths ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowMonths.forEachIndexed { colIdx, mName ->
              val monthNum = rowIdx * 3 + colIdx + 1
              val isSelected = year == selectedYearInit && monthNum == selectedMonthInit
              Surface(
                onClick = {
                  onMonthSelected(String.format(Locale.US, "%04d-%02d", year, monthNum))
                  onDismiss()
                },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    mName,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceMonthlyCalendarCard(
  monthKey: String,
  selectedIsoDate: String,
  records: List<AttendanceRecord>,
  totalActiveStaffCount: Int,
  singleEmployeeMode: Boolean,
  onSelectDate: (String) -> Unit,
  onChangeMonth: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val parsedYearMonth = remember(monthKey) {
    val parts = monthKey.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val m = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
    y to m
  }
  val year = parsedYearMonth.first
  val month = parsedYearMonth.second
  val todayIso = remember { currentDateIso() }

  val recordsByDate = remember(records, monthKey) {
    records.filter { it.monthKey == monthKey || it.date.startsWith(monthKey) }
      .groupBy { it.date }
  }

  val calendarCells = remember(year, month) {
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sunday = 1 .. Saturday = 7
    val leadingBlanks = firstDayOfWeek - Calendar.SUNDAY
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val list = mutableListOf<Int?>()
    repeat(leadingBlanks) { list += null }
    for (d in 1..daysInMonth) list += d
    while (list.size % 7 != 0) list += null
    list
  }

  // Monthly color summary counters
  val summaryCounts = remember(recordsByDate, calendarCells, totalActiveStaffCount, singleEmployeeMode) {
    var green = 0
    var blue = 0
    var red = 0
    var grey = 0
    calendarCells.filterNotNull().forEach { day ->
      val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
      val dayRecs = recordsByDate[iso].orEmpty()
      when (resolveDayTone(dayRecs, singleEmployeeMode)) {
        CalendarDayTone.PRESENT -> green++
        CalendarDayTone.HALF_DAY -> blue++
        CalendarDayTone.ABSENT -> red++
        CalendarDayTone.NOT_FILLED -> grey++
        CalendarDayTone.WEEKLY_OFF, CalendarDayTone.HOLIDAY -> Unit // not a work status, so not counted
      }
    }
    listOf(green, blue, red, grey)
  }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .testTag("attendance_monthly_calendar_card"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Month Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { onChangeMonth(shiftCalendarMonth(monthKey, -1)) },
          modifier = Modifier.testTag("calendar_prev_month"),
        ) {
          Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.common_previous_month))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            monthLabel(monthKey),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            if (singleEmployeeMode) {
              stringResource(R.string.common_calendar_tap_any_date)
            } else {
              stringResource(R.string.common_calendar_active_staff, totalActiveStaffCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = { onChangeMonth(shiftCalendarMonth(monthKey, 1)) },
          modifier = Modifier.testTag("calendar_next_month"),
        ) {
          Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.common_next_month))
        }
      }

      val offMark = stringResource(R.string.common_calendar_off_mark)
      // Color Legend Row wraps gracefully at 130%+ font scales
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Day counts only in the one-staff view; in the all-staff view one day has many statuses, so no counts.
        if (singleEmployeeMode) {
          CalendarLegendChip(AttendanceCalendarColors.Present, stringResource(R.string.common_calendar_legend_present, summaryCounts[0]))
          CalendarLegendChip(AttendanceCalendarColors.HalfDay, stringResource(R.string.common_calendar_legend_half, summaryCounts[1]))
          CalendarLegendChip(AttendanceCalendarColors.Absent, stringResource(R.string.common_calendar_legend_absent, summaryCounts[2]))
          CalendarLegendChip(AttendanceCalendarColors.NotFilled, stringResource(R.string.common_calendar_legend_not_marked, summaryCounts[3]))
        } else {
          CalendarLegendChip(AttendanceCalendarColors.Present, stringResource(R.string.common_calendar_legend_present_plain))
          CalendarLegendChip(AttendanceCalendarColors.HalfDay, stringResource(R.string.common_calendar_legend_half_plain))
          CalendarLegendChip(AttendanceCalendarColors.Absent, stringResource(R.string.common_calendar_legend_absent_plain))
          CalendarLegendChip(AttendanceCalendarColors.NotFilled, stringResource(R.string.common_calendar_legend_not_marked_plain))
        }
        CalendarLegendChip(AttendanceCalendarColors.Off, stringResource(R.string.common_calendar_legend_off), mark = offMark)
      }

      // Weekday Headers
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        stringArrayResource(R.array.common_weekday_initials).forEach { wd ->
          Text(
            text = wd,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Weeks Grid: read the spoken day words once, outside the semantics lambdas.
      val todayWord = stringResource(R.string.common_calendar_day_today)
      val toneWords = mapOf(
        CalendarDayTone.PRESENT to stringResource(R.string.common_calendar_day_present),
        CalendarDayTone.HALF_DAY to stringResource(R.string.common_calendar_day_half_day),
        CalendarDayTone.ABSENT to stringResource(R.string.common_calendar_day_absent),
        CalendarDayTone.NOT_FILLED to stringResource(R.string.common_calendar_day_not_filled),
        CalendarDayTone.WEEKLY_OFF to stringResource(R.string.common_calendar_day_weekly_off),
        CalendarDayTone.HOLIDAY to stringResource(R.string.common_calendar_day_holiday),
      )
      val approvalPendingWord = stringResource(R.string.common_calendar_day_approval_pending)
      val selectedWord = stringResource(R.string.common_state_selected)
      val notSelectedWord = stringResource(R.string.common_state_not_selected)
      calendarCells.chunked(7).forEach { week ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          week.forEach { day ->
            if (day == null) {
              Spacer(modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            } else {
              val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
              val dayRecs = recordsByDate[iso].orEmpty()
              val isSelected = iso == selectedIsoDate
              val isToday = iso == todayIso
              val tone = resolveDayTone(dayRecs, singleEmployeeMode)
              val hasPending = dayRecs.any { it.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name }

              val bgColor = when (tone) {
                CalendarDayTone.PRESENT -> AttendanceCalendarColors.PresentBg
                CalendarDayTone.HALF_DAY -> AttendanceCalendarColors.HalfDayBg
                CalendarDayTone.ABSENT -> AttendanceCalendarColors.AbsentBg
                CalendarDayTone.NOT_FILLED -> AttendanceCalendarColors.NotFilledBg
                CalendarDayTone.WEEKLY_OFF, CalendarDayTone.HOLIDAY -> AttendanceCalendarColors.OffBg
              }
              val dotColor = when (tone) {
                CalendarDayTone.PRESENT -> AttendanceCalendarColors.Present
                CalendarDayTone.HALF_DAY -> AttendanceCalendarColors.HalfDay
                CalendarDayTone.ABSENT -> AttendanceCalendarColors.Absent
                CalendarDayTone.NOT_FILLED -> AttendanceCalendarColors.NotFilled
                CalendarDayTone.WEEKLY_OFF, CalendarDayTone.HOLIDAY -> AttendanceCalendarColors.Off
              }

              // All-staff view: speak every status the dots show, with counts, not only the main tone.
              val countWords = if (singleEmployeeMode) {
                emptyList()
              } else {
                calendarDayStatusCounts(dayRecs, totalActiveStaffCount).map { (t, n) ->
                  pluralStringResource(toneCountRes(t), n, n)
                }
              }
              val dayDescription = buildString {
                append(runCatching {
                  SimpleDateFormat("d MMMM yyyy", Locale.US).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!)
                }.getOrDefault(iso))
                if (isToday) append(", ").append(todayWord)
                append(", ")
                append(if (countWords.isEmpty()) toneWords.getValue(tone) else countWords.joinToString(", "))
                if (hasPending) append(", ").append(approvalPendingWord)
              }

              val borderStroke = when {
                isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                hasPending -> BorderStroke(1.5.dp, AttendanceCalendarColors.PendingRing)
                isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                else -> null
              }

              Surface(
                onClick = { onSelectDate(iso) },
                shape = RoundedCornerShape(10.dp),
                color = bgColor,
                border = borderStroke,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .semantics {
                    role = Role.Button
                    contentDescription = dayDescription
                    stateDescription = if (isSelected) selectedWord else notSelectedWord
                  }
                  .testTag("cal_day_$iso"),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(2.dp),
                ) {
                  Text(
                    text = day.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(Modifier.height(2.dp))
                  if (tone == CalendarDayTone.WEEKLY_OFF || tone == CalendarDayTone.HOLIDAY) {
                    // A text mark, not a dot, so an off day does not look like a "Not marked" day.
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(2.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      OffMark(offMark)
                      if (!singleEmployeeMode && totalActiveStaffCount > 0 && dayRecs.size < totalActiveStaffCount) {
                        MiniDot(AttendanceCalendarColors.NotFilled)
                      }
                    }
                  } else if (singleEmployeeMode || dayRecs.isEmpty()) {
                    Box(
                      modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                    )
                  } else {
                    // Multi-status mini dots when viewing All Staff
                    val hasP = dayRecs.any { isPresentTone(it) }
                    val hasH = dayRecs.any { isHalfDayTone(it) }
                    val hasA = dayRecs.any { isAbsentTone(it) }
                    val hasOff = dayRecs.any { offStatus(it) != null }
                    val hasMissing = totalActiveStaffCount > 0 && dayRecs.size < totalActiveStaffCount
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                      if (hasP) MiniDot(AttendanceCalendarColors.Present)
                      if (hasH) MiniDot(AttendanceCalendarColors.HalfDay)
                      if (hasA) MiniDot(AttendanceCalendarColors.Absent)
                      if (hasMissing) MiniDot(AttendanceCalendarColors.NotFilled)
                    }
                    // Own line: "Off" next to the dots does not fit a 360 dp cell at 130 % text.
                    if (hasOff) OffMark(offMark)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarLegendChip(color: Color, label: String, mark: String? = null) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (mark != null) {
      OffMark(mark)
    } else {
      Box(
        modifier = Modifier
          .size(9.dp)
          .clip(CircleShape)
          .background(color),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

// Short "Off" mark for weekly off and holiday. onSurfaceVariant on the off background meets 3:1. Hidden from
// TalkBack because the day's spoken label already says "weekly off" or "holiday".
@Composable
private fun OffMark(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    color = AttendanceCalendarColors.Off,
    maxLines = 1,
    modifier = Modifier.clearAndSetSemantics {},
  )
}

@Composable
private fun MiniDot(color: Color) {
  Box(
    modifier = Modifier
      .size(5.dp)
      .clip(CircleShape)
      .background(color),
  )
}

private fun isPresentTone(rec: AttendanceRecord): Boolean =
  rec.approvalStatus != AttendanceApprovalStatus.REJECTED.name &&
    (rec.status == AttendanceStatus.PRESENT.name || rec.status == AttendanceStatus.PAID_LEAVE.name)

private fun isHalfDayTone(rec: AttendanceRecord): Boolean =
  rec.approvalStatus != AttendanceApprovalStatus.REJECTED.name &&
    rec.status == AttendanceStatus.HALF_DAY.name

// Weekly off or holiday tone for a record that is not rejected, else null.
private fun offStatus(rec: AttendanceRecord): CalendarDayTone? = when {
  rec.approvalStatus == AttendanceApprovalStatus.REJECTED.name -> null
  rec.status == AttendanceStatus.WEEKLY_OFF.name -> CalendarDayTone.WEEKLY_OFF
  rec.status == AttendanceStatus.HOLIDAY.name -> CalendarDayTone.HOLIDAY
  else -> null
}

private fun isAbsentTone(rec: AttendanceRecord): Boolean =
  rec.approvalStatus == AttendanceApprovalStatus.REJECTED.name ||
    rec.status == AttendanceStatus.ABSENT.name ||
    rec.status == AttendanceStatus.UNPAID_LEAVE.name

// All-staff view: how many staff have each status on one day, in dot order, zero counts left out.
// NOT_FILLED is the active staff with no record that day.
internal fun calendarDayStatusCounts(
  records: List<AttendanceRecord>,
  totalActiveStaffCount: Int,
): List<Pair<CalendarDayTone, Int>> = listOf(
  CalendarDayTone.PRESENT to records.count { isPresentTone(it) },
  CalendarDayTone.HALF_DAY to records.count { isHalfDayTone(it) },
  CalendarDayTone.ABSENT to records.count { isAbsentTone(it) },
  CalendarDayTone.WEEKLY_OFF to records.count { offStatus(it) == CalendarDayTone.WEEKLY_OFF },
  CalendarDayTone.HOLIDAY to records.count { offStatus(it) == CalendarDayTone.HOLIDAY },
  CalendarDayTone.NOT_FILLED to (totalActiveStaffCount - records.size).coerceAtLeast(0),
).filter { it.second > 0 }

private fun toneCountRes(tone: CalendarDayTone): Int = when (tone) {
  CalendarDayTone.PRESENT -> R.plurals.common_calendar_count_present
  CalendarDayTone.HALF_DAY -> R.plurals.common_calendar_count_half_day
  CalendarDayTone.ABSENT -> R.plurals.common_calendar_count_absent
  CalendarDayTone.NOT_FILLED -> R.plurals.common_calendar_count_not_marked
  CalendarDayTone.WEEKLY_OFF -> R.plurals.common_calendar_count_weekly_off
  CalendarDayTone.HOLIDAY -> R.plurals.common_calendar_count_holiday
}

internal fun resolveDayTone(
  records: List<AttendanceRecord>,
  singleEmployeeMode: Boolean,
): CalendarDayTone {
  if (records.isEmpty()) return CalendarDayTone.NOT_FILLED
  if (singleEmployeeMode) {
    val rec = records.first()
    return when {
      isAbsentTone(rec) -> CalendarDayTone.ABSENT
      isHalfDayTone(rec) -> CalendarDayTone.HALF_DAY
      else -> offStatus(rec) ?: CalendarDayTone.PRESENT
    }
  }
  val pCount = records.count { isPresentTone(it) }
  val hCount = records.count { isHalfDayTone(it) }
  val aCount = records.count { isAbsentTone(it) }
  return when {
    pCount >= hCount && pCount >= aCount && pCount > 0 -> CalendarDayTone.PRESENT
    hCount >= aCount && hCount > 0 -> CalendarDayTone.HALF_DAY
    aCount > 0 -> CalendarDayTone.ABSENT
    // Only off records left: holiday wins over weekly off.
    records.any { offStatus(it) == CalendarDayTone.HOLIDAY } -> CalendarDayTone.HOLIDAY
    records.any { offStatus(it) == CalendarDayTone.WEEKLY_OFF } -> CalendarDayTone.WEEKLY_OFF
    else -> CalendarDayTone.NOT_FILLED
  }
}

fun shiftCalendarMonth(monthKey: String, deltaMonths: Int): String {
  val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
  val cal = Calendar.getInstance()
  runCatching { fmt.parse(monthKey)?.let { cal.time = it } }
  cal.add(Calendar.MONTH, deltaMonths)
  return fmt.format(cal.time)
}
