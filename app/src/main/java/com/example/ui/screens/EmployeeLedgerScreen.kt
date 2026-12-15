package com.example.ui.screens

import com.example.ui.components.displayLabel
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.WhatsAppStatus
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
import com.example.ui.components.plainNumber
import com.example.ui.components.signedInr
import com.example.data.model.roundMoney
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

  // Drafts can still change, and a settled deduction is stored as REIMBURSED too (finding B8).
  val totalEarnedNet = empPayroll.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.netPayable }
  val totalReimbursed = empExpenses.filter { it.status == ExpenseStatus.REIMBURSED.name && !it.isDeduction }.sumOf { it.amount }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        title = { Text(employee.name) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.finance_back))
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
                if (employee.isDaily) {
                  stringResource(R.string.finance_ledger_code_daily_wage, employee.employeeCode, formatInr(employee.dailyWage))
                } else {
                  stringResource(R.string.finance_ledger_code_monthly_salary, employee.employeeCode, formatInr(employee.monthlySalary))
                },
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                stringResource(
                  R.string.finance_ledger_joined_effective,
                  formatIsoDateForDisplay(employee.joiningDate),
                  formatIsoDateForDisplay(employee.salaryEffectiveDate ?: employee.joiningDate),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          HairlineDivider()
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LedgerMetric(stringResource(R.string.finance_ledger_net_paid), formatInr(totalEarnedNet))
            LedgerMetric(stringResource(R.string.finance_ledger_advance_due), formatInr(employee.outstandingAdvance))
            LedgerMetric(stringResource(R.string.finance_ledger_reimbursed), formatInr(totalReimbursed), alignment = Alignment.End)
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
          listOf(
            "SALARY" to R.string.finance_ledger_tab_salary,
            "ADVANCES" to R.string.finance_advances,
            "EXPENSES" to R.string.finance_expenses,
            "ATTEND" to R.string.finance_ledger_tab_attendance,
          ).forEach { (key, labelRes) ->
            FilterChip(
              selected = activeTab == key,
              onClick = { activeTab = key },
              label = { Text(stringResource(labelRes), maxLines = 1) },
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
                title = stringResource(R.string.finance_ledger_no_payroll_title),
                subtitle = stringResource(R.string.finance_ledger_no_payroll_subtitle, employee.name),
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
                  stringResource(R.string.finance_ledger_payroll_earned, formatInr(rec.grossEarnings), signedInr(rec.reimbursements)) +
                    (if (rec.expenseDeductions > 0.0) stringResource(R.string.finance_ledger_payroll_expenses_cut, formatInr(rec.expenseDeductions)) else "") +
                    (if (rec.advanceRecovery > 0.0) stringResource(R.string.finance_ledger_payroll_advance_cut, formatInr(rec.advanceRecovery)) else "") +
                    (if (roundMoney(rec.previousPeriodAdjustment) != 0.0) stringResource(R.string.finance_ledger_payroll_correction, signedInr(rec.previousPeriodAdjustment)) else "") +
                    (rec.loanRecovery + rec.epfDeduction + rec.otherDeductions).let { if (it > 0.0) stringResource(R.string.finance_ledger_payroll_other_cut, formatInr(it)) else "" },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(stringResource(R.string.finance_ledger_net_pay), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    formatInr(rec.netPayable),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!rec.paymentDate.isNullOrBlank()) {
                  Text(
                    stringResource(
                      R.string.finance_ledger_paid_via,
                      rec.paymentDate?.let(::formatIsoDateForDisplay).orEmpty(),
                      ledgerPaymentMethodLabel(rec.paymentMethod),
                      ledgerWhatsAppLabel(rec.whatsappStatus),
                    ),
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
              MinimalSectionHeader(stringResource(R.string.finance_ledger_whatsapp_sends))
            }
            items(empWhatsApp, key = { it.id }) { log ->
              MinimalCard(contentPadding = 12.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(log.pdfFileName ?: monthLabel(log.periodKey), style = MaterialTheme.typography.bodyMedium)
                    Text(
                      stringResource(R.string.finance_ledger_whatsapp_attempts, log.whatsappNumber, log.attemptCount),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(text = ledgerWhatsAppLabel(log.status), tone = PillTone.NEUTRAL)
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
                title = stringResource(R.string.finance_ledger_no_advances_title),
                subtitle = stringResource(R.string.finance_ledger_no_advances_subtitle),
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
                    Text(AdvanceTxType.entries.firstOrNull { it.name == tx.type }?.displayLabel() ?: com.example.ui.components.humanizeEnumLabel(tx.type), style = MaterialTheme.typography.titleSmall)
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
                      stringResource(R.string.finance_ledger_balance, formatInr(tx.balanceAfter)),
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
                title = stringResource(R.string.finance_ledger_no_expenses_title),
                subtitle = stringResource(R.string.finance_ledger_no_expenses_subtitle, employee.name),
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
                    Text("${ExpenseCategory.entries.firstOrNull { it.name == exp.category }?.displayLabel() ?: com.example.ui.components.humanizeEnumLabel(exp.category)}: ${exp.description}", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${formatIsoDateForDisplay(exp.transactionDate)} • ${expenseSettlementLine(exp)} • ${expenseStageLabel(exp.status)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    if (exp.isDeduction) signedInr(exp.amount, "−") else formatInr(exp.amount),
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
                title = stringResource(R.string.finance_ledger_no_attendance_title),
                subtitle = stringResource(R.string.finance_ledger_no_attendance_subtitle),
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
                    Text(formatIsoDateForDisplay(att.date), style = MaterialTheme.typography.titleSmall)
                    if (!att.notes.isNullOrBlank()) {
                      Text(att.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!att.checkInTime.isNullOrBlank()) {
                      Text(
                        listOfNotNull(att.checkInTime, att.locationAddress?.takeIf { it.isNotBlank() }).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (att.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name) {
                      StatusPill(text = stringResource(R.string.finance_ledger_waiting), tone = PillTone.WARNING)
                    } else {
                      if (att.approvalStatus == AttendanceApprovalStatus.REJECTED.name) {
                        StatusPill(text = stringResource(R.string.finance_ledger_rejected), tone = PillTone.DANGER)
                      }
                      if (!att.approvedByName.isNullOrBlank()) {
                        Text(
                          stringResource(R.string.finance_ledger_reviewed_by, att.approvedByName),
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    if (att.approvalStatus == AttendanceApprovalStatus.REJECTED.name && !att.rejectionReason.isNullOrBlank()) {
                      Text(
                        stringResource(R.string.finance_rejected_reason, att.rejectionReason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                      )
                    }
                    if (!att.selfieBase64.isNullOrBlank()) {
                      PhotoThumbnail(
                        base64 = att.selfieBase64,
                        uriString = null,
                        contentDescription = stringResource(R.string.finance_ledger_selfie_cd, att.employeeName),
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
                      )
                    }
                    if (att.selfieBase64.isNullOrBlank() && att.selfieDeletedAt != null) {
                      Text(
                        "Attendance selfie auto-deleted after 7-day retention",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  val statusLabel = AttendanceStatus.entries.firstOrNull { it.name == att.status }?.displayLabel() ?: com.example.ui.components.humanizeEnumLabel(att.status)
                  StatusPill(
                    text = if (att.overtimeHours > 0) {
                      stringResource(R.string.finance_ledger_status_with_overtime, statusLabel, plainNumber(att.overtimeHours))
                    } else {
                      statusLabel
                    },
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
private fun ledgerWhatsAppLabel(code: String): String =
  WhatsAppStatus.entries.firstOrNull { it.name == code }?.displayLabel() ?: com.example.ui.components.humanizeEnumLabel(code)

@Composable
internal fun ledgerPaymentMethodLabel(code: String?): String = when (code) {
  null, "" -> stringResource(R.string.finance_payment_method_bank)
  "BANK_TRANSFER" -> stringResource(R.string.finance_payment_method_bank_transfer)
  "UPI" -> stringResource(R.string.finance_payment_method_upi)
  "CASH" -> stringResource(R.string.finance_payment_method_cash)
  "RAZORPAY" -> stringResource(R.string.finance_payment_method_razorpay)
  else -> code.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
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
