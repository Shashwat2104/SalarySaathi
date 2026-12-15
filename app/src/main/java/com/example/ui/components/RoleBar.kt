package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.WorkspaceRole
import com.example.ui.theme.Spacing
import com.example.ui.theme.contrastRatio

/** A custom theme with a mid-tone primary can give onPrimary less than 4.5:1; black is above 4.5:1 there. */
internal fun roleBarContentColor(scheme: ColorScheme): Color =
  if (contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5) scheme.onPrimary else Color.Black

/** Fixed bar above every tab and Settings: tells the user which role, and so which dashboard, is open. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleBar(role: WorkspaceRole, companyName: String, modifier: Modifier = Modifier) {
  val title = stringResource(
    when (role) {
      WorkspaceRole.OWNER -> R.string.role_dashboard_owner
      WorkspaceRole.MANAGER -> R.string.role_dashboard_manager
      WorkspaceRole.STAFF -> R.string.role_dashboard_staff
    }
  )
  val icon = when (role) {
    WorkspaceRole.OWNER -> Icons.Filled.Storefront
    WorkspaceRole.MANAGER -> Icons.Filled.SupervisorAccount
    WorkspaceRole.STAFF -> Icons.Filled.Badge
  }
  val description = stringResource(R.string.role_bar_cd, title, companyName)

  Surface(
    color = MaterialTheme.colorScheme.primary,
    contentColor = roleBarContentColor(MaterialTheme.colorScheme),
    modifier = modifier
      .fillMaxWidth()
      .testTag("role_bar")
      .clearAndSetSemantics { contentDescription = description },
  ) {
    // The weighted name takes the space that is left; FlowRow moves it to its own line when that is too little.
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(Spacing.m),
      verticalArrangement = Arrangement.spacedBy(Spacing.xxs, Alignment.CenterVertically),
      modifier = Modifier
        .heightIn(min = 36.dp)
        .padding(horizontal = Spacing.l, vertical = Spacing.xs),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.CenterVertically),
      ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        // No maxLines: the role may wrap, but it is never cut.
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      }
      Text(
        companyName,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
      )
    }
  }
}
