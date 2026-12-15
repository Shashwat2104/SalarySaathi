package com.example.utils

import android.util.Log
import com.example.R
import com.example.domain.AppStrings
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class ActionableError(
  val title: String,
  val message: String,
  val canRetry: Boolean = true,
  val affectedSection: String? = null,
) {
  fun toBannerText(): String = AppStrings.get(R.string.validation_error_banner, title, message)
}

/**
 * Centralized error mapper that converts backend, network, auth, upload, and validation
 * exceptions into clear, actionable messages without exposing internal stack traces or secrets.
 */
object AppErrorHandler {

  fun handle(
    operation: String,
    error: Throwable,
    tag: String = "AppErrorHandler",
    affectedSection: String? = null,
  ): ActionableError {
    runCatching { Log.e(tag, "Operation failed: $operation", error) }
    return mapToActionableError(operation, error, affectedSection)
  }

  fun mapToActionableError(
    operation: String,
    error: Throwable,
    affectedSection: String? = null,
  ): ActionableError {
    val root = unwrapCause(error)
    val rawMsg = (root.message ?: error.message).orEmpty()
    val lower = rawMsg.lowercase()

    // 1. Firestore structured error codes
    if (root is FirebaseFirestoreException) {
      return when (root.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_unable, operation),
          message = AppStrings.get(R.string.validation_error_server_unavailable),
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_request_timed_out),
          message = AppStrings.get(R.string.validation_error_server_slow, operation),
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_access_denied),
          message = AppStrings.get(R.string.validation_error_access_denied, operation),
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_session_expired),
          message = AppStrings.get(R.string.validation_error_session_expired, operation),
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.NOT_FOUND -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_not_found),
          message = AppStrings.get(R.string.validation_error_not_found, operation),
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.ALREADY_EXISTS -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_duplicate),
          message = AppStrings.get(R.string.validation_error_duplicate, operation),
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.INVALID_ARGUMENT -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_invalid_data),
          message = AppStrings.get(R.string.validation_error_invalid_data, operation),
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_busy),
          message = AppStrings.get(R.string.validation_error_busy, operation),
          canRetry = true,
          affectedSection = affectedSection,
        )
        else -> ActionableError(
          title = AppStrings.get(R.string.validation_error_title_unable, operation),
          message = AppStrings.get(R.string.validation_error_database),
          canRetry = true,
          affectedSection = affectedSection,
        )
      }
    }

    // 2. Network & timeout exceptions
    if (
      root is UnknownHostException ||
      root is ConnectException ||
      root is FirebaseNetworkException ||
      lower.contains("unable to resolve host") ||
      lower.contains("network is unreachable") ||
      lower.contains("failed to connect")
    ) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_no_internet),
        message = AppStrings.get(R.string.validation_error_no_internet, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SocketTimeoutException || lower.contains("timeout") || lower.contains("timed out")) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_connection_timed_out),
        message = AppStrings.get(R.string.validation_error_connection_timed_out, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SSLException) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_secure_connection),
        message = AppStrings.get(R.string.validation_error_secure_connection, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 3. Authentication errors
    if (root is FirebaseAuthException || lower.contains("unauthenticated") || lower.contains("sign in")) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_sign_in_required),
        message = AppStrings.get(R.string.validation_error_sign_in_required, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 4. File / Upload / Permission errors
    if (root is FileNotFoundException || lower.contains("no such file") || lower.contains("could not open")) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_file_not_opened),
        message = AppStrings.get(R.string.validation_error_file_not_opened, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SecurityException) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_permission_needed),
        message = AppStrings.get(R.string.validation_error_permission_needed, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (lower.contains("exceeds") && lower.contains("size") || lower.contains("too large")) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_file_too_large),
        message = AppStrings.get(R.string.validation_error_file_too_large),
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (lower.contains("unsupported") && (lower.contains("format") || lower.contains("font") || lower.contains("file"))) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_unsupported_file),
        message = sanitizeMessage(rawMsg, AppStrings.get(R.string.validation_error_unsupported_file)),
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (root is IOException) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_storage_or_network),
        message = AppStrings.get(R.string.validation_error_storage_or_network, operation),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 5. Validation & explicit domain errors (IllegalArgumentException / IllegalStateException with safe user text)
    if (root is IllegalArgumentException) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_check_input),
        message = sanitizeMessage(rawMsg, AppStrings.get(R.string.validation_error_invalid_input)),
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (root is IllegalStateException && isSafeUserMessage(rawMsg)) {
      return ActionableError(
        title = AppStrings.get(R.string.validation_error_title_unable, operation),
        message = rawMsg.trim(),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 6. Fallback — never leak stack traces or internal package names
    return ActionableError(
      title = AppStrings.get(R.string.validation_error_title_unable, operation),
      message = AppStrings.get(R.string.validation_error_unexpected, operation),
      canRetry = true,
      affectedSection = affectedSection,
    )
  }

  private fun unwrapCause(error: Throwable): Throwable {
    var cur: Throwable = error
    var depth = 0
    while (cur.cause != null && cur.cause !== cur && depth < 5) {
      if (cur is FirebaseFirestoreException || cur is FirebaseAuthException || cur is UnknownHostException || cur is SocketTimeoutException) {
        return cur
      }
      cur = cur.cause!!
      depth++
    }
    return cur
  }

  private fun isSafeUserMessage(msg: String): Boolean {
    if (msg.isBlank() || msg.length > 260) return false
    val forbidden = listOf("com.google.", "java.", "kotlin.", "at android.", "Exception:", "SQLite", "api_key", "secret", "token=")
    return forbidden.none { msg.contains(it, ignoreCase = true) }
  }

  private fun sanitizeMessage(raw: String, fallback: String): String {
    return if (isSafeUserMessage(raw)) raw.trim() else fallback
  }
}
