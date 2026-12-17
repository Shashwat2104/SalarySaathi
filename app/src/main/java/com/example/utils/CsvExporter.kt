package com.example.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.monthBounds
import com.example.data.model.monthLabel
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.components.plainNumber
import java.io.File
import java.util.concurrent.TimeUnit

/** A cache file to share. Deletes older ones after an hour: personal data must not stay, but a slow upload can finish. */
internal fun freshCacheFile(context: Context, folder: String, fileName: String): File {
  val dir = File(context.cacheDir, folder).apply { mkdirs() }
  val oldest = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1)
  dir.listFiles()?.filter { it.lastModified() < oldest }?.forEach { it.delete() }
  return File(dir, fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_"))
}

/** CSV files that open in Excel and Google Sheets. All data comes from lists the app already loaded. */
object CsvExporter {
  private const val TAG = "CsvExporter"
  private val PLAIN_NUMBER = Regex("[+-]?\\d+(\\.\\d+)?")

  fun salarySheet(records: List<PayrollRecord>, employees: List<Employee>): String {
    val staff = employees.associateBy { it.id }
    // One list for header, value and total, so a column cannot move away from its heading.
    val amounts: List<Pair<String, (PayrollRecord) -> Double>> = listOf(
      "Basic pay" to { it.baseEarnings },
      "Overtime pay" to { it.overtimeEarnings },
      "Bonus" to { it.bonusAmount },
      "Incentive" to { it.incentiveAmount },
      "Other additions" to { it.otherAdditions },
      "Total earned" to { it.grossEarnings },
      "Reimbursements" to { it.reimbursements },
      "Expense deductions" to { it.expenseDeductions },
      "Advance recovery" to { it.advanceRecovery },
      "Loan recovery" to { it.loanRecovery },
      "EPF" to { it.epfDeduction },
      "Other deductions" to { it.otherDeductions },
      "Correction" to { it.previousPeriodAdjustment },
      "Net pay" to { it.netPayable },
      "Carried to next month" to { it.carryForwardBalance },
    )
    val before = listOf(
      "Month", "Staff code", "Name", "Branch", "Department", "Designation", "Pay type", "Salary status",
      "Payable days", "Present days", "Half days", "Absent days", "Paid leave", "Unpaid leave",
      "Weekly off and holiday", "Overtime hours",
    )
    val rows = records.sortedWith(compareBy({ it.periodKey }, { it.employeeName.lowercase() })).map { r ->
      listOf(
        monthLabel(r.periodKey), r.employeeCode, r.employeeName, staff[r.employeeId]?.branchName, r.department, r.designation,
        payType(r.employmentType), salaryStatus(r.paymentStatus),
        r.payableDays, r.presentDays, r.halfDays, r.absentDays, r.paidLeaveDays, r.unpaidLeaveDays,
        r.weeklyOffAndHolidayDays, r.overtimeHours,
      ) + amounts.map { (_, value) -> value(r) } +
        listOf(r.paymentMethod?.let { if (it == "UPI") it else humanizeEnumLabel(it) }, r.paymentDate)
    }
    val total = listOf("Total") + List(before.size - 1) { null } + amounts.map { (_, value) -> records.sumOf { value(it) } } + listOf(null, null)
    return csv(
      before + amounts.map { it.first } + listOf("Payment method", "Payment date"),
      if (records.isEmpty()) rows else rows + listOf(total),
    )
  }

  /** One row for each person in [employees], one column for each day. Choose the people with [attendanceStaff]. */
  fun monthlyAttendance(employees: List<Employee>, attendance: List<AttendanceRecord>, monthKey: String): String {
    val days = (1..monthBounds(monthKey).second.takeLast(2).toInt()).toList()
    val byEmployee = attendance.filter { it.countsIn(monthKey) }.groupBy { it.employeeId }
    val rows = employees.sortedBy { it.name.lowercase() }.map { emp ->
      val records = byEmployee[emp.id].orEmpty()
      val approved = records.filter { it.approvalStatus == AttendanceApprovalStatus.APPROVED.name }.associateBy { it.date }
      val waiting = records.associateBy { it.date } - approved.keys
      listOf(emp.employeeCode, emp.name, emp.branchName) +
        days.map { day ->
          val date = "$monthKey-${day.toString().padStart(2, '0')}"
          approved[date]?.let { shortCode(it.status) } ?: waiting[date]?.let { "${shortCode(it.status)}?" }
        } +
        AttendanceStatus.entries.map { status -> approved.values.count { it.status == status.name } } +
        listOf(waiting.size, approved.values.sumOf { it.overtimeHours })
    }
    return csv(
      listOf("Staff code", "Name", "Branch") + days.map { "$it" } +
        AttendanceStatus.entries.map { "${it.label} (${it.shortCode})" } +
        listOf("Waiting for approval (?)", "Overtime hours"),
      rows,
    )
  }

  /** Active staff who had joined by [monthKey], and anyone else with attendance in it, also if removed since. */
  fun attendanceStaff(employees: List<Employee>, attendance: List<AttendanceRecord>, monthKey: String): List<Employee> {
    val marked = attendance.filter { it.countsIn(monthKey) }.associateBy { it.employeeId }
    val known = employees.filter {
      it.id in marked || (it.status == EmployeeStatus.ACTIVE.name && it.joiningDate.take(7) <= monthKey)
    }
    val removed = (marked - employees.map { it.id }.toSet()).values.map { Employee(id = it.employeeId, name = it.employeeName) }
    return known + removed
  }

  // Bank account and UPI details stay out on purpose: this file is made to be shared.
  fun staffList(employees: List<Employee>): String = csv(
    listOf(
      "Staff code", "Name", "Mobile", "WhatsApp", "Branch", "Department", "Designation", "Status",
      "Pay type", "Monthly salary or daily wage", "Joining date", "Leaving date",
    ),
    employees.sortedBy { it.name.lowercase() }.map { e ->
      listOf(
        e.employeeCode, e.name, e.mobile, e.whatsappNumber, e.branchName, e.department, e.designation,
        EmployeeStatus.entries.firstOrNull { it.name == e.status }?.label ?: e.status,
        payType(e.employmentType), if (e.isDaily) e.dailyWage else e.monthlySalary, e.joiningDate, e.leavingDate,
      )
    },
  )

  fun advances(advances: List<Advance>, employees: List<Employee>): String {
    val staff = employees.associateBy { it.id }
    return csv(
      listOf(
        "Staff code", "Name", "Date", "Status", "Requested amount", "Advance amount", "Recovered", "Balance due",
        "Recovery", "Monthly instalment", "Recovery starts", "Reason",
      ),
      advances.sortedByDescending { it.disbursementDate }.map { a ->
        // No money was given for these, so their amounts must not add to the totals.
        val notPaid = a.status == AdvanceStatus.PENDING_OWNER.name || a.status == AdvanceStatus.REJECTED.name
        listOf(
          staff[a.employeeId]?.employeeCode, a.employeeName, a.disbursementDate,
          AdvanceStatus.entries.firstOrNull { it.name == a.status }?.label ?: a.status,
          a.requestedAmount ?: a.amount.takeIf { notPaid },
          a.amount.takeUnless { notPaid }, a.recoveredAmount.takeUnless { notPaid }, a.remainingBalance.takeUnless { notPaid },
          RecoveryMode.entries.firstOrNull { it.name == a.recoveryMode }?.label ?: a.recoveryMode,
          a.installmentAmount.takeIf { it > 0.0 }, a.recoveryStartMonth?.takeIf { it.isNotBlank() }?.let { monthLabel(it) }, a.reason,
        )
      },
    )
  }

  /** Opens the share sheet. Returns false if the file could not be made. */
  fun share(context: Context, fileName: String, csv: String): Boolean = try {
    val file = freshCacheFile(context, "reports", fileName)
    // Excel reads Hindi names and ₹ correctly only with the byte order mark.
    file.writeText("\uFEFF$csv")
    val uri = LocationAndImageHelper.getUriForFile(context, file)
    val send = Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_STREAM, uri)
      clipData = ClipData.newRawUri(file.name, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.exports_chooser)))
    true
  } catch (e: Exception) {
    Log.w(TAG, "CSV export failed", e)
    false
  }

  private fun AttendanceRecord.countsIn(monthKey: String) =
    date.take(7) == monthKey && approvalStatus != AttendanceApprovalStatus.REJECTED.name

  private fun shortCode(status: String) = AttendanceStatus.entries.firstOrNull { it.name == status }?.shortCode ?: status

  private fun payType(type: String) = EmploymentType.entries.firstOrNull { it.name == type }?.label ?: type

  private fun salaryStatus(status: String) =
    if (status == PaymentStatus.PENDING.name) "Draft" else PaymentStatus.entries.firstOrNull { it.name == status }?.label ?: status

  private fun csv(header: List<String>, rows: List<List<Any?>>): String =
    (listOf(header) + rows).joinToString("") { row -> row.joinToString(",") { cell(it) } + "\r\n" }

  private fun cell(value: Any?): String = when (value) {
    null -> ""
    is Double -> plainNumber(value)
    is Number -> value.toString()
    else -> {
      val text = value.toString()
      // Excel runs text that starts with = + - or @ as a formula. A typed name must never do that.
      val first = text.trimStart().firstOrNull()
      val safe = if (first != null && first in "=+-@" && !PLAIN_NUMBER.matches(text)) "'$text" else text
      if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
  }
}
