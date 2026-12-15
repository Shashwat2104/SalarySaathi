package com.example.ui.components

import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDayStatusCountsTest {
  private fun rec(status: AttendanceStatus, approval: AttendanceApprovalStatus = AttendanceApprovalStatus.APPROVED) =
    AttendanceRecord(status = status.name, approvalStatus = approval.name)

  @Test
  fun mixedDayCountsEveryStatusAndLeavesOutZeros() {
    val records = listOf(rec(AttendanceStatus.PRESENT), rec(AttendanceStatus.PAID_LEAVE), rec(AttendanceStatus.ABSENT))
    assertEquals(
      listOf(CalendarDayTone.PRESENT to 2, CalendarDayTone.ABSENT to 1),
      calendarDayStatusCounts(records, totalActiveStaffCount = 3),
    )
  }

  @Test
  fun rejectedCountsAsAbsentAndMissingStaffCountAsNotMarked() {
    val records = listOf(
      rec(AttendanceStatus.PRESENT, AttendanceApprovalStatus.REJECTED),
      rec(AttendanceStatus.HALF_DAY),
      rec(AttendanceStatus.WEEKLY_OFF),
    )
    assertEquals(
      listOf(
        CalendarDayTone.HALF_DAY to 1,
        CalendarDayTone.ABSENT to 1,
        CalendarDayTone.WEEKLY_OFF to 1,
        CalendarDayTone.NOT_FILLED to 2,
      ),
      calendarDayStatusCounts(records, totalActiveStaffCount = 5),
    )
  }

  @Test
  fun emptyDayWithNoStaffHasNoCounts() {
    assertEquals(emptyList<Pair<CalendarDayTone, Int>>(), calendarDayStatusCounts(emptyList(), 0))
  }
}
