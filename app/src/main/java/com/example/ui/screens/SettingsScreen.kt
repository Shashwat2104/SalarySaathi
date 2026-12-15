package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.domain.planStatus
import com.example.ui.components.PlanPill
import com.example.ui.components.planDetail
import com.example.ui.components.planTitle
import com.example.data.model.Branch
import com.example.data.model.WorkspaceRole
import com.example.notifications.markNotificationPermissionAsked
import com.example.notifications.notificationPermissionAsked
import com.example.ui.components.displayLabel
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalListRow
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.CompanyWorkspaceData
import kotlinx.coroutines.delay

/**
 * One place for account, company and app settings (issue 15, phase 4 section 2.2).
 * Each row only opens a sheet or flow that already exists.
 */
@Composable
fun SettingsScreen(
  data: CompanyWorkspaceData,
  userName: String,
  userEmail: String,
  onBack: () -> Unit,
  onSelectCompany: (String) -> Unit,
  onOpenJoinCompany: () -> Unit,
  onOpenRegisterCompany: () -> Unit,
  onSignOut: () -> Unit,
  onEditCompany: () -> Unit,
  onAddBranch: () -> Unit,
  onOpenBranding: () -> Unit,
  onOpenBilling: () -> Unit,
  onOpenAppearance: () -> Unit,
  onShowGuide: () -> Unit,
  onEditBranch: (Branch) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val company = data.selectedCompany
  val isOwner = company != null && data.myRole == WorkspaceRole.OWNER

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs, vertical = Spacing.xs),
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.shell_back))
      }
      Text(
        stringResource(R.string.shell_settings_title),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() },
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("settings_list"),
      contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.s),
      verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
      if (isOwner && company != null && data.employeesLoaded) {
        item {
          val plan = planStatus(company, data.employees)
          SettingsGroup(stringResource(R.string.shell_settings_plan_billing)) {
            MinimalListRow(
              icon = if (plan.isPaid) Icons.Default.Star else Icons.Outlined.CreditCard,
              title = planTitle(plan),
              subtitle = planDetail(plan),
              subtitleMaxLines = Int.MAX_VALUE,
              onClick = onOpenBilling,
              modifier = Modifier.testTag("razorpay_billing_card"),
            )
          }
        }
      }

      item {
        SettingsGroup(stringResource(R.string.shell_settings_account)) {
          val yourAccount = stringResource(R.string.shell_settings_your_account)
          MinimalListRow(
            icon = Icons.Outlined.AccountCircle,
            title = userName.ifBlank { yourAccount },
            subtitle = if (company != null) stringResource(R.string.shell_settings_account_subtitle, userEmail, data.myRole.displayLabel()) else userEmail,
            trailing = if (isOwner && company != null) {
              { PlanPill(tier = planStatus(company, data.employees).tier, onClick = onOpenBilling) }
            } else {
              null
            },
          )
          RowDivider()
          // Keeps the old Home tag for existing UI tests and tools.
          Box(Modifier.testTag("sign_out_button")) {
            MinimalListRow(
              icon = Icons.AutoMirrored.Filled.Logout,
              title = stringResource(R.string.shell_sign_out),
              subtitle = stringResource(R.string.shell_settings_sign_out_subtitle),
              onClick = onSignOut,
              modifier = Modifier.testTag("settings_sign_out_button"),
            )
          }
        }
      }

      item {
        SettingsGroup(stringResource(R.string.shell_settings_company)) {
          if (data.companies.isEmpty()) {
            MinimalListRow(
              icon = Icons.Outlined.Business,
              title = stringResource(R.string.shell_settings_no_company),
              subtitle = stringResource(R.string.shell_settings_no_company_subtitle),
            )
            RowDivider()
          }
          data.companies.forEach { comp ->
            val isCurrent = comp.id == company?.id
            MinimalListRow(
              icon = Icons.Outlined.Business,
              title = comp.name,
              subtitle = if (isCurrent) stringResource(R.string.shell_settings_current_company) else stringResource(R.string.shell_settings_switch_company),
              onClick = if (isCurrent) null else ({ onSelectCompany(comp.id) }),
              trailing = if (isCurrent) {
                { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
              } else {
                null
              },
              modifier = Modifier.testTag("settings_company_${comp.id}"),
            )
            RowDivider()
          }
          MinimalListRow(
            icon = Icons.Outlined.GroupAdd,
            title = stringResource(R.string.shell_settings_join_company),
            subtitle = stringResource(R.string.shell_settings_join_company_subtitle),
            onClick = onOpenJoinCompany,
            modifier = Modifier.testTag("settings_join_company"),
          )
          RowDivider()
          MinimalListRow(
            icon = Icons.Outlined.AddBusiness,
            title = stringResource(R.string.shell_settings_register_company),
            subtitle = stringResource(R.string.shell_settings_register_company_subtitle),
            onClick = onOpenRegisterCompany,
            modifier = Modifier.testTag("settings_register_company"),
          )
        }
      }

      if (isOwner && company != null) {
        item {
          SettingsGroup(stringResource(R.string.shell_settings_company_setup)) {
            // Keeps the old Home tag for existing UI tests and tools.
            Box(Modifier.testTag("company_settings_button")) {
              MinimalListRow(
                icon = Icons.Outlined.Edit,
                title = stringResource(R.string.shell_settings_edit_company),
                subtitle = stringResource(R.string.shell_settings_edit_company_subtitle),
                onClick = onEditCompany,
                modifier = Modifier.testTag("settings_edit_company"),
              )
            }
            RowDivider()
            if (company.joinCode.isNotBlank()) {
              InviteCodeRow(companyName = company.name, joinCode = company.joinCode)
              RowDivider()
            }
            MinimalListRow(
              icon = Icons.Outlined.Draw,
              title = stringResource(R.string.shell_settings_branding),
              subtitle = stringResource(R.string.shell_settings_branding_subtitle),
              onClick = onOpenBranding,
              modifier = Modifier.testTag("open_branding_row"),
            )
          }
        }

        item {
          SettingsGroup(stringResource(R.string.shell_settings_branches)) {
            val unnamedBranch = stringResource(R.string.shell_settings_unnamed_branch)
            val headOffice = stringResource(R.string.shell_settings_head_office)
            data.branches.forEach { branch ->
              MinimalListRow(
                icon = Icons.Outlined.LocationOn,
                title = branch.name.ifBlank { unnamedBranch },
                subtitle = listOfNotNull(
                  headOffice.takeIf { branch.isHeadOffice },
                  branch.address?.takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { null },
                onClick = { onEditBranch(branch) },
                modifier = Modifier.testTag("settings_branch_${branch.id}"),
              )
              RowDivider()
            }
            MinimalListRow(
              icon = Icons.Outlined.AddLocationAlt,
              title = stringResource(R.string.shell_branch_add),
              subtitle = stringResource(R.string.shell_settings_add_branch_subtitle),
              onClick = onAddBranch,
              modifier = Modifier.testTag("settings_add_branch"),
            )
          }
        }
      }

      item {
        SettingsGroup(stringResource(R.string.shell_settings_appearance_help)) {
          // Keeps the old Home tag for existing UI tests and tools.
          Box(Modifier.testTag("appearance_settings_button")) {
            MinimalListRow(
              icon = Icons.Outlined.Palette,
              title = stringResource(R.string.shell_settings_appearance_row),
              onClick = onOpenAppearance,
              modifier = Modifier.testTag("open_appearance_row"),
            )
          }
          // The guide is about company tasks, so it shows only after you join or register a company.
          if (data.selectedCompany != null) {
            RowDivider()
            MinimalListRow(
              icon = Icons.Outlined.HelpOutline,
              title = stringResource(R.string.shell_settings_show_guide),
              subtitle = stringResource(R.string.shell_settings_show_guide_subtitle),
              onClick = onShowGuide,
              modifier = Modifier.testTag("settings_show_guide"),
            )
          }
        }
      }

      item {
        SettingsGroup(stringResource(R.string.shell_notifications)) {
          NotificationPermissionRow()
        }
      }

      item { Spacer(Modifier.size(Spacing.s)) }
    }
  }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    MinimalSectionHeader(title)
    MinimalCard(contentPadding = 0.dp) {
      Column { content() }
    }
  }
}

@Composable
private fun RowDivider() = HairlineDivider(modifier = Modifier.padding(horizontal = Spacing.l))

@Composable
private fun InviteCodeRow(companyName: String, joinCode: String) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  var codeCopied by remember { mutableStateOf(false) }
  LaunchedEffect(codeCopied) {
    if (codeCopied) {
      delay(2_500L)
      codeCopied = false
    }
  }
  // Buttons sit on their own line so the title and code keep the full width at large text sizes.
  Column {
    MinimalListRow(
      icon = Icons.Outlined.Key,
      title = stringResource(R.string.shell_settings_invite_code),
      subtitle = joinCode,
      modifier = Modifier.testTag("settings_invite_code"),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.s),
      modifier = Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s),
    ) {
      TextButton(
        onClick = {
          clipboardManager.setText(AnnotatedString(joinCode))
          codeCopied = true
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("copy_invite_code_button"),
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(if (codeCopied) stringResource(R.string.shell_settings_copied) else stringResource(R.string.shell_settings_copy))
      }
      TextButton(
        onClick = { shareInviteCode(context, companyName, joinCode) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("share_invite_code_button"),
      ) {
        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(stringResource(R.string.shell_settings_share))
      }
    }
  }
}

/** Opens the system share sheet with the team invite code. Used by Settings and the Home checklist. */
internal fun shareInviteCode(context: Context, companyName: String, joinCode: String) {
  val shareIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_TEXT, context.getString(R.string.shell_invite_share_text, companyName, joinCode))
  }
  runCatching { context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.shell_invite_share_chooser))) }
}

/**
 * Shows if phone alerts are on, with a button to turn them on.
 * On Android 13+ the button asks for the permission. When the system will not ask again,
 * or alerts are off in the phone settings, it opens the app notification settings.
 */
@Composable
fun NotificationPermissionRow(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  fun alertsOn() = NotificationManagerCompat.from(context).areNotificationsEnabled()
  // After an earlier request, no rationale means the system will not show the prompt again.
  fun systemWillNotAsk(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !context.notificationPermissionAsked()) return false
    val activity = context.findActivity() ?: return false
    return !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
  }
  var enabled by remember { mutableStateOf(alertsOn()) }
  var blocked by remember { mutableStateOf(systemWillNotAsk()) }
  // The user can change this in phone settings, so check again each time the screen comes back.
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    enabled = alertsOn()
    blocked = systemWillNotAsk()
  }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    enabled = alertsOn()
    blocked = systemWillNotAsk()
  }
  val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !blocked &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

  MinimalListRow(
    icon = if (enabled) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
    title = if (enabled) stringResource(R.string.shell_alerts_on) else stringResource(R.string.shell_alerts_off),
    subtitle = if (enabled) stringResource(R.string.shell_alerts_on_subtitle) else stringResource(R.string.shell_alerts_off_subtitle),
    modifier = modifier.testTag("settings_notifications_row"),
    trailing = if (enabled) {
      null
    } else {
      {
        TextButton(
          onClick = {
            if (canAsk) {
              context.markNotificationPermissionAsked()
              launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              openNotificationSettings(context)
            }
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("settings_notifications_turn_on"),
        ) {
          Text(if (canAsk) stringResource(R.string.shell_turn_on) else stringResource(R.string.shell_alerts_open_settings))
        }
      }
    },
  )
}

private fun openNotificationSettings(context: Context) {
  val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
  } else {
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
  }
  runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
