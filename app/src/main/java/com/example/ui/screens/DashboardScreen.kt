package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdvanceStatus
import com.example.data.model.EmployeeStatus
import com.example.data.model.PayrollPeriodStatus
import com.example.data.model.UserMembership
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentMonthKey
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.HairlineDivider
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalListRow
import com.example.ui.components.MinimalSectionHeader
import com.example.domain.planStatus
import com.example.ui.components.PillTone
import com.example.data.model.PaymentTransaction
import com.example.domain.isRecentPayment
import com.example.domain.pendingPlanPayment
import com.example.ui.components.PlanPendingCard
import com.example.ui.components.PlanPill
import com.example.ui.components.PlanUsageCard
import com.example.ui.components.StatusPill
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.CompanyWorkspaceData
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
  data: CompanyWorkspaceData,
  userEmail: String,
  onSelectCompany: (String) -> Unit,
  onOpenRegisterCompany: () -> Unit,
  onOpenJoinCompany: () -> Unit,
  onReviewPendingJoinRequests: () -> Unit,
  onQuickAddEmployee: () -> Unit,
  onNavigateToAttendance: () -> Unit,
  onNavigateToAdvances: () -> Unit,
  onNavigateToExpenses: () -> Unit = onNavigateToAdvances,
  onNavigateToPayroll: () -> Unit,
  // Opens the Payroll tab on the given month ("yyyy-MM").
  onOpenPayrollMonth: (String) -> Unit = { onNavigateToPayroll() },
  // Reloads the workspace (used by the "waiting for approval" screen).
  onRefresh: () -> Unit = {},
  // Withdraws the user's own pending join request.
  onCancelJoinRequest: (UserMembership, (String?) -> Unit) -> Unit = { _, done -> done(null) },
  // Bell and profile (Settings) buttons for the top bar.
  notificationBell: @Composable () -> Unit = {},
  onOpenPlans: () -> Unit = {},
  onRecheckPlanPayment: (PaymentTransaction, (String?) -> Unit) -> Unit = { _, done -> done(null) },
  modifier: Modifier = Modifier,
) {
  val company = data.selectedCompany
  var showCompanyMenu by remember { mutableStateOf(false) }

  if (company == null) {
    NoCompanyScreen(
      data = data,
      userEmail = userEmail,
      onOpenRegisterCompany = onOpenRegisterCompany,
      onOpenJoinCompany = onOpenJoinCompany,
      onRefresh = onRefresh,
      onCancelJoinRequest = onCancelJoinRequest,
      notificationBell = notificationBell,
      modifier = modifier,
    )
    return
  }

  val activeEmployees = data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  val plan = planStatus(company, data.employees)
  val todayIso = currentDateIso()
  val todayAttendanceIds = data.attendance.filter { it.date == todayIso }.map { it.employeeId }.toSet()
  val missingAttendanceCount = activeEmployees.count { it.id !in todayAttendanceIds }
  val activeAdvancesTotal = data.advances.filter { it.status == AdvanceStatus.ACTIVE.name }.sumOf { it.remainingBalance }
  val pendingExpenses = data.pendingExpensesForMyReview

  // "Needs your action" counts. Each comes from data the owner already loads.
  val pendingJoinCount = data.pendingJoinRequests.size
  val pendingCheckInCount = data.pendingAttendanceForApproval.size
  val pendingExpenseCount = pendingExpenses.size
  val pendingAdvanceCount = data.pendingAdvancesForOwner.size
  val lastMonthKey = shiftMonth(currentMonthKey(), -1)
  val companyStartMonth = company.createdAt?.toDate()?.let { SimpleDateFormat("yyyy-MM", Locale.US).format(it) }
  // Only remind about last month when the company existed then and has staff to pay.
  val lastMonthPayrollOpen = activeEmployees.isNotEmpty() &&
    companyStartMonth != null && companyStartMonth <= lastMonthKey &&
    data.payrollPeriods.firstOrNull { it.periodKey == lastMonthKey }?.status != PayrollPeriodStatus.PAID.name
  val needsAction = pendingJoinCount > 0 || missingAttendanceCount > 0 || pendingCheckInCount > 0 ||
    pendingExpenseCount > 0 || pendingAdvanceCount > 0 || lastMonthPayrollOpen

  // First-run checklist (J1). The app cannot see if a shared code was sent, so a tap counts as done.
  // shortcut: the tap is remembered for this session only; store it in preferences if owners see the row again.
  val context = LocalContext.current
  var inviteSharedNow by rememberSaveable(company.id) { mutableStateOf(false) }
  val hasStaff = data.employees.isNotEmpty()
  val inviteShared = inviteSharedNow || data.joinRequests.isNotEmpty() || data.employees.any { !it.staffUid.isNullOrBlank() }
  // Any attendance counts, so the card does not come back each morning once setup is done.
  val attendanceMarkedToday = data.attendance.isNotEmpty()
  val checklistDone = hasStaff && inviteShared && attendanceMarkedToday
  val currentPeriod = data.payrollPeriods.firstOrNull { it.periodKey == data.selectedMonthKey }
  val currentRecords = data.payrollRecords.filter { it.periodKey == data.selectedMonthKey }
  val totalNetThisMonth = currentPeriod?.totalNetPayable ?: currentRecords.sumOf { it.netPayable }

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
              .clickable(onClickLabel = stringResource(R.string.home_switch_business), role = Role.Button) { showCompanyMenu = true }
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
                contentDescription = stringResource(R.string.home_switch_company),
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
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                // On the second line, so the badge never shortens the company name.
                PlanPill(tier = plan.tier, onClick = onOpenPlans)
                Text(
                  text = stringResource(
                    R.string.home_staff_and_sites,
                    activeEmployees.size,
                    pluralStringResource(R.plurals.home_sites, data.branches.size, data.branches.size),
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
              }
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
              text = { Text(stringResource(R.string.home_register_new_company)) },
              onClick = {
                showCompanyMenu = false
                onOpenRegisterCompany()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.home_join_company)) },
              onClick = {
                showCompanyMenu = false
                onOpenJoinCompany()
              },
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          notificationBell()
        }
      }
    }

    if (!checklistDone) {
      item {
        FirstRunChecklist(
          hasStaff = hasStaff,
          inviteShared = inviteShared,
          attendanceMarkedToday = attendanceMarkedToday,
          canShare = company.joinCode.isNotBlank(),
          onAddStaff = onQuickAddEmployee,
          onShareCode = {
            inviteSharedNow = true
            shareInviteCode(context, company.name, company.joinCode)
          },
          onMarkAttendance = onNavigateToAttendance,
        )
      }
    }

    if (needsAction) {
      item {
        MinimalSectionHeader(stringResource(R.string.home_needs_your_action))
        Spacer(Modifier.height(Spacing.s))
        MinimalCard(contentPadding = 0.dp, modifier = Modifier.testTag("home_needs_action")) {
          Column {
            val rows = buildList<@Composable () -> Unit> {
              if (pendingJoinCount > 0) add {
                MinimalListRow(
                  icon = Icons.Outlined.GroupAdd,
                  iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                  title = pluralStringResource(R.plurals.home_join_wanting, pendingJoinCount, pendingJoinCount),
                  subtitle = stringResource(R.string.home_join_wanting_subtitle),
                  onClick = onReviewPendingJoinRequests,
                  modifier = Modifier.testTag("pending_join_requests_banner"),
                )
              }
              if (missingAttendanceCount > 0) add {
                MinimalListRow(
                  icon = Icons.Outlined.WarningAmber,
                  iconTint = MaterialTheme.colorScheme.tertiary,
                  title = pluralStringResource(R.plurals.home_unmarked_today, missingAttendanceCount, missingAttendanceCount),
                  subtitle = stringResource(R.string.home_mark_todays_attendance),
                  onClick = onNavigateToAttendance,
                  modifier = Modifier.testTag("home_action_unmarked_today"),
                )
              }
              if (pendingCheckInCount > 0) add {
                MinimalListRow(
                  icon = Icons.Outlined.HowToReg,
                  title = pluralStringResource(R.plurals.home_checkins_waiting, pendingCheckInCount, pendingCheckInCount),
                  subtitle = stringResource(R.string.home_checkins_subtitle),
                  onClick = onNavigateToAttendance,
                  modifier = Modifier.testTag("home_action_checkins"),
                )
              }
              if (pendingExpenseCount > 0) add {
                MinimalListRow(
                  icon = Icons.Outlined.ReceiptLong,
                  title = pluralStringResource(R.plurals.home_expenses_waiting, pendingExpenseCount, pendingExpenseCount),
                  subtitle = stringResource(R.string.home_review_in_finance),
                  onClick = onNavigateToExpenses,
                  modifier = Modifier.testTag("home_action_expenses"),
                )
              }
              if (pendingAdvanceCount > 0) add {
                MinimalListRow(
                  icon = Icons.Outlined.AccountBalanceWallet,
                  title = pluralStringResource(R.plurals.home_advances_waiting, pendingAdvanceCount, pendingAdvanceCount),
                  subtitle = stringResource(R.string.home_review_in_finance),
                  onClick = onNavigateToAdvances,
                  modifier = Modifier.testTag("home_action_advances"),
                )
              }
              if (lastMonthPayrollOpen) add {
                MinimalListRow(
                  icon = Icons.Outlined.CurrencyRupee,
                  title = stringResource(R.string.home_payroll_not_finished, monthLabel(lastMonthKey)),
                  subtitle = stringResource(R.string.home_open_payroll_for, monthLabel(lastMonthKey)),
                  onClick = { onOpenPayrollMonth(lastMonthKey) },
                  modifier = Modifier.testTag("home_action_last_month_payroll"),
                )
              }
            }
            rows.forEachIndexed { i, row ->
              if (i > 0) HairlineDivider(modifier = Modifier.padding(horizontal = Spacing.l))
              row()
            }
          }
        }
      }
    }

    pendingPlanPayment(data.paymentTransactions)?.takeIf { isRecentPayment(it) }?.let { tx ->
      item { PlanPendingCard(onCheckAgain = { done -> onRecheckPlanPayment(tx, done) }) }
    }
    if (data.employeesLoaded) item { PlanUsageCard(plan = plan, onAction = onOpenPlans) }

    // Quick actions: one full-width tile per row so titles fit at 360 dp and 130 % text
    item {
      MinimalSectionHeader(stringResource(R.string.home_quick_actions))
      Spacer(Modifier.height(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickActionTile(
          icon = Icons.Outlined.PersonAdd,
          title = stringResource(R.string.home_add_staff),
          subtitle = stringResource(R.string.home_active_count, activeEmployees.size),
          onClick = onQuickAddEmployee,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_add_employee"),
        )
        QuickActionTile(
          icon = Icons.Outlined.EventAvailable,
          title = stringResource(R.string.home_mark_attendance),
          subtitle = stringResource(R.string.home_calendar_and_overtime),
          onClick = onNavigateToAttendance,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_attendance"),
        )
        QuickActionTile(
          icon = Icons.Outlined.AccountBalanceWallet,
          title = stringResource(R.string.home_give_advance),
          subtitle = formatInr(activeAdvancesTotal),
          onClick = onNavigateToAdvances,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_advances"),
        )
        QuickActionTile(
          icon = Icons.Outlined.ReceiptLong,
          title = stringResource(R.string.home_add_expense),
          subtitle = if (pendingExpenses.isEmpty()) {
            stringResource(R.string.home_all_clear)
          } else {
            stringResource(R.string.home_pending_count, pendingExpenses.size)
          },
          onClick = onNavigateToExpenses,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_expenses"),
        )
      }
    }


    // This month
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
              text = stringResource(
                when (currentPeriod?.status) {
                  "PAID" -> R.string.home_status_paid
                  "APPROVED" -> R.string.home_status_approved
                  "DRAFT" -> R.string.home_status_draft
                  else -> R.string.home_status_not_run
                },
              ),
              tone = when (currentPeriod?.status) {
                "PAID", "APPROVED" -> PillTone.SUCCESS
                "DRAFT" -> PillTone.WARNING
                else -> PillTone.NEUTRAL
              },
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.home_net_pay_this_month),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (currentPeriod == null && currentRecords.isEmpty()) {
              Text(
                text = stringResource(R.string.home_not_calculated_yet),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("hero_net_pay_not_calculated"),
              )
            } else {
              Text(
                text = formatInr(totalNetThisMonth),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            QuietMetric(stringResource(R.string.home_metric_active), "${activeEmployees.size}")
            QuietMetric(stringResource(R.string.home_metric_daily), "${activeEmployees.count { it.isDaily }}")
            QuietMetric(stringResource(R.string.home_monthly), "${activeEmployees.count { !it.isDaily }}")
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
              .heightIn(min = 48.dp)
              .testTag("hero_run_payroll_button"),
          ) {
            Icon(Icons.Outlined.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(if (currentPeriod == null) R.string.home_calculate_payroll else R.string.home_open_payroll_and_payslips))
          }
        }
      }
    }

    // Recent Activity (Compact 3-item feed)
    if (data.auditLogs.isNotEmpty()) {
      item {
        MinimalSectionHeader(title = stringResource(R.string.home_recent_activity))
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
                // Known stored codes use fixed labels, so "WhatsApp" and "Razorpay" keep their case.
                text = stringResource(
                  R.string.home_dot_pair,
                  auditEntityLabel(log.entityType)?.let { stringResource(it) }
                    ?: humanizeEnumLabel(log.entityType).lowercase().replaceFirstChar { it.uppercase() },
                  auditActionLabel(log.action)?.let { stringResource(it) }
                    ?: humanizeEnumLabel(log.action).lowercase(),
                ),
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
          contentDescription = null, // the title Text below already names the action
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(19.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun auditEntityLabel(code: String): Int? = when (code) {
  "ADVANCE" -> R.string.home_entity_advance
  "ATTENDANCE" -> R.string.home_entity_attendance
  "COMPANY" -> R.string.home_entity_company
  "EMPLOYEE" -> R.string.home_entity_employee
  "EXPENSE" -> R.string.home_entity_expense
  "MEMBER" -> R.string.home_entity_member
  "PAYROLL" -> R.string.home_entity_payroll
  "RAZORPAY" -> R.string.home_entity_razorpay
  "WHATSAPP" -> R.string.home_entity_whatsapp
  else -> null
}

private fun auditActionLabel(code: String): Int? = when (code) {
  "ADD_BRANCH" -> R.string.home_action_add_branch
  "ADD_EMPLOYEE" -> R.string.home_action_add_employee
  "ADJUST_PAYROLL" -> R.string.home_action_adjust_payroll
  "APPLY_SELFIE_ATTENDANCE" -> R.string.home_action_apply_selfie_attendance
  "APPROVE_ADVANCE" -> R.string.home_action_approve_advance
  "APPROVE_ATTENDANCE" -> R.string.home_action_approve_attendance
  "APPROVE_EXPENSE" -> R.string.home_action_approve_expense
  "APPROVE_JOIN_REQUEST" -> R.string.home_action_approve_join_request
  "APPROVE_SALARY" -> R.string.home_action_approve_salary
  "ARCHIVE_EMPLOYEE_KEEP_FINANCE" -> R.string.home_action_archive_employee_keep_finance
  "AUTO_SALARY_SLIP" -> R.string.home_action_auto_salary_slip
  "BULK_ATTENDANCE" -> R.string.home_action_bulk_attendance
  "BULK_ATTENDANCE_RANGE" -> R.string.home_action_bulk_attendance_range
  "CORRECT_ATTENDANCE" -> R.string.home_action_correct_attendance
  "CUSTOM_SALARY_SLIP" -> R.string.home_action_custom_salary_slip
  "DELETE_EMPLOYEE_FULL" -> R.string.home_action_delete_employee_full
  "DISBURSE_ADVANCE" -> R.string.home_action_disburse_advance
  "DISPATCH_PAYSLIP" -> R.string.home_action_dispatch_payslip
  "GENERATE_PAYROLL" -> R.string.home_action_generate_payroll
  "MANAGER_APPROVE_EXPENSE" -> R.string.home_action_manager_approve_expense
  "MANAGER_REJECT_EXPENSE" -> R.string.home_action_manager_reject_expense
  "MANUAL_REPAYMENT" -> R.string.home_action_manual_repayment
  "RAZORPAY_PAYMENT_FAILED" -> R.string.home_action_razorpay_payment_failed
  "RAZORPAY_PAYMENT_UNVERIFIED" -> R.string.home_action_razorpay_payment_unverified
  "RAZORPAY_PLAN_UPGRADE" -> R.string.home_action_razorpay_plan_upgrade
  "REAPPLY_SELFIE_ATTENDANCE" -> R.string.home_action_reapply_selfie_attendance
  "RECORD_PAYMENT" -> R.string.home_action_record_payment
  "REGISTER_COMPANY" -> R.string.home_action_register_company
  "REJECT_ADVANCE" -> R.string.home_action_reject_advance
  "REJECT_ATTENDANCE" -> R.string.home_action_reject_attendance
  "REJECT_EXPENSE" -> R.string.home_action_reject_expense
  "REOPEN_SALARY" -> R.string.home_action_reopen_salary
  "REQUEST_ADVANCE" -> R.string.home_action_request_advance
  "RESEND_PAYSLIP" -> R.string.home_action_resend_payslip
  "REVERSE_PAYROLL" -> R.string.home_action_reverse_payroll
  "SALARY_CORRECTION" -> R.string.home_action_salary_correction
  "SALARY_PAYMENT_UNMATCHED" -> R.string.home_action_salary_payment_unmatched
  "SUBMIT_EXPENSE" -> R.string.home_action_submit_expense
  "SWITCH_RAZORPAY_ENV" -> R.string.home_action_switch_razorpay_env
  "UPDATE_BRANDING" -> R.string.home_action_update_branding
  "UPDATE_COMPANY" -> R.string.home_action_update_company
  "UPDATE_EMPLOYEE" -> R.string.home_action_update_employee
  else -> null
}

/** Short setup list for a new owner (J1). Each row shows if the step is done. */
@Composable
private fun FirstRunChecklist(
  hasStaff: Boolean,
  inviteShared: Boolean,
  attendanceMarkedToday: Boolean,
  canShare: Boolean,
  onAddStaff: () -> Unit,
  onShareCode: () -> Unit,
  onMarkAttendance: () -> Unit,
) {
  Column(modifier = Modifier.testTag("first_run_checklist")) {
    MinimalSectionHeader(stringResource(R.string.home_get_started))
    Spacer(Modifier.height(Spacing.s))
    MinimalCard(contentPadding = 0.dp) {
      Column {
        ChecklistRow(stringResource(R.string.home_checklist_add_staff), hasStaff, onAddStaff, "checklist_add_staff")
        HairlineDivider(modifier = Modifier.padding(horizontal = Spacing.l))
        ChecklistRow(
          title = stringResource(R.string.home_checklist_share_code),
          done = inviteShared,
          onClick = onShareCode.takeIf { canShare },
          tag = "checklist_share_code",
          pendingText = stringResource(
            if (canShare) R.string.home_checklist_share_hint else R.string.home_checklist_code_creating,
          ),
        )
        HairlineDivider(modifier = Modifier.padding(horizontal = Spacing.l))
        ChecklistRow(stringResource(R.string.home_mark_todays_attendance), attendanceMarkedToday, onMarkAttendance, "checklist_mark_attendance")
      }
    }
  }
}

@Composable
private fun ChecklistRow(
  title: String,
  done: Boolean,
  onClick: (() -> Unit)?,
  tag: String,
  pendingText: String? = null,
) {
  MinimalListRow(
    icon = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
    iconTint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    title = title,
    subtitle = if (done) stringResource(R.string.home_done) else pendingText ?: stringResource(R.string.home_not_done_yet),
    onClick = onClick,
    modifier = Modifier.testTag(tag),
  )
}

/**
 * First screen for a signed-in user with no company (A1, J2, C13).
 * Join and register have equal weight. A pending request shows a waiting card; a declined one shows what to do next.
 */
@Composable
private fun NoCompanyScreen(
  data: CompanyWorkspaceData,
  userEmail: String,
  onOpenRegisterCompany: () -> Unit,
  onOpenJoinCompany: () -> Unit,
  onRefresh: () -> Unit,
  onCancelJoinRequest: (UserMembership, (String?) -> Unit) -> Unit,
  notificationBell: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pending = data.myMemberships.filter { it.status == "PENDING" }
  var cancelTargetId by rememberSaveable { mutableStateOf<String?>(null) }
  var cancelBusy by remember { mutableStateOf(false) }
  var cancelError by remember { mutableStateOf<String?>(null) }
  pending.firstOrNull { it.id == cancelTargetId }?.let { target ->
    ConfirmActionDialog(
      title = stringResource(R.string.home_cancel_request_title),
      message = stringResource(R.string.home_cancel_request_message, target.companyName),
      confirmLabel = stringResource(R.string.home_cancel_request),
      cancelLabel = stringResource(R.string.home_keep_request),
      isProcessing = cancelBusy,
      errorMessage = cancelError,
      confirmTestTag = "join_waiting_cancel_confirm",
      cancelTestTag = "join_waiting_cancel_dismiss",
      onConfirm = {
        cancelBusy = true
        cancelError = null
        onCancelJoinRequest(target) { error ->
          cancelBusy = false
          cancelError = error
          if (error == null) cancelTargetId = null
        }
      },
      onDismiss = {
        cancelTargetId = null
        cancelError = null
      },
    )
  }
  val closed = data.myMemberships.filter { it.status == "REJECTED" || it.status == "REMOVED" }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.home_welcome), style = MaterialTheme.typography.headlineSmall)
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
        }
      }
    }

    pending.forEach { mem ->
      item(key = "pending_${mem.id}") {
        MinimalCard(contentPadding = Spacing.xl, modifier = Modifier.testTag("join_waiting_card")) {
          Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(R.string.home_waiting_title, mem.companyName), style = MaterialTheme.typography.titleLarge)
          Text(
            stringResource(R.string.home_waiting_body, joinRoleWords(mem.role)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = onRefresh,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("join_waiting_refresh_button"),
          ) {
            Text(stringResource(R.string.home_refresh))
          }
          TextButton(
            onClick = { cancelTargetId = mem.id },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("join_waiting_cancel_button"),
          ) {
            Text(stringResource(R.string.home_cancel_request))
          }
        }
      }
    }

    closed.forEach { mem ->
      item(key = "closed_${mem.id}") {
        MinimalCard(contentPadding = Spacing.xl, modifier = Modifier.testTag("join_declined_card")) {
          Text(
            stringResource(
              if (mem.status == "REJECTED") R.string.home_declined_title else R.string.home_removed_title,
              mem.companyName,
            ),
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            stringResource(R.string.home_declined_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = onOpenJoinCompany,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("join_try_another_code_button"),
          ) {
            Text(stringResource(R.string.home_try_another_code))
          }
        }
      }
    }

    item {
      Text(
        stringResource(if (pending.isEmpty()) R.string.home_how_to_use else R.string.home_other_options),
        style = MaterialTheme.typography.titleMedium,
      )
    }

    item {
      FirstChoiceCard(
        icon = Icons.Outlined.GroupAdd,
        title = stringResource(R.string.home_join_employer_title),
        body = stringResource(R.string.home_join_employer_body),
        buttonText = stringResource(R.string.home_enter_invite_code),
        onClick = onOpenJoinCompany,
        buttonTag = "join_company_button",
      )
    }

    item {
      FirstChoiceCard(
        icon = Icons.Outlined.AddBusiness,
        title = stringResource(R.string.home_register_business),
        body = stringResource(R.string.home_register_business_body),
        buttonText = stringResource(R.string.home_register_business),
        onClick = onOpenRegisterCompany,
        buttonTag = "register_first_company_button",
      )
    }
  }
}

/** Role in plain words for a sentence: "as staff" or "as a manager". */
@Composable
internal fun joinRoleWords(role: String): String =
  stringResource(if (role == WorkspaceRole.MANAGER.name) R.string.home_role_as_manager else R.string.home_role_as_staff)

@Composable
private fun FirstChoiceCard(
  icon: ImageVector,
  title: String,
  body: String,
  buttonText: String,
  onClick: () -> Unit,
  buttonTag: String,
) {
  MinimalCard(contentPadding = Spacing.xl) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
    }
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(Spacing.xxs))
    // Both choices use the same button style, so neither looks like the default (A1).
    OutlinedButton(
      onClick = onClick,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag(buttonTag),
    ) {
      Text(buttonText)
    }
  }
}
