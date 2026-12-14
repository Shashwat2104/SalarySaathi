package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.formatInr
import com.example.payments.RazorpayConfig
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RazorpayBillingSheet(
  company: Company,
  transactions: List<PaymentTransaction>,
  onSwitchEnvironment: (RazorpayEnvironment, (String?) -> Unit) -> Unit,
  onPayForPlan: (PlanTier) -> Unit,
  onDismiss: () -> Unit,
) {
  var pendingEnv by remember { mutableStateOf<RazorpayEnvironment?>(null) }
  var switching by remember { mutableStateOf(false) }
  var switchError by remember { mutableStateOf<String?>(null) }
  pendingEnv?.let { target ->
    val toLive = target == RazorpayEnvironment.LIVE
    ConfirmActionDialog(
      title = if (toLive) "Switch to Live payments?" else "Switch to Test mode?",
      message = if (toLive) {
        "Live mode charges real money. Use it only when you are ready to accept real payments."
      } else {
        "Test mode uses practice payments. No real money moves."
      },
      confirmLabel = if (toLive) "Switch to Live" else "Switch to Test",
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
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val activeEnv = RazorpayEnvironment.entries.firstOrNull { it.name == company.razorpayEnvironment }
    ?: RazorpayEnvironment.TEST
  val currentTier = PlanTier.entries.firstOrNull { it.name == company.planTier } ?: PlanTier.FREE
  var selectedTier by remember(company.planTier) {
    mutableStateOf(
      if (currentTier == PlanTier.STARTER || currentTier == PlanTier.BUSINESS) currentTier else PlanTier.STARTER
    )
  }

  val testReady = RazorpayConfig.isKeyConfigured(RazorpayEnvironment.TEST)
  val liveReady = RazorpayConfig.isKeyConfigured(RazorpayEnvironment.LIVE)
  val backendReady = RazorpayConfig.isBackendConfigured()
  val activeKeyReady = RazorpayConfig.isKeyConfigured(activeEnv)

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
          Text("Billing & Razorpay", style = MaterialTheme.typography.headlineSmall)
          Text(
            "Current: ${currentTier.label} (${currentTier.priceText})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = if (activeEnv == RazorpayEnvironment.LIVE) "Live" else "Test",
          tone = if (activeEnv == RazorpayEnvironment.LIVE) PillTone.SUCCESS else PillTone.WARNING,
        )
      }

      // Gateway Mode Selector
      Text("Gateway Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilterChip(
          selected = activeEnv == RazorpayEnvironment.TEST,
          onClick = { if (activeEnv != RazorpayEnvironment.TEST) pendingEnv = RazorpayEnvironment.TEST },
          leadingIcon = { Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(17.dp)) },
          label = { Text("Test Sandbox", maxLines = 1) },
          modifier = Modifier
            .weight(1f)
            .testTag("razorpay_env_test"),
        )
        FilterChip(
          selected = activeEnv == RazorpayEnvironment.LIVE,
          onClick = { if (activeEnv != RazorpayEnvironment.LIVE) pendingEnv = RazorpayEnvironment.LIVE },
          leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(17.dp)) },
          label = { Text("Live Production", maxLines = 1) },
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
          Text(
            text = RazorpayConfig.maskedKeyPreview(activeEnv),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
          )
          StatusPill(
            text = if (activeKeyReady) "Ready" else "Not set up",
            tone = if (activeKeyReady) PillTone.SUCCESS else PillTone.WARNING,
          )
        }
        Text(
          text = buildString {
            append("Test payments: ${if (testReady) "Available" else "Not set up yet"}\n")
            append("Live payments: ${if (liveReady) "Available" else "Not set up yet. Contact support to enable."}\n")
            append("Payment verification: ${if (backendReady) "Connected" else "Not connected. Needed for Live payments."}")
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Plan Selection Cards
      Text("Choose Plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      listOf(PlanTier.STARTER, PlanTier.BUSINESS).forEach { tier ->
        val isSelected = selectedTier == tier
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { selectedTier = tier }
            .testTag("razorpay_plan_${tier.name}"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = isSelected, onClick = { selectedTier = tier })
            Column(modifier = Modifier.weight(1f).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("${tier.label} • ${tier.priceText}", style = MaterialTheme.typography.titleSmall)
              Text(
                "Up to ${tier.maxEmployees} staff • PDF payslips, attendance & WhatsApp",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onDismiss, modifier = Modifier.weight(0.32f)) {
          Text("Close")
        }
        Button(
          onClick = { onPayForPlan(selectedTier) },
          enabled = activeKeyReady,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(0.68f)
            .heightIn(min = 50.dp)
            .testTag("razorpay_pay_plan_button"),
        ) {
          Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Pay ${formatInr(selectedTier.monthlyPriceInr)} (${activeEnv.name})", maxLines = 1)
        }
      }

      if (transactions.isNotEmpty()) {
        MinimalSectionHeader("Recent Transactions")
        transactions.take(5).forEach { tx ->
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
                "${tx.environment} • ${tx.razorpayPaymentId ?: tx.failureReason ?: tx.verificationStatus}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              StatusPill(
                text = tx.status.lowercase().replaceFirstChar { it.uppercase() },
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
