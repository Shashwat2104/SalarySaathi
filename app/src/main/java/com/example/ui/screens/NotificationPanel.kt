package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.data.model.AppNotification
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalEmptyState
import com.example.ui.viewmodel.UiState
import com.example.utils.ActionableError
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotificationBell(unreadCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  IconButton(onClick = onClick, modifier = modifier.testTag("notification_bell")) {
    BadgedBox(badge = {
      if (unreadCount > 0) Badge {
        Text(if (unreadCount > 99) stringResource(R.string.shell_notifications_badge_overflow) else unreadCount.toString())
      }
    }) {
      Icon(
        Icons.Default.Notifications,
        contentDescription = if (unreadCount > 0) {
          stringResource(R.string.shell_notifications_unread_description, unreadCount)
        } else {
          stringResource(R.string.shell_notifications)
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPanelSheet(
  notifications: List<AppNotification> = emptyList(),
  notificationsState: UiState<List<AppNotification>> = UiState.Success(notifications),
  onRetry: () -> Unit = {},
  onOpen: (AppNotification) -> Unit,
  onMarkAllRead: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var pushEnabled by remember(context) { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
  // The user can change this in phone settings, so check again each time the screen comes back.
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    pushEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
  }
  val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
  var unreadOnly by rememberSaveable { mutableStateOf(false) }

  val resolvedList = when (notificationsState) {
    is UiState.Success -> notificationsState.data
    else -> notifications
  }
  val unreadCount = remember(resolvedList) { resolvedList.count { !it.read } }
  val visibleNotifications = remember(resolvedList, unreadOnly) {
    if (unreadOnly) resolvedList.filter { !it.read } else resolvedList
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          stringResource(R.string.shell_notifications),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.semantics { heading() },
        )
        if (unreadCount > 0) {
          TextButton(
            onClick = onMarkAllRead,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("mark_all_read"),
          ) {
            Text(stringResource(R.string.shell_notifications_mark_all_read))
          }
        }
      }

      if (!pushEnabled) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("push_disabled_banner"),
        ) {
          Text(
            stringResource(R.string.shell_notifications_push_off),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = {
              val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
              } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
              }
              runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(R.string.shell_turn_on))
          }
        }
      }

      when (notificationsState) {
        is UiState.Loading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 36.dp)
              .testTag("notifications_loading"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
              Text(
                stringResource(R.string.shell_notifications_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        is UiState.Error -> {
          ActionableErrorBanner(
            error = ActionableError(
              title = stringResource(R.string.shell_notifications_load_error),
              message = notificationsState.message,
              canRetry = true,
            ),
            onRetry = onRetry,
            modifier = Modifier.testTag("notifications_error_banner"),
          )
        }

        is UiState.Success -> {
          if (resolvedList.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = !unreadOnly,
                onClick = { unreadOnly = false },
                label = { Text(stringResource(R.string.shell_notifications_filter_all, resolvedList.size)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("notifications_filter_all"),
              )
              FilterChip(
                selected = unreadOnly,
                onClick = { unreadOnly = true },
                label = { Text(stringResource(R.string.shell_notifications_filter_unread, unreadCount)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("notifications_filter_unread"),
              )
            }
          }

          if (visibleNotifications.isEmpty()) {
            MinimalEmptyState(
              icon = Icons.Default.Notifications,
              title = if (unreadOnly && resolvedList.isNotEmpty()) {
                stringResource(R.string.shell_notifications_caught_up)
              } else {
                stringResource(R.string.shell_notifications_empty)
              },
              subtitle = if (unreadOnly && resolvedList.isNotEmpty()) {
                stringResource(R.string.shell_notifications_caught_up_subtitle)
              } else {
                stringResource(R.string.shell_notifications_empty_subtitle)
              },
              actionLabel = if (unreadOnly && resolvedList.isNotEmpty()) stringResource(R.string.shell_notifications_show_all) else null,
              onAction = if (unreadOnly && resolvedList.isNotEmpty()) { { unreadOnly = false } } else null,
            )
          } else {
            LazyColumn(modifier = Modifier.heightIn(max = 520.dp)) {
              items(visibleNotifications, key = { it.id }) { n ->
                val readState = stringResource(if (n.read) R.string.shell_notification_state_read else R.string.shell_notification_state_unread)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onOpen(n) }
                    .padding(vertical = 12.dp)
                    .semantics {
                      stateDescription = readState
                    }
                    .testTag("notification_${n.id}"),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Box(
                    modifier = Modifier
                      .padding(top = 6.dp)
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(
                        if (n.read) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.primary
                      )
                      .testTag("notification_unread_dot_${n.id}"),
                  )
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      n.title,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold,
                    )
                    Text(n.body, style = MaterialTheme.typography.bodySmall)
                    val meta = listOfNotNull(
                      n.companyName.takeIf { it.isNotBlank() },
                      n.createdAt?.toDate()?.let { timeFmt.format(it) },
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                      Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
                HairlineDivider()
              }
            }
          }
        }
      }
      Spacer(Modifier.height(4.dp))
    }
  }
}
