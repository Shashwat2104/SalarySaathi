package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.utils.ActionableError

/**
 * Reusable accessible confirmation dialog for destructive or session-ending actions
 * (Sign-Out, Delete, Reset Settings, Reverse Payroll, etc.) with double-execution prevention.
 */
@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String,
  cancelLabel: String = stringResource(R.string.common_cancel),
  affectedItemLabel: String? = null,
  isDestructive: Boolean = true,
  isProcessing: Boolean = false,
  errorMessage: String? = null,
  confirmTestTag: String = "confirm_action_button",
  cancelTestTag: String = "cancel_action_button",
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  // A new error re-enables the buttons so the user can retry or cancel.
  var locallySubmitted by remember(title, message, affectedItemLabel, errorMessage) { mutableStateOf(false) }
  val busy = isProcessing || locallySubmitted

  AlertDialog(
    onDismissRequest = { if (!busy) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Outlined.WarningAmber,
        contentDescription = null,
        tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.testTag("confirm_dialog_title"),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!affectedItemLabel.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = affectedItemLabel,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
        Text(
          text = message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("confirm_dialog_message"),
        )
        if (!errorMessage.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier
              .fillMaxWidth()
              .semantics { liveRegion = LiveRegionMode.Polite },
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (!busy) {
            locallySubmitted = true
            onConfirm()
          }
        },
        enabled = !busy,
        colors = if (isDestructive) {
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          )
        } else {
          ButtonDefaults.buttonColors()
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag(confirmTestTag),
      ) {
        if (busy) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(8.dp))
        }
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(
        onClick = { if (!busy) onDismiss() },
        enabled = !busy,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag(cancelTestTag),
      ) {
        Text(cancelLabel)
      }
    },
  )
}

/**
 * Consistent, accessible inline error surface communicating what failed, why, and next action.
 */
@Composable
fun ActionableErrorBanner(
  error: ActionableError,
  modifier: Modifier = Modifier,
  onRetry: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.errorContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    modifier = modifier
      .fillMaxWidth()
      .semantics { liveRegion = LiveRegionMode.Polite }
      .testTag("actionable_error_banner"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.ErrorOutline,
          contentDescription = stringResource(R.string.common_error),
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = error.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = error.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
        if (onDismiss != null) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("error_dismiss_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.common_dismiss_error),
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
      if (error.canRetry && onRetry != null) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(
            onClick = onRetry,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("error_retry_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.common_try_again), color = MaterialTheme.colorScheme.onErrorContainer)
          }
        }
      }
    }
  }
}

/**
 * Accessible inline supportingText renderer for OutlinedTextField validation messages.
 */
@Composable
fun FieldValidationText(
  errorMessage: String?,
  helperText: String? = null,
  testTagName: String? = null,
) {
  if (!errorMessage.isNullOrBlank()) {
    Text(
      text = errorMessage,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.error,
      modifier = Modifier
        .semantics {
          error(errorMessage)
          liveRegion = LiveRegionMode.Polite
        }
        .let { m -> if (testTagName != null) m.testTag(testTagName) else m },
    )
  } else if (!helperText.isNullOrBlank()) {
    Text(
      text = helperText,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** A [ConfirmActionDialog] that stays open until [onConfirm] reports back, then closes or shows the error. */
@Composable
fun ConfirmAndWaitDialog(
  title: String,
  message: String,
  confirmLabel: String,
  confirmTestTag: String,
  isDestructive: Boolean = true,
  cancelLabel: String = stringResource(R.string.common_cancel),
  onConfirm: ((String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  ConfirmActionDialog(
    title = title,
    message = message,
    confirmLabel = confirmLabel,
    cancelLabel = cancelLabel,
    isDestructive = isDestructive,
    isProcessing = busy,
    errorMessage = error,
    confirmTestTag = confirmTestTag,
    onConfirm = {
      busy = true
      error = null
      onConfirm { err ->
        busy = false
        if (err == null) onDismiss() else error = err
      }
    },
    onDismiss = onDismiss,
  )
}
