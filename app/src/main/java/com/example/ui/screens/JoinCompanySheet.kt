package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanyDirectoryEntry
import com.example.data.model.UserMembership
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinCompanySheet(
  defaultName: String,
  lookupResult: CompanyDirectoryEntry?,
  lookupError: String?,
  myMemberships: List<UserMembership>,
  onLookupCode: (String) -> Unit,
  onClearLookup: () -> Unit,
  onSubmitJoinRequest: (CompanyDirectoryEntry, String, String, String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var joinCode by remember { mutableStateOf("") }
  var fullName by remember(defaultName) { mutableStateOf(defaultName) }
  var phone by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = {
      onClearLookup()
      onDismiss()
    },
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Join a Company", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Enter the Invite Code from your Company Owner to request access.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = joinCode,
          onValueChange = {
            joinCode = it.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' }
          },
          label = { Text("Invite Code *") },
          placeholder = { Text("e.g. SS48291") },
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("join_code_input"),
        )
        Button(
          onClick = { onLookupCode(joinCode) },
          enabled = joinCode.trim().length >= 4,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .height(54.dp)
            .testTag("lookup_company_button"),
        ) {
          Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Find")
        }
      }

      if (!lookupError.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            lookupError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (lookupResult != null) {
        MinimalCard(
          containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
          borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f),
          contentPadding = 14.dp,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              Icons.Default.Business,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                lookupResult.companyName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                "${lookupResult.businessType} • ${lookupResult.joinCode}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
              )
            }
            StatusPill(text = "Found", tone = PillTone.SUCCESS)
          }
        }

        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it },
          label = { Text("Your Full Name *") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("join_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Mobile / WhatsApp Number *") },
          placeholder = { Text("+91 98XXXXXXXX") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("join_phone_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Role / Note (Optional)") },
          placeholder = { Text("e.g. Site Supervisor or Electrician") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = {
              onClearLookup()
              onDismiss()
            }
          ) {
            Text("Cancel")
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              onSubmitJoinRequest(
                lookupResult,
                fullName.trim(),
                phone.trim(),
                note.trim().takeIf { it.isNotEmpty() },
              )
              onDismiss()
            },
            enabled = fullName.isNotBlank() && phone.trim().length >= 5,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("submit_join_request_button"),
          ) {
            Text("Send Request")
          }
        }
      } else {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          OutlinedButton(
            onClick = {
              onClearLookup()
              onDismiss()
            },
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Close")
          }
        }
      }

      if (myMemberships.isNotEmpty()) {
        MinimalSectionHeader("Your Requests & Companies")
        myMemberships.forEach { mem ->
          MinimalCard(contentPadding = 12.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(mem.companyName, style = MaterialTheme.typography.titleSmall)
                Text(
                  "Code ${mem.joinCode} • ${mem.role}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              StatusPill(
                text = mem.status.lowercase().replaceFirstChar { it.uppercase() },
                tone = when (mem.status) {
                  "APPROVED" -> PillTone.SUCCESS
                  "REJECTED" -> PillTone.DANGER
                  else -> PillTone.WARNING
                },
              )
            }
          }
        }
      }
      Spacer(Modifier.height(16.dp))
    }
  }
}
