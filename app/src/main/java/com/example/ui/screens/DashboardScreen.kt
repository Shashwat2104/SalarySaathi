package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdvanceStatus
import com.example.data.model.EmployeeStatus
import com.example.data.model.ExpenseStatus
import com.example.data.model.PlanTier
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData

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
  onNavigateToPayroll: () -> Unit,
  onOpenReports: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val company = data.selectedCompany
  val clipboardManager = LocalClipboardManager.current
  var showCompanyMenu by remember { mutableStateOf(false) }
  var codeCopied by remember { mutableStateOf(false) }

  if (company == null) {
    LazyColumn(
      modifier = modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Welcome to SalarySaathi", style = MaterialTheme.typography.headlineSmall)
            Text(
              userEmail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
          }
        }
      }
      item {
        ElevatedCard(
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            Image(
              painter = painterResource(id = R.drawable.img_empty_staff_1794677919230),
              contentDescription = "Register your business on SalarySaathi",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            )
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                "Register Your First Company",
                style = MaterialTheme.typography.headlineSmall,
              )
              Text(
                "Set up your business profile, head office branch, and payroll rules in 30 seconds to manage daily-wage & salaried staff without Excel.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = onOpenRegisterCompany,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("register_first_company_button"),
              ) {
                Icon(Icons.Default.AddBusiness, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Register Company")
              }
            }
          }
        }
      }
      item {
        ElevatedCard(
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Join a Company (Staff / Manager)", style = MaterialTheme.typography.titleLarge)
            Text(
              "Already working with a team on SalarySaathi? Enter your company's invite code to send a join request to the Owner.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = onOpenJoinCompany,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("join_company_button"),
            ) {
              Icon(Icons.Default.GroupAdd, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Join a Company")
            }

            if (data.myMemberships.isNotEmpty()) {
              Spacer(Modifier.height(4.dp))
              Text("Pending / Recent Join Requests", style = MaterialTheme.typography.labelLarge)
              data.myMemberships.forEach { mem ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(mem.companyName, style = MaterialTheme.typography.titleSmall)
                      Text(
                        "Code: ${mem.joinCode} • Assigned: ${mem.role}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      mem.status,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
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

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Company Bar
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable { showCompanyMenu = true }
              .padding(vertical = 4.dp, horizontal = 4.dp)
              .testTag("company_switcher"),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.Business,
                  contentDescription = "Switch company",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = company.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${data.branches.size} branch(es) • ${tier.label} Plan (${activeEmployees.size}/${if (tier.maxEmployees == Int.MAX_VALUE) "∞" else tier.maxEmployees})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                  }
                },
              )
            }
            DropdownMenuItem(
              text = { Text("+ Register New Company") },
              onClick = {
                showCompanyMenu = false
                onOpenRegisterCompany()
              },
            )
            DropdownMenuItem(
              text = { Text("Join a Company (With Code)") },
              onClick = {
                showCompanyMenu = false
                onOpenJoinCompany()
              },
            )
            DropdownMenuItem(
              text = { Text("+ Add Branch / Site") },
              onClick = {
                showCompanyMenu = false
                onOpenAddBranch()
              },
            )
          }
        }
        Row {
          IconButton(onClick = onOpenCompanySettings, modifier = Modifier.testTag("company_settings_button")) {
            Icon(Icons.Default.Settings, contentDescription = "Company settings")
          }
          IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
          }
        }
      }
    }

    // Hero Payroll Card
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(
                  MaterialTheme.colorScheme.primary,
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                )
              )
            )
            .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "PAYROLL CYCLE",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.78f),
                )
                Text(
                  text = monthLabel(data.selectedMonthKey),
                  style = MaterialTheme.typography.titleLarge,
                  color = Color.White,
                )
              }
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.16f),
              ) {
                Text(
                  text = currentPeriod?.status ?: "NOT RUN",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }

            Text(
              text = formatInr(totalNetThisMonth),
              style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              HeroStat("Active Staff", "${activeEmployees.size}")
              HeroStat("Daily Wage", "${activeEmployees.count { it.isDaily }}")
              HeroStat("Monthly", "${activeEmployees.count { !it.isDaily }}")
            }

            Button(
              onClick = onNavigateToPayroll,
              shape = RoundedCornerShape(12.dp),
              colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = Color.White,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("hero_run_payroll_button"),
            ) {
              Icon(Icons.Default.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (currentPeriod == null) "Calculate ${monthLabel(data.selectedMonthKey)} Payroll" else "Open Payroll & Payslips")
            }
          }
        }
      }
    }

    // Company Invite Code & Pending Join Requests Banner
    if (company.joinCode.isNotBlank()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "Staff & Manager Invite Code",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = company.joinCode,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
            OutlinedButton(
              onClick = {
                clipboardManager.setText(AnnotatedString(company.joinCode))
                codeCopied = true
              },
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code", modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (codeCopied) "Copied" else "Copy")
            }
          }
        }
      }
    }

    if (data.pendingJoinRequests.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onReviewPendingJoinRequests() }
            .testTag("pending_join_requests_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Default.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "${data.pendingJoinRequests.size} Join Request(s) Pending",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                "Tap to review and assign Manager or Staff role",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }
    }

    // Missing Attendance Alert Banner
    if (missingAttendanceCount > 0 && activeEmployees.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigateToAttendance() },
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Default.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "$missingAttendanceCount staff missing attendance for ${data.selectedAttendanceDate}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
              Text(
                text = "Tap to mark daily or bulk attendance",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }
      }
    }

    // Quick Action Grid
    item {
      Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(8.dp))
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionCard(
            icon = Icons.Default.PersonAdd,
            title = "Add Staff",
            subtitle = "Daily / Monthly",
            onClick = onQuickAddEmployee,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_add_employee"),
          )
          QuickActionCard(
            icon = Icons.Default.EventAvailable,
            title = "Attendance",
            subtitle = "Mark today",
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
          QuickActionCard(
            icon = Icons.Default.AccountBalanceWallet,
            title = "Advances",
            subtitle = formatInr(activeAdvancesTotal) + " due",
            onClick = onNavigateToAdvances,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_advances"),
          )
          QuickActionCard(
            icon = Icons.Default.Receipt,
            title = "Expenses",
            subtitle = "${pendingExpenses.size} pending",
            onClick = onNavigateToAdvances,
            modifier = Modifier
              .weight(1f)
              .testTag("quick_expenses"),
          )
        }
      }
    }

    // Reports & Audit CTA
    item {
      OutlinedButton(
        onClick = onOpenReports,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("open_reports_button"),
      ) {
        Icon(Icons.Default.Assessment, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Reports, EPF Summary & WhatsApp Logs")
      }
    }

    // Recent Audit Trail
    if (data.auditLogs.isNotEmpty()) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text("Recent Financial Audit Trail", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            data.auditLogs.take(5).forEach { log ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                  Text(
                    "${log.entityType} • ${log.action} • ${log.actorEmail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroStat(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.72f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
      color = Color.White,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
private fun QuickActionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(Modifier.width(10.dp))
      Column {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
