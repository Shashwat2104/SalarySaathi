package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.JoinRequest
import com.example.data.model.WorkspaceRole
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard

@Composable
fun JoinRequestApprovalDialog(
  company: Company,
  request: JoinRequest,
  unlinkedEmployees: List<Employee>,
  onApprove: (WorkspaceRole, String, Double, Employee?, (String?) -> Unit) -> Unit,
  onReject: ((String?) -> Unit) -> Unit,
  onReviewLater: () -> Unit,
) {
  var assignedRole by remember(request.id) { mutableStateOf(WorkspaceRole.STAFF) }
  var selectedEmployee by remember(request.id) { mutableStateOf<Employee?>(null) }
  var employmentType by remember(request.id) { mutableStateOf(EmploymentType.DAILY.name) }
  var rateText by remember(request.id) { mutableStateOf("") }
  var busy by remember(request.id) { mutableStateOf(false) }
  var error by remember(request.id) { mutableStateOf<String?>(null) }
  var showDeclineConfirm by remember(request.id) { mutableStateOf(false) }

  if (showDeclineConfirm) {
    ConfirmActionDialog(
      title = "Decline request?",
      message = "${request.requesterName} will not get access to ${company.name}. They can send a new request later.",
      confirmLabel = "Decline",
      isDestructive = true,
      isProcessing = busy,
      errorMessage = error,
      onConfirm = {
        busy = true
        error = null
        onReject { err ->
          busy = false
          if (err == null) {
            showDeclineConfirm = false
          } else {
            error = err
          }
        }
      },
      onDismiss = {
        showDeclineConfirm = false
        error = null
      },
    )
  }

  AlertDialog(
    onDismissRequest = { if (!busy) onReviewLater() },
    title = { Text("Team Join Request") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        MinimalCard(contentPadding = 12.dp) {
          Text(request.requesterName, style = MaterialTheme.typography.titleSmall)
          Text(
            "${request.requesterEmail} • ${request.requesterPhone}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!request.note.isNullOrBlank()) {
            Text("Note: ${request.note}", style = MaterialTheme.typography.bodySmall)
          }
          Text(
            "Requesting access to ${company.name}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text("Assign Role", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            "Can approve staff attendance and Step-1 expenses."
          } else {
            "Can mark daily attendance, claim expenses, and request advances."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (unlinkedEmployees.isNotEmpty()) {
          Text("Link Existing Staff (Optional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = selectedEmployee == null,
              onClick = { selectedEmployee = null },
              label = { Text("Create New", maxLines = 1) },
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
          Text("Pay Structure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = employmentType == EmploymentType.DAILY.name,
              onClick = { employmentType = EmploymentType.DAILY.name },
              label = { Text("Daily Wage") },
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = employmentType == EmploymentType.MONTHLY.name,
              onClick = { employmentType = EmploymentType.MONTHLY.name },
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
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        FieldValidationText(errorMessage = if (showDeclineConfirm) null else error)
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
          onClick = {
            error = null
            showDeclineConfirm = true
          },
          enabled = !busy,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("decline_join_button"),
        ) {
          Text("Decline")
        }
        Button(
          onClick = {
            val rate = rateText.toDoubleOrNull() ?: 0.0
            busy = true
            error = null
            onApprove(assignedRole, employmentType, rate, selectedEmployee) { err ->
              busy = false
              error = err
            }
          },
          enabled = !busy && (selectedEmployee != null || (rateText.toDoubleOrNull() ?: 0.0) > 0.0),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("approve_join_button"),
        ) {
          Text("Approve")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onReviewLater, enabled = !busy) {
        Spacer(Modifier.width(2.dp))
        Text("Later")
      }
    },
  )
}
