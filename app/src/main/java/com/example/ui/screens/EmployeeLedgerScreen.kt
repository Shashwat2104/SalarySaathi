package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Employee
import com.example.data.model.PaymentStatus
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.AttendanceMonthlyCalendarCard
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.expenseSettlementLine
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeLedgerScreen(
  employee: Employee,
  data: CompanyWorkspaceData,
  onBack: () -> Unit,
  onOpenPayslip: (com.example.data.model.PayrollRecord) -> Unit,
) {
  BackHandler(onBack = onBack)

  var activeTab by remember { mutableStateOf("SALARY") }
  var calMonthKey by remember { mutableStateOf(currentMonthKey()) }
  var calSelectedDate by remember { mutableStateOf(currentDateIso()) }

  val empPayroll = remember(data.payrollRecords, employee.id) {
    data.payrollRecords.filter { it.employeeId == employee.id }.sortedByDescending { it.periodKey }
  }
  val empAttendance = remember(data.attendance, employee.id) {
    data.attendance.filter { it.employeeId == employee.id }.sortedByDescending { it.date }
  }
  val empAdvanceTx = remember(data.advanceTransactions, employee.id) {
    data.advanceTransactions.filter { it.employeeId == employee.id }
  }
  val empExpenses = remember(data.expenses, employee.id) {
    data.expenses.filter { it.employeeId == employee.id }
  }
  val empWhatsApp = remember(data.whatsappLogs, employee.id) {
    data.whatsappLogs.filter { it.employeeId == employee.id }
  }

  val totalEarnedNet = empPayroll.sumOf { it.netPayable }
  val totalReimbursed = empExpenses.filter { it.status == "REIMBURSED" }.sumOf { it.amount }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        title = { Text(employee.name) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        MinimalCard(contentPadding = 16.dp) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            InitialsAvatar(name = employee.name)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                "${employee.employeeCode} • ${if (employee.isDaily) "${formatInr(employee.dailyWage)}/day" else "${formatInr(employee.monthlySalary)}/mo"}",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                "Joined ${formatIsoDateForDisplay(employee.joiningDate)} • Effective ${formatIsoDateForDisplay(employee.salaryEffectiveDate ?: employee.joiningDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          HairlineDivider()
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LedgerMetric("Net Earned", formatInr(totalEarnedNet))
            LedgerMetric("Advance Due", formatInr(employee.outstandingAdvance))
            LedgerMetric("Reimbursed", formatInr(totalReimbursed), alignment = Alignment.End)
          }
        }
      }

      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("SALARY" to "Salary", "ADVANCES" to "Advances", "EXPENSES" to "Expenses", "ATTEND" to "Attendance").forEach { (key, label) ->
            FilterChip(
              selected = activeTab == key,
              onClick = { activeTab = key },
              label = { Text(label, maxLines = 1) },
            )
          }
        }
      }

      when (activeTab) {
        "SALARY" -> {
          if (empPayroll.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.Payments,
                title = "No payroll records yet",
                subtitle = "Generated payslips for ${employee.name} will appear here.",
              )
            }
          } else {
            items(empPayroll, key = { it.id }) { rec ->
              MinimalCard(onClick = { onOpenPayslip(rec) }, contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(monthLabel(rec.periodKey), style = MaterialTheme.typography.titleSmall)
                  StatusPill(
                    text = rec.paymentStatus.lowercase().replaceFirstChar { it.uppercase() },
                    tone = when (rec.paymentStatus) {
                      PaymentStatus.PAID.name -> PillTone.SUCCESS
                      PaymentStatus.APPROVED.name -> PillTone.INFO
                      PaymentStatus.REVERSED.name -> PillTone.DANGER
                      else -> PillTone.WARNING
                    },
                  )
                }
                Text(
                  "Gross ${formatInr(rec.grossEarnings)} • Reimb +${formatInr(rec.reimbursements)}" +
                    (if (rec.expenseDeductions > 0.0) " • Exp Ded -${formatInr(rec.expenseDeductions)}" else "") +
                    " • Adv -${formatInr(rec.advanceRecovery)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Net Payable", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    formatInr(rec.netPayable),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!rec.paymentDate.isNullOrBlank()) {
                  Text(
                    "Paid ${rec.paymentDate?.let(::formatIsoDateForDisplay)} via ${rec.paymentMethod ?: "Bank"} • WhatsApp: ${rec.whatsappStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
          if (empWhatsApp.isNotEmpty()) {
            item {
              Spacer(Modifier.height(4.dp))
              MinimalSectionHeader("WhatsApp Delivery History")
            }
            items(empWhatsApp, key = { it.id }) { log ->
              MinimalCard(contentPadding = 12.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(log.pdfFileName ?: log.periodKey, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      "${log.whatsappNumber} • Attempts: ${log.attemptCount}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(text = log.status, tone = PillTone.NEUTRAL)
                }
              }
            }
          }
        }

        "ADVANCES" -> {
          if (empAdvanceTx.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.AccountBalanceWallet,
                title = "No advances recorded",
                subtitle = "Disbursements and payroll recoveries will show up here.",
              )
            }
          } else {
            items(empAdvanceTx, key = { it.id }) { tx ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tx.type.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${formatIsoDateForDisplay(tx.date)}${tx.note?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      formatInr(tx.amount),
                      style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      "Bal ${formatInr(tx.balanceAfter)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        "EXPENSES" -> {
          if (empExpenses.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.Receipt,
                title = "No expense claims",
                subtitle = "Expenses submitted by ${employee.name} will appear here.",
              )
            }
          } else {
            items(empExpenses, key = { it.id }) { exp ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${exp.category}: ${exp.description}", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${formatIsoDateForDisplay(exp.transactionDate)} • ${expenseSettlementLine(exp)} • ${expenseStageLabel(exp.status)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    (if (exp.isDeduction) "-" else "") + formatInr(exp.amount),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        "ATTEND" -> {
          item(key = "ledger_att_calendar") {
            AttendanceMonthlyCalendarCard(
              monthKey = calMonthKey,
              selectedIsoDate = calSelectedDate,
              records = empAttendance,
              totalActiveStaffCount = 1,
              singleEmployeeMode = true,
              onSelectDate = { picked ->
                calSelectedDate = picked
                calMonthKey = picked.take(7)
              },
              onChangeMonth = { newMonth -> calMonthKey = newMonth },
            )
          }
          if (empAttendance.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.EventAvailable,
                title = "No attendance logged",
                subtitle = "Marked attendance days will appear below the calendar.",
              )
            }
          } else {
            items(empAttendance, key = { it.id }) { att ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(att.date, style = MaterialTheme.typography.titleSmall)
                    if (!att.notes.isNullOrBlank()) {
                      Text(att.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (att.selfieBase64.isNullOrBlank() && att.selfieDeletedAt != null) {
                      Text(
                        "Attendance selfie auto-deleted after 7-day retention",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  StatusPill(
                    text = "${att.status.replace("_", " ")}${if (att.overtimeHours > 0) " +${att.overtimeHours}h" else ""}",
                    tone = when (att.status) {
                      "PRESENT" -> PillTone.SUCCESS
                      "ABSENT" -> PillTone.DANGER
                      "HALF_DAY" -> PillTone.INFO
                      else -> PillTone.NEUTRAL
                    },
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
private fun LedgerMetric(
  label: String,
  value: String,
  alignment: Alignment.Horizontal = Alignment.Start,
) {
  Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      value,
      style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = FontWeight.Bold,
    )
  }
}
