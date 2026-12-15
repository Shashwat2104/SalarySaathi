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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CompanyDirectoryEntry
import com.example.data.model.UserMembership
import com.example.domain.FormValidators
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.FieldValidationText
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.utils.ActionableError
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
  onSubmitJoinRequest: (CompanyDirectoryEntry, String, String, String?, (String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var joinCode by rememberSaveable { mutableStateOf("") }
  var joinCodeError by rememberSaveable { mutableStateOf<String?>(null) }
  var fullName by rememberSaveable(defaultName) { mutableStateOf(defaultName) }
  var phone by rememberSaveable { mutableStateOf("") }
  var note by rememberSaveable { mutableStateOf("") }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by rememberSaveable { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var submitError by remember { mutableStateOf<String?>(null) }
  val codeFocus = remember { FocusRequester() }
  val nameFocus = remember { FocusRequester() }
  val phoneFocus = remember { FocusRequester() }

  ModalBottomSheet(
    onDismissRequest = {
      if (!isSubmitting) {
        onClearLookup()
        onDismiss()
      }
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
      Text(stringResource(R.string.home_join_company), style = MaterialTheme.typography.headlineSmall)
      Text(
        stringResource(R.string.home_join_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
      ) {
        OutlinedTextField(
          value = joinCode,
          onValueChange = {
            val cleaned = it.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' }
            if (cleaned != joinCode) onClearLookup() // a found company belongs to the old code
            joinCode = cleaned
            if (joinCodeError != null) {
              joinCodeError = FormValidators.validateJoinCode(cleaned).errorMessage
            }
          },
          label = { Text(stringResource(R.string.home_invite_code_label)) },
          placeholder = { Text(stringResource(R.string.home_invite_code_placeholder)) },
          isError = joinCodeError != null,
          supportingText = {
            FieldValidationText(
              errorMessage = joinCodeError,
              testTagName = "join_code_error",
            )
          },
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .focusRequester(codeFocus)
            .testTag("join_code_input"),
        )
        Button(
          onClick = {
            val v = FormValidators.validateJoinCode(joinCode)
            joinCodeError = v.errorMessage
            if (!v.isValid) {
              runCatching { codeFocus.requestFocus() }
              return@Button
            }
            onLookupCode(joinCode)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .padding(top = 4.dp)
            .heightIn(min = 54.dp)
            .testTag("lookup_company_button"),
        ) {
          Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.home_find))
        }
      }

      if (!lookupError.isNullOrBlank()) {
        ActionableErrorBanner(
          error = ActionableError(
            title = stringResource(R.string.home_lookup_failed),
            message = lookupError,
            canRetry = true,
          ),
          onRetry = { onLookupCode(joinCode) },
          onDismiss = onClearLookup,
        )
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
                stringResource(
                  R.string.home_dot_pair,
                  legacyBusinessTypes[lookupResult.businessType] ?: lookupResult.businessType,
                  lookupResult.joinCode,
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
              )
            }
            StatusPill(text = stringResource(R.string.home_found), tone = PillTone.SUCCESS)
          }
        }

        OutlinedTextField(
          value = fullName,
          onValueChange = {
            fullName = it
            if (hasSubmitted) fieldErrors = FormValidators.validateJoinCompanyForm(it, phone, note).fieldErrors
          },
          label = { Text(stringResource(R.string.home_your_full_name)) },
          isError = fieldErrors.containsKey("fullName"),
          supportingText = { FieldValidationText(fieldErrors["fullName"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(nameFocus)
            .testTag("join_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            if (hasSubmitted) fieldErrors = FormValidators.validateJoinCompanyForm(fullName, it, note).fieldErrors
          },
          label = { Text(stringResource(R.string.home_mobile_label)) },
          placeholder = { Text(stringResource(R.string.home_mobile_placeholder)) },
          isError = fieldErrors.containsKey("phone"),
          supportingText = { FieldValidationText(fieldErrors["phone"]) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(phoneFocus)
            .testTag("join_phone_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = {
            note = it
            if (hasSubmitted) fieldErrors = FormValidators.validateJoinCompanyForm(fullName, phone, it).fieldErrors
          },
          label = { Text(stringResource(R.string.home_role_note_label)) },
          placeholder = { Text(stringResource(R.string.home_role_note_placeholder)) },
          isError = fieldErrors.containsKey("note"),
          supportingText = { FieldValidationText(fieldErrors["note"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        FieldValidationText(errorMessage = submitError)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = {
              onClearLookup()
              onDismiss()
            },
            enabled = !isSubmitting,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(R.string.home_cancel))
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              if (isSubmitting) return@Button
              hasSubmitted = true
              val validation = FormValidators.validateJoinCompanyForm(fullName, phone, note)
              fieldErrors = validation.fieldErrors
              if (!validation.isValid) {
                when (validation.firstErrorField) {
                  "fullName" -> runCatching { nameFocus.requestFocus() }
                  "phone" -> runCatching { phoneFocus.requestFocus() }
                }
                return@Button
              }
              isSubmitting = true
              submitError = null
              onSubmitJoinRequest(
                lookupResult,
                fullName.trim(),
                phone.trim(),
                note.trim().takeIf { it.isNotEmpty() },
              ) { err ->
                isSubmitting = false
                if (err == null) onDismiss() else submitError = err
              }
            },
            enabled = !isSubmitting && lookupResult.joinCode.equals(joinCode, ignoreCase = true),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("submit_join_request_button"),
          ) {
            Text(stringResource(R.string.home_send_request))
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
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(R.string.home_close))
          }
        }
      }

      if (myMemberships.isNotEmpty()) {
        MinimalSectionHeader(stringResource(R.string.home_your_requests))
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
                  stringResource(R.string.home_membership_meta, mem.joinCode, joinRoleWords(mem.role)),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              StatusPill(
                text = when (mem.status) {
                  "APPROVED" -> stringResource(R.string.home_status_approved)
                  "REJECTED" -> stringResource(R.string.home_status_rejected)
                  "PENDING" -> stringResource(R.string.home_status_pending)
                  "REMOVED" -> stringResource(R.string.home_status_removed)
                  else -> mem.status.lowercase().replaceFirstChar { it.uppercase() }
                },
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
