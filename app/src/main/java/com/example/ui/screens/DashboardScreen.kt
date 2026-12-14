package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdvanceStatus
import com.example.data.model.EmployeeStatus
import com.example.data.model.ExpenseStatus
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalListRow
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
  data: CompanyWorkspaceData,
  userEmail: String,
  onSelectCompany: (String) -> Unit,
  onOpenRegisterCompany: () -> Unit,
  onOpenJoinCompany: () -> Unit,
  onReviewPendingJoinRequests: () -> Unit,
  onOpenCompanySettings: () -> Unit,
  onOpenAddBranch: () -> Unit,
  onQuickAddEmployee: () -> Unit,
  onNavigateToAttendance: () -> Unit,
  onNavigateToAdvances: () -> Unit,
  onNavigateToExpenses: () -> Unit = onNavigateToAdvances,
  onNavigateToPayroll: () -> Unit,
  onOpenReports: () -> Unit,
  onOpenRazorpayBilling: () -> Unit = {},
  onOpenAppearanceSettings: () -> Unit = {},
  onOpenBranding: () -> Unit = {},
  onSignOut: () -> Unit,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val company = data.selectedCompany
  val clipboardManager = LocalClipboardManager.current
  var showCompanyMenu by remember { mutableStateOf(false) }
  var codeCopied by remember { mutableStateOf(false) }
  LaunchedEffect(codeCopied) {
    if (codeCopied) {
      delay(2_500L)
      codeCopied = false
    }
  }

  if (company == null) {
    LazyColumn(
      modifier = modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Welcome", style = MaterialTheme.typography.headlineSmall)
            Text(
              userEmail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            notificationBell()
            IconButton(
              onClick = onOpenAppearanceSettings,
              modifier = Modifier.testTag("appearance_settings_button"),
            ) {
              Icon(Icons.Outlined.Palette, contentDescription = "Appearance and help settings")
            }
            IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
              Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
            }
          }
        }
      }

      item {
        MinimalCard(contentPadding = 20.dp) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              Icons.Outlined.AddBusiness,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          Text("Create your company", style = MaterialTheme.typography.titleLarge)
          Text(
            "Set up your business in 30 seconds to manage staff, daily attendance, and monthly salaries.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(2.dp))
          Button(
            onClick = onOpenRegisterCompany,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("register_first_company_button"),
          ) {
            Text("Register Company")
          }
        }
      }

      item {
        MinimalCard(contentPadding = 20.dp) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              Icons.Outlined.GroupAdd,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text("Join as Staff or Manager", style = MaterialTheme.typography.titleLarge)
          Text(
            "Have an invite code from your employer? Send a join request and start marking attendance.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(2.dp))
          OutlinedButton(
            onClick = onOpenJoinCompany,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("join_company_button"),
          ) {
            Text("Enter Invite Code")
          }

          if (data.myMemberships.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            HairlineDivider()
            Spacer(Modifier.height(4.dp))
            Text(
              "Your Join Requests",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            data.myMemberships.forEach { mem ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(mem.companyName, style = MaterialTheme.typography.titleSmall)
                  Text(
                    "${mem.joinCode} • ${mem.role}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPill(
                  text = mem.status.lowercase().replaceFirstChar { it.uppercase() },
                  tone = when (mem.status) {
                    "APPROVED" -> PillTone.SUCCESS
                    "REJECTED" -> PillTone.DANGER
                    else -> PillTone.WARNING
                  },
                )
              }
            }
          }
        }
      }
    }
    return
  }

  val activeEmployees = data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  val todayAttendanceIds = data.attendance.filter { it.date == data.selectedAttendanceDate }.map { it.employeeId }.toSet()
  val missingAttendanceCount = activeEmployees.count { it.id !in todayAttendanceIds }
  val activeAdvancesTotal = data.advances.filter { it.status == AdvanceStatus.ACTIVE.name }.sumOf { it.remainingBalance }
  val pendingExpenses = data.expenses.filter {
    it.status == ExpenseStatus.PENDING_MANAGER.name || it.status == ExpenseStatus.PENDING_OWNER.name
  }
  val currentPeriod = data.payrollPeriods.firstOrNull { it.periodKey == data.selectedMonthKey }
  val currentRecords = data.payrollRecords.filter { it.periodKey == data.selectedMonthKey }
  val totalNetThisMonth = currentPeriod?.totalNetPayable ?: currentRecords.sumOf { it.netPayable }
  val tier = PlanTier.entries.firstOrNull { it.name == company.planTier } ?: PlanTier.FREE
  val rzpEnv = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
    ?: RazorpayEnvironment.TEST

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Clean Minimal Top Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable { showCompanyMenu = true }
              .padding(vertical = 4.dp, horizontal = 2.dp)
              .testTag("company_switcher"),
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Outlined.Business,
                contentDescription = "Switch company",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
              )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = company.name,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                  Icons.Default.KeyboardArrowDown,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text = "${activeEmployees.size} staff • ${data.branches.size} site(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
          }

          DropdownMenu(
            expanded = showCompanyMenu,
            onDismissRequest = { showCompanyMenu = false },
          ) {
            data.companies.forEach { comp ->
              DropdownMenuItem(
                text = { Text(comp.name) },
                onClick = {
                  onSelectCompany(comp.id)
                  showCompanyMenu = false
                },
                leadingIcon = {
                  if (comp.id == company.id) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                  }
                },
              )
            }
            HairlineDivider()
            DropdownMenuItem(
              text = { Text("Register New Company") },
              onClick = {
                showCompanyMenu = false
                onOpenRegisterCompany()
              },
            )
            DropdownMenuItem(
              text = { Text("Join a Company") },
              onClick = {
                showCompanyMenu = false
                onOpenJoinCompany()
              },
            )
            DropdownMenuItem(
              text = { Text("Add Branch / Site") },
              onClick = {
                showCompanyMenu = false
                onOpenAddBranch()
              },
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          notificationBell()
          IconButton(
            onClick = onOpenAppearanceSettings,
            modifier = Modifier.testTag("appearance_settings_button"),
          ) {
            Icon(Icons.Outlined.Palette, contentDescription = "Appearance and help settings")
          }
          IconButton(onClick = onOpenCompanySettings, modifier = Modifier.testTag("company_settings_button")) {
            Icon(Icons.Outlined.Settings, contentDescription = "Company settings")
          }
          IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
          }
        }
      }
    }

    // Calm Primary Payroll Summary Card
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = monthLabel(data.selectedMonthKey),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusPill(
              text = when (currentPeriod?.status) {
                "PAID" -> "Paid"
                "APPROVED" -> "Approved"
                "DRAFT" -> "Draft"
                else -> "Not Run"
              },
              tone = when (currentPeriod?.status) {
                "PAID", "APPROVED" -> PillTone.SUCCESS
                "DRAFT" -> PillTone.INFO
                else -> PillTone.NEUTRAL
              },
            )
          }

          Text(
            text = formatInr(totalNetThisMonth),
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            QuietMetric("Active", "${activeEmployees.size}")
            QuietMetric("Daily", "${activeEmployees.count { it.isDaily }}")
            QuietMetric("Monthly", "${activeEmployees.count { !it.isDaily }}")
          }

          Button(
            onClick = onNavigateToPayroll,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("hero_run_payroll_button"),
          ) {
            Icon(Icons.Outlined.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (currentPeriod == null) "Calculate Payroll" else "Open Payroll & Payslips")
          }
        }
      }
    }

    // Quiet Attention Strip (Join requests / Unmarked attendance)
    if (data.pendingJoinRequests.isNotEmpty() || (missingAttendanceCount > 0 && activeEmployees.isNotEmpty())) {
      item {
        MinimalCard(contentPadding = 0.dp) {
          Column {
            if (data.pendingJoinRequests.isNotEmpty()) {
              MinimalListRow(
                icon = Icons.Outlined.GroupAdd,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "${data.pendingJoinRequests.size} join request(s) waiting",
                subtitle = "Tap to approve and assign role",
                onClick = onReviewPendingJoinRequests,
                modifier = Modifier.testTag("pending_join_requests_banner"),
              )
              if (missingAttendanceCount > 0 && activeEmployees.isNotEmpty()) {
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
              }
            }
            if (missingAttendanceCount > 0 && activeEmployees.isNotEmpty()) {
              MinimalListRow(
                icon = Icons.Outlined.WarningAmber,
                iconTint = MaterialTheme.colorScheme.tertiary,
                title = "$missingAttendanceCount staff unmarked today",
                subtitle = "Tap to mark daily attendance",
                onClick = onNavigateToAttendance,
              )
            }
          }
        }
      }
    }

    // Clean 2x2 Quick Actions
    item {
      MinimalSectionHeader("Quick Actions")
      Spacer(Modifier.height(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            icon = Icons.Outlined.PersonAdd,
            title = "Add Staff",
            subtitle = "${activeEmployees.size} active",
            onClick = onQuickAddEmployee,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_add_employee"),
          )
          QuickActionTile(
            icon = Icons.Outlined.EventAvailable,
            title = "Attendance",
            subtitle = "Calendar & OT",
            onClick = onNavigateToAttendance,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_attendance"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = "Advances",
            subtitle = formatInr(activeAdvancesTotal),
            onClick = onNavigateToAdvances,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_advances"),
          )
          QuickActionTile(
            icon = Icons.Outlined.ReceiptLong,
            title = "Expenses",
            subtitle = if (pendingExpenses.isEmpty()) "All clear" else "${pendingExpenses.size} pending",
            onClick = onNavigateToExpenses,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_expenses"),
          )
        }
      }
    }

    // Unified Workspace & Tools Grouped List (Invite Code, Razorpay Plan, Reports)
    item {
      MinimalSectionHeader("Workspace & Billing")
      Spacer(Modifier.height(10.dp))
      MinimalCard(contentPadding = 0.dp) {
        Column {
          if (company.joinCode.isNotBlank()) {
            MinimalListRow(
              icon = Icons.Outlined.Key,
              title = "Team Invite Code",
              subtitle = company.joinCode,
              trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  TextButton(
                    onClick = {
                      clipboardManager.setText(AnnotatedString(company.joinCode))
                      codeCopied = true
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (codeCopied) "Copied" else "Copy")
                  }
                  IconButton(
                    onClick = {
                      val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                          Intent.EXTRA_TEXT,
                          "Join ${company.name} on SalarySaathi using invite code: ${company.joinCode}",
                        )
                      }
                      runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share invite code"))
                      }
                    },
                    modifier = Modifier.testTag("share_invite_code_button"),
                  ) {
                    Icon(Icons.Default.Share, contentDescription = "Share invite code", modifier = Modifier.size(18.dp))
                  }
                }
              },
            )
            HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
          }

          MinimalListRow(
            icon = Icons.Outlined.CreditCard,
            title = "${tier.label} Plan & Razorpay",
            subtitle = "Manage plan or switch Test / Live",
            trailing = {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                  text = if (rzpEnv == RazorpayEnvironment.TEST) "Test" else "Live",
                  tone = if (rzpEnv == RazorpayEnvironment.TEST) PillTone.WARNING else PillTone.SUCCESS,
                )
                Icon(
                  Icons.Default.ChevronRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            onClick = onOpenRazorpayBilling,
            modifier = Modifier.testTag("razorpay_billing_card"),
          )
          HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))

          MinimalListRow(
            icon = Icons.Outlined.Assessment,
            title = "Reports & Delivery Logs",
            subtitle = "EPF summary, WhatsApp & audit trail",
            onClick = onOpenReports,
            modifier = Modifier.testTag("open_reports_button"),
          )
          HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
          MinimalListRow(
            icon = Icons.Outlined.Palette,
            title = "Appearance, Fonts & Guide",
            subtitle = "Themes, custom fonts, text size & tour",
            onClick = onOpenAppearanceSettings,
            modifier = Modifier.testTag("open_appearance_row"),
          )
          HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
          MinimalListRow(
            icon = Icons.Outlined.Draw,
            title = "Salary Statement Branding",
            subtitle = "Company logo, header and footer",
            onClick = onOpenBranding,
            modifier = Modifier.testTag("open_branding_row"),
          )
        }
      }
    }

    // Recent Activity (Compact 3-item feed)
    if (data.auditLogs.isNotEmpty()) {
      item {
        MinimalSectionHeader(
          title = "Recent Activity",
          actionLabel = "View all",
          onActionClick = onOpenReports,
        )
        Spacer(Modifier.height(8.dp))
        MinimalCard(contentPadding = 14.dp) {
          data.auditLogs.take(3).forEachIndexed { idx, log ->
            if (idx > 0) HairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = log.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${humanizeEnumLabel(log.entityType)} • ${humanizeEnumLabel(log.action)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(8.dp)) }
  }
}

@Composable
private fun QuietMetric(label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
private fun QuickActionTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.heightIn(min = 76.dp),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(19.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
