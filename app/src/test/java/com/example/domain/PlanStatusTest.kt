package com.example.domain

import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PayrollRecord
import com.example.data.model.PlanTier
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PlanStatusTest {
  private val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
  private fun at(text: String): Date = format.parse(text)!!
  private val now = at("2026-12-15 10:00").time

  private fun staff(active: Int, inactive: Int = 0) =
    List(active) { Employee(id = "a$it") } + List(inactive) { Employee(id = "i$it", status = EmployeeStatus.INACTIVE.name) }

  private fun status(tier: PlanTier, end: String?, active: Int, inactive: Int = 0) =
    planStatus(Company(planTier = tier.name, planValidUntil = end?.let { Timestamp(at(it)) }), staff(active, inactive), now)

  @Test
  fun limitsAreFiveTenAndSeventyFive() {
    assertEquals(listOf(5, 10, 75), listOf(PlanTier.FREE, PlanTier.STARTER, PlanTier.BUSINESS).map { it.maxEmployees })
  }

  @Test
  fun onlyActiveStaffUsePlaces() {
    val s = status(PlanTier.FREE, null, active = 4, inactive = 6)
    assertEquals(1, s.placesLeft)
    assertFalse(s.isFull)
    assertTrue(s.needsAttention)
  }

  @Test
  fun freePlanIsFullAtFiveAndOverLimitAboveIt() {
    assertTrue(status(PlanTier.FREE, null, 5).isFull)
    assertFalse(status(PlanTier.FREE, null, 5).isOverLimit)
    val over = status(PlanTier.FREE, null, 8)
    assertTrue(over.isOverLimit)
    assertEquals(0, over.placesLeft)
  }

  @Test
  fun paidPlanWithoutEndDateCountsAsFree() {
    val s = status(PlanTier.BUSINESS, null, 3)
    assertEquals(PlanTier.FREE, s.tier)
    assertNull(s.endedTier)
  }

  @Test
  fun activePaidPlanGivesItsLimitAndWarnsFiveDaysBefore() {
    val s = status(PlanTier.STARTER, "2026-12-21 10:00", 7)
    assertEquals(3, s.placesLeft)
    assertEquals(6, s.daysLeft)
    assertFalse(s.endsSoon)
    assertTrue(status(PlanTier.STARTER, "2026-12-20 10:00", 7).endsSoon)
    assertEquals(1, status(PlanTier.STARTER, "2026-12-15 11:00", 7).daysLeft)
  }

  @Test
  fun endedPlanReturnsToFreeAndKeepsItsName() {
    val s = status(PlanTier.STARTER, "2026-12-15 10:00", 7)
    assertEquals(PlanTier.FREE, s.tier)
    assertEquals(PlanTier.STARTER, s.endedTier)
    assertTrue(s.isFull)
  }

  @Test
  fun nextTierHasRoomForOneMore() {
    assertEquals(PlanTier.STARTER, status(PlanTier.FREE, null, 5).nextTier)
    assertEquals(PlanTier.BUSINESS, status(PlanTier.FREE, null, 10).nextTier)
    assertEquals(PlanTier.BUSINESS, status(PlanTier.STARTER, "2027-01-10 10:00", 10).nextTier)
    assertNull(status(PlanTier.BUSINESS, "2027-01-10 10:00", 75).nextTier)
  }

  @Test
  fun activeBusinessPlanCannotBuyStarter() {
    val s = status(PlanTier.BUSINESS, "2027-01-10 10:00", 3)
    assertFalse(s.canBuy(PlanTier.STARTER))
    assertTrue(s.canBuy(PlanTier.BUSINESS))
    assertFalse(s.canBuy(PlanTier.ENTERPRISE))
    assertTrue(status(PlanTier.BUSINESS, "2026-12-01 10:00", 3).canBuy(PlanTier.STARTER))
  }

  @Test
  fun pendingAndFailedPaymentsNeverGiveAPlan() {
    fun tx(status: String, day: String) =
      PaymentTransaction(purpose = "PLAN_UPGRADE", status = status, createdAt = Timestamp(at("$day 10:00")))
    val pending = tx("PENDING_VERIFICATION", "2026-12-14")
    assertEquals(pending, pendingPlanPayment(listOf(tx("FAILED", "2026-12-15"), pending)))
    assertNull(pendingPlanPayment(listOf(pending.copy(purpose = "SALARY_PAYOUT"))))
    // An old one can still be checked again, but it is no longer news for Home.
    val old = tx("PENDING_VERIFICATION", "2026-12-01")
    assertEquals(old, pendingPlanPayment(listOf(old)))
    assertFalse(isRecentPayment(old, now))
    // The server confirmed the same payment before the phone saved its entry.
    val late = pending.copy(razorpayPaymentId = "pay_1")
    assertNull(pendingPlanPayment(listOf(late, tx("SUCCESS", "2026-12-14").copy(razorpayPaymentId = "pay_1"))))
    assertTrue(lastPlanPaymentFailed(listOf(tx("FAILED", "2026-12-15"), tx("SUCCESS", "2026-12-01")), now))
    assertFalse(lastPlanPaymentFailed(listOf(tx("SUCCESS", "2026-12-15"), tx("FAILED", "2026-12-14")), now))
    assertFalse(lastPlanPaymentFailed(listOf(tx("FAILED", "2026-12-01")), now))
  }

  @Test
  fun receivedSalaryPaymentsMatchOneWaitingSalary() {
    val received = PaymentTransaction(
      purpose = "SALARY_PAYOUT", referenceId = "p1", amountPaise = 1234550, status = "PENDING_VERIFICATION",
      verificationStatus = "VERIFIED", razorpayPaymentId = "pay_1",
    )
    val approved = PayrollRecord(id = "p1", netPayable = 12345.5, paymentStatus = PaymentStatus.APPROVED.name)
    assertEquals(listOf(received), receivedSalaryPayments(listOf(received), listOf(approved)))

    assertTrue(receivedSalaryPayments(listOf(received), listOf(approved.copy(netPayable = 12000.0))).isEmpty())
    assertTrue(receivedSalaryPayments(listOf(received), listOf(approved.copy(paymentStatus = PaymentStatus.PAID.name))).isEmpty())
    assertTrue(receivedSalaryPayments(listOf(received.copy(verificationStatus = "UNMATCHED")), listOf(approved)).isEmpty())
    val paid = received.copy(id = "done", status = "SUCCESS")
    assertTrue(receivedSalaryPayments(listOf(paid, received), listOf(approved)).isEmpty())
    assertEquals(listOf(paid), withoutConfirmedPending(listOf(paid, received)))

    // Paid in cash or changed: the owner must check it, and a second Razorpay payment is stopped.
    val inCash = approved.copy(paymentStatus = PaymentStatus.PAID.name)
    assertEquals(listOf(received), salaryPaymentsToCheck(listOf(received), listOf(inCash)))
    assertEquals(listOf(received), salaryPaymentsToCheck(listOf(received), listOf(approved.copy(netPayable = 12000.0))))
    assertTrue(salaryPaymentsToCheck(listOf(received), listOf(approved)).isEmpty())
    assertTrue(salaryPaymentsToCheck(listOf(received), listOf(inCash.copy(razorpayPaymentId = "pay_1"))).isEmpty())
    assertTrue(salaryPaymentsToCheck(listOf(received), emptyList()).isEmpty())
    assertTrue(hasReceivedSalaryPayment(listOf(received), "p1"))
    assertFalse(hasReceivedSalaryPayment(listOf(received), "p2"))
    assertTrue(hasReceivedSalaryPayment(listOf(received.copy(status = "SUCCESS")), "p1"))
    assertFalse(hasReceivedSalaryPayment(listOf(received.copy(status = "FAILED")), "p1"))
  }

  @Test
  fun planEndDates() {
    val starter = PlanTier.STARTER.name
    // First payment, early renewal, late renewal, upgrade, and a month with fewer days.
    assertEquals(at("2027-01-15 10:00"), nextPlanEnd(PlanTier.FREE.name, null, PlanTier.STARTER, now))
    assertEquals(at("2027-01-20 10:00"), nextPlanEnd(starter, at("2026-12-20 10:00"), PlanTier.STARTER, now))
    assertEquals(at("2027-01-15 10:00"), nextPlanEnd(starter, at("2026-12-01 10:00"), PlanTier.STARTER, now))
    assertEquals(at("2027-01-15 10:00"), nextPlanEnd(starter, at("2026-12-20 10:00"), PlanTier.BUSINESS, now))
    assertEquals(at("2027-02-28 10:00"), nextPlanEnd(null, null, PlanTier.STARTER, at("2027-01-31 10:00").time))
  }
}
