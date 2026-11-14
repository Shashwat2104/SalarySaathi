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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.example.data.model.Employee
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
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
    topBar = {
      TopAppBar(
        title = { Text("${employee.name} • Financial Ledger") },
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
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "${employee.employeeCode} • ${if (employee.isDaily) "Daily Wage (${formatInr(employee.dailyWage)}/day)" else "Monthly (${formatInr(employee.monthlySalary)}/mo)"}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              "Joined ${employee.joiningDate} • Effective ${employee.salaryEffectiveDate ?: employee.joiningDate}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              LedgerMetric("Net Paid/Due", formatInr(totalEarnedNet))
              LedgerMetric("Advance Due", formatInr(employee.outstandingAdvance))
              LedgerMetric("Reimbursed", formatInr(totalReimbursed))
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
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
            item { EmptyLedgerText("No payroll records generated for ${employee.name} yet.") }
          } else {
            items(empPayroll, key = { it.id }) { rec ->
              Card(
                onClick = { onOpenPayslip(rec) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(monthLabel(rec.periodKey), style = MaterialTheme.typography.titleMedium)
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                      Text(
                        rec.paymentStatus,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                  Text(
                    "Gross ${formatInr(rec.grossEarnings)}  •  Reimb +${formatInr(rec.reimbursements)}  •  Adv -${formatInr(rec.advanceRecovery)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text("Net Payable", style = MaterialTheme.typography.labelLarge)
                    Text(
                      formatInr(rec.netPayable),
                      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                      color = MaterialTheme.colorScheme.secondary,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  if (!rec.paymentDate.isNullOrBlank()) {
                    Text(
                      "Paid on ${rec.paymentDate} via ${rec.paymentMethod ?: "Bank"} • WhatsApp: ${rec.whatsappStatus}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
          if (empWhatsApp.isNotEmpty()) {
            item {
              Spacer(Modifier.height(6.dp))
              Text("WhatsApp Payslip Delivery History", style = MaterialTheme.typography.titleSmall)
            }
            items(empWhatsApp, key = { it.id }) { log ->
              Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(log.pdfFileName ?: log.periodKey, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      "To ${log.whatsappNumber} • Attempts: ${log.attemptCount}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(log.status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
          }
        }

        "ADVANCES" -> {
          if (empAdvanceTx.isEmpty()) {
            item { EmptyLedgerText("No advances or recovery transactions recorded.") }
          } else {
            items(empAdvanceTx, key = { it.id }) { tx ->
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
                    Text(tx.type.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${tx.date} • ${tx.note ?: ""}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      formatInr(tx.amount),
                      style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    )
                    Text(
                      "Bal: ${formatInr(tx.balanceAfter)}",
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
            item { EmptyLedgerText("No company expenses submitted by ${employee.name}.") }
          } else {
            items(empExpenses, key = { it.id }) { exp ->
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
                    Text("${exp.category}: ${exp.description}", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${exp.transactionDate} • ${exp.status}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    formatInr(exp.amount),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        "ATTEND" -> {
          if (empAttendance.isEmpty()) {
            item { EmptyLedgerText("No attendance records marked yet.") }
          } else {
            items(empAttendance, key = { it.id }) { att ->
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
                  Column {
                    Text(att.date, style = MaterialTheme.typography.titleSmall)
                    if (!att.notes.isNullOrBlank()) {
                      Text(att.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                  Text(
                    "${att.status}${if (att.overtimeHours > 0) " + ${att.overtimeHours}h OT" else ""}",
                    style = MaterialTheme.typography.labelLarge,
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
}

@Composable
private fun LedgerMetric(label: String, value: String) {
  Column {
    Text(
      label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
    )
    Text(
      value,
      style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onPrimaryContainer,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
private fun EmptyLedgerText(message: String) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(20.dp),
    )
  }
}
