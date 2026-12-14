package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.data.model.PlanTier
import com.example.domain.FormValidators
import com.example.ui.components.CollapsibleOptionalSection
import com.example.ui.components.FieldValidationText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyFormSheet(
  existingCompany: Company? = null,
  onDismiss: () -> Unit,
  onSave: (Company, String, (String?) -> Unit) -> Unit,
) {
  var isSubmitting by remember(existingCompany?.id) { mutableStateOf(false) }
  // Swiping the sheet away during a save would hide its result.
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
  )
  var name by rememberSaveable(existingCompany) { mutableStateOf(existingCompany?.name ?: "") }
  var businessType by rememberSaveable(existingCompany) {
    mutableStateOf(existingCompany?.businessType ?: "Construction & Contracting")
  }
  var phone by rememberSaveable(existingCompany) { mutableStateOf(existingCompany?.phone ?: "") }
  var whatsappBusiness by rememberSaveable(existingCompany) {
    mutableStateOf(existingCompany?.whatsappBusinessNumber ?: "")
  }
  var address by rememberSaveable(existingCompany) { mutableStateOf(existingCompany?.address ?: "") }
  var gstin by rememberSaveable(existingCompany) { mutableStateOf(existingCompany?.gstin ?: "") }
  var branchName by rememberSaveable { mutableStateOf("Head Office") }
  var workingDays by rememberSaveable(existingCompany) {
    mutableStateOf((existingCompany?.defaultWorkingDaysPerMonth ?: 26L).toString())
  }
  var otMultiplier by rememberSaveable(existingCompany) {
    mutableStateOf((existingCompany?.overtimeHourlyMultiplier ?: 1.5).toString())
  }
  var epfEnabled by rememberSaveable(existingCompany) { mutableStateOf(existingCompany?.epfEnabled ?: false) }
  var planTier by rememberSaveable(existingCompany) {
    mutableStateOf(existingCompany?.planTier ?: PlanTier.FREE.name)
  }
  var showPolicyDetails by rememberSaveable(existingCompany) { mutableStateOf(existingCompany != null) }
  var fieldErrors by remember(existingCompany) { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by rememberSaveable(existingCompany) { mutableStateOf(false) }
  var saveError by remember(existingCompany) { mutableStateOf<String?>(null) }

  val nameFocus = remember { FocusRequester() }
  val phoneFocus = remember { FocusRequester() }
  val branchFocus = remember { FocusRequester() }
  val whatsappFocus = remember { FocusRequester() }
  val workingDaysFocus = remember { FocusRequester() }
  val otMultiplierFocus = remember { FocusRequester() }
  val gstinFocus = remember { FocusRequester() }

  fun revalidate(
    curName: String = name,
    curPhone: String = phone,
    curWhatsapp: String = whatsappBusiness,
    curWorkingDays: String = workingDays,
    curOtMult: String = otMultiplier,
    curGstin: String = gstin,
    curBranch: String = branchName,
  ) = FormValidators.validateCompanyForm(
    name = curName,
    phone = curPhone,
    whatsappBusiness = curWhatsapp,
    workingDays = curWorkingDays,
    otMultiplier = curOtMult,
    gstin = curGstin,
    branchName = curBranch,
    isNewCompany = existingCompany == null,
  )

  val businessCategories = listOf(
    "Construction & Contracting",
    "Retail Shop / Trading",
    "Service Company",
    "Manufacturing / Workshop",
    "Logistics & Transport",
  )

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (existingCompany == null) "Register Company" else "Company Settings",
        style = MaterialTheme.typography.headlineSmall,
      )
      Text(
        text = if (existingCompany == null) {
          "Enter your core business details to get started in seconds."
        } else {
          "Update your company profile and monthly payroll rules."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          if (hasSubmitted) fieldErrors = revalidate(curName = it).fieldErrors
        },
        label = { Text("Company Name *") },
        placeholder = { Text("e.g. Sharma Constructions") },
        isError = fieldErrors.containsKey("name"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["name"],
            testTagName = "company_name_error",
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(nameFocus)
          .testTag("company_name_input"),
      )

      Text("Business Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        businessCategories.forEach { cat ->
          FilterChip(
            selected = businessType == cat,
            onClick = { businessType = cat },
            label = { Text(cat, maxLines = 1) },
          )
        }
      }

      OutlinedTextField(
        value = phone,
        onValueChange = {
          phone = it
          if (hasSubmitted) fieldErrors = revalidate(curPhone = it).fieldErrors
        },
        label = { Text("Business Phone *") },
        placeholder = { Text("+91 9876543210") },
        isError = fieldErrors.containsKey("phone"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["phone"],
            testTagName = "company_phone_error",
          )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(phoneFocus)
          .testTag("company_phone_input"),
      )

      if (existingCompany == null) {
        OutlinedTextField(
          value = branchName,
          onValueChange = {
            branchName = it
            if (hasSubmitted) fieldErrors = revalidate(curBranch = it).fieldErrors
          },
          label = { Text("Primary Branch") },
          isError = fieldErrors.containsKey("branch"),
          supportingText = { FieldValidationText(fieldErrors["branch"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(branchFocus),
        )
      }

      // Progressive Disclosure for Payroll Policy & Optional Fields
      CollapsibleOptionalSection(
        title = "Payroll Policy & Optional Details",
        expanded = showPolicyDetails,
        onToggle = { showPolicyDetails = !showPolicyDetails },
      ) {
        OutlinedTextField(
          value = whatsappBusiness,
          onValueChange = {
            whatsappBusiness = it
            if (hasSubmitted) fieldErrors = revalidate(curWhatsapp = it).fieldErrors
          },
          label = { Text("WhatsApp Business Number") },
          placeholder = { Text("Used for payslip sharing") },
          isError = fieldErrors.containsKey("whatsapp"),
          supportingText = { FieldValidationText(fieldErrors["whatsapp"]) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(whatsappFocus),
        )

        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("Registered Address") },
          placeholder = { Text("Shop / Office Address, City") },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = workingDays,
            onValueChange = {
              val filtered = it.filter { ch -> ch.isDigit() }
              workingDays = filtered
              if (hasSubmitted) fieldErrors = revalidate(curWorkingDays = filtered).fieldErrors
            },
            label = { Text("Working Days/Mo") },
            isError = fieldErrors.containsKey("workingDays"),
            supportingText = { FieldValidationText(fieldErrors["workingDays"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .focusRequester(workingDaysFocus),
          )
          OutlinedTextField(
            value = otMultiplier,
            onValueChange = {
              otMultiplier = it
              if (hasSubmitted) fieldErrors = revalidate(curOtMult = it).fieldErrors
            },
            label = { Text("OT Multiplier") },
            isError = fieldErrors.containsKey("otMultiplier"),
            supportingText = { FieldValidationText(fieldErrors["otMultiplier"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .focusRequester(otMultiplierFocus),
          )
        }

        OutlinedTextField(
          value = gstin,
          onValueChange = {
            val upper = it.uppercase()
            gstin = upper
            if (hasSubmitted) fieldErrors = revalidate(curGstin = upper).fieldErrors
          },
          label = { Text("GSTIN (Optional)") },
          placeholder = { Text("e.g. 27AAPFU0939F1ZV") },
          isError = fieldErrors.containsKey("gstin"),
          supportingText = { FieldValidationText(fieldErrors["gstin"]) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(gstinFocus),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Enable Statutory EPF (12%)", style = MaterialTheme.typography.titleSmall)
            Text(
              "12% employee EPF deduction (capped at ₹15,000 basic).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = epfEnabled, onCheckedChange = { epfEnabled = it })
        }

        Text("Subscription Plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PlanTier.entries.forEach { tier ->
            FilterChip(
              selected = planTier == tier.name,
              onClick = { planTier = tier.name },
              label = { Text("${tier.label} (${tier.priceText})", maxLines = 1) },
            )
          }
        }
      }

      FieldValidationText(errorMessage = saveError)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss, enabled = !isSubmitting) {
          Text("Cancel")
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            if (isSubmitting) return@Button
            hasSubmitted = true
            val result = revalidate()
            fieldErrors = result.fieldErrors
            if (!result.isValid) {
              val optionalKeys = setOf("whatsapp", "workingDays", "otMultiplier", "gstin")
              if (result.fieldErrors.keys.any { it in optionalKeys }) {
                showPolicyDetails = true
              }
              when (result.firstErrorField) {
                "name" -> runCatching { nameFocus.requestFocus() }
                "phone" -> runCatching { phoneFocus.requestFocus() }
                "branch" -> runCatching { branchFocus.requestFocus() }
                "whatsapp" -> runCatching { whatsappFocus.requestFocus() }
                "workingDays" -> runCatching { workingDaysFocus.requestFocus() }
                "otMultiplier" -> runCatching { otMultiplierFocus.requestFocus() }
                "gstin" -> runCatching { gstinFocus.requestFocus() }
              }
              return@Button
            }
            isSubmitting = true
            val days = (workingDays.toLongOrNull() ?: 26L).coerceIn(1L, 31L)
            val otMult = (otMultiplier.toDoubleOrNull() ?: 1.5).coerceIn(0.5, 5.0)
            val model = (existingCompany ?: Company()).copy(
              name = name.trim(),
              businessType = businessType.trim(),
              phone = phone.trim(),
              whatsappBusinessNumber = whatsappBusiness.trim().takeIf { it.isNotEmpty() },
              address = address.trim().takeIf { it.isNotEmpty() },
              gstin = gstin.trim().takeIf { it.isNotEmpty() },
              defaultWorkingDaysPerMonth = days,
              overtimeHourlyMultiplier = otMult,
              epfEnabled = epfEnabled,
              epfEmployeeRate = 12.0,
              planTier = planTier,
            )
            saveError = null
            onSave(model, branchName.trim().ifBlank { "Head Office" }) { err ->
              isSubmitting = false
              saveError = err
            }
          },
          enabled = !isSubmitting,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("save_company_button"),
        ) {
          Text(if (existingCompany == null) "Register Company" else "Save Changes")
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
