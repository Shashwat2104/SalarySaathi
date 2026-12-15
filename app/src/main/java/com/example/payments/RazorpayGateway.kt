package com.example.payments

import android.app.Activity
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.RazorpayEnvironment
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.razorpay.Checkout
import com.razorpay.PaymentData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToLong

data class PendingRazorpayRequest(
  val companyId: String,
  val purpose: String, // "PLAN_UPGRADE" or "SALARY_PAYOUT"
  val referenceId: String, // PlanTier.name or PayrollRecord.id
  val description: String,
  val amountInr: Double,
  val environment: RazorpayEnvironment,
  val createdOrderId: String? = null,
)

sealed interface RazorpayCheckoutResult {
  data class Success(
    val request: PendingRazorpayRequest,
    val paymentId: String,
    val orderId: String?,
    val signature: String?,
  ) : RazorpayCheckoutResult

  data class Failure(
    val request: PendingRazorpayRequest?,
    val code: Int,
    val message: String,
    val orderId: String?,
  ) : RazorpayCheckoutResult
}

object RazorpayConfig {
  private const val PLACEHOLDER_PREFIX = "MY_RAZORPAY_"

  fun testKeyIdOrNull(): String? = sanitizeKey(BuildConfig.RAZORPAY_TEST_KEY_ID, RazorpayEnvironment.TEST)

  fun liveKeyIdOrNull(): String? = sanitizeKey(BuildConfig.RAZORPAY_LIVE_KEY_ID, RazorpayEnvironment.LIVE)

  fun resolveKeyId(environment: RazorpayEnvironment): String? =
    when (environment) {
      RazorpayEnvironment.TEST -> testKeyIdOrNull()
      RazorpayEnvironment.LIVE -> liveKeyIdOrNull()
    }

  fun backendOrderUrlOrNull(): String? {
    val raw = BuildConfig.RAZORPAY_BACKEND_ORDER_URL.trim()
    if (raw.isBlank() || raw.startsWith(PLACEHOLDER_PREFIX) || raw.equals("null", ignoreCase = true)) {
      return null
    }
    return if (raw.startsWith("https://", ignoreCase = true)) raw.trimEnd('/') else null
  }

  fun isKeyConfigured(environment: RazorpayEnvironment): Boolean = resolveKeyId(environment) != null

  fun isBackendConfigured(): Boolean = backendOrderUrlOrNull() != null

  fun maskedKeyPreview(environment: RazorpayEnvironment): String {
    val key = resolveKeyId(environment) ?: return "Not set up"
    val suffix = if (key.length > 4) key.takeLast(4) else "****"
    return "${environment.expectedKeyPrefix}••••$suffix"
  }

  internal fun sanitizeKey(rawValue: String?, environment: RazorpayEnvironment): String? {
    val key = rawValue?.trim().orEmpty()
    if (key.isBlank() || key.startsWith(PLACEHOLDER_PREFIX) || key.equals("null", ignoreCase = true)) {
      return null
    }
    return if (key.startsWith(environment.expectedKeyPrefix)) key else null
  }
}

object RazorpayPaymentCoordinator {
  private const val TAG = "RazorpayCoordinator"

  @Volatile
  private var activeRequest: PendingRazorpayRequest? = null

  private val _results = MutableSharedFlow<RazorpayCheckoutResult>(extraBufferCapacity = 4)
  val results: SharedFlow<RazorpayCheckoutResult> = _results.asSharedFlow()

  fun setPendingRequest(request: PendingRazorpayRequest) {
    activeRequest = request
  }

  fun clearPendingRequest() {
    activeRequest = null
  }

  fun dispatchSuccess(paymentId: String?, paymentData: PaymentData?) {
    val req = activeRequest
    activeRequest = null
    val resolvedPaymentId = paymentData?.paymentId?.takeIf { it.isNotBlank() } ?: paymentId.orEmpty()
    if (req == null) {
      Log.w(TAG, "Received Razorpay success without active request: $resolvedPaymentId")
      return
    }
    _results.tryEmit(
      RazorpayCheckoutResult.Success(
        request = req,
        paymentId = resolvedPaymentId,
        orderId = paymentData?.orderId?.takeIf { it.isNotBlank() } ?: req.createdOrderId,
        signature = paymentData?.signature?.takeIf { it.isNotBlank() },
      )
    )
  }

  fun dispatchError(code: Int, response: String?, paymentData: PaymentData?) {
    val req = activeRequest
    activeRequest = null
    val readable = parseRazorpayErrorMessage(response)
    _results.tryEmit(
      RazorpayCheckoutResult.Failure(
        request = req,
        code = code,
        message = readable,
        orderId = paymentData?.orderId?.takeIf { it.isNotBlank() } ?: req?.createdOrderId,
      )
    )
  }

  internal fun parseRazorpayErrorMessage(raw: String?): String {
    if (raw.isNullOrBlank()) return "Payment cancelled or failed."
    return try {
      val json = JSONObject(raw)
      val errObj = json.optJSONObject("error")
      errObj?.optString("description")?.takeIf { it.isNotBlank() }
        ?: json.optString("description").takeIf { it.isNotBlank() }
        ?: raw.take(180)
    } catch (_: Exception) {
      raw.take(180)
    }
  }
}

object RazorpayBackendClient {
  private const val CONNECT_TIMEOUT_MS = 10_000
  private const val READ_TIMEOUT_MS = 15_000
  private const val VERIFY_ATTEMPTS = 3

  /** The backend accepts only signed-in users. */
  private suspend fun bearerToken(): String =
    "Bearer " + checkNotNull(Firebase.auth.currentUser?.getIdToken(false)?.await()?.token) { "Sign in again to continue." }

  suspend fun createOrderIfConfigured(
    amountPaise: Long,
    receipt: String,
    environment: RazorpayEnvironment,
    notes: Map<String, String>,
  ): Result<String?> = withContext(Dispatchers.IO) {
    val baseUrl = RazorpayConfig.backendOrderUrlOrNull() ?: return@withContext Result.success(null)
    runCatching {
      val bearer = bearerToken()
      val url = URL("$baseUrl/orders")
      val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", bearer)
      }
      try {
        val payload = JSONObject().apply {
          put("amount", amountPaise)
          put("currency", "INR")
          put("receipt", receipt.take(40))
          put("environment", environment.name)
          put("notes", JSONObject(notes))
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
          writer.write(payload.toString())
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
          ?.bufferedReader()
          ?.use(BufferedReader::readText)
          .orEmpty()
        if (code !in 200..299) {
          throw IllegalStateException("Order server returned HTTP $code: ${body.take(140)}")
        }
        val json = JSONObject(body)
        json.optString("order_id").takeIf { it.isNotBlank() }
          ?: json.optString("id").takeIf { it.isNotBlank() }
          ?: throw IllegalStateException("Order server response missing order_id")
      } finally {
        conn.disconnect()
      }
    }
  }

  suspend fun verifyPaymentIfConfigured(
    paymentId: String,
    orderId: String?,
    signature: String?,
    environment: RazorpayEnvironment,
  ): String = withContext(Dispatchers.IO) {
    val baseUrl = RazorpayConfig.backendOrderUrlOrNull()
      ?: return@withContext if (environment == RazorpayEnvironment.TEST) "TEST_SANDBOX" else "UNVERIFIED_CLIENT_ONLY"

    if (orderId.isNullOrBlank() || signature.isNullOrBlank()) {
      return@withContext "UNVERIFIED_MISSING_SIGNATURE"
    }

    // The check is a pure signature comparison, so repeating it after a temporary failure is safe.
    repeat(VERIFY_ATTEMPTS - 1) { attempt ->
      val status = verifyOnce(baseUrl, paymentId, orderId, signature, environment)
      if (status != "VERIFICATION_ERROR") return@withContext status
      delay(1_000L * (attempt + 1))
    }
    verifyOnce(baseUrl, paymentId, orderId, signature, environment)
  }

  private suspend fun verifyOnce(
    baseUrl: String,
    paymentId: String,
    orderId: String,
    signature: String,
    environment: RazorpayEnvironment,
  ): String =
    runCatching {
      val bearer = bearerToken()
      val url = URL("$baseUrl/verify")
      val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", bearer)
      }
      try {
        val payload = JSONObject().apply {
          put("razorpay_payment_id", paymentId)
          put("razorpay_order_id", orderId)
          put("razorpay_signature", signature)
          put("environment", environment.name)
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
          ?.bufferedReader()
          ?.use(BufferedReader::readText)
          .orEmpty()
        if (code >= 500) return@runCatching "VERIFICATION_ERROR"
        if (code !in 200..299) return@runCatching "VERIFICATION_FAILED"
        val verified = JSONObject(body).optBoolean("verified", false)
        if (verified) "VERIFIED" else "VERIFICATION_FAILED"
      } finally {
        conn.disconnect()
      }
    }.getOrElse { if (it is CancellationException) throw it else "VERIFICATION_ERROR" }
}

object RazorpayCheckoutLauncher {
  fun launch(
    activity: Activity,
    request: PendingRazorpayRequest,
    merchantName: String,
    customerEmail: String?,
    customerPhone: String?,
  ): Result<Unit> = runCatching {
    val keyId = RazorpayConfig.resolveKeyId(request.environment)
      ?: throw IllegalStateException(
        if (request.environment == RazorpayEnvironment.TEST) {
          "Razorpay Test Key missing. Set RAZORPAY_TEST_KEY_ID (rzp_test_...) in AI Studio Secrets."
        } else {
          "Razorpay Live Key missing. Set RAZORPAY_LIVE_KEY_ID (rzp_live_...) in AI Studio Secrets."
        }
      )

    val amountPaise = (request.amountInr * 100.0).roundToLong()
    require(amountPaise >= 100L) { "Minimum Razorpay transaction amount is ₹1.00." }

    val checkout = Checkout()
    checkout.setKeyID(keyId)

    val options = JSONObject().apply {
      put("name", merchantName.ifBlank { "SalarySaathi" })
      put("description", request.description.take(200))
      put("currency", "INR")
      put("amount", amountPaise)
      request.createdOrderId?.takeIf { it.isNotBlank() }?.let { put("order_id", it) }

      put(
        "theme",
        JSONObject().apply {
          put("color", "#16335B")
          put("backdrop_color", "#0A1D38")
        },
      )

      put(
        "retry",
        JSONObject().apply {
          put("enabled", true)
          put("max_count", 3)
        },
      )

      val prefill = JSONObject().apply {
        customerEmail?.takeIf { it.isNotBlank() }?.let { put("email", it) }
        customerPhone?.filter { it.isDigit() || it == '+' }?.takeIf { it.length >= 10 }?.let { put("contact", it) }
      }
      if (prefill.length() > 0) {
        put("prefill", prefill)
      }

      put(
        "notes",
        JSONObject().apply {
          put("company_id", request.companyId)
          put("purpose", request.purpose)
          put("reference_id", request.referenceId)
          put("environment", request.environment.name)
        },
      )
    }

    RazorpayPaymentCoordinator.setPendingRequest(request)
    try {
      checkout.open(activity, options)
    } catch (e: Exception) {
      RazorpayPaymentCoordinator.clearPendingRequest()
      throw e
    }
  }
}
