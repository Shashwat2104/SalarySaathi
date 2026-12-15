package com.example.payments

import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class RazorpayGatewayTest {

  @Test
  fun sanitizeKey_acceptsMatchingPrefixAndRejectsPlaceholdersOrMismatchedEnv() {
    assertEquals(
      "rzp_test_1234567890abcd",
      RazorpayConfig.sanitizeKey("  rzp_test_1234567890abcd  ", RazorpayEnvironment.TEST),
    )
    assertEquals(
      "rzp_live_9876543210wxyz",
      RazorpayConfig.sanitizeKey("rzp_live_9876543210wxyz", RazorpayEnvironment.LIVE),
    )

    // Cross-environment key prefix must be rejected
    assertNull(RazorpayConfig.sanitizeKey("rzp_live_9876543210wxyz", RazorpayEnvironment.TEST))
    assertNull(RazorpayConfig.sanitizeKey("rzp_test_1234567890abcd", RazorpayEnvironment.LIVE))

    // Template placeholders and empty/null values must be rejected
    assertNull(RazorpayConfig.sanitizeKey("MY_RAZORPAY_TEST_KEY_ID", RazorpayEnvironment.TEST))
    assertNull(RazorpayConfig.sanitizeKey("MY_RAZORPAY_LIVE_KEY_ID", RazorpayEnvironment.LIVE))
    assertNull(RazorpayConfig.sanitizeKey("   ", RazorpayEnvironment.TEST))
    assertNull(RazorpayConfig.sanitizeKey(null, RazorpayEnvironment.TEST))
  }

  @Test
  fun parseRazorpayErrorMessage_extractsJsonDescriptionOrFallsBackCleanly() {
    val nestedJson = """{"error":{"code":"BAD_REQUEST_ERROR","description":"Payment cancelled by user"}}"""
    assertEquals("Payment cancelled by user", RazorpayPaymentCoordinator.parseRazorpayErrorMessage(nestedJson))

    val flatJson = """{"description":"Network timeout while contacting bank"}"""
    assertEquals("Network timeout while contacting bank", RazorpayPaymentCoordinator.parseRazorpayErrorMessage(flatJson))

    assertEquals("Payment cancelled or failed.", RazorpayPaymentCoordinator.parseRazorpayErrorMessage("   "))
    assertEquals("Plain error text", RazorpayPaymentCoordinator.parseRazorpayErrorMessage("Plain error text"))
  }

  @Test
  fun pendingRequest_survivesAppRestart() {
    val request = PendingRazorpayRequest("c1", "PLAN_UPGRADE", "STARTER", "Shop • Starter", 199.0, RazorpayEnvironment.TEST, "order_1")
    assertEquals(request, pendingRequestFromJson(request.toJson()))
    assertEquals(request.copy(createdOrderId = null), pendingRequestFromJson(request.copy(createdOrderId = null).toJson()))
    assertNull(pendingRequestFromJson("not json"))
  }

  @Test
  fun parseVerifyResponse_readsThePlanOnlyWhenItIsVerifiedAndComplete() {
    fun parse(body: String) = RazorpayBackendClient.parseVerifyResponse(body)
    val plan = """"plan":{"tier":"STARTER","valid_until":"2027-01-15T04:30:00.000Z"}"""

    assertEquals(
      PaymentVerification("VERIFIED", VerifiedPlan(PlanTier.STARTER, Date(1_799_987_400_000L))),
      parse("""{"verified":true,$plan}"""),
    )

    val verifiedWithoutPlan = PaymentVerification("VERIFIED")
    assertEquals(verifiedWithoutPlan, parse("""{"verified":true}"""))
    assertEquals(verifiedWithoutPlan, parse("""{"verified":true,"plan":null}"""))
    assertEquals(verifiedWithoutPlan, parse("""{"verified":true,"plan":{"tier":"STARTER","valid_until":"2027-13-45"}}"""))
    assertEquals(verifiedWithoutPlan, parse("""{"verified":true,"plan":{"tier":"STARTER"}}"""))
    assertEquals(verifiedWithoutPlan, parse("""{"verified":true,"plan":{"tier":"GOLD","valid_until":"2027-01-15T04:30:00.000Z"}}"""))

    assertEquals(PaymentVerification("VERIFICATION_FAILED"), parse("""{"verified":false,$plan}"""))
    assertEquals(PaymentVerification("VERIFICATION_FAILED"), parse("{}"))
  }
}
