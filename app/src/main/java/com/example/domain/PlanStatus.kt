package com.example.domain

import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PayrollRecord
import com.example.data.model.PlanTier
import java.util.Calendar
import java.util.Date

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val RENEWAL_NOTICE_DAYS = 5
private const val PAYMENT_NOTICE_DAYS = 7

/** The plan that applies now. [tier] is FREE after a paid plan ends; [endedTier] then names the old plan. */
data class PlanStatus(
  val tier: PlanTier,
  val activeStaff: Int,
  val validUntil: Date? = null,
  val daysLeft: Int = 0,
  val endedTier: PlanTier? = null,
) {
  val isPaid: Boolean get() = tier != PlanTier.FREE
  val placesLeft: Int get() = (tier.maxEmployees - activeStaff).coerceAtLeast(0)
  val isFull: Boolean get() = placesLeft == 0
  val isOverLimit: Boolean get() = activeStaff > tier.maxEmployees
  val endsSoon: Boolean get() = isPaid && daysLeft <= RENEWAL_NOTICE_DAYS
  val needsAttention: Boolean get() = endedTier != null || endsSoon || placesLeft <= 1

  /** The cheapest plan on sale with room for one more person, or null when no plan is bigger. */
  val nextTier: PlanTier?
    get() = listOf(PlanTier.STARTER, PlanTier.BUSINESS).firstOrNull { it > tier && it.maxEmployees > activeStaff }

  /** An active bigger plan must end first. */
  fun canBuy(target: PlanTier): Boolean = target.monthlyPriceInr > 0.0 && target >= tier
}

fun planStatus(company: Company, employees: List<Employee>, nowMillis: Long = System.currentTimeMillis()): PlanStatus {
  val activeStaff = employees.count { it.status == EmployeeStatus.ACTIVE.name }
  val saved = PlanTier.entries.firstOrNull { it.name == company.planTier } ?: PlanTier.FREE
  // A paid plan with no end date was picked in the old company form without a payment, so it counts as Free.
  val until = company.planValidUntil?.toDate()
  return when {
    saved == PlanTier.FREE || until == null -> PlanStatus(PlanTier.FREE, activeStaff)
    until.time <= nowMillis -> PlanStatus(PlanTier.FREE, activeStaff, endedTier = saved)
    else -> PlanStatus(saved, activeStaff, until, daysLeft = ((until.time - nowMillis + DAY_MS - 1) / DAY_MS).toInt())
  }
}

/** A plan payment that the server has not confirmed yet. It never gives plan access. */
fun pendingPlanPayment(transactions: List<PaymentTransaction>): PaymentTransaction? {
  return withoutConfirmedPending(transactions).firstOrNull {
    it.purpose == "PLAN_UPGRADE" && it.status == "PENDING_VERIFICATION"
  }
}

/** The phone and the server can each save a pending entry for a payment that the other one has already confirmed. */
fun withoutConfirmedPending(transactions: List<PaymentTransaction>): List<PaymentTransaction> {
  val confirmed = transactions.filter { it.status == "SUCCESS" }.mapNotNull { it.razorpayPaymentId }.toSet()
  return transactions.filterNot { it.status == "PENDING_VERIFICATION" && it.razorpayPaymentId in confirmed }
}

/** Salary payments that the server received while the app was closed, and whose salary still waits for this exact amount. */
fun receivedSalaryPayments(transactions: List<PaymentTransaction>, records: List<PayrollRecord>): List<PaymentTransaction> =
  verifiedSalaryEntries(transactions).filter { tx -> records.any { it.id == tx.referenceId && it.waitsFor(tx) } }

/** Received salary payments that no longer fit their salary, for example after a cash payment. The owner must check them. */
fun salaryPaymentsToCheck(transactions: List<PaymentTransaction>, records: List<PayrollRecord>): List<PaymentTransaction> =
  verifiedSalaryEntries(transactions).filter { tx ->
    records.any { it.id == tx.referenceId && !it.waitsFor(tx) && it.razorpayPaymentId != tx.razorpayPaymentId }
  }

/** A payment for this salary was received, applied or not, so a second Razorpay payment would pay it twice. */
fun hasReceivedSalaryPayment(transactions: List<PaymentTransaction>, recordId: String): Boolean =
  transactions.any {
    it.purpose == "SALARY_PAYOUT" && it.referenceId == recordId && (it.status == "PENDING_VERIFICATION" || it.status == "SUCCESS")
  }

private fun verifiedSalaryEntries(transactions: List<PaymentTransaction>) =
  withoutConfirmedPending(transactions).filter {
    it.purpose == "SALARY_PAYOUT" && it.status == "PENDING_VERIFICATION" && it.verificationStatus == "VERIFIED"
  }

private fun PayrollRecord.waitsFor(tx: PaymentTransaction) =
  paymentStatus == PaymentStatus.APPROVED.name && kotlin.math.round(netPayable * 100.0).toLong() == tx.amountPaise

/** Recent payments are news for Home. Older ones stay in the plan sheet. */
fun isRecentPayment(tx: PaymentTransaction, nowMillis: Long = System.currentTimeMillis()): Boolean =
  nowMillis - (tx.createdAt?.toDate()?.time ?: nowMillis) < PAYMENT_NOTICE_DAYS * DAY_MS

/** True when the newest plan payment failed, so the owner has nothing to wait for. Expects the newest first. */
fun lastPlanPaymentFailed(transactions: List<PaymentTransaction>, nowMillis: Long = System.currentTimeMillis()): Boolean =
  transactions.firstOrNull { it.purpose == "PLAN_UPGRADE" }?.let { it.status == "FAILED" && isRecentPayment(it, nowMillis) } == true

/** End date after a payment now. A renewal before the end adds a month to the old end date; any other payment starts a new month. */
fun nextPlanEnd(savedTier: String?, savedEnd: Date?, target: PlanTier, nowMillis: Long = System.currentTimeMillis()): Date =
  Calendar.getInstance().apply {
    timeInMillis = if (savedTier == target.name && savedEnd != null && savedEnd.time > nowMillis) savedEnd.time else nowMillis
    add(Calendar.MONTH, 1)
  }.time
