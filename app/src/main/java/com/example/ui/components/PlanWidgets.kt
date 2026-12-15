package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlanTier
import com.example.domain.PlanStatus
import com.example.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun planDate(date: Date): String = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(date)

@Composable
fun planTitle(plan: PlanStatus): String {
  val ended = plan.endedTier
  return when {
    ended != null -> stringResource(R.string.plan_ended_title, ended.displayLabel())
    plan.endsSoon -> pluralStringResource(R.plurals.plan_ends_title, plan.daysLeft, plan.daysLeft, plan.tier.displayLabel())
    plan.isPaid -> stringResource(R.string.plan_member, plan.tier.displayLabel())
    else -> stringResource(R.string.plan_free_usage, plan.activeStaff, plan.tier.maxEmployees)
  }
}

@Composable
fun planDetail(plan: PlanStatus): String {
  val places = when {
    plan.isOverLimit -> stringResource(R.string.plan_over_limit, plan.activeStaff, plan.tier.maxEmployees)
    plan.isFull -> stringResource(R.string.plan_all_used, plan.tier.maxEmployees)
    else -> pluralStringResource(R.plurals.plan_can_add, plan.placesLeft, plan.placesLeft)
  }
  val until = plan.validUntil
  return when {
    plan.endedTier != null -> stringResource(R.string.plan_records_safe) + " " + places
    until != null -> stringResource(R.string.plan_paid_usage, plan.activeStaff, plan.tier.maxEmployees, planDate(until)) + "\n" + places
    else -> places
  }
}

@Composable
private fun planAction(plan: PlanStatus): String = stringResource(
  when {
    plan.endedTier != null || plan.endsSoon -> R.string.plan_renew
    plan.isFull && plan.nextTier != null -> R.string.plan_see_plans
    plan.isPaid -> R.string.plan_manage
    else -> R.string.plan_upgrade
  },
)

/** Small plan badge beside the company details. The star marks a paid member. */
@Composable
fun PlanPill(tier: PlanTier, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val paid = tier != PlanTier.FREE
  val description = stringResource(R.string.plan_pill_cd, tier.displayLabel())
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(999.dp),
    color = if (paid) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    contentColor = if (paid) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
    modifier = modifier.semantics { contentDescription = description }.testTag("plan_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp).clearAndSetSemantics {},
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
      if (paid) Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
      Text(tier.displayLabel().uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
  }
}

@Composable
private fun PlanProgress(plan: PlanStatus) {
  LinearProgressIndicator(
    progress = { (plan.activeStaff.toFloat() / plan.tier.maxEmployees).coerceAtMost(1f) },
    color = if (plan.isFull) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
    trackColor = MaterialTheme.colorScheme.outlineVariant,
    // The text beside it gives the same numbers.
    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
  )
}

/** Plan, places used and the way to the plans. [onAction] == null hides the button (plan sheet). */
@Composable
fun PlanUsageCard(plan: PlanStatus, onAction: (() -> Unit)?, modifier: Modifier = Modifier) {
  val highlight = plan.needsAttention
  MinimalCard(
    modifier = modifier.testTag("plan_usage_card"),
    containerColor = if (highlight) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
    borderColor = if (highlight) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
  ) {
    val ink = if (highlight) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
      Icon(
        if (plan.isPaid) Icons.Default.Star else Icons.Outlined.Groups,
        contentDescription = null,
        tint = if (plan.isPaid && !highlight) MaterialTheme.colorScheme.tertiary else ink,
        modifier = Modifier.size(24.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(planTitle(plan), style = MaterialTheme.typography.titleSmall, color = ink)
        Text(
          planDetail(plan),
          style = MaterialTheme.typography.bodySmall,
          color = if (highlight) ink else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    PlanProgress(plan)
    if (onAction != null) {
      Button(
        onClick = onAction,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("plan_usage_action"),
      ) {
        Text(planAction(plan))
      }
    }
  }
}

/** A plan payment that is not confirmed yet. It looks like a notice, never like a member card. */
@Composable
fun PlanPendingCard(onCheckAgain: ((String?) -> Unit) -> Unit, modifier: Modifier = Modifier) {
  var checking by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  MinimalCard(modifier = modifier.testTag("plan_pending_card"), borderColor = MaterialTheme.colorScheme.tertiary) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
      Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(24.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(stringResource(R.string.plan_pending_title), style = MaterialTheme.typography.titleSmall)
        Text(
          stringResource(R.string.plan_pending_body),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    FieldValidationText(errorMessage = error)
    OutlinedButton(
      onClick = {
        checking = true
        error = null
        onCheckAgain { err ->
          checking = false
          error = err
        }
      },
      enabled = !checking,
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("plan_check_again"),
    ) {
      Text(stringResource(if (checking) R.string.plan_pending_checking else R.string.plan_pending_check))
    }
  }
}

/** One line above the staff list. */
@Composable
fun PlanStaffLine(plan: PlanStatus, onAction: () -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth().testTag("plan_staff_line")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        // An ended or ending plan matters more here than the count, which the header also shows.
        if (plan.endedTier != null || plan.endsSoon) planTitle(plan) else stringResource(R.string.plan_staff_line, plan.activeStaff, plan.tier.maxEmployees),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (plan.needsAttention) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(planAction(plan)) }
    }
    PlanProgress(plan)
  }
}

@Composable
fun PlanLimitDialog(plan: PlanStatus, onSeePlans: () -> Unit, onDismiss: () -> Unit) {
  val next = plan.nextTier
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text(stringResource(R.string.plan_limit_title, plan.tier.maxEmployees)) },
    text = {
      Text(
        if (next != null) {
          stringResource(R.string.plan_limit_next, next.displayLabel(), next.maxEmployees, next.priceText)
        } else {
          stringResource(R.string.plan_limit_biggest)
        },
      )
    },
    confirmButton = {
      if (next != null) {
        Button(onClick = onSeePlans, modifier = Modifier.heightIn(min = 48.dp).testTag("plan_limit_see_plans")) {
          Text(stringResource(R.string.plan_see_plans))
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(if (next != null) R.string.plan_limit_not_now else R.string.plan_limit_ok))
      }
    },
    modifier = Modifier.testTag("plan_limit_dialog"),
  )
}

/** Shown once, after a plan payment is saved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanActivatedSheet(tier: PlanTier, validUntil: Date, onAddStaff: () -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Spacing.xl, vertical = Spacing.l)
        .testTag("plan_activated_sheet"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
      Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Icon(
          Icons.Default.Star,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.padding(Spacing.l).size(40.dp),
        )
      }
      Text(
        stringResource(R.string.plan_success_title, tier.displayLabel()),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
      )
      Text(
        stringResource(R.string.plan_success_body, tier.maxEmployees, planDate(validUntil)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onAddStaff,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("plan_activated_add_staff"),
      ) {
        Text(stringResource(R.string.plan_success_add_staff))
      }
      TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.plan_success_done))
      }
    }
  }
}
