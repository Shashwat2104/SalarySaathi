package com.example.ui.components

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
import androidx.compose.material.icons.outlined.AutoAwesome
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.WorkspaceRole

data class OnboardingTourStep(
  val title: String,
  val subtitle: String,
  val highlightTip: String,
  val icon: ImageVector,
)

fun buildOnboardingSteps(role: WorkspaceRole, hasCompany: Boolean): List<OnboardingTourStep> {
  return when {
    role == WorkspaceRole.OWNER -> listOf(
      OnboardingTourStep(
        title = "Welcome to SalarySaathi",
        subtitle = if (hasCompany) {
          "Your cloud ledger is ready. Manage daily-wage and monthly staff, track attendance, and share PDF payslips from one calm workspace."
        } else {
          "Get started in 30 seconds by registering your company as an Owner, or enter an Invite Code to join an employer as Staff or Manager."
        },
        highlightTip = "Tip: You can revisit this tour anytime from Appearance & Help (palette icon on Home).",
        icon = Icons.Outlined.Dashboard,
      ),
      OnboardingTourStep(
        title = "Simple Bottom Navigation",
        subtitle = "Switch effortlessly between Home, Staff, Attend, Finance, and Payroll. On tablets, navigation automatically adapts into a side rail.",
        highlightTip = "Home shows monthly net payroll, pending join requests, invite code, and Reports & Delivery Logs.",
        icon = Icons.Outlined.AccountBalanceWallet,
      ),
      OnboardingTourStep(
        title = "Color-Coded Attendance Calendar",
        subtitle = "Open the Attend tab to view monthly presence at a glance—Green for Present, Blue for Half Day, Red for Absent, and Grey for Not Filled.",
        highlightTip = "Tap any date using the calendar picker to mark individual or bulk attendance and review staff selfie check-ins.",
        icon = Icons.Outlined.EventAvailable,
      ),
      OnboardingTourStep(
        title = "Payroll, Payslips & Jarvis AI",
        subtitle = "Calculate monthly salary with automatic advance recovery and approved expenses, generate PDF payslips, or tap the top Jarvis bar for voice/text automation.",
        highlightTip = "Jarvis understands English and Indian regional languages (like Hindi) to add staff or prepare salary actions safely.",
        icon = Icons.Outlined.AutoAwesome,
      ),
      OnboardingTourStep(
        title = "Personalize Themes, Fonts & Size",
        subtitle = "Tap the Palette icon in the header to pick built-in Light/Dark/High-Contrast themes, build a custom theme, import .ttf/.otf fonts, or scale text up to 145%.",
        highlightTip = "All appearance settings are saved privately to your account and restored automatically on every login.",
        icon = Icons.Outlined.Palette,
      ),
    )

    role == WorkspaceRole.MANAGER -> listOf(
      OnboardingTourStep(
        title = "Welcome, Manager",
        subtitle = "Use Check-In to submit your own selfie & GPS attendance, request advances, or log expenses, and use Approvals to review team submissions.",
        highlightTip = "Same-day team attendance and Step-1 expense approvals sync live with the Company Owner.",
        icon = Icons.Outlined.EventAvailable,
      ),
      OnboardingTourStep(
        title = "Jarvis Assistant & Personalization",
        subtitle = "Tap the top Jarvis bar for quick voice or text help, and tap the Palette icon in the header to customize themes, fonts, and readable text size.",
        highlightTip = "You can restart this tour anytime from Appearance & Help.",
        icon = Icons.Outlined.Palette,
      ),
    )

    else -> listOf(
      OnboardingTourStep(
        title = "Welcome to Your Staff Portal",
        subtitle = "Mark daily attendance with live GPS and a quick selfie, submit expense bills, request salary advances, and view your color-coded calendar history.",
        highlightTip = "Tap the History tab anytime to view approved attendance and monthly payslip details.",
        icon = Icons.Outlined.CurrencyRupee,
      ),
      OnboardingTourStep(
        title = "Themes, Fonts & Readable Text",
        subtitle = "Tap the Palette icon in the header to switch themes, adjust text size up to 145%, or restart this guide whenever you need a refresher.",
        highlightTip = "Your preferences stay private to your own account.",
        icon = Icons.Outlined.Palette,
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
) {
  val steps = remember(role, hasCompany) { buildOnboardingSteps(role, hasCompany) }
  var currentIndex by remember(role, hasCompany) { mutableIntStateOf(0) }
  val step = steps[currentIndex.coerceIn(0, steps.lastIndex)]
  val isLast = currentIndex >= steps.lastIndex

  AlertDialog(
    onDismissRequest = onSkip,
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
          text = "Step ${currentIndex + 1} of ${steps.size}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("onboarding_step_counter"),
        )
        Text(
          text = step.title,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.testTag("onboarding_step_title"),
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = step.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = step.highlightTip,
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
            Text("Customize Theme & Fonts")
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
        Text(if (isLast) "Get Started" else "Next")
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
            Text("Back")
          }
        }
        TextButton(
          onClick = onSkip,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("onboarding_skip_button"),
        ) {
          Text("Skip")
        }
      }
    },
  )
}
