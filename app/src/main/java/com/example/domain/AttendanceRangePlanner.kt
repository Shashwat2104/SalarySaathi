package com.example.domain

import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class RangeAction(val label: String) {
  CREATE("New"),
  UPDATE("Update"),
  UNCHANGED("No change"),
  CONFLICT("Conflict"),
  LOCKED("Salary locked"),
}

data class RangeDayPlan(
  val date: String,
  val desiredStatus: String,
  val existingStatus: String?,
  val existingApproval: String?,
  val action: RangeAction,
  val note: String? = null,
)

/**
 * Decides, per day, what a bulk owner entry does to the employee's daily attendance record.
 * The record id is always "{employeeId}_{date}", so a day can never get two records.
 */
object AttendanceRangePlanner {
  const val MAX_DAYS = 62

  fun datesBetween(startDate: String, endDate: String): List<String> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val start = runCatching { fmt.parse(startDate) }.getOrNull()
    val end = runCatching { fmt.parse(endDate) }.getOrNull()
    require(start != null && end != null) { "Choose a valid start and end date." }
    require(!end.before(start)) { "End date must be on or after the start date." }
    val cal = Calendar.getInstance().apply { time = start }
    val dates = mutableListOf<String>()
    while (!cal.time.after(end)) {
      dates += fmt.format(cal.time)
      require(dates.size <= MAX_DAYS) { "Choose at most $MAX_DAYS days at a time." }
      cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return dates
  }

  fun plan(date: String, desiredStatus: String, existing: AttendanceRecord?, salaryLocked: Boolean): RangeDayPlan {
    val base = RangeDayPlan(date, desiredStatus, existing?.status, existing?.approvalStatus, RangeAction.CREATE)
    return when {
      salaryLocked -> base.copy(action = RangeAction.LOCKED, note = "Salary for ${date.take(7)} is approved or paid")
      existing == null -> base
      existing.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name ->
        base.copy(action = RangeAction.CONFLICT, note = "Employee submission waiting for approval")
      existing.approvalStatus == AttendanceApprovalStatus.APPROVED.name && existing.status == desiredStatus ->
        base.copy(action = RangeAction.UNCHANGED)
      existing.approvalStatus == AttendanceApprovalStatus.APPROVED.name ->
        base.copy(action = RangeAction.CONFLICT, note = "Already approved as ${existing.status}")
      else -> base.copy(action = RangeAction.UPDATE)
    }
  }

  fun shouldWrite(plan: RangeDayPlan, overwriteConflicts: Boolean): Boolean = when (plan.action) {
    RangeAction.CREATE, RangeAction.UPDATE -> true
    RangeAction.CONFLICT -> overwriteConflicts
    RangeAction.UNCHANGED, RangeAction.LOCKED -> false
  }
}
