package com.example.notifications

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Dispatches authenticated notification hints to the optional external Node.js webhook
 * (deployed on a free host such as Render, Koyeb, or Railway) so real FCM push + in-app
 * notifications work on Firebase's free Spark plan without Cloud Functions / Blaze billing.
 *
 * Security: The client never sends notification text or recipients. The server verifies the
 * caller's Firebase Auth ID token, checks company membership/role, reads the authoritative
 * Firestore document, and dispatches notifications via Firebase Admin SDK.
 */
object NotificationWebhookClient {
  private const val TAG = "NotifyWebhook"
  private const val PLACEHOLDER_PREFIX = "MY_NOTIFICATION_"
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun webhookUrlOrNull(): String? = sanitizeUrl(BuildConfig.NOTIFICATION_WEBHOOK_URL)

  fun isConfigured(): Boolean = webhookUrlOrNull() != null

  internal fun sanitizeUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isBlank() || trimmed.startsWith(PLACEHOLDER_PREFIX) || trimmed.equals("null", ignoreCase = true)) {
      return null
    }
    return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed.trimEnd('/') else null
  }

  /**
   * Non-blocking, best-effort webhook trigger called right after a Firestore write succeeds.
   * No-ops cleanly in local tests or whenever NOTIFICATION_WEBHOOK_URL is not configured.
   */
  fun notifyAsync(
    ownerUid: String,
    companyId: String,
    kind: String,
    docId: String,
    created: Boolean = false,
    beforeStatus: String? = null,
    beforeNetPayable: Double? = null,
    eventId: String? = null,
    beforeAttendanceStatus: String? = null,
    beforeRangeAuditId: String? = null,
    beforeOvertimeHours: Double? = null,
    beforePay: Map<String, Any>? = null,
    cancelled: Boolean = false,
  ) {
    val baseUrl = webhookUrlOrNull() ?: return
    if (ownerUid.isBlank() || companyId.isBlank() || docId.isBlank()) return

    scope.launch {
      runCatching {
        val token = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
        if (token.isNullOrBlank()) return@runCatching

        val payload = JSONObject().apply {
          put("ownerUid", ownerUid)
          put("companyId", companyId)
          put("kind", kind)
          put("docId", docId)
          put("created", created)
          beforeStatus?.let { put("beforeStatus", it) }
          beforeNetPayable?.let { put("beforeNetPayable", it) }
          beforeAttendanceStatus?.let { put("beforeAttendanceStatus", it) }
          beforeRangeAuditId?.let { put("beforeRangeAuditId", it) }
          beforeOvertimeHours?.let { put("beforeOvertimeHours", it) }
          beforePay?.let { put("beforePay", JSONObject(it)) }
          if (cancelled) put("cancelled", true)
          eventId?.let { put("eventId", it) }
        }

        val conn = (URL("$baseUrl/api/notify").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 8_000
          readTimeout = 12_000
          doOutput = true
          setRequestProperty("Content-Type", "application/json; charset=utf-8")
          setRequestProperty("Authorization", "Bearer $token")
        }
        try {
          OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload.toString())
          }
          val code = conn.responseCode
          if (code !in 200..299) {
            Log.w(TAG, "Webhook returned HTTP $code for $kind/$docId")
          }
        } finally {
          conn.disconnect()
        }
      }.onFailure { err ->
        Log.w(TAG, "Webhook dispatch skipped/failed for $kind/$docId", err)
      }
    }
  }
}
