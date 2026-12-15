package com.example.domain

import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Company
import com.example.data.model.CustomSalaryField
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollGenerationMode
import com.example.data.model.PayrollAdjustment
import com.example.data.model.PayrollAdjustmentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.WhatsAppStatus
import com.example.data.model.formatInr
import com.example.data.model.roundMoney
import com.example.ui.components.formatIsoDateForDisplay
import java.util.Calendar
import java.util.GregorianCalendar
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
    pendingCorrections: List<PayrollAdjustment> = emptyList(),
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
        "Daily pay: ${dayNumber(payableDays)} ${if (payableDays == 1.0) "day" else "days"} to pay (${dayBreakdown(presentCount.toLong(), halfDayCount, paidLeaveCount, weeklyOffAndHolidayCount)}) × ${formatInr(employee.dailyWage)} a day = ${formatInr(baseEarnings)}"
    } else {
      val lastDay = employee.leavingDate?.trim()?.takeIf { it.isNotEmpty() }
      // Someone who left and came back: the joining date is the date of the return.
      val rejoined = employee.status == EmployeeStatus.ACTIVE.name && lastDay != null && employee.joiningDate > lastDay
      val leavingDate = lastDay?.takeIf { rejoined || employee.status == EmployeeStatus.INACTIVE.name }
      val prorationFactor = if (rejoined) {
        val beforeLeaving = computeMonthlyProrationFactor("", leavingDate, periodKey, workingDaysBase)
        val afterReturn =
          if (employee.joiningDate.take(7) > periodKey) 0.0
          else computeMonthlyProrationFactor(employee.joiningDate, null, periodKey, workingDaysBase)
        min(1.0, beforeLeaving + afterReturn)
      } else {
        computeMonthlyProrationFactor(employee.joiningDate, leavingDate, periodKey, workingDaysBase)
      }
      val leavingCutsPay =
        prorationFactor < computeMonthlyProrationFactor(employee.joiningDate, null, periodKey, workingDaysBase)
      val proratedTargetDays = roundMoney(workingDaysBase * prorationFactor)
      // Days after the leaving date are already cut by the factor, so they must not be deducted again.
      val unpaidDeductionDays = empAttendance.filter {
        leavingDate == null || it.date <= leavingDate || (rejoined && it.date >= employee.joiningDate)
      }.sumOf {
        when (it.status) {
          AttendanceStatus.ABSENT.name, AttendanceStatus.UNPAID_LEAVE.name -> 1.0
          AttendanceStatus.HALF_DAY.name -> 0.5
          else -> 0.0
        }
      }
      payableDays = roundMoney(max(0.0, proratedTargetDays - unpaidDeductionDays))
      val dailyRate = if (workingDaysBase > 0) employee.monthlySalary / workingDaysBase else 0.0
      baseEarnings = roundMoney(payableDays * dailyRate)
      baseFormulaText =
        "Monthly pay: ${dayNumber(payableDays)} of ${dayNumber(workingDaysBase)} days to pay" +
          (if (unpaidDeductionDays > 0.0) " (${dayNumber(unpaidDeductionDays)} unpaid ${if (unpaidDeductionDays == 1.0) "day" else "days"} taken off)" else "") +
          (if (leavingCutsPay) " (last working day: ${formatIsoDateForDisplay(leavingDate.orEmpty())})" else "") +
          " × ${formatInr(dailyRate)} a day = ${formatInr(baseEarnings)}"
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

    // Approved, not-yet-settled expenses whose settlement month has arrived. An expense approved
    // after an earlier month was paid rolls into the next unpaid payroll. REIMBURSED ones are excluded,
    // so a settled expense can never be counted twice.
    val employeeApprovedExpenses =
      approvedExpenses.filter {
        it.employeeId == employee.id &&
          it.status == ExpenseStatus.APPROVED.name &&
          it.effectiveSettlementMonth <= periodKey
      }
    val reimbursements = roundMoney(employeeApprovedExpenses.filterNot { it.isDeduction }.sumOf { it.amount })
    val expenseDeductions = roundMoney(employeeApprovedExpenses.filter { it.isDeduction }.sumOf { it.amount })

    val employeeCorrections = pendingCorrections.filter {
      it.employeeId == employee.id && it.status == PayrollAdjustmentStatus.PENDING.name
    }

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

    val loanRecovery = roundMoney(max(0.0, adjustments.loanRecovery))
    val otherDeductions = roundMoney(max(0.0, adjustments.otherDeductions))

    val epfDeduction =
      if (company.epfEnabled && employee.epfApplicable) {
        roundMoney(min(baseEarnings, 15000.0) * (company.epfEmployeeRate / 100.0))
      } else {
        0.0
      }

    val prevAdj = roundMoney(adjustments.previousPeriodAdjustment + employeeCorrections.sumOf { it.amount })
    val advanceRecovery = capAdvanceRecovery(
      requestedRecovery, totalOutstandingAdvance,
      grossEarnings + reimbursements + prevAdj - expenseDeductions - loanRecovery - epfDeduction - otherDeductions,
    )
    val rawNet =
      roundMoney(
        grossEarnings +
          reimbursements +
          prevAdj -
          expenseDeductions -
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
        appendLine("Overtime: ${dayNumber(totalOvertimeHours)} ${if (totalOvertimeHours == 1.0) "hour" else "hours"} × ${formatInr(effectiveOtRate)} an hour = ${formatInr(overtimeEarnings)}")
      }
      if (bonus + incentive + otherAdd > 0) {
        appendLine("Bonus, incentive and other additions: ${formatInr(bonus + incentive + otherAdd)}")
      }
      appendLine("Gross earnings: ${formatInr(grossEarnings)}")
      if (reimbursements > 0) {
        appendLine("Expense reimbursements (${claimCount(employeeApprovedExpenses.count { !it.isDeduction })}, not salary): +${formatInr(reimbursements)}")
      }
      if (expenseDeductions > 0) {
        appendLine("Expense deductions (${claimCount(employeeApprovedExpenses.count { it.isDeduction })}): -${formatInr(expenseDeductions)}")
      }
      if (advanceRecovery > 0) {
        appendLine("Advance recovery (up to ${formatInr(totalOutstandingAdvance)} due): -${formatInr(advanceRecovery)}")
      }
      if (epfDeduction > 0) {
        appendLine("EPF (${company.epfEmployeeRate}% of base pay up to ₹15,000): -${formatInr(epfDeduction)}")
      }
      if (loanRecovery + otherDeductions > 0) {
        appendLine("Loan and other deductions: -${formatInr(loanRecovery + otherDeductions)}")
      }
      if (prevAdj != 0.0) {
        appendLine("Correction from last month: ${if (prevAdj > 0) "+" else ""}${formatInr(prevAdj)}")
      }
      append("Net pay: ${formatInr(netPayable)}")
      if (carryForward > 0) {
        append(" (carry forward to next month: ${formatInr(carryForward)})")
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
      expenseDeductions = expenseDeductions,
      advanceRecovery = advanceRecovery,
      loanRecovery = loanRecovery,
      epfDeduction = epfDeduction,
      otherDeductions = otherDeductions,
      previousPeriodAdjustment = prevAdj,
      adjustmentReason = adjustments.adjustmentReason
        ?: employeeCorrections.takeIf { it.isNotEmpty() }?.joinToString("; ") { "Correction ${it.sourcePeriodKey}: ${it.reason}" },
      netPayable = netPayable,
      carryForwardBalance = carryForward,
      expenseIds = employeeApprovedExpenses.map { it.id },
      adjustmentIds = employeeCorrections.map { it.id },
      paymentStatus = PaymentStatus.PENDING.name,
      payslipGenerated = false,
      whatsappStatus = WhatsAppStatus.NOT_SENT.name,
      explanationSummary = explanation,
      managerUids = employee.managerUids,
    )
  }

  /** The automatic value of each custom field, used to prefill the form and for the audit trail. */
  fun systemValues(auto: PayrollRecord, employee: Employee): Map<CustomSalaryField, Double> = mapOf(
    CustomSalaryField.SALARY_RATE to
      if (employee.employmentType == EmploymentType.DAILY.name) employee.dailyWage else employee.monthlySalary,
    CustomSalaryField.PAYABLE_DAYS to auto.payableDays,
    CustomSalaryField.INCENTIVE to auto.incentiveAmount,
    CustomSalaryField.BONUS to auto.bonusAmount,
    CustomSalaryField.EXPENSES to auto.reimbursements,
    CustomSalaryField.OTHER_ADDITIONS to auto.otherAdditions,
    CustomSalaryField.ADVANCE_RECOVERY to auto.advanceRecovery,
    CustomSalaryField.LOAN_RECOVERY to auto.loanRecovery,
    CustomSalaryField.OTHER_DEDUCTIONS to auto.otherDeductions,
  ).mapValues { roundMoney(it.value) }

  /**
   * Builds a CUSTOM slip from the automatic record. Each input replaces that component for this
   * slip only: attendance, expense and advance documents are never changed. Values equal to the
   * automatic value are not stored as overrides. Advance recovery stays capped by the balance due.
   */
  fun applyCustomInputs(
    auto: PayrollRecord,
    company: Company,
    employee: Employee,
    totalOutstandingAdvance: Double,
    employeeExpenses: List<Expense>,
    inputs: Map<CustomSalaryField, Double>,
  ): PayrollRecord {
    inputs.forEach { (field, value) ->
      require(value.isFinite() && value >= 0.0) { "${field.label} must be zero or more." }
      if (field == CustomSalaryField.PAYABLE_DAYS) {
        require(value <= 31.0) { "Payable days cannot be more than 31." }
      } else {
        require(value <= 10_000_000.0) { "${field.label} is too large." }
      }
    }
    val system = systemValues(auto, employee)
    inputs[CustomSalaryField.EXPENSES]?.let { e ->
      val due = system.getValue(CustomSalaryField.EXPENSES)
      // Paying a slip settles every linked claim, so a part payment would silently lose the rest.
      require(e == 0.0 || roundMoney(e) >= due) {
        "Expense reimbursement must be 0 (claims move to the next payroll) or at least ${formatInr(due)} (the approved claims)."
      }
    }
    val overrides = inputs.mapValues { roundMoney(it.value) }.filter { (f, v) -> v != system.getValue(f) }
    fun v(f: CustomSalaryField) = overrides[f] ?: system.getValue(f)

    val workingDays = company.defaultWorkingDaysPerMonth.coerceIn(1L, 31L).toDouble()
    val isDaily = employee.employmentType == EmploymentType.DAILY.name
    val rate = v(CustomSalaryField.SALARY_RATE)
    val days = v(CustomSalaryField.PAYABLE_DAYS)
    val base = if (overrides.containsKey(CustomSalaryField.SALARY_RATE) || overrides.containsKey(CustomSalaryField.PAYABLE_DAYS)) {
      roundMoney(if (isDaily) days * rate else days * (rate / workingDays))
    } else {
      auto.baseEarnings
    }
    val bonus = v(CustomSalaryField.BONUS)
    val incentive = v(CustomSalaryField.INCENTIVE)
    val otherAdd = v(CustomSalaryField.OTHER_ADDITIONS)
    val gross = roundMoney(base + auto.overtimeEarnings + bonus + incentive + otherAdd)
    val reimbursements = v(CustomSalaryField.EXPENSES)
    val loan = v(CustomSalaryField.LOAN_RECOVERY)
    val otherDed = v(CustomSalaryField.OTHER_DEDUCTIONS)
    val epf = if (company.epfEnabled && employee.epfApplicable) {
      roundMoney(min(base, 15000.0) * (company.epfEmployeeRate / 100.0))
    } else {
      0.0
    }
    val prevAdj = auto.previousPeriodAdjustment
    val advance = capAdvanceRecovery(
      v(CustomSalaryField.ADVANCE_RECOVERY), totalOutstandingAdvance,
      gross + reimbursements + prevAdj - auto.expenseDeductions - loan - epf - otherDed,
    )
    val rawNet = roundMoney(gross + reimbursements + prevAdj - auto.expenseDeductions - advance - loan - epf - otherDed)

    // Expense reimbursement set to 0: the claims stay APPROVED and roll to the next payroll.
    // Any other amount settles the linked claims when this slip is paid.
    val expenseIds = if (overrides[CustomSalaryField.EXPENSES] == 0.0) {
      val reimbursable = employeeExpenses.filterNot { it.isDeduction }.map { it.id }.toSet()
      auto.expenseIds.filterNot { it in reimbursable }
    } else {
      auto.expenseIds
    }

    val explanation = buildString {
      appendLine("Custom salary slip")
      appendLine(
        if (isDaily) "Base: $days days × ${formatInr(rate)}/day = ${formatInr(base)}"
        else "Base: $days/$workingDays days × ${formatInr(rate)}/month = ${formatInr(base)}"
      )
      if (auto.overtimeEarnings > 0) appendLine("Overtime (from attendance): ${formatInr(auto.overtimeEarnings)}")
      appendLine("Gross earnings: ${formatInr(gross)}")
      if (reimbursements > 0) appendLine("Expense reimbursements: +${formatInr(reimbursements)}")
      val deductions = auto.expenseDeductions + advance + loan + epf + otherDed
      if (deductions > 0) appendLine("Deductions: -${formatInr(deductions)}")
      if (prevAdj != 0.0) appendLine("Correction from last month: ${if (prevAdj > 0) "+" else ""}${formatInr(prevAdj)}")
      if (overrides.isNotEmpty()) {
        appendLine("Changed by owner (automatic → custom):")
        overrides.forEach { (f, value) -> appendLine("• ${f.label}: ${system.getValue(f)} → $value") }
      }
      append("Net pay: ${formatInr(max(0.0, rawNet))}")
      if (rawNet < 0) append(" (carry forward to next month: ${formatInr(-rawNet)})")
    }

    return auto.copy(
      payableDays = days,
      baseEarnings = base,
      bonusAmount = bonus,
      incentiveAmount = incentive,
      otherAdditions = otherAdd,
      grossEarnings = gross,
      reimbursements = reimbursements,
      advanceRecovery = advance,
      loanRecovery = loan,
      epfDeduction = epf,
      otherDeductions = otherDed,
      netPayable = max(0.0, rawNet),
      carryForwardBalance = if (rawNet < 0) roundMoney(-rawNet) else 0.0,
      expenseIds = expenseIds,
      generationMode = PayrollGenerationMode.CUSTOM.name,
      customInputs = overrides.mapKeys { it.key.name },
      systemValues = overrides.keys.associate { it.name to system.getValue(it) },
      explanationSummary = explanation,
    )
  }

  private fun computeMonthlyProrationFactor(
    joiningDate: String,
    leavingDate: String?,
    periodKey: String,
    workingDaysBase: Double,
  ): Double {
    if (leavingDate != null && leavingDate.take(7) < periodKey) return 0.0
    val totalCalendarDays = 30
    val firstDay = min(dayInPeriod(joiningDate, periodKey) ?: 1, totalCalendarDays)
    // The real last day (28 Feb, 31 Jan) is a full month on the 30-day basis.
    val lastDay = leavingDate?.let { dayInPeriod(it, periodKey) }?.takeIf { it < daysInMonth(periodKey) } ?: totalCalendarDays
    val activeDays = lastDay - firstDay + 1
    if (activeDays <= 0) return 0.0
    return min(1.0, activeDays / totalCalendarDays.toDouble()).coerceAtLeast(1.0 / workingDaysBase)
  }

  /** Day of the month of an ISO date, or null when the date is not in the period. */
  private fun dayInPeriod(isoDate: String, periodKey: String): Int? =
    isoDate.takeIf { it.startsWith(periodKey) && it.length >= 10 }?.substring(8, 10)?.toIntOrNull()

  private fun daysInMonth(periodKey: String): Int =
    GregorianCalendar(periodKey.take(4).toInt(), periodKey.substring(5, 7).toInt() - 1, 1).getActualMaximum(Calendar.DAY_OF_MONTH)

  fun recalculateWithAdjustments(
    existing: PayrollRecord,
    company: Company,
    employee: Employee,
    totalOutstandingAdvance: Double,
    adjustments: PayrollAdjustments,
    /** Sum of the salary corrections already linked to this record (record.adjustmentIds). */
    correctionsTotal: Double = 0.0,
  ): PayrollRecord {
    val bonus = roundMoney(max(0.0, adjustments.bonusAmount))
    val incentive = roundMoney(max(0.0, adjustments.incentiveAmount))
    val otherAdd = roundMoney(max(0.0, adjustments.otherAdditions))
    val gross = roundMoney(existing.baseEarnings + existing.overtimeEarnings + bonus + incentive + otherAdd)
    val requestedAdv = adjustments.advanceRecoveryOverride ?: existing.advanceRecovery
    val loan = roundMoney(max(0.0, adjustments.loanRecovery))
    val otherDed = roundMoney(max(0.0, adjustments.otherDeductions))
    val prevAdj = roundMoney(adjustments.previousPeriodAdjustment + correctionsTotal)
    val epf =
      if (company.epfEnabled && employee.epfApplicable) {
        roundMoney(min(existing.baseEarnings, 15000.0) * (company.epfEmployeeRate / 100.0))
      } else {
        existing.epfDeduction
      }

    val advRecovery = capAdvanceRecovery(
      requestedAdv, totalOutstandingAdvance,
      gross + existing.reimbursements + prevAdj - existing.expenseDeductions - loan - epf - otherDed,
    )
    val rawNet =
      roundMoney(gross + existing.reimbursements + prevAdj - existing.expenseDeductions - advRecovery - loan - epf - otherDed)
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
        "Base pay ${formatInr(existing.baseEarnings)} + overtime ${formatInr(existing.overtimeEarnings)} + additions ${formatInr(bonus + incentive + otherAdd)} = gross ${formatInr(gross)}\nReimbursements +${formatInr(existing.reimbursements)}\nDeductions -${formatInr(existing.expenseDeductions + advRecovery + loan + epf + otherDed)}" +
          (if (prevAdj != 0.0) "\nCorrection from last month: ${if (prevAdj > 0) "+" else ""}${formatInr(prevAdj)}" else "") +
          "\nNet pay: ${formatInr(net)}",
    )
  }

  /**
   * Advance recovered from a salary: what was asked, limited by the balance due and by the pay
   * left after every other deduction. The rest of the advance stays due for the next payroll,
   * so an advance is never marked recovered for money that was not withheld.
   */
  fun capAdvanceRecovery(requested: Double, outstanding: Double, payBeforeAdvance: Double): Double =
    roundMoney(minOf(max(0.0, requested), outstanding, max(0.0, payBeforeAdvance)))

  /** "1 claim", "2 claims". */
  internal fun claimCount(n: Int): String = if (n == 1) "1 claim" else "$n claims"

  /**
   * Shows a stored explanationSummary in the current plain words. Drafts made by an older build
   * keep their old text (for example "Monthly: 14.73/26.0 payable days ... Net Payable") until
   * they are recalculated, so the old phrases are changed here when the text is shown.
   */
  fun readableExplanation(raw: String): String {
    fun num(t: String) = t.toDoubleOrNull()?.let { dayNumber(it) } ?: t
    var text = raw
    text = Regex("""Monthly: ([\d.]+)/([\d.]+) payable days \(deducted ([\d.]+) unpaid/half days\) × (\S+)/day""").replace(text) { m ->
      val (paid, base, off, rate) = m.destructured
      val offDays = off.toDoubleOrNull() ?: 0.0
      "Monthly pay: ${num(paid)} of ${num(base)} days to pay" +
        (if (offDays > 0.0) " (${num(off)} unpaid ${if (offDays == 1.0) "day" else "days"} taken off)" else "") +
        " × $rate a day"
    }
    text = Regex("""Daily: ([\d.]+) payable days \((\d+)P, (\d+)HD, (\d+)PL, (\d+)WO/H\) × (\S+)/day""").replace(text) { m ->
      val (days, p, hd, pl, wo, rate) = m.destructured
      val d = days.toDoubleOrNull() ?: 0.0
      "Daily pay: ${num(days)} ${if (d == 1.0) "day" else "days"} to pay (${dayBreakdown(p.toLong(), hd.toLong(), pl.toLong(), wo.toLong())}) × $rate a day"
    }
    text = Regex("""Overtime: ([\d.]+)(?:h| hours) × (\S+?)(?:/h| an hour)""").replace(text) { m ->
      val h = m.groupValues[1]
      "Overtime: ${num(h)} ${if (h.toDoubleOrNull() == 1.0) "hour" else "hours"} × ${m.groupValues[2]} an hour"
    }
    text = Regex("""\((\d+) claims, non-salary\)""").replace(text) { m -> "(${claimCount(m.groupValues[1].toInt())}, not salary)" }
    text = Regex("""\((\d+) claims\)""").replace(text) { m -> "(${claimCount(m.groupValues[1].toInt())})" }
    text = Regex("""EPF \(([\d.]+)% on eligible base\)""").replace(text) { m -> "EPF (${m.groupValues[1]}% of base pay up to ₹15,000)" }
    listOf(
      "Additions (Bonus/Incentive/Other):" to "Bonus, incentive and other additions:",
      "Gross Earnings:" to "Gross earnings:",
      "Expense Reimbursements (" to "Expense reimbursements (",
      "Expense Reimbursement:" to "Expense reimbursements:",
      "Expense Deductions (" to "Expense deductions (",
      "Advance Recovery (capped at " to "Advance recovery (up to ",
      "Loan & Other Deductions:" to "Loan and other deductions:",
      "Previous Period Adjustment:" to "Correction from last month:",
      "Net Payable:" to "Net pay:",
      "(Carry Forward Due:" to "(carry forward to next month:",
      "Changed by owner (system → custom):" to "Changed by owner (automatic → custom):",
      // A zero amount has no sign. The newline stops "+₹0.50" from matching.
      "Reimbursements +₹0\n" to "Reimbursements ₹0\n",
      "Deductions -₹0\n" to "Deductions ₹0\n",
    ).forEach { (old, new) -> text = text.replace(old, new) }
    // Show a true minus sign, as signedInr does. The stored text keeps the hyphen.
    text = text.replace("-₹", "−₹")
    // Records saved before formatInr showed two paise digits have ₹378.6; show ₹378.60.
    text = Regex("""(₹[\d,]+\.\d)(?!\d)""").replace(text) { m -> m.value + "0" }
    return text
  }

  /** Plain-words day counts, e.g. "1 present, 2 half days". Zero parts are left out. */
  /** A day count without a trailing ".0": 26.0 -> "26", 1.5 -> "1.5". */
  internal fun dayNumber(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

  internal fun dayBreakdown(present: Long, halfDays: Long, paidLeave: Long, offOrHoliday: Long): String =
    listOfNotNull(
      "$present present".takeIf { present > 0 },
      (if (halfDays == 1L) "1 half day" else "$halfDays half days").takeIf { halfDays > 0 },
      "$paidLeave paid leave".takeIf { paidLeave > 0 },
      (if (offOrHoliday == 1L) "1 weekly off or holiday" else "$offOrHoliday weekly offs or holidays").takeIf { offOrHoliday > 0 },
    ).joinToString(", ").ifEmpty { "no attendance" }

  /** Corrections already linked to a payroll record, as stored in record.adjustmentIds. */
  fun linkedCorrectionsTotal(record: PayrollRecord, corrections: List<PayrollAdjustment>): Double =
    roundMoney(corrections.filter { it.id in record.adjustmentIds }.sumOf { it.amount })

  /**
   * Splits a payroll advance recovery across the employee's ACTIVE advances, oldest first.
   * Returns advanceId -> amount. Throws if the advances cannot cover the amount, so a stale
   * payroll can never push a balance below zero.
   */
  fun allocateAdvanceRecovery(advances: List<Advance>, amount: Double): Map<String, Double> {
    val target = roundMoney(amount)
    if (target <= 0.0) return emptyMap()
    val eligible = advances
      .filter { it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0 }
      .sortedWith(compareBy({ it.disbursementDate }, { it.id }))
    val available = roundMoney(eligible.sumOf { it.remainingBalance })
    require(available >= target) {
      "Advance recovery ${formatInr(target)} exceeds the outstanding balance ${formatInr(available)}. Recalculate this payroll (for a custom slip, generate the slip again)."
    }
    var left = target
    val result = linkedMapOf<String, Double>()
    for (adv in eligible) {
      if (left <= 0.0) break
      val take = roundMoney(min(left, adv.remainingBalance))
      result[adv.id] = take
      left = roundMoney(left - take)
    }
    return result
  }
}
