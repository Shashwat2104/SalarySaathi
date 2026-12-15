package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.Company
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.formatInr
import com.example.domain.PlanStatus
import com.example.domain.lastPlanPaymentFailed
import com.example.domain.nextPlanEnd
import com.example.domain.pendingPlanPayment
import com.example.domain.withoutConfirmedPending
import com.example.payments.RazorpayConfig
import com.example.ui.components.displayLabel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.PlanPendingCard
import com.example.ui.components.PlanUsageCard
import com.example.ui.components.StatusPill
import com.example.ui.components.planDate
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RazorpayBillingSheet(
  company: Company,
  plan: PlanStatus,
  transactions: List<PaymentTransaction>,
  onSwitchEnvironment: (RazorpayEnvironment, (String?) -> Unit) -> Unit,
  onPayForPlan: (PlanTier) -> Unit,
  onRecheckPayment: (PaymentTransaction, (String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var pendingEnv by remember { mutableStateOf<RazorpayEnvironment?>(null) }
  var switching by remember { mutableStateOf(false) }
  var switchError by remember { mutableStateOf<String?>(null) }
  pendingEnv?.let { target ->
    val toLive = target == RazorpayEnvironment.LIVE
    ConfirmActionDialog(
      title = if (toLive) stringResource(R.string.sheets_switch_to_real_title) else stringResource(R.string.sheets_switch_to_test_title),
      message = if (toLive) {
        stringResource(R.string.sheets_switch_to_real_message)
      } else {
        stringResource(R.string.sheets_switch_to_test_message)
      },
      confirmLabel = if (toLive) stringResource(R.string.sheets_switch_to_live) else stringResource(R.string.sheets_switch_to_test),
      isDestructive = toLive,
      isProcessing = switching,
      errorMessage = switchError,
      onConfirm = {
        switching = true
        switchError = null
        onSwitchEnvironment(target) { err ->
          switching = false
          if (err == null) {
            pendingEnv = null
          } else {
            switchError = err
          }
        }
      },
      onDismiss = {
        pendingEnv = null
        switchError = null
      },
    )
  }
  val pendingPayment = pendingPlanPayment(transactions)
  var confirmSecondPayment by remember { mutableStateOf(false) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val activeEnv = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
    ?: RazorpayEnvironment.TEST
  // Renew first when the plan ended or ends soon; otherwise start on the plan that has room for the staff.
  var selectedTier by remember(plan.tier) {
    val renewable = plan.endedTier?.takeIf { plan.canBuy(it) && it.maxEmployees >= plan.activeStaff }
    mutableStateOf(renewable ?: if (plan.isPaid && (plan.endsSoon || !plan.isFull)) plan.tier else plan.nextTier ?: PlanTier.BUSINESS)
  }

  val testReady = RazorpayConfig.isKeyConfigured(RazorpayEnvironment.TEST)
  val liveReady = RazorpayConfig.isKeyConfigured(RazorpayEnvironment.LIVE)
  val backendReady = RazorpayConfig.isBackendConfigured()
  val activeKeyReady = RazorpayConfig.isKeyConfigured(activeEnv)

  if (confirmSecondPayment) {
    ConfirmActionDialog(
      title = stringResource(R.string.plan_pay_again_title),
      message = stringResource(R.string.plan_pay_again_message),
      confirmLabel = stringResource(R.string.plan_pay_again_confirm),
      onConfirm = {
        confirmSecondPayment = false
        onPayForPlan(selectedTier)
      },
      onDismiss = { confirmSecondPayment = false },
    )
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.sheets_plan_and_billing), style = MaterialTheme.typography.headlineSmall)
        }
      }
      PlanUsageCard(plan = plan, onAction = null)
      if (pendingPayment != null) {
        PlanPendingCard(onCheckAgain = { done -> onRecheckPayment(pendingPayment, done) })
      } else if (lastPlanPaymentFailed(transactions)) {
        MinimalCard(borderColor = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("plan_failed_card")) {
          Text(stringResource(R.string.plan_failed_title), style = MaterialTheme.typography.titleSmall)
          Text(
            stringResource(R.string.plan_failed_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Developer view: gateway mode and key status. Owners never see it in release builds.
      if (BuildConfig.DEBUG) {
      Text(stringResource(R.string.sheets_payment_mode), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilterChip(
          selected = activeEnv == RazorpayEnvironment.TEST,
          onClick = { if (activeEnv != RazorpayEnvironment.TEST) pendingEnv = RazorpayEnvironment.TEST },
          leadingIcon = { Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(17.dp)) },
          label = { Text(stringResource(R.string.sheets_test_payments), maxLines = 1) },
          modifier = Modifier
            .weight(1f)
            .testTag("razorpay_env_test"),
        )
        FilterChip(
          selected = activeEnv == RazorpayEnvironment.LIVE,
          onClick = { if (activeEnv != RazorpayEnvironment.LIVE) pendingEnv = RazorpayEnvironment.LIVE },
          leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(17.dp)) },
          label = { Text(stringResource(R.string.sheets_real_payments), maxLines = 1) },
          modifier = Modifier
            .weight(1f)
            .testTag("razorpay_env_live"),
        )
      }

      // Concise Readiness Status Card
      MinimalCard(contentPadding = 14.dp) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // With no key, name the mode here; the pill alone says "Not set up".
          Text(
            text = when {
              activeKeyReady -> RazorpayConfig.maskedKeyPreview(activeEnv)
              activeEnv == RazorpayEnvironment.LIVE -> stringResource(R.string.sheets_real_payments)
              else -> stringResource(R.string.sheets_test_payments)
            },
            style = if (activeKeyReady) MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono) else MaterialTheme.typography.labelLarge,
          )
          StatusPill(
            text = if (activeKeyReady) stringResource(R.string.sheets_ready) else stringResource(R.string.sheets_not_set_up),
            tone = if (activeKeyReady) PillTone.SUCCESS else PillTone.WARNING,
          )
        }
        Text(
          text = listOf(
            stringResource(R.string.sheets_status_test_payments, if (testReady) stringResource(R.string.sheets_available) else stringResource(R.string.sheets_not_set_up_yet)),
            stringResource(R.string.sheets_status_real_payments, if (liveReady) stringResource(R.string.sheets_available) else stringResource(R.string.sheets_real_not_set_up)),
            stringResource(R.string.sheets_status_verification, if (backendReady) stringResource(R.string.sheets_connected) else stringResource(R.string.sheets_not_connected)),
          ).joinToString("\n"),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      }

      // Plan Selection Cards
      Text(stringResource(R.string.sheets_choose_plan), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      listOf(PlanTier.STARTER, PlanTier.BUSINESS).forEach { tier ->
        val isSelected = selectedTier == tier
        val canBuy = plan.canBuy(tier)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, enabled = canBuy, role = Role.RadioButton, onClick = { selectedTier = tier })
            .testTag("razorpay_plan_${tier.name}"),
        ) {
          Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = isSelected, onClick = null, enabled = canBuy)
            Column(modifier = Modifier.weight(1f).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(stringResource(R.string.sheets_dot_pair, tier.displayLabel(), tier.priceText), style = MaterialTheme.typography.titleSmall)
              Text(
                if (canBuy) stringResource(R.string.sheets_plan_features, tier.maxEmployees) else stringResource(R.string.plan_after_business, plan.tier.displayLabel()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (tier == plan.tier) StatusPill(text = stringResource(R.string.plan_current), tone = PillTone.SUCCESS)
          }
        }
      }

      val newEnd = planDate(nextPlanEnd(plan.tier.name, plan.validUntil, selectedTier))
      Text(
        when {
          !plan.isPaid -> stringResource(R.string.plan_note_new, newEnd)
          selectedTier == plan.tier -> stringResource(R.string.plan_note_renew, newEnd)
          else -> stringResource(R.string.plan_note_upgrade, newEnd, plan.tier.displayLabel())
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("plan_period_note"),
      )

      if (!activeKeyReady || !backendReady) {
        Text(
          stringResource(R.string.sheets_payments_unavailable),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("razorpay_unavailable_note"),
        )
      }
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(
          onClick = { if (pendingPayment != null) confirmSecondPayment = true else onPayForPlan(selectedTier) },
          // Without the server a payment cannot be confirmed, so no plan could start.
          enabled = activeKeyReady && backendReady,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("razorpay_pay_plan_button"),
        ) {
          Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.plan_pay_one_month, formatInr(selectedTier.monthlyPriceInr)))
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
          Text(stringResource(R.string.sheets_close))
        }
      }

      if (transactions.isNotEmpty()) {
        MinimalSectionHeader(stringResource(R.string.sheets_recent_payments))
        withoutConfirmedPending(transactions).take(5).forEach { tx ->
          MinimalCard(contentPadding = 12.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(tx.description, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
              Text(
                formatInr(tx.amountInr),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (BuildConfig.DEBUG) {
                  stringResource(R.string.sheets_dot_pair, tx.environment, tx.razorpayPaymentId ?: tx.failureReason ?: tx.verificationStatus)
                } else {
                  tx.failureReason.orEmpty()
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              StatusPill(
                text = when (tx.status) {
                  "SUCCESS" -> stringResource(R.string.sheets_tx_paid)
                  "PENDING_VERIFICATION" -> stringResource(R.string.sheets_tx_checking)
                  else -> stringResource(R.string.sheets_tx_failed)
                },
                tone = when (tx.status) {
                  "SUCCESS" -> PillTone.SUCCESS
                  "PENDING_VERIFICATION" -> PillTone.WARNING
                  else -> PillTone.DANGER
                },
              )
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))
    }
  }
}
