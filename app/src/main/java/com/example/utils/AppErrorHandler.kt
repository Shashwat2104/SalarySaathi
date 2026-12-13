package com.example.utils

import android.util.Log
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
  fun toBannerText(): String = "$title: $message"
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
          title = "Unable to $operation",
          message = "The cloud ledger server could not be reached. Check your internet connection and try again.",
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> ActionableError(
          title = "Request timed out",
          message = "Unable to $operation because the server took too long to respond. Check your network speed and retry.",
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> ActionableError(
          title = "Access denied",
          message = "Unable to $operation because your current role does not have permission for this record, or a required field failed server validation. Verify your access and input values, then try again.",
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> ActionableError(
          title = "Session expired",
          message = "Unable to $operation because your sign-in session is no longer active. Sign out and continue with Google again.",
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.NOT_FOUND -> ActionableError(
          title = "Record not found",
          message = "Unable to $operation because the requested item no longer exists or was removed. Refresh the screen to view the latest data.",
          canRetry = true,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.ALREADY_EXISTS -> ActionableError(
          title = "Duplicate record",
          message = "Unable to $operation because a matching record already exists. Review the existing entry instead of creating a duplicate.",
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.INVALID_ARGUMENT -> ActionableError(
          title = "Invalid data submitted",
          message = "Unable to $operation because one or more values did not pass server validation. Review highlighted fields and try again.",
          canRetry = false,
          affectedSection = affectedSection,
        )
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> ActionableError(
          title = "Service temporarily busy",
          message = "Unable to $operation because request limits were reached. Wait a moment and try again.",
          canRetry = true,
          affectedSection = affectedSection,
        )
        else -> ActionableError(
          title = "Unable to $operation",
          message = "A cloud database error interrupted this action. Your screen inputs were preserved—please try again.",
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
        title = "No internet connection",
        message = "Unable to $operation because the server could not be reached. Check your Wi-Fi or mobile data and try again.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SocketTimeoutException || lower.contains("timeout") || lower.contains("timed out")) {
      return ActionableError(
        title = "Connection timed out",
        message = "Unable to $operation because the request timed out. Move to a stronger signal and tap retry.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SSLException) {
      return ActionableError(
        title = "Secure connection failed",
        message = "Unable to $operation due to a secure connection issue. Verify your device date/time and network, then try again.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 3. Authentication errors
    if (root is FirebaseAuthException || lower.contains("unauthenticated") || lower.contains("sign in")) {
      return ActionableError(
        title = "Authentication required",
        message = "Unable to $operation because your Google account could not be verified. Sign in again and retry.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 4. File / Upload / Permission errors
    if (root is FileNotFoundException || lower.contains("no such file") || lower.contains("could not open")) {
      return ActionableError(
        title = "File could not be opened",
        message = "Unable to $operation because the selected file is missing or inaccessible. Pick the file again and retry.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (root is SecurityException) {
      return ActionableError(
        title = "Permission needed",
        message = "Unable to $operation because Android denied access to the requested resource. Grant permission when prompted and try again.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    if (lower.contains("exceeds") && lower.contains("size") || lower.contains("too large")) {
      return ActionableError(
        title = "File too large",
        message = "The selected file exceeds the maximum supported size. Choose a smaller file and try again.",
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (lower.contains("unsupported") && (lower.contains("format") || lower.contains("font") || lower.contains("file"))) {
      return ActionableError(
        title = "Unsupported file format",
        message = sanitizeMessage(rawMsg, "The selected file format is not supported. Choose a supported file type and try again."),
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (root is IOException) {
      return ActionableError(
        title = "Storage or network error",
        message = "Unable to $operation due to an input/output error. Check available storage and network connectivity, then try again.",
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 5. Validation & explicit domain errors (IllegalArgumentException / IllegalStateException with safe user text)
    if (root is IllegalArgumentException) {
      return ActionableError(
        title = "Check your input",
        message = sanitizeMessage(rawMsg, "One or more entered values are invalid. Review the form fields and try again."),
        canRetry = false,
        affectedSection = affectedSection,
      )
    }

    if (root is IllegalStateException && isSafeUserMessage(rawMsg)) {
      return ActionableError(
        title = "Unable to $operation",
        message = rawMsg.trim(),
        canRetry = true,
        affectedSection = affectedSection,
      )
    }

    // 6. Fallback — never leak stack traces or internal package names
    return ActionableError(
      title = "Unable to $operation",
      message = "An unexpected error occurred while trying to $operation. Your changes were not lost—please try again.",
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
