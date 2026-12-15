package com.example.domain

import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.PayrollRecord
import com.example.data.model.roundMoney

/** What the Adjust dialog shows while the user types: the new net pay and the advance recovery limit. */
data class AdjustmentPreview(
  val netPay: Double,
  /** Largest advance recovery allowed: the open advance balance, and never more than the pay left. */
  val maxRecovery: Double,
  val recoveryTooHigh: Boolean,
)

object AdjustmentPreviewCalc {

  /** Reads the dialog fields. Returns null when a field is not a number (an empty field included). */
  fun parse(
    bonus: String,
    incentive: String,
    otherAdditions: String,
    advanceRecovery: String,
    loanRecovery: String,
    otherDeductions: String,
    correction: String,
    recoverCorrection: Boolean,
    reason: String,
  ): PayrollAdjustments? {
    val n = listOf(bonus, incentive, otherAdditions, advanceRecovery, loanRecovery, otherDeductions, correction)
      .map { it.trim().toDoubleOrNull() ?: return null }
    return PayrollAdjustments(
      bonusAmount = n[0],
      incentiveAmount = n[1],
      otherAdditions = n[2],
      advanceRecoveryOverride = n[3],
      loanRecovery = n[4],
      otherDeductions = n[5],
      previousPeriodAdjustment = if (recoverCorrection) -n[6] else n[6],
      adjustmentReason = reason.trim(),
    )
  }

  /** Uses the same calculation as the save (PayrollEngine.recalculateWithAdjustments). */
  fun preview(
    record: PayrollRecord,
    company: Company,
    employee: Employee,
    outstandingAdvance: Double,
    linkedCorrections: Double,
    adjustments: PayrollAdjustments,
  ): AdjustmentPreview {
    fun recalc(adj: PayrollAdjustments) =
      PayrollEngine.recalculateWithAdjustments(record, company, employee, outstandingAdvance, adj, linkedCorrections)
    // Net pay with no advance recovery is the pay left before the advance.
    val payBeforeAdvance = recalc(adjustments.copy(advanceRecoveryOverride = 0.0)).netPayable
    val max = PayrollEngine.capAdvanceRecovery(Double.MAX_VALUE, outstandingAdvance, payBeforeAdvance)
    val requested = adjustments.advanceRecoveryOverride ?: record.advanceRecovery
    val tooHigh = requested > max + 0.001
    return AdjustmentPreview(
      // The save caps the recovery, so over the limit show the typed amount taken off (it can be negative).
      netPay = if (tooHigh) roundMoney(payBeforeAdvance - requested) else recalc(adjustments).netPayable,
      maxRecovery = max,
      recoveryTooHigh = tooHigh,
    )
  }
}
