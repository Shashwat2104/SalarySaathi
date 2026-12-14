package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.RecoveryMode
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.model.nextMonthKey
import com.example.data.model.roundMoney
import com.example.domain.FormValidators
import com.example.ui.components.AdvanceHistoryList
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.ExpenseSettlementPicker
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.PillTone
import com.example.ui.components.ScreenTopHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.expenseSettlementLine
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.AppErrorHandler
import com.example.utils.LocationAndImageHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancesExpensesScreen(
  data: CompanyWorkspaceData,
  onDisburseAdvance: (Advance, (String?) -> Unit) -> Unit,
  onReviewAdvanceRequest: (Advance, Boolean, String?) -> Unit,
  onApproveAdvanceRequest: (advance: Advance, approvedAmount: Double, fromCurrentMonth: Boolean) -> Unit,
  onRecordRepayment: (Advance, Double, String, (String?) -> Unit) -> Unit,
  onSubmitExpense: (Expense, (String?) -> Unit) -> Unit,
  onApproveExpense: (Expense) -> Unit,
  onRejectExpense: (Expense, String) -> Unit,
  requestedTabEvent: Pair<Int, Long>? = null,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Advances, 1 = Expenses
  LaunchedEffect(requestedTabEvent) {
    requestedTabEvent?.let { (target, _) ->
      selectedTab = target.coerceIn(0, 1)
    }
  }
  var advanceFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, REQUESTED, ACTIVE, SETTLED
  var expenseFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, PENDING, APPROVED, REJECTED
  var showAdvanceSheet by remember { mutableStateOf(false) }
  var showExpenseSheet by remember { mutableStateOf(false) }
  var repayTarget by remember { mutableStateOf<Advance?>(null) }
  var rejectAdvanceTarget by remember { mutableStateOf<Advance?>(null) }
  var approveAdvanceTarget by remember { mutableStateOf<Advance?>(null) }
  var rejectTarget by remember { mutableStateOf<Expense?>(null) }

  val activeStaff = remember(data.employees) {
    data.employees.filter { it.status == EmployeeStatus.ACTIVE.name }
  }

  val filteredAdvances = remember(data.advances, advanceFilter) {
    when (advanceFilter) {
      "REQUESTED" -> data.advances.filter { it.status == AdvanceStatus.PENDING_OWNER.name }
      "ACTIVE" -> data.advances.filter { it.status == AdvanceStatus.ACTIVE.name }
      "SETTLED" -> data.advances.filter { it.status == AdvanceStatus.SETTLED.name || it.status == AdvanceStatus.REJECTED.name }
      else -> data.advances
    }
  }

  val filteredExpenses = remember(data.expenses, expenseFilter) {
    when (expenseFilter) {
      "PENDING" -> data.expenses.filter {
        it.status == ExpenseStatus.PENDING_MANAGER.name || it.status == ExpenseStatus.PENDING_OWNER.name
      }
      "APPROVED" -> data.expenses.filter {
        it.status == ExpenseStatus.APPROVED.name || it.status == ExpenseStatus.REIMBURSED.name
      }
      "REJECTED" -> data.expenses.filter { it.status == ExpenseStatus.REJECTED.name }
      else -> data.expenses
    }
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
      ScreenTopHeader(
        title = "Finance",
        trailing = { notificationBell() },
      )
      Spacer(Modifier.height(10.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(0, 2),
          modifier = Modifier.heightIn(min = 48.dp).testTag("tab_advances"),
        ) {
          Text("Advances")
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(1, 2),
          modifier = Modifier.heightIn(min = 48.dp).testTag("tab_expenses"),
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
            Column(modifier = Modifier.weight(1f)) {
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
        Spacer(Modifier.height(10.dp))

        if (data.advances.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              "ALL" to "All (${data.advances.size})",
              "REQUESTED" to "Requested (${data.advances.count { it.status == AdvanceStatus.PENDING_OWNER.name }})",
              "ACTIVE" to "Active (${data.advances.count { it.status == AdvanceStatus.ACTIVE.name }})",
              "SETTLED" to "Closed (${data.advances.count { it.status == AdvanceStatus.SETTLED.name || it.status == AdvanceStatus.REJECTED.name }})",
            ).forEach { (key, label) ->
              FilterChip(
                selected = advanceFilter == key,
                onClick = { advanceFilter = key },
                label = { Text(label, maxLines = 1) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("advances_filter_${key.lowercase()}"),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
          contentPadding = PaddingValues(bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (data.advances.isEmpty()) {
            item(key = "empty_advances") {
              MinimalEmptyState(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "No salary advances",
                subtitle = "Tap + to give a staff advance with automatic recovery.",
              )
            }
          } else if (filteredAdvances.isEmpty()) {
            item(key = "empty_advances_filter") {
              MinimalEmptyState(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "No advances in this filter",
                subtitle = "Switch back to All to see every advance record.",
                actionLabel = "Show All",
                onAction = { advanceFilter = "ALL" },
              )
            }
          } else {
            items(filteredAdvances, key = { it.id }) { adv ->
              AdvanceCard(
                advance = adv,
                transactions = data.advanceTransactions.filter { it.advanceId == adv.id },
                onRepay = { repayTarget = adv },
                onApproveRequest = { approveAdvanceTarget = adv },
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
        Spacer(Modifier.height(10.dp))

        if (data.expenses.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              "ALL" to "All (${data.expenses.size})",
              "PENDING" to "Pending (${data.expenses.count { it.status == ExpenseStatus.PENDING_MANAGER.name || it.status == ExpenseStatus.PENDING_OWNER.name }})",
              "APPROVED" to "Approved (${data.expenses.count { it.status == ExpenseStatus.APPROVED.name || it.status == ExpenseStatus.REIMBURSED.name }})",
              "REJECTED" to "Rejected (${data.expenses.count { it.status == ExpenseStatus.REJECTED.name }})",
            ).forEach { (key, label) ->
              FilterChip(
                selected = expenseFilter == key,
                onClick = { expenseFilter = key },
                label = { Text(label, maxLines = 1) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("expenses_filter_${key.lowercase()}"),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
          contentPadding = PaddingValues(bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (data.expenses.isEmpty()) {
            item(key = "empty_expenses") {
              MinimalEmptyState(
                icon = Icons.Outlined.ReceiptLong,
                title = "No expense claims",
                subtitle = "Tap + to log a staff-paid bill or expense claim.",
              )
            }
          } else if (filteredExpenses.isEmpty()) {
            item(key = "empty_expenses_filter") {
              MinimalEmptyState(
                icon = Icons.Outlined.ReceiptLong,
                title = "No expenses in this filter",
                subtitle = "Switch back to All to see every expense claim.",
                actionLabel = "Show All",
                onAction = { expenseFilter = "ALL" },
              )
            }
          } else {
            items(filteredExpenses, key = { it.id }) { exp ->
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
      onSave = { adv, onResult ->
        onDisburseAdvance(adv) { err ->
          onResult(err)
          if (err == null) showAdvanceSheet = false
        }
      },
    )
  }

  if (showExpenseSheet) {
    SubmitExpenseSheet(
      employees = activeStaff,
      onDismiss = { showExpenseSheet = false },
      onSave = { exp, onResult ->
        onSubmitExpense(exp) { err ->
          onResult(err)
          if (err == null) showExpenseSheet = false
        }
      },
    )
  }

  repayTarget?.let { adv ->
    ManualRepaymentDialog(
      advance = adv,
      onDismiss = { repayTarget = null },
      onConfirm = { amt, note, onResult ->
        onRecordRepayment(adv, amt, note) { err ->
          onResult(err)
          if (err == null) repayTarget = null
        }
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

  approveAdvanceTarget?.let { adv ->
    ApproveAdvanceDialog(
      advance = adv,
      onDismiss = { approveAdvanceTarget = null },
      onConfirm = { amount, fromCurrentMonth ->
        onApproveAdvanceRequest(adv, amount, fromCurrentMonth)
        approveAdvanceTarget = null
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
  transactions: List<AdvanceTransaction>,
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
          "${formatIsoDateForDisplay(advance.disbursementDate)} • ${RecoveryMode.entries.firstOrNull { it.name == advance.recoveryMode }?.label ?: advance.recoveryMode}",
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
    val requested = advance.requestedAmount
    if (requested != null && requested != advance.amount && advance.status != AdvanceStatus.PENDING_OWNER.name) {
      Text(
        "Requested ${formatInr(requested)} • Approved ${formatInr(advance.amount)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
            modifier = Modifier.heightIn(min = 48.dp).testTag("reject_advance_button"),
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Decline")
          }
          Button(
            onClick = onApproveRequest,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("approve_advance_button"),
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
        Column(modifier = Modifier.weight(1f)) {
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
          OutlinedButton(
            onClick = onRepay,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("repay_advance_button"),
          ) {
            Text("Repay")
          }
        }
      }
      AdvanceHistoryList(transactions)
    }
  }
}

@Composable
private fun ApproveAdvanceDialog(
  advance: Advance,
  onDismiss: () -> Unit,
  onConfirm: (Double, Boolean) -> Unit,
) {
  val requested = advance.requestedAmount ?: advance.amount
  var amountText by remember { mutableStateOf(plainAmount(roundMoney(requested))) }
  var fromCurrentMonth by remember { mutableStateOf(false) }
  val amount = amountText.toDoubleOrNull()
  val error = when {
    amount == null || amount <= 0.0 -> "Enter an amount greater than zero."
    amount > requested -> "Cannot exceed the requested ${formatInr(requested)}."
    else -> null
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Approve Advance") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${advance.employeeName} requested ${formatInr(requested)}", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Approved amount (₹)") },
          isError = error != null,
          supportingText = { FieldValidationText(error) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("approve_advance_amount_input"),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.toggleable(value = fromCurrentMonth, role = Role.Switch, onValueChange = { fromCurrentMonth = it }),
        ) {
          Text("Allow deduction from this month's salary", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = fromCurrentMonth, onCheckedChange = null)
        }
        Text(
          "You choose how much to deduct in each payroll (Adjust). The balance reduces only after the salary is paid.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { amount?.let { onConfirm(it, fromCurrentMonth) } },
        enabled = error == null,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("confirm_approve_advance_button"),
      ) { Text("Approve") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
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
        val categoryDisplay = ExpenseCategory.entries.firstOrNull { it.name == expense.category }?.label
          ?: com.example.ui.components.humanizeEnumLabel(expense.category)
        Text(
          "$categoryDisplay • ${expense.description}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          "${formatIsoDateForDisplay(expense.transactionDate)} • ${expenseSettlementLine(expense)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        (if (expense.isDeduction) "-" else "") + formatInr(expense.amount),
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
            modifier = Modifier.heightIn(min = 48.dp).testTag("reject_expense_button"),
          ) {
            Text("Reject")
          }
          Button(
            onClick = onApprove,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("approve_expense_button"),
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
  onSave: (Advance, (String?) -> Unit) -> Unit,
) {
  var isSubmitting by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
  )
  var selectedEmployee by remember { mutableStateOf(employees.firstOrNull()) }
  var amountText by remember { mutableStateOf("") }
  var dateText by remember { mutableStateOf(currentDateIso()) }
  var recoveryMode by remember { mutableStateOf(RecoveryMode.FIXED_INSTALLMENT.name) }
  var installmentText by remember { mutableStateOf("") }
  var reason by remember { mutableStateOf("") }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by remember { mutableStateOf(false) }
  val amountFocus = remember { FocusRequester() }
  val installmentFocus = remember { FocusRequester() }
  val reasonFocus = remember { FocusRequester() }

  fun revalidate(
    curEmp: Employee? = selectedEmployee,
    curAmt: String = amountText,
    curMode: String = recoveryMode,
    curInst: String = installmentText,
    curReason: String = reason,
  ) = FormValidators.validateAdvanceForm(
    hasSelectedEmployee = curEmp != null,
    amountRaw = curAmt,
    recoveryMode = curMode,
    installmentRaw = curInst,
    reason = curReason,
  )

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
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
            onClick = {
              selectedEmployee = emp
              if (hasSubmitted) fieldErrors = revalidate(curEmp = emp).fieldErrors
            },
            label = { Text(emp.name, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }
      if (fieldErrors.containsKey("employee")) {
        FieldValidationText(fieldErrors["employee"])
      }

      OutlinedTextField(
        value = amountText,
        onValueChange = {
          val filtered = it.filter { c -> c.isDigit() || c == '.' }
          amountText = filtered
          if (hasSubmitted) fieldErrors = revalidate(curAmt = filtered).fieldErrors
        },
        label = { Text("Amount (₹) *") },
        isError = fieldErrors.containsKey("amount"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["amount"],
            testTagName = "advance_amount_error",
          )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(amountFocus)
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
            onClick = {
              recoveryMode = mode.name
              if (hasSubmitted) fieldErrors = revalidate(curMode = mode.name).fieldErrors
            },
            label = { Text(mode.label, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      if (recoveryMode == RecoveryMode.FIXED_INSTALLMENT.name) {
        OutlinedTextField(
          value = installmentText,
          onValueChange = {
            val filtered = it.filter { c -> c.isDigit() || c == '.' }
            installmentText = filtered
            if (hasSubmitted) fieldErrors = revalidate(curInst = filtered).fieldErrors
          },
          label = { Text("Monthly Installment (₹)") },
          isError = fieldErrors.containsKey("installment"),
          supportingText = {
            FieldValidationText(
              errorMessage = fieldErrors["installment"],
              helperText = "Leave blank to recover full advance at once.",
              testTagName = "advance_installment_error",
            )
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(installmentFocus),
        )
      }

      OutlinedTextField(
        value = reason,
        onValueChange = {
          reason = it
          if (hasSubmitted) fieldErrors = revalidate(curReason = it).fieldErrors
        },
        label = { Text("Note (Optional)") },
        isError = fieldErrors.containsKey("reason"),
        supportingText = { FieldValidationText(fieldErrors["reason"]) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(reasonFocus),
      )

      if (!saveError.isNullOrBlank()) {
        FieldValidationText(errorMessage = saveError, testTagName = "advance_save_error")
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = onDismiss,
          enabled = !isSubmitting,
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Cancel") }
        Button(
          onClick = {
            if (isSubmitting) return@Button
            hasSubmitted = true
            val result = revalidate()
            fieldErrors = result.fieldErrors
            if (!result.isValid) {
              when (result.firstErrorField) {
                "amount" -> runCatching { amountFocus.requestFocus() }
                "installment" -> runCatching { installmentFocus.requestFocus() }
                "reason" -> runCatching { reasonFocus.requestFocus() }
              }
              return@Button
            }
            val emp = selectedEmployee ?: return@Button
            isSubmitting = true
            saveError = null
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
              ),
            ) { err ->
              isSubmitting = false
              if (err != null) saveError = err
            }
          },
          enabled = !isSubmitting,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("save_advance_button"),
        ) {
          Text(if (isSubmitting) "Saving..." else "Save Advance")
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
  onSave: (Expense, (String?) -> Unit) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isSubmitting by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
  )
  var selectedEmployee by remember { mutableStateOf(employees.firstOrNull()) }
  var category by remember { mutableStateOf(ExpenseCategory.MISCELLANEOUS.name) }
  var description by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var dateText by remember { mutableStateOf(currentDateIso()) }
  var settlementType by remember { mutableStateOf(ExpenseSettlementType.REIMBURSE.name) }
  var settleThisMonth by remember { mutableStateOf(true) }
  var receiptUri by remember { mutableStateOf<Uri?>(null) }
  var receiptBase64 by remember { mutableStateOf<String?>(null) }
  var receiptError by remember { mutableStateOf<String?>(null) }
  var compressingReceipt by remember { mutableStateOf(false) }
  var pendingCameraFilePath by remember { mutableStateOf<String?>(null) }
  var pendingCameraUriString by remember { mutableStateOf<String?>(null) }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by remember { mutableStateOf(false) }
  val descFocus = remember { FocusRequester() }
  val amountFocus = remember { FocusRequester() }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri ->
      receiptUri = uri
      if (uri != null) {
        compressingReceipt = true
        receiptBase64 = null
        scope.launch {
          runCatching {
            LocationAndImageHelper.compressUriToBase64(context, uri)
          }.onSuccess { b64 ->
            receiptBase64 = b64
            receiptError = null
          }.onFailure { err ->
            receiptError = AppErrorHandler.handle("attach bill receipt", err, "ExpenseSheet").message
          }
          compressingReceipt = false
        }
      }
    },
  )

  val cameraPreviewFallback = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicturePreview(),
  ) { bitmap ->
    if (bitmap != null) {
      compressingReceipt = true
      scope.launch {
        runCatching { LocationAndImageHelper.compressBitmapToBase64(bitmap) }
          .onSuccess { b64 ->
            receiptBase64 = b64
            receiptUri = null
            receiptError = null
          }
          .onFailure { err ->
            receiptError = AppErrorHandler.handle("capture bill photo", err, "ExpenseSheet").message
          }
        compressingReceipt = false
      }
    }
  }

  val cameraIntentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
    val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val filePath = pendingCameraFilePath
    val returnedUri = result.data?.data
    val thumbBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      result.data?.getParcelableExtra("data", Bitmap::class.java)
    } else {
      @Suppress("DEPRECATION")
      result.data?.extras?.get("data") as? Bitmap
    }
    compressingReceipt = true
    scope.launch {
      val encoded = runCatching {
        val file = filePath?.let { java.io.File(it) }
        if (file != null && file.exists() && file.length() > 0L) {
          LocationAndImageHelper.compressFileToBase64(file)
        } else if (uri != null) {
          LocationAndImageHelper.compressUriToBase64(context, uri)
        } else {
          throw IllegalStateException("Missing captured bill photo")
        }
      }.recoverCatching {
        if (returnedUri != null) LocationAndImageHelper.compressUriToBase64(context, returnedUri) else throw it
      }.recoverCatching {
        if (thumbBitmap != null) LocationAndImageHelper.compressBitmapToBase64(thumbBitmap) else throw it
      }
      encoded.onSuccess { b64 ->
        receiptBase64 = b64
        receiptUri = uri
        receiptError = null
      }.onFailure { err ->
        receiptError = AppErrorHandler.handle("capture bill photo", err, "ExpenseSheet").message
      }
      compressingReceipt = false
    }
  }

  fun launchBillCamera() {
    val prepared = runCatching {
      val file = LocationAndImageHelper.createReceiptCaptureFile(context)
      val uri = LocationAndImageHelper.getUriForFile(context, file)
      val intent = LocationAndImageHelper.buildReceiptCameraIntent(context, uri)
      Triple(file.absolutePath, uri, intent)
    }
    prepared.onSuccess { (path, uri, intent) ->
      pendingCameraFilePath = path
      pendingCameraUriString = uri.toString()
      runCatching { cameraIntentLauncher.launch(intent) }.onFailure {
        runCatching { cameraPreviewFallback.launch(null) }.onFailure {
          receiptError = "Camera is unavailable on this device. Choose a photo from Gallery instead."
        }
      }
    }.onFailure {
      runCatching { cameraPreviewFallback.launch(null) }.onFailure {
        receiptError = "Camera is unavailable on this device. Choose a photo from Gallery instead."
      }
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      launchBillCamera()
    } else {
      receiptError = "Camera permission is needed to snap a bill photo. You can still attach from Gallery."
    }
  }

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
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
            onClick = {
              selectedEmployee = emp
              if (hasSubmitted) {
                fieldErrors = FormValidators.validateExpenseForm(true, description, amountText).fieldErrors
              }
            },
            label = { Text(emp.name, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }
      if (fieldErrors.containsKey("employee")) {
        FieldValidationText(fieldErrors["employee"])
      }

      Text("Category", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExpenseCategory.selectable.forEach { cat ->
          FilterChip(
            selected = category == cat.name,
            onClick = { category = cat.name },
            label = { Text(cat.label, maxLines = 1) },
            shape = RoundedCornerShape(999.dp),
          )
        }
      }

      ExpenseSettlementPicker(
        settlementType = settlementType,
        onSettlementTypeChange = { settlementType = it },
        settleThisMonth = settleThisMonth,
        onSettleThisMonthChange = { settleThisMonth = it },
      )

      OutlinedTextField(
        value = description,
        onValueChange = {
          description = it
          if (hasSubmitted) {
            fieldErrors = FormValidators.validateExpenseForm(selectedEmployee != null, it, amountText).fieldErrors
          }
        },
        label = { Text("Description *") },
        placeholder = { Text("e.g. Fuel or site materials") },
        isError = fieldErrors.containsKey("description"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["description"],
            testTagName = "expense_description_error",
          )
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(descFocus)
          .testTag("expense_description_input"),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            val filtered = it.filter { c -> c.isDigit() || c == '.' }
            amountText = filtered
            if (hasSubmitted) {
              fieldErrors = FormValidators.validateExpenseForm(selectedEmployee != null, description, filtered).fieldErrors
            }
          },
          label = { Text("Amount (₹) *") },
          isError = fieldErrors.containsKey("amount"),
          supportingText = {
            FieldValidationText(
              errorMessage = fieldErrors["amount"],
              testTagName = "expense_amount_error",
            )
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .focusRequester(amountFocus)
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

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
              launchBillCamera()
            } else {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("expense_camera_button"),
        ) {
          Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Snap Bill")
        }
        OutlinedButton(
          onClick = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("expense_gallery_button"),
        ) {
          Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (receiptBase64 == null && receiptUri == null) "Gallery" else "Change")
        }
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
        FieldValidationText(receiptError)
      }
      if (!saveError.isNullOrBlank()) {
        FieldValidationText(errorMessage = saveError, testTagName = "expense_save_error")
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = onDismiss,
          enabled = !isSubmitting,
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Cancel") }
        Button(
          onClick = {
            if (isSubmitting) return@Button
            hasSubmitted = true
            val result = FormValidators.validateExpenseForm(selectedEmployee != null, description, amountText)
            fieldErrors = result.fieldErrors
            if (!result.isValid) {
              when (result.firstErrorField) {
                "description" -> runCatching { descFocus.requestFocus() }
                "amount" -> runCatching { amountFocus.requestFocus() }
              }
              return@Button
            }
            val emp = selectedEmployee ?: return@Button
            isSubmitting = true
            saveError = null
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
                settlementType = settlementType,
                settlementMonth = if (settleThisMonth) currentMonthKey() else nextMonthKey(currentMonthKey()),
              ),
            ) { err ->
              isSubmitting = false
              if (err != null) saveError = err
            }
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("save_expense_button"),
        ) {
          Text(
            when {
              compressingReceipt -> "Preparing receipt..."
              isSubmitting -> "Saving..."
              else -> "Save Expense"
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ManualRepaymentDialog(
  advance: Advance,
  onDismiss: () -> Unit,
  onConfirm: (Double, String, (String?) -> Unit) -> Unit,
) {
  var amountText by remember { mutableStateOf(plainAmount(advance.remainingBalance)) }
  var note by remember { mutableStateOf("") }
  var amountError by remember { mutableStateOf<String?>(null) }
  var saveError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val amountFocus = remember { FocusRequester() }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Record Repayment") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Balance due: ${formatInr(advance.remainingBalance)}")
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            val filtered = it.filter { c -> c.isDigit() || c == '.' }
            amountText = filtered
            if (hasSubmitted || filtered.isNotEmpty()) {
              amountError = FormValidators.validateRepaymentAmount(filtered, advance.remainingBalance).errorMessage
            }
          },
          label = { Text("Amount (₹) *") },
          isError = amountError != null,
          supportingText = { FieldValidationText(amountError) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.focusRequester(amountFocus),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note") },
          placeholder = { Text("Cash / UPI") },
          shape = RoundedCornerShape(12.dp),
        )
        if (!saveError.isNullOrBlank()) {
          FieldValidationText(errorMessage = saveError, testTagName = "repayment_save_error")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val v = FormValidators.validateRepaymentAmount(amountText, advance.remainingBalance)
          amountError = v.errorMessage
          if (!v.isValid) {
            runCatching { amountFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          saveError = null
          onConfirm(amountText.toDoubleOrNull() ?: 0.0, note.trim()) { err ->
            isSubmitting = false
            if (err != null) saveError = err
          }
        },
        enabled = !isSubmitting,
      ) {
        Text(if (isSubmitting) "Saving..." else "Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}

@Composable
private fun RejectExpenseDialog(
  expense: Expense,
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
    title = { Text("Reject Expense") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${expense.employeeName} • ${formatInr(expense.amount)}")
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it
            if (hasSubmitted) {
              reasonError = FormValidators.validateRequiredText(
                fieldLabel = "Rejection Reason",
                value = it,
                minLength = 3,
                maxLength = 250,
                example = "Missing receipt",
              ).errorMessage
            }
          },
          label = { Text("Reason *") },
          placeholder = { Text("e.g. Missing receipt") },
          isError = reasonError != null,
          supportingText = { FieldValidationText(reasonError) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.focusRequester(reasonFocus),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val v = FormValidators.validateRequiredText(
            fieldLabel = "Rejection Reason",
            value = reason,
            minLength = 3,
            maxLength = 250,
            example = "Missing receipt",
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
      ) {
        Text("Reject")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}
