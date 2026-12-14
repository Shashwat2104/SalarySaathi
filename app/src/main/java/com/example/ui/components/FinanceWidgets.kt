package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.Expense
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.formatInr
import com.example.data.model.monthLabel

/** Employee choice: reimburse or deduct, and whether the current month's salary settles it. */
@Composable
fun ExpenseSettlementPicker(
  settlementType: String,
  onSettlementTypeChange: (String) -> Unit,
  settleThisMonth: Boolean,
  onSettleThisMonthChange: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text("Salary settlement", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ExpenseSettlementType.entries.forEach { type ->
        FilterChip(
          selected = settlementType == type.name,
          onClick = { onSettlementTypeChange(type.name) },
          label = { Text(type.label, maxLines = 1) },
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.testTag("expense_settlement_${type.name.lowercase()}"),
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        if (settleThisMonth) "Settle in this month's salary" else "Settle in next month's salary",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      Switch(
        checked = settleThisMonth,
        onCheckedChange = onSettleThisMonthChange,
        modifier = Modifier.testTag("expense_settle_this_month_switch"),
      )
    }
    Text(
      "The amount is applied only after approval, and only once.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** One line describing how an expense affects salary, for expense cards. */
fun expenseSettlementLine(expense: Expense): String {
  val verb = if (expense.isDeduction) "Deduct from" else "Reimburse in"
  return when (expense.status) {
    ExpenseStatus.REIMBURSED.name ->
      if (expense.isDeduction) "Deducted in salary" else "Reimbursed in salary"
    else -> "$verb ${monthLabel(expense.effectiveSettlementMonth)} salary"
  }
}

/** Full, permanent history of one advance: disbursement, each salary deduction with its date, repayments. */
@Composable
fun AdvanceHistoryList(transactions: List<AdvanceTransaction>) {
  if (transactions.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("advance_history")) {
    Text("History", style = MaterialTheme.typography.labelLarge)
    transactions.sortedWith(compareBy({ it.date }, { it.createdAt })).forEach { tx ->
      val sign = if (tx.type == AdvanceTxType.DISBURSEMENT.name) "+" else "-"
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          "${formatIsoDateForDisplay(tx.date)} • ${AdvanceTxType.entries.firstOrNull { it.name == tx.type }?.label ?: tx.type}" +
            (tx.payrollPeriodKey?.let { " (${monthLabel(it)})" } ?: ""),
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.weight(1f),
        )
        Text(
          "$sign${formatInr(tx.amount)} → ${formatInr(tx.balanceAfter)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
