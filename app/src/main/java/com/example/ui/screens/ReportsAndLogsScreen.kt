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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RecoveryMode
import com.example.data.model.AdvanceStatus
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.displayLabel
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.shiftCalendarMonth
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.CsvExporter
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
  val payslipMissingMessage = stringResource(R.string.sheets_payslip_missing)

  var selectedReport by rememberSaveable { mutableStateOf("SUMMARY") }
  var monthKey by rememberSaveable { mutableStateOf(data.selectedMonthKey) }
  val periodRecords = remember(data.payrollRecords, monthKey) {
    data.payrollRecords.filter { it.periodKey == monthKey }
  }
  val activeAdvances = remember(data.advances) {
    data.advances.filter { it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0 }
  }
  val hasMonthAttendance = remember(data.attendance, monthKey) {
    data.attendance.any { it.date.take(7) == monthKey && it.approvalStatus != AttendanceApprovalStatus.REJECTED.name }
  }
  val exportFailedMessage = stringResource(R.string.exports_failed)
  val shareCsv: (String, String) -> Unit = { fileName, csv ->
    if (!CsvExporter.share(context, fileName, csv)) scope.launch { snackbarHostState.showSnackbar(exportFailedMessage) }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        title = { Text(stringResource(R.string.sheets_reports_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.sheets_back))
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
            "SUMMARY" to stringResource(R.string.sheets_report_summary),
            "ADVANCES" to stringResource(R.string.sheets_report_advances),
            "WHATSAPP" to stringResource(R.string.sheets_report_whatsapp, data.whatsappLogs.size),
            "AUDIT" to stringResource(R.string.sheets_report_audit, data.auditLogs.size),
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
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = { monthKey = shiftCalendarMonth(monthKey, -1) },
                modifier = Modifier.testTag("reports_prev_month"),
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.sheets_previous_month))
              }
              Text(monthLabel(monthKey), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("reports_month_label"))
              IconButton(
                onClick = { monthKey = shiftCalendarMonth(monthKey, 1) },
                modifier = Modifier.testTag("reports_next_month"),
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.sheets_next_month))
              }
            }
          }
          item {
            ReportCard(stringResource(R.string.sheets_payroll_summary, monthLabel(monthKey))) {
              ReportRow(stringResource(R.string.sheets_staff_paid), "${periodRecords.count { it.paymentStatus == PaymentStatus.PAID.name }}")
              ReportRow(stringResource(R.string.sheets_total_earned), formatInr(periodRecords.sumOf { it.grossEarnings }))
              ReportRow(stringResource(R.string.sheets_reimbursements), formatInr(periodRecords.sumOf { it.reimbursements }))
              ReportRow(stringResource(R.string.sheets_advance_cuts), formatInr(periodRecords.sumOf { it.advanceRecovery }))
              val correction = periodRecords.sumOf { it.previousPeriodAdjustment }
              ReportRow(stringResource(R.string.sheets_correction), (if (correction > 0.0) "+" else "") + formatInr(correction))
              val otherCuts = periodRecords.sumOf { it.expenseDeductions + it.loanRecovery + it.epfDeduction + it.otherDeductions }
              if (otherCuts > 0.0) ReportRow(stringResource(R.string.sheets_other_cuts), formatInr(otherCuts))
              HairlineDivider()
              ReportRow(stringResource(R.string.sheets_net_pay), formatInr(periodRecords.sumOf { it.netPayable }), bold = true)
            }
          }
          item {
            val totalEmployeeEpf = periodRecords.sumOf { it.epfDeduction }
            ReportCard(stringResource(R.string.sheets_epf_report)) {
              ReportRow(stringResource(R.string.sheets_epf_enabled), if (data.selectedCompany?.epfEnabled == true) stringResource(R.string.sheets_epf_yes) else stringResource(R.string.sheets_epf_disabled))
              ReportRow(stringResource(R.string.sheets_staff_share), formatInr(totalEmployeeEpf))
              ReportRow(stringResource(R.string.sheets_your_share), formatInr(totalEmployeeEpf))
              HairlineDivider()
              ReportRow(stringResource(R.string.sheets_total_epf), formatInr(totalEmployeeEpf * 2), bold = true)
            }
          }
          item {
            val approvedExp = data.expenses.filter { it.status == ExpenseStatus.APPROVED.name && !it.isDeduction }
            val waitingExp = data.expenses.filter {
              it.status == ExpenseStatus.PENDING_MANAGER.name || it.status == ExpenseStatus.PENDING_OWNER.name
            }
            ReportCard(stringResource(R.string.sheets_bills_to_repay)) {
              ReportRow(stringResource(R.string.sheets_approved_not_paid, approvedExp.size), formatInr(approvedExp.sumOf { it.amount }), bold = true)
              ReportRow(stringResource(R.string.sheets_waiting_for_approval, waitingExp.size), formatInr(waitingExp.sumOf { it.amount }))
            }
          }
          item {
            ReportCard(stringResource(R.string.exports_title)) {
              Text(
                stringResource(R.string.exports_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              ExportButton(
                label = stringResource(R.string.exports_salary_sheet, monthLabel(monthKey)),
                emptyHint = stringResource(R.string.exports_salary_sheet_empty, monthLabel(monthKey)),
                enabled = periodRecords.isNotEmpty(),
                testTag = "export_salary_sheet",
              ) { shareCsv("Salary_sheet_$monthKey.csv", CsvExporter.salarySheet(periodRecords, data.employees)) }
              ExportButton(
                label = stringResource(R.string.exports_attendance, monthLabel(monthKey)),
                emptyHint = stringResource(R.string.exports_attendance_empty, monthLabel(monthKey)),
                enabled = hasMonthAttendance,
                testTag = "export_attendance",
              ) {
                val staff = CsvExporter.attendanceStaff(data.employees, data.attendance, monthKey)
                shareCsv("Attendance_$monthKey.csv", CsvExporter.monthlyAttendance(staff, data.attendance, monthKey))
              }
              ExportButton(
                label = stringResource(R.string.exports_staff_list),
                emptyHint = stringResource(R.string.exports_staff_list_empty),
                enabled = data.employees.isNotEmpty(),
                testTag = "export_staff_list",
              ) { shareCsv("Staff_list.csv", CsvExporter.staffList(data.employees)) }
            }
          }
        }

        "ADVANCES" -> {
          item {
            ReportCard(stringResource(R.string.sheets_advances_due)) {
              ReportRow(stringResource(R.string.sheets_open_advances), "${activeAdvances.size}")
              ReportRow(stringResource(R.string.sheets_total_due), formatInr(activeAdvances.sumOf { it.remainingBalance }), bold = true)
              ExportButton(
                label = stringResource(R.string.exports_advances),
                emptyHint = stringResource(R.string.exports_advances_empty),
                enabled = data.advances.isNotEmpty(),
                testTag = "export_advances",
              ) { shareCsv("Advances.csv", CsvExporter.advances(data.advances, data.employees)) }
            }
          }
          if (activeAdvances.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.AccountBalanceWallet,
                title = stringResource(R.string.sheets_no_active_advances),
                subtitle = stringResource(R.string.sheets_no_active_advances_hint),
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
                      stringResource(R.string.sheets_disbursed, formatIsoDateForDisplay(adv.disbursementDate), RecoveryMode.entries.firstOrNull { it.name == adv.recoveryMode }?.displayLabel() ?: adv.recoveryMode),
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
                title = stringResource(R.string.sheets_no_whatsapp),
                subtitle = stringResource(R.string.sheets_no_whatsapp_hint),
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
                    Text(stringResource(R.string.sheets_name_with_detail, log.employeeName, monthLabel(log.periodKey)), style = MaterialTheme.typography.titleSmall)
                    Text(
                      stringResource(R.string.sheets_whatsapp_attempts, log.whatsappNumber, log.attemptCount),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusPill(
                    text = when (log.status) {
                      WhatsAppStatus.QUEUED.name -> stringResource(R.string.sheets_opened_in_whatsapp)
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
                        scope.launch { snackbarHostState.showSnackbar(payslipMissingMessage) }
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
                        val number = emp?.whatsappNumber?.takeIf { it.isNotBlank() } ?: rec.whatsappNumber
                        WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(
                          context = context,
                          pdfUri = pdf.contentUri,
                          message = msg,
                          whatsappNumber = number,
                        )
                        // The app cannot know if the user tapped Send, so never log SENT or DELIVERED.
                        onRetryWhatsApp(log.copy(whatsappNumber = number ?: log.whatsappNumber), WhatsAppStatus.QUEUED.name)
                      }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (canRetry) stringResource(R.string.sheets_retry) else stringResource(R.string.sheets_send_again))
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
                title = stringResource(R.string.sheets_no_audit),
                subtitle = stringResource(R.string.sheets_no_audit_hint),
              )
            }
          } else {
            items(data.auditLogs, key = { it.id }) { log ->
              MinimalCard(contentPadding = 14.dp) {
                Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                Text(
                  stringResource(R.string.sheets_dot_triple, humanizeEnumLabel(log.entityType), humanizeEnumLabel(log.action), log.actorEmail),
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

/** A disabled export always says why. */
@Composable
private fun ExportButton(label: String, emptyHint: String, enabled: Boolean, testTag: String, onClick: () -> Unit) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag),
  ) {
    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text(label)
  }
  if (!enabled) {
    Text(emptyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
