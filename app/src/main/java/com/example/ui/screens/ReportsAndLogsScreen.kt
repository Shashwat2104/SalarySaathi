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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdvanceStatus
import com.example.data.model.ExpenseStatus
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsAndLogsScreen(
  data: CompanyWorkspaceData,
  onRetryWhatsApp: (WhatsAppLog) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var selectedReport by remember { mutableStateOf("SUMMARY") }
  val monthKey = data.selectedMonthKey
  val periodRecords = remember(data.payrollRecords, monthKey) {
    data.payrollRecords.filter { it.periodKey == monthKey }
  }
  val activeAdvances = remember(data.advances) {
    data.advances.filter { it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0 }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Reports & Delivery Logs") },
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
      contentPadding = PaddingValues(16.dp),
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
            "SUMMARY" to "Payroll & EPF",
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
            ReportCard("Monthly Payroll Summary • ${monthLabel(monthKey)}") {
              ReportRow("Employees Processed", "${periodRecords.size}")
              ReportRow("Gross Salary Earnings", formatInr(periodRecords.sumOf { it.grossEarnings }))
              ReportRow("Expense Reimbursements", formatInr(periodRecords.sumOf { it.reimbursements }))
              ReportRow("Advance Recoveries", formatInr(periodRecords.sumOf { it.advanceRecovery }))
              ReportRow("Total Net Payable", formatInr(periodRecords.sumOf { it.netPayable }), bold = true)
            }
          }
          item {
            val totalEmployeeEpf = periodRecords.sumOf { it.epfDeduction }
            ReportCard("EPF Statutory Contribution Report") {
              ReportRow("EPF Enabled", if (data.selectedCompany?.epfEnabled == true) "Yes (12%)" else "Disabled")
              ReportRow("Employee EPF Share", formatInr(totalEmployeeEpf))
              ReportRow("Employer EPF Share (Est.)", formatInr(totalEmployeeEpf))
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
              ReportRow("Pending / Approved Claims", "${pendingExp.size}")
              ReportRow("Total Unreimbursed Amount", formatInr(pendingExp.sumOf { it.amount }), bold = true)
            }
          }
        }

        "ADVANCES" -> {
          item {
            ReportCard("Outstanding Advances Report") {
              ReportRow("Active Advances Count", "${activeAdvances.size}")
              ReportRow("Total Outstanding Balance", formatInr(activeAdvances.sumOf { it.remainingBalance }), bold = true)
            }
          }
          items(activeAdvances, key = { it.id }) { adv ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(adv.employeeName, style = MaterialTheme.typography.titleSmall)
                  Text("Disbursed ${adv.disbursementDate} • ${adv.recoveryMode}", style = MaterialTheme.typography.bodySmall)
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

        "WHATSAPP" -> {
          if (data.whatsappLogs.isEmpty()) {
            item { Text("No WhatsApp payslip deliveries logged yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
          } else {
            items(data.whatsappLogs, key = { it.id }) { log ->
              Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${log.employeeName} (${monthLabel(log.periodKey)})", style = MaterialTheme.typography.titleSmall)
                    Text("${log.whatsappNumber} • ${log.status} • Attempts: ${log.attemptCount}", style = MaterialTheme.typography.bodySmall)
                  }
                  if (log.status == WhatsAppStatus.FAILED.name || log.status == WhatsAppStatus.QUEUED.name) {
                    OutlinedButton(onClick = { onRetryWhatsApp(log) }) {
                      Icon(Icons.Default.Refresh, contentDescription = null)
                      Text("Resend")
                    }
                  }
                }
              }
            }
          }
        }

        "AUDIT" -> {
          if (data.auditLogs.isEmpty()) {
            item { Text("No audit events yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
          } else {
            items(data.auditLogs, key = { it.id }) { log ->
              Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                  Text("${log.entityType} • ${log.action} • ${log.actorEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ReportCard(title: String, content: @Composable () -> Unit) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(2.dp))
      content()
    }
  }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
    Text(
      value,
      style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium).copy(fontFamily = JetBrainsMono),
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
  }
}
