package com.example

import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.utils.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
  private fun lines(csv: String) = csv.trimEnd().split("\r\n")

  /** Column values by heading; only for rows without quoted cells. */
  private fun row(csv: String, index: Int) = lines(csv).let { it[0].split(",").zip(it[index].split(",")).toMap() }

  private fun mark(
    employeeId: String,
    date: String,
    status: AttendanceStatus = AttendanceStatus.PRESENT,
    approval: AttendanceApprovalStatus = AttendanceApprovalStatus.APPROVED,
    overtime: Double = 0.0,
  ) = AttendanceRecord(
    employeeId = employeeId, employeeName = "Name $employeeId", date = date, monthKey = date.take(7),
    status = status.name, approvalStatus = approval.name, overtimeHours = overtime,
  )

  @Test
  fun textIsQuotedAndFormulasAreBlocked() {
    val csv = CsvExporter.staffList(
      listOf(
        Employee(name = "Ravi, \"Raju\"", employeeCode = "E1"),
        Employee(name = "=HYPERLINK(1)", employeeCode = " @cmd", mobile = "+919876543210"),
        Employee(name = "सीता", employeeCode = "E3"),
      ),
    )
    assertTrue(csv, csv.contains("E1,\"Ravi, \"\"Raju\"\"\","))
    assertTrue(csv, csv.contains("' @cmd,'=HYPERLINK(1),+919876543210,"))
    assertTrue(csv, csv.contains("E3,सीता,"))
  }

  @Test
  fun staffListHasNoBankDetails() {
    val csv = CsvExporter.staffList(listOf(Employee(name = "A", bankAccountNumber = "12345678901", ifscCode = "SBIN0001", upiId = "a@upi")))
    assertFalse(csv, csv.contains("12345678901") || csv.contains("SBIN0001") || csv.contains("a@upi"))
  }

  @Test
  fun salarySheetShowsStatusAndTotals() {
    val csv = CsvExporter.salarySheet(
      listOf(
        PayrollRecord(periodKey = "2026-12", employeeId = "1", employeeName = "A", grossEarnings = 1000.5, previousPeriodAdjustment = -200.0, netPayable = 800.5),
        PayrollRecord(periodKey = "2026-12", employeeId = "2", employeeName = "B", grossEarnings = 500.0, netPayable = 500.0, paymentStatus = PaymentStatus.PAID.name, paymentMethod = "BANK_TRANSFER", paymentDate = "2026-12-31"),
      ),
      listOf(Employee(id = "1", branchName = "Main")),
    )
    assertEquals("Draft", row(csv, 1)["Salary status"])
    assertEquals("Main", row(csv, 1)["Branch"])
    assertEquals("-200", row(csv, 1)["Correction"])
    assertEquals("Paid", row(csv, 2)["Salary status"])
    assertEquals("Bank Transfer", row(csv, 2)["Payment method"])
    assertEquals("Total", row(csv, 3)["Month"])
    assertEquals("1500.5", row(csv, 3)["Total earned"])
    assertEquals("1300.5", row(csv, 3)["Net pay"])
  }

  @Test
  fun attendanceSeparatesPendingAndIgnoresRejected() {
    val csv = CsvExporter.monthlyAttendance(
      listOf(Employee(id = "1", name = "A")),
      listOf(
        mark("1", "2026-02-01", overtime = 2.5),
        mark("1", "2026-02-02", AttendanceStatus.HALF_DAY, AttendanceApprovalStatus.PENDING_APPROVAL, overtime = 4.0),
        mark("1", "2026-02-03", approval = AttendanceApprovalStatus.REJECTED),
        mark("1", "2026-03-01"),
        mark("2", "2026-02-01"),
      ),
      "2026-02",
    )
    assertEquals(2, lines(csv).size)
    val a = row(csv, 1)
    assertEquals(listOf("P", "HD?", "", ""), listOf("1", "2", "3", "28").map { a[it] })
    assertFalse("February 2026 has 28 days", "29" in a)
    assertEquals("1", a["Present (P)"])
    assertEquals("0", a["Half day (HD)"])
    assertEquals("1", a["Waiting for approval (?)"])
    assertEquals("2.5", a["Overtime hours"])
  }

  @Test
  fun attendanceStaffKeepsPeopleWhoLeftAndDropsLaterJoiners() {
    val inactive = EmployeeStatus.INACTIVE.name
    val staff = CsvExporter.attendanceStaff(
      listOf(
        Employee(id = "active", joiningDate = "2026-01-10"),
        Employee(id = "later", joiningDate = "2026-03-01"),
        Employee(id = "left", status = inactive),
        Employee(id = "leftBefore", status = inactive),
      ),
      listOf(mark("left", "2026-02-01"), mark("deleted", "2026-02-01"), mark("leftBefore", "2026-01-31")),
      "2026-02",
    )
    assertEquals(listOf("active", "left", "deleted"), staff.map { it.id })
    assertEquals("Name deleted", staff.last().name)
  }

  @Test
  fun advanceAmountsCountOnlyWhenMoneyWasGiven() {
    val csv = CsvExporter.advances(
      listOf(
        Advance(employeeId = "1", employeeName = "A", disbursementDate = "2026-12-02", amount = 1000.0, recoveredAmount = 400.0, remainingBalance = 600.0),
        Advance(employeeId = "1", employeeName = "A", disbursementDate = "2026-12-01", amount = 700.0, remainingBalance = 700.0, status = AdvanceStatus.PENDING_OWNER.name),
      ),
      listOf(Employee(id = "1", employeeCode = "E1")),
    )
    assertEquals("600", row(csv, 1)["Balance due"])
    assertEquals("E1", row(csv, 1)["Staff code"])
    assertEquals("700", row(csv, 2)["Requested amount"])
    assertEquals("", row(csv, 2)["Balance due"])
  }
}
