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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.example.data.model.AppNotification
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalEmptyState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotificationBell(unreadCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  IconButton(onClick = onClick, modifier = modifier.testTag("notification_bell")) {
    BadgedBox(badge = {
      if (unreadCount > 0) Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
    }) {
      Icon(Icons.Default.Notifications, contentDescription = "Notifications, $unreadCount unread")
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPanelSheet(
  notifications: List<AppNotification>,
  onOpen: (AppNotification) -> Unit,
  onMarkAllRead: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val pushEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
  val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Notifications", style = MaterialTheme.typography.headlineSmall)
        if (notifications.any { !it.read }) {
          TextButton(onClick = onMarkAllRead, modifier = Modifier.testTag("mark_all_read")) { Text("Mark all read") }
        }
      }
      if (!pushEnabled) {
        // Phone notifications are off; items still arrive here.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("push_disabled_banner")) {
          Text(
            "Phone notifications are off. You still see every update here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
              Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
            }
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
          }) { Text("Turn on") }
        }
      }
      if (notifications.isEmpty()) {
        MinimalEmptyState(
          icon = Icons.Default.Notifications,
          title = "No notifications yet",
          subtitle = "Approvals, salary and attendance updates appear here.",
        )
      } else {
        LazyColumn(modifier = Modifier.heightIn(max = 560.dp)) {
          items(notifications, key = { it.id }) { n ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen(n) }
                .padding(vertical = 10.dp)
                .semantics { if (!n.read) stateDescription = "Unread" }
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
                Text(
                  listOfNotNull(n.companyName.takeIf { it.isNotBlank() }, n.createdAt?.toDate()?.let { timeFmt.format(it) })
                    .joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            HairlineDivider()
          }
        }
      }
    }
  }
}
