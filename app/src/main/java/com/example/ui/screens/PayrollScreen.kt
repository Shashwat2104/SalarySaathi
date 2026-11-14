package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollPeriodStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.WhatsAppStatus
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.domain.PayrollAdjustments
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PayrollScreen(
  data: CompanyWorkspaceData,
  onSelectMonth: (String) -> Unit,
  onGeneratePayroll: () -> Unit,
  onApplyAdjustment: (PayrollRecord, PayrollAdjustments) -> Unit,
  onApprovePayroll: () -> Unit,
  onMarkPaid: (PayrollRecord, String) -> Unit,
  onReverseRecord: (PayrollRecord, String) -> Unit,
  onLogPayslipDispatch: (PayrollRecord, String, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val company = data.selectedCompany
  val monthKey = data.selectedMonthKey
  val period = data.payrollPeriods.firstOrNull { it.periodKey == monthKey }
  val periodRecords = remember(data.payrollRecords, monthKey) {
    data.payrollRecords.filter { it.periodKey == monthKey }
  }
  val activeStaff = remember(data.employees) {
    data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  }
  val monthAttendanceEmployeeIds = remember(data.attendance, monthKey) {
    data.attendance.filter { it.monthKey == monthKey }.map { it.employeeId }.toSet()
  }
  val missingAttendanceStaff = activeStaff.filter { it.id !in monthAttendanceEmployeeIds }

  var adjustmentTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var payslipPreviewTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var paymentTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var reverseTarget by remember { mutableStateOf<PayrollRecord?>(null) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(12.dp))
    Text("Payroll & Payslips", style = MaterialTheme.typography.headlineSmall)

    // Period Switcher
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, -1)) }) {
        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
      }
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = "${monthLabel(monthKey)} (${period?.status ?: "NEW"})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
      IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, 1)) }) {
        Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
      }
    }

    if (missingAttendanceStaff.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.WarningAmber, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            "${missingAttendanceStaff.size} active staff have no attendance entries for ${monthLabel(monthKey)}.",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
      Spacer(Modifier.height(8.dp))
    }

    // Period Action Buttons
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val isLocked = period?.status == PayrollPeriodStatus.APPROVED.name || period?.status == PayrollPeriodStatus.PAID.name
      Button(
        onClick = onGeneratePayroll,
        enabled = company != null && activeStaff.isNotEmpty() && !isLocked,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .testTag("generate_payroll_button"),
      ) {
        Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (periodRecords.isEmpty()) "Generate Payroll" else "Recalculate", maxLines = 1)
      }
      if (periodRecords.isNotEmpty() && !isLocked) {
        Button(
          onClick = onApprovePayroll,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
          modifier = Modifier
            .weight(1f)
            .testTag("approve_payroll_button"),
        ) {
          Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Approve & Lock", maxLines = 1)
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    if (periodRecords.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          "Tap Generate Payroll to preview employee-wise wages, overtime, approved expense reimbursements, and advance recoveries.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp),
        )
      }
    } else {
      // Period Totals Banner
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text("Gross", style = MaterialTheme.typography.labelSmall)
            Text(formatInr(periodRecords.sumOf { it.grossEarnings }), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono))
          }
          Column {
            Text("Reimb", style = MaterialTheme.typography.labelSmall)
            Text(formatInr(periodRecords.sumOf { it.reimbursements }), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono))
          }
          Column {
            Text("Adv Rec", style = MaterialTheme.typography.labelSmall)
            Text(formatInr(periodRecords.sumOf { it.advanceRecovery }), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono))
          }
          Column(horizontalAlignment = Alignment.End) {
            Text("Net Payable", style = MaterialTheme.typography.labelSmall)
            Text(
              formatInr(periodRecords.sumOf { it.netPayable }),
              style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
      Spacer(Modifier.height(8.dp))

      LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(periodRecords, key = { it.id }) { rec ->
          PayrollRecordCard(
            record = rec,
            onAdjust = { adjustmentTarget = rec },
            onMarkPaid = { paymentTarget = rec },
            onReverse = { reverseTarget = rec },
            onOpenPayslip = { payslipPreviewTarget = rec },
            onSendWhatsApp = {
              if (company != null) {
                val emp = data.employees.firstOrNull { it.id == rec.employeeId }
                val pdf = PayslipPdfGenerator.generatePayslipPdf(context, company, emp, rec)
                val msg = WhatsAppDeliveryHelper.buildPayslipMessage(company, rec)
                val openedDirect = WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(
                  context = context,
                  pdfUri = pdf.contentUri,
                  message = msg,
                  whatsappNumber = rec.whatsappNumber,
                )
                onLogPayslipDispatch(
                  rec,
                  pdf.fileName,
                  msg,
                  if (openedDirect) WhatsAppStatus.SENT.name else WhatsAppStatus.QUEUED.name,
                )
              }
            },
          )
        }
      }
    }
  }

  adjustmentTarget?.let { rec ->
    val maxAdv = data.advances
      .filter { it.employeeId == rec.employeeId && it.status == "ACTIVE" }
      .sumOf { it.remainingBalance }
    PayrollAdjustmentDialog(
      record = rec,
      maxAdvanceDue = maxAdv,
      onDismiss = { adjustmentTarget = null },
      onSave = { adj ->
        onApplyAdjustment(rec, adj)
        adjustmentTarget = null
      },
    )
  }

  paymentTarget?.let { rec ->
    MarkPaidDialog(
      record = rec,
      onDismiss = { paymentTarget = null },
      onConfirm = { method ->
        onMarkPaid(rec, method)
        paymentTarget = null
      },
    )
  }

  reverseTarget?.let { rec ->
    ReversePayrollDialog(
      record = rec,
      onDismiss = { reverseTarget = null },
      onConfirm = { reason ->
        onReverseRecord(rec, reason)
        reverseTarget = null
      },
    )
  }

  if (payslipPreviewTarget != null && company != null) {
    val rec = payslipPreviewTarget!!
    val emp = data.employees.firstOrNull { it.id == rec.employeeId }
    PayslipPreviewSheet(
      company = company,
      employee = emp,
      record = rec,
      onDismiss = { payslipPreviewTarget = null },
      onOpenPdf = {
        val pdf = PayslipPdfGenerator.generatePayslipPdf(context, company, emp, rec)
        WhatsAppDeliveryHelper.openPdfViewer(context, pdf.contentUri)
        onLogPayslipDispatch(rec, pdf.fileName, "PDF Payslip generated", rec.whatsappStatus)
      },
      onSendWhatsApp = {
        val pdf = PayslipPdfGenerator.generatePayslipPdf(context, company, emp, rec)
        val msg = WhatsAppDeliveryHelper.buildPayslipMessage(company, rec)
        val direct = WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(context, pdf.contentUri, msg, rec.whatsappNumber)
        onLogPayslipDispatch(
          rec,
          pdf.fileName,
          msg,
          if (direct) WhatsAppStatus.SENT.name else WhatsAppStatus.QUEUED.name,
        )
      },
    )
  }
}

@Composable
private fun PayrollRecordCard(
  record: PayrollRecord,
  onAdjust: () -> Unit,
  onMarkPaid: () -> Unit,
  onReverse: () -> Unit,
  onOpenPayslip: () -> Unit,
  onSendWhatsApp: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("payroll_card_${record.employeeCode}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(record.employeeName, style = MaterialTheme.typography.titleMedium)
          Text(
            "${record.employeeCode} • ${record.payableDays} payable days • ${record.paymentStatus}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text(
            formatInr(record.netPayable),
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
          )
          if (record.carryForwardBalance > 0.0) {
            Text(
              "Carry Fwd: ${formatInr(record.carryForwardBalance)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Gross ${formatInr(record.grossEarnings)}", style = MaterialTheme.typography.bodySmall)
        Text("Reimb +${formatInr(record.reimbursements)}", style = MaterialTheme.typography.bodySmall)
        Text(
          "Ded -${formatInr(record.advanceRecovery + record.loanRecovery + record.epfDeduction + record.otherDeductions)}",
          style = MaterialTheme.typography.bodySmall,
        )
      }

      TextButton(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(0.dp),
      ) {
        Icon(
          if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(if (expanded) "Hide Calculation Explanation" else "Explain Calculation")
      }

      if (expanded && !record.explanationSummary.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = record.explanationSummary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (record.paymentStatus == PaymentStatus.PENDING.name) {
          OutlinedButton(
            onClick = onAdjust,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Adjust")
          }
        } else if (record.paymentStatus == PaymentStatus.APPROVED.name) {
          Button(
            onClick = onMarkPaid,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("mark_paid_${record.employeeCode}"),
          ) {
            Text("Record Paid")
          }
        }

        if (record.paymentStatus != PaymentStatus.REVERSED.name) {
          OutlinedButton(
            onClick = onOpenPayslip,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("view_payslip_${record.employeeCode}"),
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Payslip")
          }
          Button(
            onClick = onSendWhatsApp,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
              .weight(1f)
              .testTag("whatsapp_payslip_${record.employeeCode}"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("WhatsApp")
          }
        }
      }

      if (record.paymentStatus == PaymentStatus.APPROVED.name || record.paymentStatus == PaymentStatus.PAID.name) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            "WhatsApp: ${record.whatsappStatus}${if (!record.paymentDate.isNullOrBlank()) " • Paid ${record.paymentDate}" else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(onClick = onReverse) {
            Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reverse")
          }
        }
      }
    }
  }
}

@Composable
private fun PayrollAdjustmentDialog(
  record: PayrollRecord,
  maxAdvanceDue: Double,
  onDismiss: () -> Unit,
  onSave: (PayrollAdjustments) -> Unit,
) {
  var bonus by remember { mutableStateOf(record.bonusAmount.toInt().toString()) }
  var incentive by remember { mutableStateOf(record.incentiveAmount.toInt().toString()) }
  var otherAdd by remember { mutableStateOf(record.otherAdditions.toInt().toString()) }
  var advRec by remember { mutableStateOf(record.advanceRecovery.toInt().toString()) }
  var loanRec by remember { mutableStateOf(record.loanRecovery.toInt().toString()) }
  var otherDed by remember { mutableStateOf(record.otherDeductions.toInt().toString()) }
  var prevAdj by remember { mutableStateOf(record.previousPeriodAdjustment.toInt().toString()) }
  var reason by remember { mutableStateOf(record.adjustmentReason ?: "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Adjustments • ${record.employeeName}") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = bonus,
          onValueChange = { bonus = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Bonus (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = incentive,
          onValueChange = { incentive = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Incentive (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = otherAdd,
          onValueChange = { otherAdd = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Other Additions (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = advRec,
          onValueChange = { advRec = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Advance Recovery (Max ${formatInr(maxAdvanceDue)})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = loanRec,
          onValueChange = { loanRec = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Loan Recovery (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = otherDed,
          onValueChange = { otherDed = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Other Deductions (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = prevAdj,
          onValueChange = { prevAdj = it },
          label = { Text("Previous Period Correction (+/- ₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Adjustment Reason *") },
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            PayrollAdjustments(
              bonusAmount = bonus.toDoubleOrNull() ?: 0.0,
              incentiveAmount = incentive.toDoubleOrNull() ?: 0.0,
              otherAdditions = otherAdd.toDoubleOrNull() ?: 0.0,
              advanceRecoveryOverride = advRec.toDoubleOrNull() ?: 0.0,
              loanRecovery = loanRec.toDoubleOrNull() ?: 0.0,
              otherDeductions = otherDed.toDoubleOrNull() ?: 0.0,
              previousPeriodAdjustment = prevAdj.toDoubleOrNull() ?: 0.0,
              adjustmentReason = reason.trim(),
            )
          )
        },
        enabled = reason.isNotBlank(),
      ) {
        Text("Apply")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun MarkPaidDialog(
  record: PayrollRecord,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var method by remember { mutableStateOf("UPI") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Salary Payment") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pay ${formatInr(record.netPayable)} to ${record.employeeName}")
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("UPI", "BANK_TRANSFER", "CASH").forEach { m ->
            FilterChip(
              selected = method == m,
              onClick = { method = m },
              label = { Text(m.replace("_", " "), maxLines = 1) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(method) }) { Text("Confirm Paid") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ReversePayrollDialog(
  record: PayrollRecord,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Controlled Reversal") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reversing ${record.employeeName}'s locked payroll is logged permanently in the audit trail.")
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reversal Reason *") },
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(reason.trim()) },
        enabled = reason.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      ) {
        Text("Reverse Payroll")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayslipPreviewSheet(
  company: Company,
  employee: Employee?,
  record: PayrollRecord,
  onDismiss: () -> Unit,
  onOpenPdf: () -> Unit,
  onSendWhatsApp: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(company.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
          Text(
            "Salary Payslip • ${monthLabel(record.periodKey)} • ${record.paymentStatus}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
          )
        }
      }

      val roleDetail = listOfNotNull(
        employee?.designation?.takeIf { it.isNotBlank() },
        employee?.department?.takeIf { it.isNotBlank() },
      ).joinToString(" • ")
      Text(
        text = if (roleDetail.isNotEmpty()) "${record.employeeName} (${record.employeeCode}) • $roleDetail" else "${record.employeeName} (${record.employeeCode})",
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        "Payable Days: ${record.payableDays} • Present: ${record.presentDays} • Half: ${record.halfDays} • Absent: ${record.absentDays} • OT: ${record.overtimeHours}h",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          SlipLine("Base Salary / Wages", record.baseEarnings)
          SlipLine("Overtime Earnings", record.overtimeEarnings)
          SlipLine("Bonuses & Incentives", record.bonusAmount + record.incentiveAmount + record.otherAdditions)
          SlipLine("Gross Earnings", record.grossEarnings, bold = true)
          SlipLine("Expense Reimbursements (Non-Salary)", record.reimbursements)
          SlipLine("Advance Recovery", -record.advanceRecovery)
          SlipLine("Loan & Other Deductions", -(record.loanRecovery + record.otherDeductions))
          if (record.epfDeduction > 0) SlipLine("EPF Contribution", -record.epfDeduction)
          SlipLine("Net Payable", record.netPayable, bold = true)
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onOpenPdf,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("open_pdf_button"),
        ) {
          Icon(Icons.Default.PictureAsPdf, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Open PDF")
        }
        Button(
          onClick = onSendWhatsApp,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
          modifier = Modifier
            .weight(1f)
            .testTag("sheet_whatsapp_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Send WhatsApp")
        }
      }
    }
  }
}

@Composable
private fun SlipLine(label: String, amount: Double, bold: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(
      label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
    Text(
      formatInr(amount),
      style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).copy(fontFamily = JetBrainsMono),
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
  }
}

private fun shiftMonth(monthKey: String, deltaMonths: Int): String {
  return try {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    val d = sdf.parse(monthKey) ?: return monthKey
    val cal = Calendar.getInstance().apply {
      time = d
      add(Calendar.MONTH, deltaMonths)
    }
    sdf.format(cal.time)
  } catch (_: Exception) {
    monthKey
  }
}
