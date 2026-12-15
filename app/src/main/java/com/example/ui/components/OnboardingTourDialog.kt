package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.WorkspaceRole

/** One tour step. Fields are string resource ids; the dialog resolves them. */
data class OnboardingTourStep(
  @StringRes val title: Int,
  @StringRes val subtitle: Int,
  @StringRes val highlightTip: Int,
  val icon: ImageVector,
)

fun buildOnboardingSteps(role: WorkspaceRole, hasCompany: Boolean): List<OnboardingTourStep> {
  val themeTip = R.string.common_tour_theme_tip
  return when {
    role == WorkspaceRole.OWNER -> listOf(
      OnboardingTourStep(
        title = if (hasCompany) R.string.common_tour_owner_add_staff_title else R.string.common_tour_owner_setup_title,
        subtitle = if (hasCompany) R.string.common_tour_owner_add_staff_body else R.string.common_tour_owner_setup_body,
        highlightTip = if (hasCompany) R.string.common_tour_owner_add_staff_tip else R.string.common_tour_owner_setup_tip,
        icon = Icons.Outlined.Dashboard,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_owner_attendance_title,
        subtitle = R.string.common_tour_owner_attendance_body,
        highlightTip = R.string.common_tour_owner_attendance_tip,
        icon = Icons.Outlined.EventAvailable,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_owner_payroll_title,
        subtitle = R.string.common_tour_owner_payroll_body,
        highlightTip = themeTip,
        icon = Icons.Outlined.Payments,
      ),
    )

    role == WorkspaceRole.MANAGER -> listOf(
      OnboardingTourStep(
        title = R.string.common_tour_check_in_title,
        subtitle = R.string.common_tour_check_in_body,
        highlightTip = R.string.common_tour_check_in_tip,
        icon = Icons.Outlined.EventAvailable,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_requests_title,
        subtitle = R.string.common_tour_manager_requests_body,
        highlightTip = R.string.common_tour_manager_requests_tip,
        icon = Icons.Outlined.CurrencyRupee,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_payslips_title,
        subtitle = R.string.common_tour_payslips_body,
        highlightTip = themeTip,
        icon = Icons.Outlined.Payments,
      ),
    )

    else -> listOf(
      OnboardingTourStep(
        title = R.string.common_tour_check_in_title,
        subtitle = R.string.common_tour_check_in_body,
        highlightTip = R.string.common_tour_check_in_tip,
        icon = Icons.Outlined.EventAvailable,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_requests_title,
        subtitle = R.string.common_tour_staff_requests_body,
        highlightTip = R.string.common_tour_staff_requests_tip,
        icon = Icons.Outlined.CurrencyRupee,
      ),
      OnboardingTourStep(
        title = R.string.common_tour_payslips_title,
        subtitle = R.string.common_tour_payslips_body,
        highlightTip = themeTip,
        icon = Icons.Outlined.Payments,
      ),
    )
  }
}

@Composable
fun OnboardingTourDialog(
  role: WorkspaceRole,
  hasCompany: Boolean,
  onOpenAppearanceSettings: () -> Unit,
  onComplete: () -> Unit,
  onSkip: () -> Unit,
  onDismiss: () -> Unit,
) {
  val steps = remember(role, hasCompany) { buildOnboardingSteps(role, hasCompany) }
  var currentIndex by rememberSaveable(role, hasCompany) { mutableIntStateOf(0) }
  val step = steps[currentIndex.coerceIn(0, steps.lastIndex)]
  val isLast = currentIndex >= steps.lastIndex

  AlertDialog(
    onDismissRequest = onDismiss, // outside tap or Back: hide only, do not mark the tour completed
    icon = {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = step.icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(24.dp),
        )
      }
    },
    title = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.common_onboarding_step_counter, currentIndex + 1, steps.size),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("onboarding_step_counter"),
        )
        Text(
          text = stringResource(step.title),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.testTag("onboarding_step_title"),
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(step.subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(step.highlightTip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(12.dp),
          )
        }

        // Step Progress Dots
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          steps.indices.forEach { idx ->
            Box(
              modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(if (idx == currentIndex) 10.dp else 7.dp)
                .clip(CircleShape)
                .background(
                  if (idx == currentIndex) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant
                ),
            )
          }
        }

        if (isLast) {
          OutlinedButton(
            onClick = {
              onComplete()
              onOpenAppearanceSettings()
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("onboarding_open_appearance_button"),
          ) {
            Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.common_onboarding_change_theme))
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isLast) onComplete() else currentIndex += 1
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag(if (isLast) "onboarding_finish_button" else "onboarding_next_button"),
      ) {
        Text(stringResource(if (isLast) R.string.common_onboarding_get_started else R.string.common_next))
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (currentIndex > 0) {
          TextButton(
            onClick = { currentIndex -= 1 },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("onboarding_back_button"),
          ) {
            Text(stringResource(R.string.common_back))
          }
        }
        TextButton(
          onClick = onSkip,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("onboarding_skip_button"),
        ) {
          Text(stringResource(R.string.common_skip))
        }
      }
    },
  )
}
