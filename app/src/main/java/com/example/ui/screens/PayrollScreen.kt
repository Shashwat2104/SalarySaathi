package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import com.example.data.model.Advance
import com.example.data.model.AdvanceTransaction
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.PayrollAdjustment
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.WhatsAppStatus
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.model.CustomSalaryField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.domain.DocumentBranding
import com.example.domain.FormValidators
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.data.model.roundMoney
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MonthPickerDialog
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayrollScreen(
  data: CompanyWorkspaceData,
  onSelectMonth: (String) -> Unit,
  onGeneratePayroll: () -> Unit,
  onApplyAdjustment: (PayrollRecord, PayrollAdjustments) -> Unit,
  onApproveAllDrafts: () -> Unit,
  onApproveRecord: (PayrollRecord) -> Unit,
  onMarkPaid: (PayrollRecord, String) -> Unit,
  onPayWithRazorpay: (PayrollRecord) -> Unit = {},
  onReopenRecord: (PayrollRecord, String) -> Unit,
  onCreateCorrection: (PayrollRecord, Double, String) -> Unit,
  onLogPayslipDispatch: (PayrollRecord, String, String, String) -> Unit,
  onSaveSalarySlip: (Employee, Map<CustomSalaryField, Double>?, (String?) -> Unit) -> Unit,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val company = data.selectedCompany
  val monthKey = data.selectedMonthKey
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
  var reopenTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var correctionTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var showMonthPicker by remember { mutableStateOf(false) }
  var showRecalcConfirm by remember { mutableStateOf(false) }
  var showApproveAllConfirm by remember { mutableStateOf(false) }
  // employeeId (null = pick in the sheet) to "start in custom mode"
  var slipSheet by remember { mutableStateOf<Pair<String?, Boolean>?>(null) }
  // Staff with a manager are approved by that manager, so the owner sees Approve only for the rest.
  val approvableIds = remember(data.payrollRecords, data.employees, data.myRole) {
    data.salariesAwaitingMyApproval.map { it.id }.toSet()
  }
  val approvableCount = periodRecords.count { it.id in approvableIds }

  // Status is per employee; the month summary is derived from the individual records.
  val paidCount = periodRecords.count { it.paymentStatus == PaymentStatus.PAID.name }
  val draftCount = periodRecords.count { it.paymentStatus == PaymentStatus.PENDING.name }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(6.dp))

    // Minimalist Title + Period Status Pill + Notification Bell
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Payroll", style = MaterialTheme.typography.headlineSmall)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StatusPill(
          text = when {
            periodRecords.isEmpty() -> "Not Run"
            paidCount == periodRecords.size -> "All Paid"
            else -> "$paidCount/${periodRecords.size} Paid"
          },
          tone = when {
            periodRecords.isEmpty() -> PillTone.NEUTRAL
            paidCount == periodRecords.size -> PillTone.SUCCESS
            draftCount > 0 -> PillTone.WARNING
            else -> PillTone.INFO
          },
        )
        notificationBell()
      }
    }

    Spacer(Modifier.height(10.dp))

    // Clean Hairline Month Selector Bar
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, -1)) }) {
          Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
        }
        Surface(
          onClick = { showMonthPicker = true },
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.testTag("payroll_month_picker_pill"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(
              Icons.Default.CalendarMonth,
              contentDescription = "Select payroll month",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = monthLabel(monthKey),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        IconButton(onClick = { onSelectMonth(shiftMonth(monthKey, 1)) }) {
          Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
        }
      }
    }

    if (showMonthPicker) {
      MonthPickerDialog(
        initialMonthKey = monthKey,
        onMonthSelected = onSelectMonth,
        onDismiss = { showMonthPicker = false },
      )
    }

    // Period actions scroll with the content, so at large text sizes the staff cards still get room.
    val periodHeader: @Composable () -> Unit = {
      Column {
        if (missingAttendanceStaff.isNotEmpty()) {
          Spacer(Modifier.height(10.dp))
          MinimalCard(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
            contentPadding = 12.dp,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(
                Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Text(
                "${missingAttendanceStaff.size} active staff have no attendance entries for ${monthLabel(monthKey)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        // Primary Period Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { if (periodRecords.isEmpty()) onGeneratePayroll() else showRecalcConfirm = true },
            enabled = company != null && activeStaff.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("generate_payroll_button"),
          ) {
            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (periodRecords.isEmpty()) "Generate Payroll" else "Recalculate",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (approvableCount > 0) {
            Button(
              onClick = { showApproveAllConfirm = true },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("approve_payroll_button"),
            ) {
              Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Approve $approvableCount", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = { slipSheet = null to false },
          enabled = company != null && activeStaff.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("salary_slip_button"),
        ) {
          Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Salary slip for one person")
        }

        Spacer(Modifier.height(12.dp))
      }
    }

    if (periodRecords.isEmpty()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        periodHeader()
        MinimalEmptyState(
          icon = Icons.Default.Payments,
          title = "No payroll for ${monthLabel(monthKey)}",
          subtitle = "Generate payroll to compute wages, overtime, reimbursements, and advance recoveries automatically.",
          actionLabel = if (company != null && activeStaff.isNotEmpty()) "Generate Payroll" else null,
          onAction = if (company != null && activeStaff.isNotEmpty()) onGeneratePayroll else null,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item {
          Column {
            periodHeader()
            // Calm 4-Metric Totals Card
            MinimalCard(contentPadding = 14.dp) {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TotalsMetric(label = "Gross", value = formatInr(periodRecords.sumOf { it.grossEarnings }))
                TotalsMetric(label = "Reimb", value = formatInr(periodRecords.sumOf { it.reimbursements }))
                TotalsMetric(label = "Adv Rec", value = formatInr(periodRecords.sumOf { it.advanceRecovery }))
                TotalsMetric(
                  label = "Net Pay",
                  value = formatInr(periodRecords.sumOf { it.netPayable }),
                  highlight = true,
                  alignment = Alignment.End,
                )
              }
            }
          }
        }
        items(periodRecords, key = { it.id }) { rec ->
          PayrollRecordCard(
            record = rec,
            corrections = data.payrollAdjustments.filter { it.sourceRecordId == rec.id || it.appliedPayrollId == rec.id || it.id in rec.adjustmentIds },
            onAdjust = { if (rec.isCustom) slipSheet = rec.employeeId to true else adjustmentTarget = rec },
            canApprove = rec.id in approvableIds,
            onApprove = { onApproveRecord(rec) },
            onMarkPaid = { paymentTarget = rec },
            onReopen = { reopenTarget = rec },
            onCorrect = { correctionTarget = rec },
            onOpenPayslip = { payslipPreviewTarget = rec },
            onSendWhatsApp = {
              if (company != null) {
                val emp = data.employees.firstOrNull { it.id == rec.employeeId }
                val pdf = PayslipPdfGenerator.generatePayslipPdf(
                  context = context,
                  company = company,
                  employee = emp,
                  record = rec,
                  advances = data.advances,
                  advanceTransactions = data.advanceTransactions,
                )
                val msg = WhatsAppDeliveryHelper.buildPayslipMessage(company, rec)
                WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(
                  context = context,
                  pdfUri = pdf.contentUri,
                  message = msg,
                  whatsappNumber = rec.whatsappNumber,
                )
                // The app cannot know if the user tapped Send, so it only records that WhatsApp opened.
                onLogPayslipDispatch(rec, pdf.fileName, msg, WhatsAppStatus.QUEUED.name)
              }
            },
          )
        }
      }
    }
  }

  if (showRecalcConfirm) {
    ConfirmActionDialog(
      title = "Recalculate payroll?",
      message = "Draft salaries for ${monthLabel(monthKey)} are calculated again from attendance. Manual adjustments you made will be replaced.",
      confirmLabel = "Recalculate",
      isDestructive = true,
      onConfirm = {
        showRecalcConfirm = false
        onGeneratePayroll()
      },
      onDismiss = { showRecalcConfirm = false },
    )
  }

  if (showApproveAllConfirm) {
    ConfirmActionDialog(
      title = "Approve $approvableCount salaries?",
      message = "Total net pay ${formatInr(periodRecords.filter { it.id in approvableIds }.sumOf { it.netPayable })}. Approved salaries are locked until you reopen them.",
      confirmLabel = "Approve all",
      isDestructive = false,
      onConfirm = {
        showApproveAllConfirm = false
        onApproveAllDrafts()
      },
      onDismiss = { showApproveAllConfirm = false },
    )
  }

  slipSheet?.let { (employeeId, custom) ->
    SalarySlipSheet(
      data = data,
      initialEmployeeId = employeeId,
      initialCustom = custom,
      onSelectMonth = onSelectMonth,
      onGenerate = onSaveSalarySlip,
      onDismiss = { slipSheet = null },
    )
  }

  adjustmentTarget?.let { rec ->
    val maxAdv = data.advances
      .filter { it.employeeId == rec.employeeId && it.status == "ACTIVE" }
      .sumOf { it.remainingBalance }
    PayrollAdjustmentDialog(
      record = rec,
      linkedCorrections = PayrollEngine.linkedCorrectionsTotal(rec, data.payrollAdjustments),
      maxAdvanceDue = maxAdv,
      onDismiss = { adjustmentTarget = null },
      onSave = { adj ->
        onApplyAdjustment(rec, adj)
        adjustmentTarget = null
      },
    )
  }

  paymentTarget?.let { rec ->
    val activeRzpEnv = RazorpayEnvironment.entries.firstOrNull { it.name == company?.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    MarkPaidDialog(
      record = rec,
      razorpayEnv = activeRzpEnv,
      onDismiss = { paymentTarget = null },
      onConfirm = { method ->
        if (method == "RAZORPAY") {
          onPayWithRazorpay(rec)
        } else {
          onMarkPaid(rec, method)
        }
        paymentTarget = null
      },
    )
  }

  reopenTarget?.let { rec ->
    ReversePayrollDialog(
      record = rec,
      title = "Reopen Salary",
      message = "${rec.employeeName}'s salary goes back to draft so you can correct it. Other employees are not affected.",
      confirmLabel = "Reopen",
      onDismiss = { reopenTarget = null },
      onConfirm = { reason ->
        onReopenRecord(rec, reason)
        reopenTarget = null
      },
    )
  }

  correctionTarget?.let { rec ->
    PayrollCorrectionDialog(
      record = rec,
      onDismiss = { correctionTarget = null },
      onConfirm = { amount, reason ->
        onCreateCorrection(rec, amount, reason)
        correctionTarget = null
      },
    )
  }

  if (payslipPreviewTarget != null && company != null) {
    val rec = data.payrollRecords.firstOrNull { it.id == payslipPreviewTarget!!.id } ?: payslipPreviewTarget!!
    val emp = data.employees.firstOrNull { it.id == rec.employeeId }
    PayslipPreviewSheet(
      company = company,
      employee = emp,
      record = rec,
      advances = data.advances,
      advanceTransactions = data.advanceTransactions,
      onDismiss = { payslipPreviewTarget = null },
      onOpenPdf = {
        val pdf = PayslipPdfGenerator.generatePayslipPdf(
          context = context,
          company = company,
          employee = emp,
          record = rec,
          advances = data.advances,
          advanceTransactions = data.advanceTransactions,
        )
        WhatsAppDeliveryHelper.openPdfViewer(context, pdf.contentUri)
        onLogPayslipDispatch(rec, pdf.fileName, "PDF Payslip generated", rec.whatsappStatus)
      },
      onSendWhatsApp = {
        val pdf = PayslipPdfGenerator.generatePayslipPdf(
          context = context,
          company = company,
          employee = emp,
          record = rec,
          advances = data.advances,
          advanceTransactions = data.advanceTransactions,
        )
        val msg = WhatsAppDeliveryHelper.buildPayslipMessage(company, rec)
        WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(context, pdf.contentUri, msg, rec.whatsappNumber)
        onLogPayslipDispatch(rec, pdf.fileName, msg, WhatsAppStatus.QUEUED.name)
      },
    )
  }
}

@Composable
private fun TotalsMetric(
  label: String,
  value: String,
  highlight: Boolean = false,
  alignment: Alignment.Horizontal = Alignment.Start,
) {
  Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
      color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
      fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayrollRecordCard(
  record: PayrollRecord,
  corrections: List<PayrollAdjustment>,
  onAdjust: () -> Unit,
  canApprove: Boolean,
  onApprove: () -> Unit,
  onMarkPaid: () -> Unit,
  onReopen: () -> Unit,
  onCorrect: () -> Unit,
  onOpenPayslip: () -> Unit,
  onSendWhatsApp: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }

  val statusTone = when (record.paymentStatus) {
    PaymentStatus.PAID.name -> PillTone.SUCCESS
    PaymentStatus.APPROVED.name -> PillTone.INFO
    PaymentStatus.REVERSED.name -> PillTone.DANGER
    else -> PillTone.WARNING
  }

  MinimalCard(
    modifier = Modifier.testTag("payroll_card_${record.employeeCode}"),
    contentPadding = 16.dp,
  ) {
    // Top Row: Avatar + Name + Net Pay
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      InitialsAvatar(name = record.employeeName)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = record.employeeName,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${record.employeeCode} • ${record.payableDays} payable days",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = formatInr(record.netPayable),
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Bold,
        )
        StatusPill(
          text = record.paymentStatus.lowercase().replaceFirstChar { it.uppercase() },
          tone = statusTone,
        )
        if (record.isCustom) {
          StatusPill(text = "Custom", tone = PillTone.INFO, modifier = Modifier.testTag("custom_slip_${record.employeeCode}"))
        }
      }
    }

    if (record.carryForwardBalance > 0.0) {
      Text(
        text = "Carry forward balance: ${formatInr(record.carryForwardBalance)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    // Quiet inline breakdown strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        "Gross ${formatInr(record.grossEarnings)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        "Reimb +${formatInr(record.reimbursements)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        "Ded -${formatInr(record.expenseDeductions + record.advanceRecovery + record.loanRecovery + record.epfDeduction + record.otherDeductions)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (!record.explanationSummary.isNullOrBlank()) {
      TextButton(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.heightIn(min = 36.dp),
      ) {
        Icon(
          if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          if (expanded) "Hide Breakdown" else "View Breakdown",
          style = MaterialTheme.typography.labelMedium,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = record.explanationSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }

    // Buttons wrap to a new line at large text sizes instead of truncating.
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (record.paymentStatus == PaymentStatus.PENDING.name) {
        OutlinedButton(
          onClick = onAdjust,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp),
        ) {
          Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Adjust", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (canApprove) {
          Button(
            onClick = onApprove,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .testTag("approve_salary_${record.employeeCode}"),
          ) {
            Text("Approve", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        } else {
          Text(
            "Awaiting manager approval",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .weight(1f)
              .align(Alignment.CenterVertically)
              .testTag("awaiting_manager_${record.employeeCode}"),
          )
        }
      } else if (record.paymentStatus == PaymentStatus.APPROVED.name) {
        Button(
          onClick = onMarkPaid,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .testTag("mark_paid_${record.employeeCode}"),
        ) {
          Text("Mark Paid", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      if (record.paymentStatus != PaymentStatus.REVERSED.name) {
        val waNotSent = record.whatsappStatus == WhatsAppStatus.NOT_SENT.name
        val waFailed = record.whatsappStatus == WhatsAppStatus.FAILED.name

        TextButton(
          onClick = onOpenPayslip,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .testTag("view_payslip_${record.employeeCode}"),
        ) {
          Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Payslip", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Drafts are not final, so they are not sent to staff.
        if (record.paymentStatus != PaymentStatus.PENDING.name) {
          OutlinedButton(
            onClick = onSendWhatsApp,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .testTag(
                if (waNotSent) "whatsapp_payslip_${record.employeeCode}"
                else "resend_payslip_${record.employeeCode}"
              ),
          ) {
            Icon(
              imageVector = if (waNotSent) Icons.AutoMirrored.Filled.Send else Icons.Default.Refresh,
              contentDescription = null,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              when {
                waNotSent -> "WhatsApp"
                waFailed -> "Retry"
                else -> "Send again"
              },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Quiet delivery / payment metadata + Reverse
    if (record.paymentStatus == PaymentStatus.APPROVED.name ||
      record.paymentStatus == PaymentStatus.PAID.name ||
      record.payslipGenerated ||
      record.whatsappStatus != WhatsAppStatus.NOT_SENT.name
    ) {
      HairlineDivider()
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          buildString {
            append("WhatsApp: ${WhatsAppStatus.entries.firstOrNull { it.name == record.whatsappStatus }?.label ?: record.whatsappStatus}")
            if (!record.paymentDate.isNullOrBlank()) {
              append(" • Paid ${record.paymentDate?.let(::formatIsoDateForDisplay)}")
              if (!record.paymentMethod.isNullOrBlank()) append(" (${record.paymentMethod})")
            }
            if (!record.razorpayPaymentId.isNullOrBlank()) {
              append("\nRazorpay ${record.razorpayEnvironment ?: "TEST"}: ${record.razorpayPaymentId}")
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        if (record.paymentStatus == PaymentStatus.APPROVED.name) {
          TextButton(onClick = onReopen, modifier = Modifier.testTag("reopen_salary_${record.employeeCode}")) {
            Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reopen")
          }
        } else if (record.paymentStatus == PaymentStatus.PAID.name) {
          TextButton(onClick = onCorrect, modifier = Modifier.testTag("correct_salary_${record.employeeCode}")) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Correction")
          }
        }
      }
    }

    corrections.forEach { c ->
      Text(
        if (c.appliedPayrollId == record.id) {
          "Includes correction from ${monthLabel(c.sourcePeriodKey)}: ${formatInr(c.amount)} (${c.reason})"
        } else {
          "Correction ${formatInr(c.amount)} → ${if (c.status == "APPLIED") "applied in a later payroll" else "pending, applies to next payroll"} (${c.reason})"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun PayrollCorrectionDialog(
  record: PayrollRecord,
  onDismiss: () -> Unit,
  onConfirm: (Double, String) -> Unit,
) {
  var amountText by remember { mutableStateOf("") }
  var reason by remember { mutableStateOf("") }
  val amount = amountText.toDoubleOrNull()
  val valid = amount != null && amount != 0.0 && reason.trim().length >= 3
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Salary Correction") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "${record.employeeName}'s ${monthLabel(record.periodKey)} salary is paid and stays unchanged. " +
            "This correction is added to the next payroll and recorded permanently.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = { v -> amountText = v.filterIndexed { i, c -> c.isDigit() || c == '.' || (c == '-' && i == 0) } },
          label = { Text("Amount (₹, use - to recover)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("correction_amount_input"),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reason *") },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("correction_reason_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { amount?.let { onConfirm(it, reason.trim()) } },
        enabled = valid,
        shape = RoundedCornerShape(10.dp),
      ) { Text("Save Correction") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun PayrollAdjustmentDialog(
  record: PayrollRecord,
  linkedCorrections: Double,
  maxAdvanceDue: Double,
  onDismiss: () -> Unit,
  onSave: (PayrollAdjustments) -> Unit,
) {
  var bonus by remember { mutableStateOf(plainAmount(record.bonusAmount)) }
  var incentive by remember { mutableStateOf(plainAmount(record.incentiveAmount)) }
  var otherAdd by remember { mutableStateOf(plainAmount(record.otherAdditions)) }
  var advRec by remember { mutableStateOf(plainAmount(record.advanceRecovery)) }
  var loanRec by remember { mutableStateOf(plainAmount(record.loanRecovery)) }
  var otherDed by remember { mutableStateOf(plainAmount(record.otherDeductions)) }
  var prevAdj by remember { mutableStateOf(plainAmount(roundMoney(record.previousPeriodAdjustment - linkedCorrections))) }
  var reason by remember { mutableStateOf(record.adjustmentReason ?: "") }
  val amountsValid = listOf(bonus, incentive, otherAdd, advRec, loanRec, otherDed, prevAdj).all { it.trim().toDoubleOrNull() != null }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Adjustments • ${record.employeeName}") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = bonus,
            onValueChange = { bonus = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Bonus (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = incentive,
            onValueChange = { incentive = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Incentive (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = otherAdd,
          onValueChange = { otherAdd = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Other Additions (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = advRec,
          onValueChange = { advRec = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Advance Recovery (Max ${formatInr(maxAdvanceDue)})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = loanRec,
            onValueChange = { loanRec = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Loan (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = otherDed,
            onValueChange = { otherDed = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Other Ded (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = prevAdj,
          onValueChange = { prevAdj = it },
          label = { Text("Previous Period Correction (+/- ₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reason *") },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        if (!amountsValid) FieldValidationText("Enter a valid number in every amount field. Use 0 if none.")
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            PayrollAdjustments(
              bonusAmount = bonus.trim().toDouble(),
              incentiveAmount = incentive.trim().toDouble(),
              otherAdditions = otherAdd.trim().toDouble(),
              advanceRecoveryOverride = advRec.trim().toDouble(),
              loanRecovery = loanRec.trim().toDouble(),
              otherDeductions = otherDed.trim().toDouble(),
              previousPeriodAdjustment = prevAdj.trim().toDouble(),
              adjustmentReason = reason.trim(),
            )
          )
        },
        enabled = reason.isNotBlank() && amountsValid,
        shape = RoundedCornerShape(10.dp),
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
  razorpayEnv: RazorpayEnvironment,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var method by remember { mutableStateOf<String?>(null) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Payment") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MinimalCard(contentPadding = 12.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(record.employeeName, style = MaterialTheme.typography.titleSmall)
            Text(
              formatInr(record.netPayable),
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            )
          }
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("UPI", "BANK_TRANSFER", "CASH", "RAZORPAY").forEach { m ->
            FilterChip(
              selected = method == m,
              onClick = { method = m },
              label = { Text(m.replace("_", " "), maxLines = 1) },
              modifier = Modifier.testTag("pay_method_${m.lowercase()}"),
            )
          }
        }
        if (method == "RAZORPAY") {
          Text(
            text = "Opens Razorpay Checkout in ${razorpayEnv.label} (${razorpayEnv.name}) for ${formatInr(record.netPayable)}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { method?.let(onConfirm) },
        enabled = method != null,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("confirm_mark_paid_button"),
      ) {
        Text(if (method == "RAZORPAY") "Pay via Razorpay (${razorpayEnv.name})" else "Confirm Paid")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ReversePayrollDialog(
  record: PayrollRecord,
  title: String = "Reverse Payroll",
  message: String = "Reversing ${record.employeeName}'s locked payroll is recorded permanently in the audit log.",
  confirmLabel: String = "Reverse",
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val reasonFocus = remember { FocusRequester() }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it
            if (hasSubmitted) {
              reasonError = FormValidators.validateRequiredText(
                fieldLabel = "Reversal Reason",
                value = it,
                minLength = 3,
                maxLength = 250,
                example = "Attendance correction",
              ).errorMessage
            }
          },
          label = { Text("Reason *") },
          placeholder = { Text("e.g. Attendance correction") },
          isError = reasonError != null,
          supportingText = { FieldValidationText(reasonError) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(reasonFocus),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val v = FormValidators.validateRequiredText(
            fieldLabel = "Reversal Reason",
            value = reason,
            minLength = 3,
            maxLength = 250,
            example = "Attendance correction",
          )
          reasonError = v.errorMessage
          if (!v.isValid) {
            runCatching { reasonFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          onConfirm(reason.trim())
        },
        enabled = !isSubmitting,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayslipPreviewSheet(
  company: Company,
  employee: Employee?,
  record: PayrollRecord,
  advances: List<Advance>,
  advanceTransactions: List<AdvanceTransaction>,
  onDismiss: () -> Unit,
  onOpenPdf: () -> Unit,
  onSendWhatsApp: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val branding = remember(company) { DocumentBranding.forCompany(company) }
  val advSummary = remember(record, advances, advanceTransactions) {
    DocumentBranding.advanceSummaryForRecord(record, advances, advanceTransactions)
  }
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Branded Business Header (Logo + Header Title + Subtitle)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
      ) {
        if (!branding.logoBase64.isNullOrBlank()) {
          PhotoThumbnail(
            base64 = branding.logoBase64,
            uriString = null,
            contentDescription = "${branding.headerTitle} logo",
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp)),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(branding.headerTitle, style = MaterialTheme.typography.titleLarge)
          if (branding.headerSubtitle.isNotBlank()) {
            Text(
              branding.headerSubtitle,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            "Salary Payslip • ${monthLabel(record.periodKey)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = record.paymentStatus.lowercase().replaceFirstChar { it.uppercase() },
          tone = when (record.paymentStatus) {
            PaymentStatus.PAID.name -> PillTone.SUCCESS
            PaymentStatus.APPROVED.name -> PillTone.INFO
            else -> PillTone.WARNING
          },
        )
      }

      val roleDetail = listOfNotNull(
        employee?.designation?.takeIf { it.isNotBlank() },
        employee?.department?.takeIf { it.isNotBlank() },
      ).joinToString(" • ")

      MinimalCard(contentPadding = 14.dp) {
        Text(
          text = if (roleDetail.isNotEmpty()) "${record.employeeName} (${record.employeeCode}) • $roleDetail"
          else "${record.employeeName} (${record.employeeCode})",
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          "Payable ${record.payableDays}d • Present ${record.presentDays} • Half ${record.halfDays} • Absent ${record.absentDays} • OT ${record.overtimeHours}h",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      MinimalCard(contentPadding = 16.dp) {
        SlipLine("Base Salary / Wages", record.baseEarnings)
        SlipLine("Overtime Earnings", record.overtimeEarnings)
        SlipLine("Bonuses & Incentives", record.bonusAmount + record.incentiveAmount + record.otherAdditions)
        HairlineDivider()
        SlipLine("Gross Earnings", record.grossEarnings, bold = true)
        SlipLine("Expense Reimbursements", record.reimbursements)
        if (record.expenseDeductions > 0) SlipLine("Expense Deductions", -record.expenseDeductions)
        if (record.previousPeriodAdjustment != 0.0) SlipLine("Previous Period Correction", record.previousPeriodAdjustment)
        SlipLine("Advance Recovery", -record.advanceRecovery)
        SlipLine("Loan & Other Deductions", -(record.loanRecovery + record.otherDeductions))
        if (record.epfDeduction > 0) SlipLine("EPF Contribution", -record.epfDeduction)
        HairlineDivider()
        SlipLine("Net Payable", record.netPayable, bold = true, highlight = true)
      }

      if (advSummary.hasContent) {
        MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("payslip_advance_summary")) {
          Text("Advance Summary", style = MaterialTheme.typography.titleSmall)
          val dateText = advSummary.deductionDate?.let { " on $it" } ?: ""
          SlipLine("Deducted in this payslip$dateText", advSummary.deductedInStatement)
          SlipLine(
            if (advSummary.isProjected) "Projected Remaining Balance" else "Remaining Balance After Deduction",
            advSummary.remainingBalanceAfter,
            bold = true,
          )
          advSummary.lines.forEach { line ->
            Text(
              "${formatIsoDateForDisplay(line.deductionDate)}: Deducted ${formatInr(line.amountDeducted)} → Remaining ${formatInr(line.remainingAfter)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Text(
        branding.footer,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("payslip_branding_footer"),
      )

      val waNotSent = record.whatsappStatus == WhatsAppStatus.NOT_SENT.name
      val canSend = record.paymentStatus != PaymentStatus.PENDING.name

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
            .heightIn(min = 48.dp)
            .testTag("open_pdf_button"),
        ) {
          Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Open PDF")
        }
        if (canSend) {
          Button(
            onClick = onSendWhatsApp,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("sheet_whatsapp_button"),
          ) {
            Icon(
              imageVector = if (waNotSent) Icons.AutoMirrored.Filled.Send else Icons.Default.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (waNotSent) "WhatsApp" else "Send again", maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun SlipLine(
  label: String,
  amount: Double,
  bold: Boolean = false,
  highlight: Boolean = false,
) {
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
      formatInr(amount),
      style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).copy(fontFamily = JetBrainsMono),
      color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

internal fun shiftMonth(monthKey: String, deltaMonths: Int): String {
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
