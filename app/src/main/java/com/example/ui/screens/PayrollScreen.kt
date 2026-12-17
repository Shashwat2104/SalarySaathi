package com.example.ui.screens

import android.net.Uri
import android.util.Log
import android.widget.Toast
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import com.example.R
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
import com.example.domain.AdjustmentPreviewCalc
import com.example.domain.DocumentBranding
import com.example.domain.FormValidators
import com.example.domain.PayrollAdjustments
import com.example.domain.PayrollEngine
import com.example.data.model.roundMoney
import com.example.ui.components.displayLabel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ConfirmAndWaitDialog
import com.example.ui.components.plainNumber
import com.example.ui.components.FieldValidationText
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.HairlineDivider
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MonthPickerDialog
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.signedInr
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.payrollRunStaff
import com.example.ui.viewmodel.salarySlipStaff
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayrollScreen(
  data: CompanyWorkspaceData,
  onSelectMonth: (String) -> Unit,
  onGeneratePayroll: () -> Unit,
  onApplyAdjustment: (PayrollRecord, PayrollAdjustments, (String?) -> Unit) -> Unit,
  onApproveAllDrafts: () -> Unit,
  onApproveRecord: (PayrollRecord) -> Unit,
  onMarkPaid: (PayrollRecord, String, (String?) -> Unit) -> Unit,
  onPayWithRazorpay: (PayrollRecord) -> Unit = {},
  onReopenRecord: (PayrollRecord, String, (String?) -> Unit) -> Unit,
  onCreateCorrection: (PayrollRecord, Double, String, (String?) -> Unit) -> Unit,
  onLogPayslipDispatch: (PayrollRecord, String, String, String) -> Unit,
  onSaveSalarySlip: (Employee, Map<CustomSalaryField, Double>?, (String?) -> Unit) -> Unit,
  onDeleteDraft: (PayrollRecord, (String?) -> Unit) -> Unit = { _, _ -> },
  onOpenAttendance: () -> Unit = {},
  onOpenReports: () -> Unit = {},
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
  val slipStaff = remember(data) { salarySlipStaff(data) }
  val runStaff = remember(data) { payrollRunStaff(data) }
  val monthAttendanceEmployeeIds = remember(data.attendance, monthKey) {
    data.attendance.filter { it.monthKey == monthKey }.map { it.employeeId }.toSet()
  }
  val missingAttendanceStaff = activeStaff.filter { it.id !in monthAttendanceEmployeeIds }

  var adjustmentTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var payslipPreviewTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var paymentTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var reopenTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var correctionTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var deleteDraftTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var showMonthPicker by remember { mutableStateOf(false) }
  var showRecalcConfirm by remember { mutableStateOf(false) }
  var showApproveAllConfirm by remember { mutableStateOf(false) }
  var showShareSlips by remember { mutableStateOf(false) }
  // employeeId (null = pick in the sheet) to "start in custom mode"
  var slipSheet by remember { mutableStateOf<Pair<String?, Boolean>?>(null) }
  val approvableIds = remember(data.payrollRecords, data.employees, data.myRole) {
    data.salariesAwaitingMyApproval.map { it.id }.toSet()
  }
  val approvableCount = periodRecords.count { it.id in approvableIds }

  // Drafts can still change and reversed salaries are void, so neither is shared.
  val shareableRecords = periodRecords.filter {
    it.paymentStatus == PaymentStatus.APPROVED.name || it.paymentStatus == PaymentStatus.PAID.name
  }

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
      Text(stringResource(R.string.payroll_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(end = 8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StatusPill(
          text = when {
            periodRecords.isEmpty() -> stringResource(R.string.payroll_period_not_run)
            paidCount == periodRecords.size -> stringResource(R.string.payroll_period_all_paid)
            else -> stringResource(R.string.payroll_period_some_paid, paidCount, periodRecords.size)
          },
          tone = when {
            periodRecords.isEmpty() -> PillTone.NEUTRAL
            paidCount == periodRecords.size -> PillTone.SUCCESS
            draftCount > 0 -> PillTone.WARNING
            else -> PillTone.INFO
          },
        )
        IconButton(onClick = onOpenReports, modifier = Modifier.testTag("open_reports_button")) {
          Icon(Icons.Outlined.Assessment, contentDescription = stringResource(R.string.payroll_reports_description))
        }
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
          Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.payroll_previous_month))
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
              contentDescription = stringResource(R.string.payroll_select_month_description),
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
          Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.payroll_next_month))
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
              val shownNames = missingAttendanceStaff.take(3).joinToString(", ") { it.name }
              val names = if (missingAttendanceStaff.size > 3) {
                stringResource(R.string.payroll_names_and_more, shownNames, missingAttendanceStaff.size - 3)
              } else {
                shownNames
              }
              Text(
                pluralStringResource(
                  R.plurals.payroll_missing_attendance,
                  missingAttendanceStaff.size,
                  missingAttendanceStaff.size,
                  monthLabel(monthKey),
                  names,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            TextButton(onClick = onOpenAttendance, modifier = Modifier.testTag("payroll_open_attendance")) {
              Text(stringResource(R.string.payroll_open_attendance))
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        // Primary period actions. At large text sizes the second button moves to its own full-width line.
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { if (periodRecords.isEmpty()) onGeneratePayroll() else showRecalcConfirm = true },
            enabled = company != null && runStaff.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("generate_payroll_button"),
          ) {
            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (periodRecords.isEmpty()) stringResource(R.string.payroll_generate_payroll) else stringResource(R.string.payroll_recalculate))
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
              Text(stringResource(R.string.payroll_approve_count, approvableCount))
            }
          }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = { slipSheet = null to false },
          enabled = company != null && slipStaff.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("salary_slip_button"),
        ) {
          Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.payroll_salary_slip_one_person))
        }
        if (company != null && shareableRecords.isNotEmpty()) {
          Spacer(Modifier.height(8.dp))
          OutlinedButton(
            onClick = { showShareSlips = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("share_many_payslips_button"),
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.share_slips_button))
          }
        }

        Spacer(Modifier.height(12.dp))
      }
    }

    if (periodRecords.isEmpty()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        periodHeader()
        MinimalEmptyState(
          icon = Icons.Default.Payments,
          title = stringResource(R.string.payroll_empty_title, monthLabel(monthKey)),
          subtitle = stringResource(R.string.payroll_empty_subtitle),
          actionLabel = if (company != null && activeStaff.isNotEmpty()) stringResource(R.string.payroll_generate_payroll) else null,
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
                TotalsMetric(label = stringResource(R.string.payroll_total_gross), value = formatInr(periodRecords.sumOf { it.grossEarnings }))
                // Same signs as the staff cards: "+" for money added, "−" for money taken from pay.
                TotalsMetric(label = stringResource(R.string.payroll_total_reimbursements), value = signedInr(periodRecords.sumOf { it.reimbursements }))
                TotalsMetric(label = stringResource(R.string.payroll_total_advance_recovery), value = signedInr(periodRecords.sumOf { it.advanceRecovery }, "-"))
                // Net = Gross + Reimbursements - Advance recovery - Other deductions + Correction.
                // Staff with a negative net show 0 and carry the rest forward, so their total can differ.
                TotalsMetric(
                  label = stringResource(R.string.payroll_total_other_deductions),
                  value = signedInr(
                    periodRecords.sumOf { it.expenseDeductions + it.loanRecovery + it.epfDeduction + it.otherDeductions },
                    "-",
                  ),
                )
                val correctionTotal = roundMoney(periodRecords.sumOf { it.previousPeriodAdjustment })
                if (correctionTotal != 0.0) {
                  TotalsMetric(
                    label = stringResource(R.string.payroll_total_correction),
                    value = signedInr(correctionTotal),
                  )
                }
                TotalsMetric(
                  label = stringResource(R.string.payroll_total_net_pay),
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
            onDeleteDraft = { deleteDraftTarget = rec },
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
                // The salary keeps the number of its day; the owner can have corrected it since.
                val number = emp?.whatsappNumber?.takeIf { it.isNotBlank() } ?: rec.whatsappNumber
                WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(
                  context = context,
                  pdfUri = pdf.contentUri,
                  message = msg,
                  whatsappNumber = number,
                )
                // The app cannot know if the user tapped Send, so it only records that WhatsApp opened.
                onLogPayslipDispatch(rec.copy(whatsappNumber = number), pdf.fileName, msg, WhatsAppStatus.QUEUED.name)
              }
            },
            onSharePayment = { methodLabel ->
              val emp = data.employees.firstOrNull { it.id == rec.employeeId }
              val number = emp?.whatsappNumber?.takeIf { it.isNotBlank() }
                ?: rec.whatsappNumber?.takeIf { it.isNotBlank() }
                ?: emp?.mobile
              val message = WhatsAppDeliveryHelper.buildSalaryPaidMessage(context, company?.name.orEmpty(), rec, methodLabel)
              if (!WhatsAppDeliveryHelper.shareText(context, number, message)) {
                Toast.makeText(context, R.string.share_no_app, Toast.LENGTH_LONG).show()
              }
            },
          )
        }
      }
    }
  }

  if (showRecalcConfirm) {
    ConfirmActionDialog(
      title = stringResource(R.string.payroll_recalc_title),
      message = stringResource(R.string.payroll_recalc_message, monthLabel(monthKey)),
      confirmLabel = stringResource(R.string.payroll_recalculate),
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
      title = pluralStringResource(R.plurals.payroll_approve_all_title, approvableCount, approvableCount),
      message = stringResource(
        R.string.payroll_approve_all_message,
        formatInr(periodRecords.filter { it.id in approvableIds }.sumOf { it.netPayable }),
      ),
      confirmLabel = pluralStringResource(R.plurals.payroll_approve_all, approvableCount),
      isDestructive = false,
      onConfirm = {
        showApproveAllConfirm = false
        onApproveAllDrafts()
      },
      onDismiss = { showApproveAllConfirm = false },
    )
  }

  if (showShareSlips && company != null) {
    SharePayslipsSheet(
      company = company,
      data = data,
      monthKey = monthKey,
      records = shareableRecords,
      onDismiss = { showShareSlips = false },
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
      company = data.selectedCompany,
      employee = data.employees.firstOrNull { it.id == rec.employeeId },
      onDismiss = { adjustmentTarget = null },
      onSave = { adj, done -> onApplyAdjustment(rec, adj, done) },
    )
  }

  paymentTarget?.let { rec ->
    val activeRzpEnv = RazorpayEnvironment.entries.firstOrNull { it.name == company?.razorpayEnvironment }
      ?: RazorpayEnvironment.TEST
    MarkPaidDialog(
      record = rec,
      razorpayEnv = activeRzpEnv,
      onDismiss = { paymentTarget = null },
      onConfirm = { method, done ->
        if (method == "RAZORPAY") {
          // Razorpay answers later through its own checkout, so this dialog closes at once.
          onPayWithRazorpay(rec)
          done(null)
        } else {
          onMarkPaid(rec, method, done)
        }
      },
    )
  }

  reopenTarget?.let { rec ->
    ReversePayrollDialog(
      record = rec,
      title = stringResource(R.string.payroll_reopen_title),
      message = stringResource(R.string.payroll_reopen_message, rec.employeeName),
      confirmLabel = stringResource(R.string.payroll_reopen),
      onDismiss = { reopenTarget = null },
      onConfirm = { reason, done -> onReopenRecord(rec, reason, done) },
    )
  }

  deleteDraftTarget?.let { rec ->
    ConfirmAndWaitDialog(
      title = stringResource(R.string.payroll_delete_draft_title),
      message = stringResource(R.string.payroll_delete_draft_message, monthLabel(rec.periodKey), rec.employeeName),
      confirmLabel = stringResource(R.string.payroll_delete_draft),
      confirmTestTag = "confirm_delete_draft",
      onConfirm = { done -> onDeleteDraft(rec, done) },
      onDismiss = { deleteDraftTarget = null },
    )
  }

  correctionTarget?.let { rec ->
    PayrollCorrectionDialog(
      record = rec,
      onDismiss = { correctionTarget = null },
      onConfirm = { amount, reason, done -> onCreateCorrection(rec, amount, reason, done) },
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
        onLogPayslipDispatch(rec, pdf.fileName, "PDF payslip generated", rec.whatsappStatus)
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
        val number = emp?.whatsappNumber?.takeIf { it.isNotBlank() } ?: rec.whatsappNumber
        WhatsAppDeliveryHelper.sharePayslipViaWhatsApp(context, pdf.contentUri, msg, number)
        onLogPayslipDispatch(rec.copy(whatsappNumber = number), pdf.fileName, msg, WhatsAppStatus.QUEUED.name)
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SharePayslipsSheet(
  company: Company,
  data: CompanyWorkspaceData,
  monthKey: String,
  records: List<PayrollRecord>,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  // Closing the sheet cancels this scope, so it also stops the PDF work.
  val scope = rememberCoroutineScope()
  var selectedIds by remember { mutableStateOf(emptySet<String>()) }
  var creating by remember { mutableStateOf<Pair<Int, Int>?>(null) } // current PDF to total
  var failedNames by remember { mutableStateOf(emptyList<String>()) }
  // PDFs that are ready when others failed. The owner decides whether to share them.
  var readyUris by remember { mutableStateOf(emptyList<Uri>()) }
  val picked = records.filter { it.id in selectedIds }

  fun select(ids: Set<String>) {
    selectedIds = ids
    failedNames = emptyList()
    readyUris = emptyList()
  }

  fun share(uris: List<Uri>) {
    if (WhatsAppDeliveryHelper.sharePayslips(context, uris)) {
      onDismiss()
    } else {
      Toast.makeText(context, R.string.share_no_app, Toast.LENGTH_LONG).show()
    }
  }

  fun createAndShare() {
    if (creating != null || picked.isEmpty()) return
    val batch = picked
    creating = 1 to batch.size
    failedNames = emptyList()
    scope.launch {
      val uris = mutableListOf<Uri>()
      val failed = mutableListOf<String>()
      batch.forEachIndexed { index, rec ->
        creating = index + 1 to batch.size
        try {
          uris += withContext(Dispatchers.IO) {
            PayslipPdfGenerator.generatePayslipPdf(
              context = context,
              company = company,
              employee = data.employees.firstOrNull { it.id == rec.employeeId },
              record = rec,
              advances = data.advances,
              advanceTransactions = data.advanceTransactions,
            ).contentUri
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w("SharePayslips", "Payslip PDF failed", e)
          failed += rec.employeeName
        }
      }
      creating = null
      failedNames = failed
      if (failed.isEmpty()) share(uris) else readyUris = uris
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // The text above the button scrolls with the list, so the button stays visible at large text sizes.
      LazyColumn(
        modifier = Modifier.weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.share_slips_title, monthLabel(monthKey)), style = MaterialTheme.typography.titleLarge)
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                stringResource(R.string.share_slips_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp).testTag("share_slips_warning"),
              )
            }
            Text(
              stringResource(R.string.share_slips_drafts_hidden),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              TextButton(
                onClick = { select(records.map { it.id }.toSet()) },
                enabled = creating == null && picked.size < records.size,
                modifier = Modifier.heightIn(min = 48.dp).testTag("share_slips_select_all"),
              ) {
                Text(stringResource(R.string.share_slips_select_all))
              }
              TextButton(
                onClick = { select(emptySet()) },
                enabled = creating == null && picked.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("share_slips_clear"),
              ) {
                Text(stringResource(R.string.share_slips_clear))
              }
            }
          }
        }
        items(records, key = { it.id }) { rec ->
          val checked = rec.id in selectedIds
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .toggleable(value = checked, enabled = creating == null, role = Role.Checkbox) {
                select(if (checked) selectedIds - rec.id else selectedIds + rec.id)
              }
              .testTag("share_slip_${rec.employeeCode}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = creating == null)
            Column(modifier = Modifier.weight(1f)) {
              Text(rec.employeeName, style = MaterialTheme.typography.titleSmall)
              Text(
                "${rec.employeeCode} • ${salaryStatusLabel(rec.paymentStatus)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(formatInr(rec.netPayable), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
          }
        }
      }
      val progress = creating
      Text(
        if (progress != null) {
          stringResource(R.string.share_slips_progress, progress.first, progress.second)
        } else {
          stringResource(R.string.share_slips_selected, picked.size, records.size)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (progress != null) {
        LinearProgressIndicator(
          progress = { progress.first.toFloat() / progress.second },
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (failedNames.isNotEmpty()) {
        FieldValidationText(stringResource(R.string.share_slips_failed, failedNames.joinToString(", ")))
      }
      Button(
        onClick = { if (readyUris.isNotEmpty()) share(readyUris) else createAndShare() },
        enabled = creating == null && picked.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("share_slips_confirm"),
      ) {
        Text(
          if (readyUris.isNotEmpty()) {
            pluralStringResource(R.plurals.share_slips_confirm_rest, readyUris.size, readyUris.size)
          } else {
            pluralStringResource(R.plurals.share_slips_confirm, picked.size, picked.size)
          },
        )
      }
    }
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
  onDeleteDraft: () -> Unit,
  onOpenPayslip: () -> Unit,
  onSendWhatsApp: () -> Unit,
  onSharePayment: (methodLabel: String?) -> Unit,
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
        // Code and days on separate lines so neither is cut at 360 dp and large text.
        listOf(record.employeeCode, payableDaysLabel(record.payableDays)).forEach { line ->
          Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = formatInr(record.netPayable),
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Bold,
        )
        StatusPill(
          text = salaryStatusLabel(record.paymentStatus),
          tone = statusTone,
        )
        if (record.isCustom) {
          StatusPill(text = stringResource(R.string.payroll_custom), tone = PillTone.INFO, modifier = Modifier.testTag("custom_slip_${record.employeeCode}"))
        }
      }
    }

    if (record.carryForwardBalance > 0.0) {
      Text(
        text = stringResource(R.string.payroll_carry_forward, formatInr(record.carryForwardBalance)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    // Quiet inline breakdown strip. The parts add up to the net pay shown above (before carry forward).
    // Wraps at 360 dp and large text instead of squeezing.
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val adj = record.previousPeriodAdjustment
      val deductions = record.expenseDeductions + record.advanceRecovery + record.loanRecovery + record.epfDeduction + record.otherDeductions
      // A zero amount shows as "₹0" with no sign, the same as the payslip.
      listOfNotNull(
        stringResource(R.string.payroll_part_gross, formatInr(record.grossEarnings)),
        stringResource(R.string.payroll_part_reimbursements, signedInr(record.reimbursements)),
        stringResource(R.string.payroll_part_deductions, signedInr(deductions, "−")),
        if (roundMoney(adj) != 0.0) stringResource(R.string.payroll_part_correction, signedInr(adj)) else null,
      ).forEach { part ->
        Text(
          part,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!record.explanationSummary.isNullOrBlank()) {
      TextButton(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Icon(
          if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          if (expanded) stringResource(R.string.payroll_hide_breakdown) else stringResource(R.string.payroll_view_breakdown),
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
            text = PayrollEngine.readableExplanation(record.explanationSummary),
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
            .heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.payroll_adjust))
        }
        if (canApprove) {
          Button(
            onClick = onApprove,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("approve_salary_${record.employeeCode}"),
          ) {
            Text(stringResource(R.string.payroll_approve))
          }
        }
        TextButton(
          onClick = onDeleteDraft,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("delete_draft_${record.employeeCode}"),
        ) {
          Text(stringResource(R.string.payroll_delete_draft), color = MaterialTheme.colorScheme.error)
        }
      } else if (record.paymentStatus == PaymentStatus.APPROVED.name) {
        Button(
          onClick = onMarkPaid,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("mark_paid_${record.employeeCode}"),
        ) {
          Text(stringResource(R.string.payroll_mark_paid))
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
            .heightIn(min = 48.dp)
            .testTag("view_payslip_${record.employeeCode}"),
        ) {
          Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.payroll_payslip))
        }

        // Drafts are not final, so they are not sent to staff.
        if (record.paymentStatus != PaymentStatus.PENDING.name) {
          OutlinedButton(
            onClick = onSendWhatsApp,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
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
                waNotSent -> stringResource(R.string.payroll_whatsapp)
                waFailed -> stringResource(R.string.payroll_retry)
                else -> stringResource(R.string.payroll_send_again)
              },
            )
          }
        }
        if (record.paymentStatus == PaymentStatus.PAID.name) {
          val methodLabel = record.paymentMethod?.takeIf { it.isNotBlank() }?.let { ledgerPaymentMethodLabel(it) }
          TextButton(
            onClick = { onSharePayment(methodLabel) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("share_payment_${record.employeeCode}"),
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.share_payment))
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
        val whatsAppText = stringResource(
          R.string.payroll_whatsapp_status,
          WhatsAppStatus.entries.firstOrNull { it.name == record.whatsappStatus }?.displayLabel() ?: record.whatsappStatus,
        )
        val paidText = stringResource(R.string.payroll_paid_on, record.paymentDate?.let(::formatIsoDateForDisplay).orEmpty())
        val razorpayText = stringResource(R.string.payroll_razorpay_payment, record.razorpayPaymentId.orEmpty())
        Text(
          buildString {
            append(whatsAppText)
            if (!record.paymentDate.isNullOrBlank()) {
              append(" • ")
              append(paidText)
              if (!record.paymentMethod.isNullOrBlank()) append(" (${ledgerPaymentMethodLabel(record.paymentMethod)})")
            }
            if (!record.razorpayPaymentId.isNullOrBlank()) {
              append("\n")
              append(razorpayText)
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        if (record.paymentStatus == PaymentStatus.APPROVED.name) {
          TextButton(
            onClick = onReopen,
            modifier = Modifier.heightIn(min = 48.dp).testTag("reopen_salary_${record.employeeCode}"),
          ) {
            Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.payroll_reopen))
          }
        } else if (record.paymentStatus == PaymentStatus.PAID.name) {
          TextButton(
            onClick = onCorrect,
            modifier = Modifier.heightIn(min = 48.dp).testTag("correct_salary_${record.employeeCode}"),
          ) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.payroll_correction))
          }
        }
      }
    }

    corrections.forEach { c ->
      Text(
        if (c.appliedPayrollId == record.id) {
          stringResource(R.string.payroll_correction_included, monthLabel(c.sourcePeriodKey), formatInr(c.amount), c.reason)
        } else if (c.status == "APPLIED") {
          stringResource(R.string.payroll_correction_applied, formatInr(c.amount), c.reason)
        } else {
          stringResource(R.string.payroll_correction_pending, formatInr(c.amount), c.reason)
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
  onConfirm: (Double, String, (String?) -> Unit) -> Unit,
) {
  var amountText by remember { mutableStateOf("") }
  var reason by remember { mutableStateOf("") }
  var recover by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var submitError by remember { mutableStateOf<String?>(null) }
  val amount = amountText.toDoubleOrNull()
  val valid = amount != null && amount != 0.0 && reason.trim().length >= 3
  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.payroll_correction_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          stringResource(R.string.payroll_correction_message, record.employeeName, monthLabel(record.periodKey)),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          FilterChip(
            selected = !recover,
            onClick = { recover = false },
            label = { Text(stringResource(R.string.payroll_add_to_pay)) },
            modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton }.testTag("correction_add_chip"),
          )
          FilterChip(
            selected = recover,
            onClick = { recover = true },
            label = { Text(stringResource(R.string.payroll_recover_from_pay)) },
            modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton }.testTag("correction_recover_chip"),
          )
        }
        OutlinedTextField(
          value = amountText,
          onValueChange = { v -> amountText = v.filter { c -> c.isDigit() || c == '.' } },
          label = { Text(stringResource(R.string.payroll_amount_label)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("correction_amount_input"),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text(stringResource(R.string.payroll_reason_required)) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("correction_reason_input"),
        )
        FieldValidationText(submitError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (amount != null && !isSubmitting) {
            isSubmitting = true
            submitError = null
            onConfirm(if (recover) -amount else amount, reason.trim()) { err ->
              isSubmitting = false
              if (err == null) onDismiss() else submitError = err
            }
          }
        },
        enabled = valid && !isSubmitting,
        shape = RoundedCornerShape(10.dp),
      ) { Text(if (isSubmitting) stringResource(R.string.payroll_saving) else stringResource(R.string.payroll_save_correction)) }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.payroll_cancel)) } },
  )
}

@Composable
private fun PayrollAdjustmentDialog(
  record: PayrollRecord,
  linkedCorrections: Double,
  maxAdvanceDue: Double,
  company: Company?,
  employee: Employee?,
  onDismiss: () -> Unit,
  onSave: (PayrollAdjustments, (String?) -> Unit) -> Unit,
) {
  var isSubmitting by remember { mutableStateOf(false) }
  var submitError by remember { mutableStateOf<String?>(null) }
  var bonus by remember { mutableStateOf(plainAmount(record.bonusAmount)) }
  var incentive by remember { mutableStateOf(plainAmount(record.incentiveAmount)) }
  var otherAdd by remember { mutableStateOf(plainAmount(record.otherAdditions)) }
  var advRec by remember { mutableStateOf(plainAmount(record.advanceRecovery)) }
  var loanRec by remember { mutableStateOf(plainAmount(record.loanRecovery)) }
  var otherDed by remember { mutableStateOf(plainAmount(record.otherDeductions)) }
  val prevAdjStart = roundMoney(record.previousPeriodAdjustment - linkedCorrections)
  var prevAdj by remember { mutableStateOf(plainAmount(kotlin.math.abs(prevAdjStart))) }
  var prevRecover by remember { mutableStateOf(prevAdjStart < 0.0) }
  var reason by remember { mutableStateOf(record.adjustmentReason ?: "") }
  val adjustments = AdjustmentPreviewCalc.parse(bonus, incentive, otherAdd, advRec, loanRec, otherDed, prevAdj, prevRecover, reason)
  val amountsValid = adjustments != null
  val preview = if (adjustments != null && company != null && employee != null) {
    AdjustmentPreviewCalc.preview(record, company, employee, maxAdvanceDue, linkedCorrections, adjustments)
  } else null
  val recoveryTooHigh = preview?.recoveryTooHigh == true

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.payroll_adjust_title, record.employeeName)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = bonus,
            onValueChange = { bonus = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.payroll_bonus_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = incentive,
            onValueChange = { incentive = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.payroll_incentive_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = otherAdd,
          onValueChange = { otherAdd = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text(stringResource(R.string.payroll_other_additions_label)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = advRec,
          onValueChange = { advRec = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text(stringResource(R.string.payroll_advance_recovery_label)) },
          isError = recoveryTooHigh,
          supportingText = {
            val max = formatInr(preview?.maxRecovery ?: maxAdvanceDue)
            Text(if (recoveryTooHigh) stringResource(R.string.payroll_adjust_recovery_too_high, max) else stringResource(R.string.payroll_up_to, max))
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = loanRec,
            onValueChange = { loanRec = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.payroll_loan_recovery_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = otherDed,
            onValueChange = { otherDed = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text(stringResource(R.string.payroll_other_deductions_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          FilterChip(
            selected = !prevRecover,
            onClick = { prevRecover = false },
            label = { Text(stringResource(R.string.payroll_add_to_pay)) },
            modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton }.testTag("prev_adj_add_chip"),
          )
          FilterChip(
            selected = prevRecover,
            onClick = { prevRecover = true },
            label = { Text(stringResource(R.string.payroll_recover_from_pay)) },
            modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton }.testTag("prev_adj_recover_chip"),
          )
        }
        OutlinedTextField(
          value = prevAdj,
          onValueChange = { prevAdj = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text(stringResource(R.string.payroll_correction_label)) },
          supportingText = { Text(stringResource(R.string.payroll_carried_from_last_month)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text(stringResource(R.string.payroll_reason_required)) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        if (!amountsValid) FieldValidationText(stringResource(R.string.payroll_amounts_invalid))
        preview?.let {
          Text(
            stringResource(R.string.payroll_adjust_new_net_pay, formatInr(it.netPay)),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("adjust_new_net_pay"),
          )
        }
        FieldValidationText(submitError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting || recoveryTooHigh) return@Button
          val adj = adjustments ?: return@Button
          isSubmitting = true
          submitError = null
          onSave(adj) { err ->
            isSubmitting = false
            if (err == null) onDismiss() else submitError = err
          }
        },
        enabled = reason.isNotBlank() && amountsValid && !recoveryTooHigh && !isSubmitting,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(if (isSubmitting) stringResource(R.string.payroll_saving) else stringResource(R.string.payroll_apply))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.payroll_cancel)) } },
  )
}

@Composable
private fun MarkPaidDialog(
  record: PayrollRecord,
  razorpayEnv: RazorpayEnvironment,
  onDismiss: () -> Unit,
  onConfirm: (String, (String?) -> Unit) -> Unit,
) {
  var method by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }
  var submitError by remember { mutableStateOf<String?>(null) }
  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.payroll_record_payment)) },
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
              label = { Text(ledgerPaymentMethodLabel(m), maxLines = 1) },
              modifier = Modifier.testTag("pay_method_${m.lowercase()}"),
            )
          }
        }
        if (method == "RAZORPAY") {
          Text(
            text = stringResource(R.string.payroll_razorpay_opens, formatInr(record.netPayable)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        FieldValidationText(submitError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          method?.let { m ->
            if (!isSubmitting) {
              isSubmitting = true
              submitError = null
              onConfirm(m) { err ->
                isSubmitting = false
                if (err == null) onDismiss() else submitError = err
              }
            }
          }
        },
        enabled = method != null && !isSubmitting,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("confirm_mark_paid_button"),
      ) {
        Text(
          when {
            isSubmitting -> stringResource(R.string.payroll_saving)
            method == "RAZORPAY" -> stringResource(R.string.payroll_pay_with_razorpay)
            else -> stringResource(R.string.payroll_confirm_paid)
          },
        )
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.payroll_cancel)) } },
  )
}

@Composable
private fun ReversePayrollDialog(
  record: PayrollRecord,
  title: String = stringResource(R.string.payroll_reverse_title),
  message: String = stringResource(R.string.payroll_reverse_message, record.employeeName),
  confirmLabel: String = stringResource(R.string.payroll_reverse),
  onDismiss: () -> Unit,
  onConfirm: (String, (String?) -> Unit) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  var submitError by remember { mutableStateOf<String?>(null) }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val reasonFocus = remember { FocusRequester() }
  val reasonFieldLabel = stringResource(R.string.payroll_reversal_reason)
  val reasonExample = stringResource(R.string.payroll_reversal_example)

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
                fieldLabel = reasonFieldLabel,
                value = it,
                minLength = 3,
                maxLength = 250,
                example = reasonExample,
              ).errorMessage
            }
          },
          label = { Text(stringResource(R.string.payroll_reason_required)) },
          placeholder = { Text(stringResource(R.string.payroll_reversal_placeholder)) },
          isError = reasonError != null,
          supportingText = { FieldValidationText(reasonError) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(reasonFocus),
        )
        FieldValidationText(submitError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val v = FormValidators.validateRequiredText(
            fieldLabel = reasonFieldLabel,
            value = reason,
            minLength = 3,
            maxLength = 250,
            example = reasonExample,
          )
          reasonError = v.errorMessage
          if (!v.isValid) {
            runCatching { reasonFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          submitError = null
          onConfirm(reason.trim()) { err ->
            isSubmitting = false
            if (err == null) onDismiss() else submitError = err
          }
        },
        enabled = !isSubmitting,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      ) {
        Text(if (isSubmitting) stringResource(R.string.payroll_saving) else confirmLabel)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.payroll_cancel)) } },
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
            contentDescription = stringResource(R.string.payroll_logo_description, branding.headerTitle),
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
            stringResource(R.string.payroll_payslip_month, monthLabel(record.periodKey)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = salaryStatusLabel(record.paymentStatus),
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
          // Zero parts are left out, so the line stays short.
          listOfNotNull(
            payableDaysLabel(record.payableDays),
            stringResource(R.string.payroll_present_days, plainNumber(record.presentDays)),
            record.halfDays.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.payroll_half_days, it.toInt(), it.toInt()) },
            record.absentDays.takeIf { it > 0 }?.let { stringResource(R.string.payroll_absent_days, it.toInt()) },
            record.overtimeHours.takeIf { it > 0.0 }?.let { pluralStringResource(R.plurals.payroll_overtime_hours, if (it == 1.0) 1 else 2, plainNumber(it)) },
          ).joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      MinimalCard(contentPadding = 16.dp) {
        SlipLine(stringResource(R.string.payroll_line_base_pay), record.baseEarnings)
        SlipLine(stringResource(R.string.payroll_line_overtime), record.overtimeEarnings)
        SlipLine(stringResource(R.string.payroll_line_additions), record.bonusAmount + record.incentiveAmount + record.otherAdditions)
        HairlineDivider()
        SlipLine(stringResource(R.string.payroll_line_gross), record.grossEarnings, bold = true)
        SlipLine(stringResource(R.string.payroll_line_reimbursements), record.reimbursements)
        if (record.expenseDeductions > 0) SlipLine(stringResource(R.string.payroll_line_expense_deductions), -record.expenseDeductions)
        if (record.previousPeriodAdjustment != 0.0) SlipLine(stringResource(R.string.payroll_line_correction), record.previousPeriodAdjustment)
        SlipLine(stringResource(R.string.payroll_line_advance_recovery), -record.advanceRecovery)
        SlipLine(stringResource(R.string.payroll_line_loan_other), -(record.loanRecovery + record.otherDeductions))
        if (record.epfDeduction > 0) SlipLine(stringResource(R.string.payroll_line_epf), -record.epfDeduction)
        HairlineDivider()
        SlipLine(stringResource(R.string.payroll_line_net_pay), record.netPayable, bold = true, highlight = true)
      }

      if (advSummary.hasContent) {
        MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("payslip_advance_summary")) {
          Text(stringResource(R.string.payroll_advance_summary), style = MaterialTheme.typography.titleSmall)
          val deductedLabel = advSummary.deductionDate?.let { stringResource(R.string.payroll_deducted_in_payslip_on, it) }
            ?: stringResource(R.string.payroll_deducted_in_payslip)
          SlipLine(deductedLabel, advSummary.deductedInStatement)
          SlipLine(
            if (advSummary.isProjected) stringResource(R.string.payroll_balance_after_salary) else stringResource(R.string.payroll_balance_after_deduction),
            advSummary.remainingBalanceAfter,
            bold = true,
          )
          advSummary.lines.forEach { line ->
            Text(
              stringResource(
                R.string.payroll_advance_line,
                formatIsoDateForDisplay(line.deductionDate),
                formatInr(line.amountDeducted),
                formatInr(line.remainingAfter),
              ),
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
          Text(stringResource(R.string.payroll_open_pdf))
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
            Text(if (waNotSent) stringResource(R.string.payroll_whatsapp) else stringResource(R.string.payroll_send_again), maxLines = 1)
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

/** The stored PENDING status is shown to people as "Draft". */
@Composable
internal fun salaryStatusLabel(status: String): String = when (status) {
  PaymentStatus.PENDING.name -> stringResource(R.string.payroll_status_draft)
  PaymentStatus.APPROVED.name -> stringResource(R.string.payroll_status_approved)
  PaymentStatus.PAID.name -> stringResource(R.string.payroll_status_paid)
  PaymentStatus.REVERSED.name -> stringResource(R.string.payroll_status_reversed)
  else -> status.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
}

/** "1 payable day", "1.5 payable days". Only exactly 1 is singular. */
@Composable
private fun payableDaysLabel(days: Double): String =
  // shortcut: English plural rule only (exactly 1 -> one, else other); revisit if a translation is added.
  pluralStringResource(R.plurals.payroll_payable_days, if (days == 1.0) 1 else 2, plainNumber(days))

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
