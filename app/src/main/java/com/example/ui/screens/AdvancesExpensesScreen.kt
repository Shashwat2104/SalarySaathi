package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.RecoveryMode
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.LocationAndImageHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancesExpensesScreen(
  data: CompanyWorkspaceData,
  onDisburseAdvance: (Advance) -> Unit,
  onReviewAdvanceRequest: (Advance, Boolean, String?) -> Unit,
  onRecordRepayment: (Advance, Double, String) -> Unit,
  onSubmitExpense: (Expense) -> Unit,
  onApproveExpense: (Expense) -> Unit,
  onRejectExpense: (Expense, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableStateOf(0) } // 0 = Advances, 1 = Expenses
  var showAdvanceSheet by remember { mutableStateOf(false) }
  var showExpenseSheet by remember { mutableStateOf(false) }
  var repayTarget by remember { mutableStateOf<Advance?>(null) }
  var rejectAdvanceTarget by remember { mutableStateOf<Advance?>(null) }
  var rejectTarget by remember { mutableStateOf<Expense?>(null) }

  val activeStaff = remember(data.employees) {
    data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      if (activeStaff.isNotEmpty()) {
        FloatingActionButton(
          onClick = {
            if (selectedTab == 0) showAdvanceSheet = true else showExpenseSheet = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.testTag(if (selectedTab == 0) "add_advance_fab" else "add_expense_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = if (selectedTab == 0) "Give advance" else "Submit expense")
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
    ) {
      Spacer(Modifier.height(6.dp))
      Text("Finance", style = MaterialTheme.typography.headlineSmall)
      Spacer(Modifier.height(10.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(0, 2),
          modifier = Modifier.testTag("tab_advances"),
        ) {
          Text("Advances")
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(1, 2),
          modifier = Modifier.testTag("tab_expenses"),
        ) {
          Text("Expenses")
        }
      }
      Spacer(Modifier.height(12.dp))

      if (selectedTab == 0) {
        val totalOutstanding = data.advances.filter { it.status == AdvanceStatus.ACTIVE.name }.sumOf { it.remainingBalance }
        MinimalCard(contentPadding = 16.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Outstanding Advances", style = MaterialTheme.typography.titleSmall)
              Text(
                "Auto-recovered safely in payroll",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              formatInr(totalOutstanding),
              style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
              fontWeight = FontWeight.Bold,
            )
          }
        }
        Spacer(Modifier.height(12.dp))

        if (data.advances.isEmpty()) {
          MinimalEmptyState(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = "No salary advances",
            subtitle = "Tap + to give a staff advance with automatic recovery.",
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(data.advances, key = { it.id }) { adv ->
              AdvanceCard(
                advance = adv,
                onRepay = { repayTarget = adv },
                onApproveRequest = { onReviewAdvanceRequest(adv, true, null) },
                onRejectRequest = { rejectAdvanceTarget = adv },
              )
            }
          }
        }
      } else {
        val pendingTotal = data.expenses.filter {
          it.status == ExpenseStatus.PENDING_MANAGER.name || it.status == ExpenseStatus.PENDING_OWNER.name
        }.sumOf { it.amount }
        val approvedTotal = data.expenses.filter { it.status == ExpenseStatus.APPROVED.name }.sumOf { it.amount }
        MinimalCard(contentPadding = 16.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text("Pending Review", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(formatInr(pendingTotal), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Approved for Payroll", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                formatInr(approvedTotal),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
        Spacer(Modifier.height(12.dp))

        if (data.expenses.isEmpty()) {
          MinimalEmptyState(
            icon = Icons.Outlined.ReceiptLong,
            title = "No expense claims",
            subtitle = "Tap + to log a staff-paid bill or expense claim.",
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(data.expenses, key = { it.id }) { exp ->
              ExpenseCard(
                expense = exp,
                onApprove = { onApproveExpense(exp) },
                onReject = { rejectTarget = exp },
              )
            }
          }
        }
      }
    }
  }

  if (showAdvanceSheet) {
    DisburseAdvanceSheet(
      employees = activeStaff,
      onDismiss = { showAdvanceSheet = false },
      onSave = { adv ->
        onDisburseAdvance(adv)
        showAdvanceSheet = false
      },
    )
  }

  if (showExpenseSheet) {
    SubmitExpenseSheet(
      employees = activeStaff,
      onDismiss = { showExpenseSheet = false },
      onSave = { exp ->
        onSubmitExpense(exp)
        showExpenseSheet = false
      },
    )
  }

  repayTarget?.let { adv ->
    ManualRepaymentDialog(
      advance = adv,
      onDismiss = { repayTarget = null },
      onConfirm = { amt, note ->
        onRecordRepayment(adv, amt, note)
        repayTarget = null
      },
    )
  }

  rejectAdvanceTarget?.let { adv ->
    ReasonPromptDialog(
      title = "Decline Advance",
      subtitle = "${adv.employeeName} • ${formatInr(adv.amount)}",
      label = "Rejection Reason *",
      onDismiss = { rejectAdvanceTarget = null },
      onConfirm = { reason ->
        onReviewAdvanceRequest(adv, false, reason)
        rejectAdvanceTarget = null
      },
    )
  }

  rejectTarget?.let { exp ->
    RejectExpenseDialog(
      expense = exp,
      onDismiss = { rejectTarget = null },
      onConfirm = { reason ->
        onRejectExpense(exp, reason)
        rejectTarget = null
      },
    )
  }
}

@Composable
private fun AdvanceCard(
  advance: Advance,
  onRepay: () -> Unit,
  onApproveRequest: () -> Unit,
  onRejectRequest: () -> Unit,
) {
  MinimalCard(contentPadding = 14.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(advance.employeeName, style = MaterialTheme.typography.titleSmall)
        Text(
          "${advance.disbursementDate} • ${advance.recoveryMode.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = when (advance.status) {
          AdvanceStatus.SETTLED.name -> "Settled"
          AdvanceStatus.REJECTED.name -> "Declined"
          AdvanceStatus.PENDING_OWNER.name -> "Requested"
          else -> "Active"
        },
        tone = when (advance.status) {
          AdvanceStatus.SETTLED.name -> PillTone.SUCCESS
          AdvanceStatus.REJECTED.name -> PillTone.DANGER
          AdvanceStatus.PENDING_OWNER.name -> PillTone.INFO
          else -> PillTone.WARNING
        },
      )
    }

    if (!advance.recoveryStartMonth.isNullOrBlank()) {
      Text(
        "Recovery starts ${monthLabel(advance.recoveryStartMonth)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (!advance.reason.isNullOrBlank()) {
      Text(advance.reason, style = MaterialTheme.typography.bodySmall)
    }
    if (!advance.rejectionReason.isNullOrBlank()) {
      Text(
        "Declined: ${advance.rejectionReason}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    if (advance.status == AdvanceStatus.PENDING_OWNER.name) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          formatInr(advance.amount),
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onRejectRequest,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("reject_advance_button"),
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Decline")
          }
          Button(
            onClick = onApproveRequest,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("approve_advance_button"),
          ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Approve")
          }
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            "Due ${formatInr(advance.remainingBalance)}",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            fontWeight = FontWeight.Bold,
          )
          Text(
            "of ${formatInr(advance.amount)} (Recovered ${formatInr(advance.recoveredAmount)})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (advance.status == AdvanceStatus.ACTIVE.name && advance.remainingBalance > 0.0) {
          OutlinedButton(onClick = onRepay, shape = RoundedCornerShape(10.dp)) {
            Text("Repay")
          }
        }
      }
    }
  }
}

@Composable
private fun ExpenseCard(
  expense: Expense,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  MinimalCard(contentPadding = 14.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(expense.employeeName, style = MaterialTheme.typography.titleSmall)
        Text(
          "${expense.category} • ${expense.description}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          expense.transactionDate,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        formatInr(expense.amount),
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
        fontWeight = FontWeight.Bold,
      )
    }

    if (!expense.receiptBase64.isNullOrBlank() || !expense.receiptUri.isNullOrBlank()) {
      PhotoThumbnail(
        base64 = expense.receiptBase64,
        uriString = expense.receiptUri,
        contentDescription = "Expense bill receipt",
        modifier = Modifier
          .fillMaxWidth()
          .height(110.dp)
          .clip(RoundedCornerShape(10.dp)),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StatusPill(
        text = expenseStageLabel(expense.status),
        tone = when (expense.status) {
          ExpenseStatus.APPROVED.name, ExpenseStatus.REIMBURSED.name -> PillTone.SUCCESS
          ExpenseStatus.REJECTED.name -> PillTone.DANGER
          else -> PillTone.WARNING
        },
      )

      if (expense.status == ExpenseStatus.PENDING_MANAGER.name || expense.status == ExpenseStatus.PENDING_OWNER.name) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onReject,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("reject_expense_button"),
          ) {
            Text("Reject")
          }
          Button(
            onClick = onApprove,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("approve_expense_button"),
          ) {
            Text("Approve")
          }
        }
      }
    }
    if (!expense.rejectionReason.isNullOrBlank()) {
      Text(
        "Rejected: ${expense.rejectionReason}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisburseAdvanceSheet(
  employees: List<Employee>,
  onDismiss: () -> Unit,
  onSave: (Advance) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedEmployee by remember { mutableStateOf(employees.firstOrNull()) }
  var amountText by remember { mutableStateOf("") }
  var dateText by remember { mutableStateOf(currentDateIso()) }
  var recoveryMode by remember { mutableStateOf(RecoveryMode.FIXED_INSTALLMENT.name) }
  var installmentText by remember { mutableStateOf("") }
  var reason by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Give Advance", style = MaterialTheme.typography.headlineSmall)
      Text("Select Staff", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        employees.forEach { emp ->
          FilterChip(
            selected = selectedEmployee?.id == emp.id,
            onClick = { selectedEmployee = emp },
            label = { Text(emp.name, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
        label = { Text("Amount (₹) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("advance_amount_input"),
      )

      CalendarDatePickerField(
        value = dateText,
        onDateSelected = { dateText = it },
        label = "Disbursement Date",
        testTagName = "advance_date_picker",
        modifier = Modifier.fillMaxWidth(),
      )

      Text("Recovery Plan", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        RecoveryMode.entries.forEach { mode ->
          FilterChip(
            selected = recoveryMode == mode.name,
            onClick = { recoveryMode = mode.name },
            label = { Text(mode.label, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      if (recoveryMode == RecoveryMode.FIXED_INSTALLMENT.name) {
        OutlinedTextField(
          value = installmentText,
          onValueChange = { installmentText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Monthly Installment (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      OutlinedTextField(
        value = reason,
        onValueChange = { reason = it },
        label = { Text("Note (Optional)") },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Button(
          onClick = {
            val emp = selectedEmployee ?: return@Button
            val amt = amountText.toDoubleOrNull() ?: 0.0
            val inst = installmentText.toDoubleOrNull() ?: amt
            onSave(
              Advance(
                employeeId = emp.id,
                employeeName = emp.name,
                amount = amt,
                recoveredAmount = 0.0,
                remainingBalance = amt,
                disbursementDate = dateText.trim().ifBlank { currentDateIso() },
                recoveryMode = recoveryMode,
                installmentAmount = if (recoveryMode == RecoveryMode.FIXED_INSTALLMENT.name) inst else amt,
                reason = reason.trim().takeIf { it.isNotEmpty() },
              )
            )
          },
          enabled = selectedEmployee != null && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("save_advance_button"),
        ) {
          Text("Save Advance")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubmitExpenseSheet(
  employees: List<Employee>,
  onDismiss: () -> Unit,
  onSave: (Expense) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedEmployee by remember { mutableStateOf(employees.firstOrNull()) }
  var category by remember { mutableStateOf(ExpenseCategory.MISCELLANEOUS.name) }
  var description by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var dateText by remember { mutableStateOf(currentDateIso()) }
  var receiptUri by remember { mutableStateOf<Uri?>(null) }
  var receiptBase64 by remember { mutableStateOf<String?>(null) }
  var receiptError by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri ->
      receiptUri = uri
      if (uri != null) {
        scope.launch {
          runCatching {
            LocationAndImageHelper.compressUriToBase64(context, uri)
          }.onSuccess { b64 ->
            receiptBase64 = b64
            receiptError = null
          }.onFailure { err ->
            receiptError = err.localizedMessage ?: "Failed to process receipt image."
          }
        }
      }
    },
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Add Expense", style = MaterialTheme.typography.headlineSmall)

      Text("Staff Member", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        employees.forEach { emp ->
          FilterChip(
            selected = selectedEmployee?.id == emp.id,
            onClick = { selectedEmployee = emp },
            label = { Text(emp.name, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      Text("Category", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExpenseCategory.entries.forEach { cat ->
          FilterChip(
            selected = category == cat.name,
            onClick = { category = cat.name },
            label = { Text(cat.label, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      OutlinedTextField(
        value = description,
        onValueChange = { description = it },
        label = { Text("Description *") },
        placeholder = { Text("e.g. Fuel or site materials") },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("expense_description_input"),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Amount (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("expense_amount_input"),
        )
        CalendarDatePickerField(
          value = dateText,
          onDateSelected = { dateText = it },
          label = "Date",
          testTagName = "expense_date_picker",
          modifier = Modifier.weight(1f),
        )
      }

      OutlinedButton(
        onClick = {
          photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (receiptUri == null) "Attach Bill Photo (Optional)" else "Change Bill Photo")
      }

      if (receiptBase64 != null || receiptUri != null) {
        PhotoThumbnail(
          base64 = receiptBase64,
          uriString = receiptUri?.toString(),
          contentDescription = "Selected receipt",
          modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp)),
        )
      }
      if (!receiptError.isNullOrBlank()) {
        Text(receiptError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Button(
          onClick = {
            val emp = selectedEmployee ?: return@Button
            val amt = amountText.toDoubleOrNull() ?: 0.0
            onSave(
              Expense(
                staffUid = emp.staffUid,
                employeeId = emp.id,
                employeeName = emp.name,
                category = category,
                description = description.trim(),
                amount = amt,
                transactionDate = dateText.trim().ifBlank { currentDateIso() },
                receiptUri = receiptUri?.toString(),
                receiptBase64 = receiptBase64,
                status = ExpenseStatus.APPROVED.name,
              )
            )
          },
          enabled = selectedEmployee != null && description.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("save_expense_button"),
        ) {
          Text("Save Expense")
        }
      }
    }
  }
}

@Composable
private fun ManualRepaymentDialog(
  advance: Advance,
  onDismiss: () -> Unit,
  onConfirm: (Double, String) -> Unit,
) {
  var amountText by remember { mutableStateOf(advance.remainingBalance.toInt().toString()) }
  var note by remember { mutableStateOf("") }
  val parsed = amountText.toDoubleOrNull() ?: 0.0
  val valid = parsed > 0.0 && parsed <= advance.remainingBalance

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Repayment") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Balance due: ${formatInr(advance.remainingBalance)}")
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Amount (₹)") },
          isError = amountText.isNotEmpty() && !valid,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note") },
          placeholder = { Text("Cash / UPI") },
          shape = RoundedCornerShape(12.dp),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(parsed, note) }, enabled = valid) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun RejectExpenseDialog(
  expense: Expense,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Reject Expense") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${expense.employeeName} • ${formatInr(expense.amount)}")
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reason *") },
          placeholder = { Text("e.g. Missing receipt") },
          shape = RoundedCornerShape(12.dp),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(reason.trim()) }, enabled = reason.isNotBlank()) {
        Text("Reject")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
