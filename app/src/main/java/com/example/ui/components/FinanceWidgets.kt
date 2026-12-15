package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.Expense
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.ExpenseStatus
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.model.roundMoney

/**
 * Money with a sign in front: [sign] for a positive amount, the minus sign U+2212 for a negative one.
 * A [sign] of "-" also shows as U+2212, so every screen uses one minus style.
 * An amount that rounds to zero paise shows no sign ("₹0", never "+₹0" or "−₹0").
 * A word joiner U+2060 follows the sign, so a line never breaks between the sign and "₹".
 */
fun signedInr(amount: Double, sign: String = "+"): String {
  val rounded = roundMoney(amount)
  return when {
    rounded > 0.0 -> (if (sign == "-") "−" else sign) + "\u2060" + formatInr(rounded)
    rounded < 0.0 -> "−\u2060" + formatInr(-rounded)
    else -> formatInr(0.0)
  }
}

/**
 * Reimburse or deduct, and whether the current month's salary settles it.
 * [showSettlementType] is false for staff: a claim from staff is always reimbursed (finding C2).
 */
@Composable
fun ExpenseSettlementPicker(
  settlementType: String,
  onSettlementTypeChange: (String) -> Unit,
  settleThisMonth: Boolean,
  onSettleThisMonthChange: (Boolean) -> Unit,
  showSettlementType: Boolean = true,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(stringResource(R.string.common_salary_settlement), style = MaterialTheme.typography.labelLarge)
    if (showSettlementType) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpenseSettlementType.entries.forEach { type ->
          FilterChip(
            selected = settlementType == type.name,
            onClick = { onSettlementTypeChange(type.name) },
            label = { Text(type.displayLabel(), maxLines = 1) },
            shape = CircleShape,
            modifier = Modifier.testTag("expense_settlement_${type.name.lowercase()}"),
          )
        }
      }
    }
    // One toggleable row, so TalkBack reads the label with the switch (finding C19).
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .toggleable(value = settleThisMonth, role = Role.Switch, onValueChange = onSettleThisMonthChange),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        stringResource(R.string.common_settle_this_month),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      Switch(
        checked = settleThisMonth,
        onCheckedChange = null,
        modifier = Modifier.testTag("expense_settle_this_month_switch"),
      )
    }
    Text(
      stringResource(R.string.common_settlement_after_approval),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** One line describing how an expense affects salary, for expense cards. */
@Composable
fun expenseSettlementLine(expense: Expense): String = when {
  expense.status == ExpenseStatus.REIMBURSED.name ->
    stringResource(if (expense.isDeduction) R.string.finance_settle_deducted else R.string.finance_settle_reimbursed)
  else -> stringResource(
    if (expense.isDeduction) R.string.finance_settle_deduct_from else R.string.finance_settle_reimburse_in,
    monthLabel(expense.effectiveSettlementMonth),
  )
}

/** Full, permanent history of one advance: disbursement, each salary deduction with its date, repayments. */
@Composable
fun AdvanceHistoryList(transactions: List<AdvanceTransaction>) {
  if (transactions.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("advance_history")) {
    Text(stringResource(R.string.common_history), style = MaterialTheme.typography.labelLarge)
    transactions.sortedWith(compareBy({ it.date }, { it.createdAt })).forEach { tx ->
      val sign = if (tx.type == AdvanceTxType.DISBURSEMENT.name) "+" else "−"
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          "${formatIsoDateForDisplay(tx.date)} • ${AdvanceTxType.entries.firstOrNull { it.name == tx.type }?.displayLabel() ?: humanizeEnumLabel(tx.type)}" +
            (tx.payrollPeriodKey?.let { " (${monthLabel(it)})" } ?: ""),
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.weight(1f),
        )
        Text(
          "${signedInr(tx.amount, sign)} → ${formatInr(tx.balanceAfter)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
