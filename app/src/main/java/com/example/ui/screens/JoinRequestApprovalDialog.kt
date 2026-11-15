package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.JoinRequest
import com.example.data.model.WorkspaceRole

@Composable
fun JoinRequestApprovalDialog(
  company: Company,
  request: JoinRequest,
  unlinkedEmployees: List<Employee>,
  onApprove: (WorkspaceRole, String, Double, Employee?) -> Unit,
  onReject: () -> Unit,
  onReviewLater: () -> Unit,
) {
  var assignedRole by remember(request.id) { mutableStateOf(WorkspaceRole.STAFF) }
  var selectedEmployee by remember(request.id) { mutableStateOf<Employee?>(null) }
  var employmentType by remember(request.id) { mutableStateOf(EmploymentType.DAILY.name) }
  var rateText by remember(request.id) { mutableStateOf("800") }

  AlertDialog(
    onDismissRequest = onReviewLater,
    icon = { Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("New Team Join Request") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              request.requesterName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(request.requesterEmail, style = MaterialTheme.typography.bodySmall)
            Text("Mobile: ${request.requesterPhone}", style = MaterialTheme.typography.bodySmall)
            if (!request.note.isNullOrBlank()) {
              Text("Note: ${request.note}", style = MaterialTheme.typography.bodySmall)
            }
            Text(
              "Requesting access to ${company.name}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
          }
        }

        Text("Assign App Role", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = assignedRole == WorkspaceRole.STAFF,
            onClick = { assignedRole = WorkspaceRole.STAFF },
            label = { Text("Staff") },
            modifier = Modifier
              .weight(1f)
              .testTag("assign_role_staff"),
          )
          FilterChip(
            selected = assignedRole == WorkspaceRole.MANAGER,
            onClick = { assignedRole = WorkspaceRole.MANAGER },
            label = { Text("Manager") },
            modifier = Modifier
              .weight(1f)
              .testTag("assign_role_manager"),
          )
        }
        Text(
          if (assignedRole == WorkspaceRole.MANAGER) {
            "Managers can approve staff same-day attendance and perform Step-1 expense review (cannot self-approve)."
          } else {
            "Staff can mark attendance with Selfie + GPS + Time, submit miscellaneous expenses, and request advances."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (unlinkedEmployees.isNotEmpty()) {
          Text("Link to Existing Staff Profile (Optional)", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = selectedEmployee == null,
              onClick = { selectedEmployee = null },
              label = { Text("Create New Profile", maxLines = 1) },
            )
            unlinkedEmployees.forEach { emp ->
              FilterChip(
                selected = selectedEmployee?.id == emp.id,
                onClick = { selectedEmployee = emp },
                label = { Text("${emp.name} (${emp.employeeCode})", maxLines = 1) },
              )
            }
          }
        }

        if (selectedEmployee == null) {
          Text("Salary Profile", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = employmentType == EmploymentType.DAILY.name,
              onClick = {
                employmentType = EmploymentType.DAILY.name
                if (rateText == "18000") rateText = "800"
              },
              label = { Text("Daily Wage") },
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = employmentType == EmploymentType.MONTHLY.name,
              onClick = {
                employmentType = EmploymentType.MONTHLY.name
                if (rateText == "800") rateText = "18000"
              },
              label = { Text("Monthly") },
              modifier = Modifier.weight(1f),
            )
          }

          OutlinedTextField(
            value = rateText,
            onValueChange = { rateText = it.filter { c -> c.isDigit() || c == '.' } },
            label = {
              Text(if (employmentType == EmploymentType.DAILY.name) "Daily Wage (₹) *" else "Monthly Salary (₹) *")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
          onClick = onReject,
          modifier = Modifier.testTag("decline_join_button"),
        ) {
          Text("Decline")
        }
        Button(
          onClick = {
            val rate = rateText.toDoubleOrNull() ?: 0.0
            onApprove(assignedRole, employmentType, rate, selectedEmployee)
          },
          enabled = selectedEmployee != null || (rateText.toDoubleOrNull() ?: 0.0) > 0.0,
          modifier = Modifier.testTag("approve_join_button"),
        ) {
          Text("Approve")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onReviewLater) {
        Spacer(Modifier.width(2.dp))
        Text("Later")
      }
    },
  )
}
