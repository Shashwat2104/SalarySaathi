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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RecoveryMode
import com.example.data.model.AdvanceStatus
import com.example.data.model.ExpenseStatus
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsAndLogsScreen(
  data: CompanyWorkspaceData,
  onRetryWhatsApp: (WhatsAppLog, String) -> Unit,
  onBack: () -> Unit,
  snackbarHostState: SnackbarHostState,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var selectedReport by remember { mutableStateOf("SUMMARY") }
  val monthKey = data.selectedMonthKey
  val periodRecords = remember(data.payrollRecords, monthKey) {
    data.payrollRecords.filter { it.periodKey == monthKey }
  }
  val activeAdvances = remember(data.advances) {
    data.advances.filter { it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0 }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        title = { Text("Reports & Logs") },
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
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            "SUMMARY" to "Summary",
            "ADVANCES" to "Advances",
            "WHATSAPP" to "WhatsApp (${data.whatsappLogs.size})",
            "AUDIT" to "Audit (${data.auditLogs.size})",
          ).forEach { (key, label) ->
            FilterChip(
              selected = selectedReport == key,
              onClick = { selectedReport = key },
              label = { Text(label, maxLines = 1) },
            )
          }
        }
      }

      when (selectedReport) {
        "SUMMARY" -> {
          item {
            ReportCard("Payroll Summary • ${monthLabel(monthKey)}") {
              ReportRow("Employees Processed", "${periodRecords.size}")
              ReportRow("Gross Earnings", formatInr(periodRecords.sumOf { it.grossEarnings }))
              ReportRow("Reimbursements", formatInr(periodRecords.sumOf { it.reimbursements }))
              ReportRow("Advance Recoveries", formatInr(periodRecords.sumOf { it.advanceRecovery }))
              HairlineDivider()
              ReportRow("Net Payable", formatInr(periodRecords.sumOf { it.netPayable }), bold = true)
            }
          }
          item {
            val totalEmployeeEpf = periodRecords.sumOf { it.epfDeduction }
            ReportCard("EPF Statutory Report") {
              ReportRow("EPF Enabled", if (data.selectedCompany?.epfEnabled == true) "Yes (12%)" else "Disabled")
              ReportRow("Employee Share", formatInr(totalEmployeeEpf))
              ReportRow("Employer Share (Est.)", formatInr(totalEmployeeEpf))
              HairlineDivider()
              ReportRow("Total EPF Liability", formatInr(totalEmployeeEpf * 2), bold = true)
            }
          }
          item {
            val pendingExp = data.expenses.filter {
              it.status == ExpenseStatus.PENDING_MANAGER.name ||
                it.status == ExpenseStatus.PENDING_OWNER.name ||
                it.status == ExpenseStatus.APPROVED.name
            }
            ReportCard("Outstanding Reimbursements") {
              ReportRow("Open Claims", "${pendingExp.size}")
              ReportRow("Total Unreimbursed", formatInr(pendingExp.sumOf { it.amount }), bold = true)
            }
          }
        }

        "ADVANCES" -> {
          item {
            ReportCard("Outstanding Advances") {
              ReportRow("Active Advances", "${activeAdvances.size}")
              ReportRow("Total Balance", formatInr(activeAdvances.sumOf { it.remainingBalance }), bold = true)
            }
          }
          if (activeAdvances.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.AccountBalanceWallet,
                title = "No active advances",
                subtitle = "All employee salary advances are settled.",
              )
            }
          } else {
            items(activeAdvances, key = { it.id }) { adv ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(adv.employeeName, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Disbursed ${formatIsoDateForDisplay(adv.disbursementDate)} • ${RecoveryMode.entries.firstOrNull { it.name == adv.recoveryMode }?.label ?: adv.recoveryMode}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    formatInr(adv.remainingBalance),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        "WHATSAPP" -> {
          if (data.whatsappLogs.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = "No WhatsApp deliveries",
                subtitle = "Sent payslips and retry statuses will appear here.",
              )
            }
          } else {
            items(data.whatsappLogs, key = { it.id }) { log ->
              val isCurrentMonth = log.periodKey == currentMonthKey()
              val canRetry = log.status == WhatsAppStatus.FAILED.name || log.status == WhatsAppStatus.QUEUED.name
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${log.employeeName} (${monthLabel(log.periodKey)})", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${log.whatsappNumber} • Attempts: ${log.attemptCount}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(
                    text = when (log.status) {
                      WhatsAppStatus.QUEUED.name -> "Opened in WhatsApp"
                      else -> humanizeEnumLabel(log.status)
                    },
                    tone = when (log.status) {
                      WhatsAppStatus.SENT.name, WhatsAppStatus.DELIVERED.name -> PillTone.SUCCESS
                      WhatsAppStatus.FAILED.name -> PillTone.DANGER
                      else -> PillTone.WARNING
                    },
                  )
                }
                if (canRetry || isCurrentMonth) {
                  OutlinedButton(
                    onClick = {
                      val comp = data.selectedCompany
                      val rec = data.payrollRecords.firstOrNull { it.id == log.payrollRecordId }
                      if (comp == null || rec == null) {
                        scope.launch { snackbarHostState.showSnackbar("This payslip record is no longer available, so it cannot be sent.") }
                      } else {
                        val emp = data.employees.firstOrNull { it.id == rec.employeeId }
                        val pdf = PayslipPdfGenerator.generatePayslipPdf(
                          context = context,
                          company = comp,
                          employee = emp,
                          record = rec,
                          advances = data.advances,
                          advanceTransactions = data.advanceTransactions,
                        )
                        val msg = WhatsAppDeliveryHelper.buildPayslipMessage(comp, rec)
                        WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(
                          context = context,
                          pdfUri = pdf.contentUri,
                          message = msg,
                          whatsappNumber = rec.whatsappNumber,
                        )
                        // The app cannot know if the user tapped Send, so never log SENT or DELIVERED.
                        onRetryWhatsApp(log, WhatsAppStatus.QUEUED.name)
                      }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (canRetry) "Retry" else "Send Again")
                  }
                }
              }
            }
          }
        }

        "AUDIT" -> {
          if (data.auditLogs.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.History,
                title = "No audit events",
                subtitle = "Every payroll, staff, and approval action is logged automatically.",
              )
            }
          } else {
            items(data.auditLogs, key = { it.id }) { log ->
              MinimalCard(contentPadding = 14.dp) {
                Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                Text(
                  "${humanizeEnumLabel(log.entityType)} • ${humanizeEnumLabel(log.action)} • ${log.actorEmail}",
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

@Composable
private fun ReportCard(title: String, content: @Composable () -> Unit) {
  MinimalCard(contentPadding = 16.dp) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    content()
  }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
      color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    )
    Text(
      value,
      style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
    )
  }
}
