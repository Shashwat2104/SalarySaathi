package com.example.domain

import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.WhatsAppStatus
import com.example.data.model.formatInr
import com.example.data.model.roundMoney
import kotlin.math.max
import kotlin.math.min

data class PayrollAdjustments(
  val bonusAmount: Double = 0.0,
  val incentiveAmount: Double = 0.0,
  val otherAdditions: Double = 0.0,
  val advanceRecoveryOverride: Double? = null,
  val loanRecovery: Double = 0.0,
  val otherDeductions: Double = 0.0,
  val previousPeriodAdjustment: Double = 0.0,
  val adjustmentReason: String? = null,
)

object PayrollEngine {

  /**
   * Computes an explainable PayrollRecord enforcing all SalarySaathi Section 8 Business Rules:
   * - Daily vs Monthly calculation with proration (APPROVED attendance only)
   * - Gross Earnings = Base + Overtime + Bonuses + Incentives + OtherAdditions
   * - Reimbursements kept strictly separate from salary earnings (same-month Owner-approved claims)
   * - Advance recovery starts in recoveryStartMonth (next month for staff requests) and never exceeds balance due
   * - Negative net pay carried forward cleanly
   */
  fun calculateEmployeePayroll(
    company: Company,
    employee: Employee,
    periodKey: String,
    attendanceRecords: List<AttendanceRecord>,
    activeAdvances: List<Advance>,
    approvedExpenses: List<Expense>,
    adjustments: PayrollAdjustments = PayrollAdjustments(),
  ): PayrollRecord {
    val empAttendance = attendanceRecords.filter {
      it.employeeId == employee.id &&
        it.monthKey == periodKey &&
        it.approvalStatus == AttendanceApprovalStatus.APPROVED.name
    }
    val presentCount = empAttendance.count { it.status == AttendanceStatus.PRESENT.name }.toDouble()
    val halfDayCount = empAttendance.count { it.status == AttendanceStatus.HALF_DAY.name }.toLong()
    val absentCount = empAttendance.count { it.status == AttendanceStatus.ABSENT.name }.toLong()
    val paidLeaveCount = empAttendance.count { it.status == AttendanceStatus.PAID_LEAVE.name }.toLong()
    val unpaidLeaveCount = empAttendance.count { it.status == AttendanceStatus.UNPAID_LEAVE.name }.toLong()
    val weeklyOffAndHolidayCount =
      empAttendance.count {
        it.status == AttendanceStatus.WEEKLY_OFF.name || it.status == AttendanceStatus.HOLIDAY.name
      }.toLong()
    val totalOvertimeHours = roundMoney(empAttendance.sumOf { it.overtimeHours })

    val workingDaysBase = company.defaultWorkingDaysPerMonth.coerceIn(1L, 31L).toDouble()

    val payableDays: Double
    val baseEarnings: Double
    val baseFormulaText: String

    if (employee.employmentType == EmploymentType.DAILY.name) {
      payableDays = roundMoney(presentCount + (halfDayCount * 0.5) + paidLeaveCount + weeklyOffAndHolidayCount)
      baseEarnings = roundMoney(payableDays * employee.dailyWage)
      baseFormulaText =
        "Daily: $payableDays payable days (${presentCount.toInt()}P, ${halfDayCount}HD, ${paidLeaveCount}PL, ${weeklyOffAndHolidayCount}WO/H) × ${formatInr(employee.dailyWage)}/day = ${formatInr(baseEarnings)}"
    } else {
      val prorationFactor = computeMonthlyProrationFactor(employee.joiningDate, periodKey, workingDaysBase)
      val proratedTargetDays = roundMoney(workingDaysBase * prorationFactor)
      val unpaidDeductionDays = absentCount + unpaidLeaveCount + (halfDayCount * 0.5)
      payableDays = roundMoney(max(0.0, proratedTargetDays - unpaidDeductionDays))
      val dailyRate = if (workingDaysBase > 0) employee.monthlySalary / workingDaysBase else 0.0
      baseEarnings = roundMoney(payableDays * dailyRate)
      baseFormulaText =
        "Monthly: $payableDays/$workingDaysBase payable days (deducted $unpaidDeductionDays unpaid/half days) × ${formatInr(dailyRate)}/day = ${formatInr(baseEarnings)}"
    }

    val effectiveOtRate =
      if (employee.overtimeHourlyRate > 0.0) {
        employee.overtimeHourlyRate
      } else {
        val dailyEquivalent =
          if (employee.employmentType == EmploymentType.DAILY.name) employee.dailyWage
          else employee.monthlySalary / workingDaysBase
        roundMoney((dailyEquivalent / 8.0) * company.overtimeHourlyMultiplier)
      }
    val overtimeEarnings = roundMoney(totalOvertimeHours * effectiveOtRate)

    val bonus = roundMoney(max(0.0, adjustments.bonusAmount))
    val incentive = roundMoney(max(0.0, adjustments.incentiveAmount))
    val otherAdd = roundMoney(max(0.0, adjustments.otherAdditions))

    val grossEarnings = roundMoney(baseEarnings + overtimeEarnings + bonus + incentive + otherAdd)

    // Reimbursements are strictly separate from salary earnings (same month Owner-approved expenses)
    val employeeApprovedExpenses =
      approvedExpenses.filter {
        it.employeeId == employee.id &&
          it.status == ExpenseStatus.APPROVED.name &&
          (it.transactionDate.isBlank() || it.transactionDate.take(7) == periodKey)
      }
    val reimbursements = roundMoney(employeeApprovedExpenses.sumOf { it.amount })

    // Advance recovery starts in recoveryStartMonth (next month for approved staff requests) and never exceeds outstanding advance
    val employeeActiveAdvances =
      activeAdvances.filter {
        it.employeeId == employee.id &&
          it.status == AdvanceStatus.ACTIVE.name &&
          it.remainingBalance > 0.0 &&
          (it.recoveryStartMonth.isNullOrBlank() || periodKey >= it.recoveryStartMonth)
      }
    val totalOutstandingAdvance = roundMoney(employeeActiveAdvances.sumOf { it.remainingBalance })
    val scheduledRecovery =
      employeeActiveAdvances.sumOf { adv ->
        when (adv.recoveryMode) {
          RecoveryMode.FULL_NEXT_PAYROLL.name -> adv.remainingBalance
          RecoveryMode.FIXED_INSTALLMENT.name ->
            min(adv.installmentAmount.takeIf { it > 0 } ?: adv.remainingBalance, adv.remainingBalance)
          else -> 0.0
        }
      }
    val requestedRecovery = adjustments.advanceRecoveryOverride ?: scheduledRecovery
    val advanceRecovery = roundMoney(min(max(0.0, requestedRecovery), totalOutstandingAdvance))

    val loanRecovery = roundMoney(max(0.0, adjustments.loanRecovery))
    val otherDeductions = roundMoney(max(0.0, adjustments.otherDeductions))

    val epfDeduction =
      if (company.epfEnabled && employee.epfApplicable) {
        roundMoney(min(baseEarnings, 15000.0) * (company.epfEmployeeRate / 100.0))
      } else {
        0.0
      }

    val prevAdj = roundMoney(adjustments.previousPeriodAdjustment)
    val rawNet =
      roundMoney(
        grossEarnings +
          reimbursements +
          prevAdj -
          advanceRecovery -
          loanRecovery -
          epfDeduction -
          otherDeductions
      )

    // Negative net pay carries forward (Rule 8.6)
    val netPayable: Double
    val carryForward: Double
    if (rawNet < 0.0) {
      netPayable = 0.0
      carryForward = roundMoney(-rawNet)
    } else {
      netPayable = rawNet
      carryForward = 0.0
    }

    val explanation = buildString {
      appendLine(baseFormulaText)
      if (overtimeEarnings > 0) {
        appendLine("Overtime: ${totalOvertimeHours}h × ${formatInr(effectiveOtRate)}/h = ${formatInr(overtimeEarnings)}")
      }
      if (bonus + incentive + otherAdd > 0) {
        appendLine("Additions (Bonus/Incentive/Other): ${formatInr(bonus + incentive + otherAdd)}")
      }
      appendLine("Gross Earnings: ${formatInr(grossEarnings)}")
      if (reimbursements > 0) {
        appendLine("Expense Reimbursements (${employeeApprovedExpenses.size} claims, non-salary): +${formatInr(reimbursements)}")
      }
      if (advanceRecovery > 0) {
        appendLine("Advance Recovery (capped at ${formatInr(totalOutstandingAdvance)} due): -${formatInr(advanceRecovery)}")
      }
      if (epfDeduction > 0) {
        appendLine("EPF (${company.epfEmployeeRate}% on eligible base): -${formatInr(epfDeduction)}")
      }
      if (loanRecovery + otherDeductions > 0) {
        appendLine("Loan & Other Deductions: -${formatInr(loanRecovery + otherDeductions)}")
      }
      if (prevAdj != 0.0) {
        appendLine("Previous Period Adjustment: ${if (prevAdj > 0) "+" else ""}${formatInr(prevAdj)}")
      }
      append("Net Payable: ${formatInr(netPayable)}")
      if (carryForward > 0) {
        append(" (Carry Forward Due: ${formatInr(carryForward)})")
      }
    }

    return PayrollRecord(
      id = "${periodKey}_${employee.id}",
      userId = employee.userId,
      companyId = employee.companyId,
      staffUid = employee.staffUid,
      periodKey = periodKey,
      employeeId = employee.id,
      employeeName = employee.name,
      employeeCode = employee.employeeCode,
      employmentType = employee.employmentType,
      department = employee.department,
      designation = employee.designation,
      whatsappNumber = employee.whatsappNumber ?: employee.mobile,
      payableDays = payableDays,
      presentDays = presentCount,
      halfDays = halfDayCount,
      absentDays = absentCount,
      paidLeaveDays = paidLeaveCount,
      unpaidLeaveDays = unpaidLeaveCount,
      weeklyOffAndHolidayDays = weeklyOffAndHolidayCount,
      overtimeHours = totalOvertimeHours,
      baseEarnings = baseEarnings,
      overtimeEarnings = overtimeEarnings,
      bonusAmount = bonus,
      incentiveAmount = incentive,
      otherAdditions = otherAdd,
      grossEarnings = grossEarnings,
      reimbursements = reimbursements,
      advanceRecovery = advanceRecovery,
      loanRecovery = loanRecovery,
      epfDeduction = epfDeduction,
      otherDeductions = otherDeductions,
      previousPeriodAdjustment = prevAdj,
      adjustmentReason = adjustments.adjustmentReason,
      netPayable = netPayable,
      carryForwardBalance = carryForward,
      paymentStatus = PaymentStatus.PENDING.name,
      payslipGenerated = false,
      whatsappStatus = WhatsAppStatus.NOT_SENT.name,
      explanationSummary = explanation,
    )
  }

  private fun computeMonthlyProrationFactor(
    joiningDate: String,
    periodKey: String,
    workingDaysBase: Double,
  ): Double {
    if (!joiningDate.startsWith(periodKey) || joiningDate.length < 10) return 1.0
    val dayOfMonth = joiningDate.substring(8, 10).toIntOrNull() ?: return 1.0
    val totalCalendarDays = 30.0
    val activeDays = max(1.0, totalCalendarDays - (dayOfMonth - 1))
    return min(1.0, activeDays / totalCalendarDays).coerceAtLeast(1.0 / workingDaysBase)
  }

  fun recalculateWithAdjustments(
    existing: PayrollRecord,
    company: Company,
    employee: Employee,
    totalOutstandingAdvance: Double,
    adjustments: PayrollAdjustments,
  ): PayrollRecord {
    val bonus = roundMoney(max(0.0, adjustments.bonusAmount))
    val incentive = roundMoney(max(0.0, adjustments.incentiveAmount))
    val otherAdd = roundMoney(max(0.0, adjustments.otherAdditions))
    val gross = roundMoney(existing.baseEarnings + existing.overtimeEarnings + bonus + incentive + otherAdd)
    val requestedAdv = adjustments.advanceRecoveryOverride ?: existing.advanceRecovery
    val advRecovery = roundMoney(min(max(0.0, requestedAdv), totalOutstandingAdvance))
    val loan = roundMoney(max(0.0, adjustments.loanRecovery))
    val otherDed = roundMoney(max(0.0, adjustments.otherDeductions))
    val prevAdj = roundMoney(adjustments.previousPeriodAdjustment)
    val epf =
      if (company.epfEnabled && employee.epfApplicable) {
        roundMoney(min(existing.baseEarnings, 15000.0) * (company.epfEmployeeRate / 100.0))
      } else {
        existing.epfDeduction
      }

    val rawNet =
      roundMoney(gross + existing.reimbursements + prevAdj - advRecovery - loan - epf - otherDed)
    val net = if (rawNet < 0.0) 0.0 else rawNet
    val carryForward = if (rawNet < 0.0) roundMoney(-rawNet) else 0.0

    return existing.copy(
      bonusAmount = bonus,
      incentiveAmount = incentive,
      otherAdditions = otherAdd,
      grossEarnings = gross,
      advanceRecovery = advRecovery,
      loanRecovery = loan,
      epfDeduction = epf,
      otherDeductions = otherDed,
      previousPeriodAdjustment = prevAdj,
      adjustmentReason = adjustments.adjustmentReason,
      netPayable = net,
      carryForwardBalance = carryForward,
      explanationSummary =
        "Base ${formatInr(existing.baseEarnings)} + OT ${formatInr(existing.overtimeEarnings)} + Bonus/Add ${formatInr(bonus + incentive + otherAdd)} = Gross ${formatInr(gross)} | Reimb +${formatInr(existing.reimbursements)} | Deductions -${formatInr(advRecovery + loan + epf + otherDed)} | Net ${formatInr(net)}",
    )
  }
}
