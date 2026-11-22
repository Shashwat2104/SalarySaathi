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
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.PlanTier
import com.example.ui.components.CollapsibleOptionalSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyFormSheet(
  existingCompany: Company? = null,
  onDismiss: () -> Unit,
  onSave: (Company, String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(existingCompany) { mutableStateOf(existingCompany?.name ?: "") }
  var businessType by remember(existingCompany) {
    mutableStateOf(existingCompany?.businessType ?: "Construction & Contracting")
  }
  var phone by remember(existingCompany) { mutableStateOf(existingCompany?.phone ?: "") }
  var whatsappBusiness by remember(existingCompany) {
    mutableStateOf(existingCompany?.whatsappBusinessNumber ?: "")
  }
  var address by remember(existingCompany) { mutableStateOf(existingCompany?.address ?: "") }
  var gstin by remember(existingCompany) { mutableStateOf(existingCompany?.gstin ?: "") }
  var branchName by remember { mutableStateOf("Head Office") }
  var workingDays by remember(existingCompany) {
    mutableStateOf((existingCompany?.defaultWorkingDaysPerMonth ?: 26L).toString())
  }
  var otMultiplier by remember(existingCompany) {
    mutableStateOf((existingCompany?.overtimeHourlyMultiplier ?: 1.5).toString())
  }
  var epfEnabled by remember(existingCompany) { mutableStateOf(existingCompany?.epfEnabled ?: false) }
  var planTier by remember(existingCompany) {
    mutableStateOf(existingCompany?.planTier ?: PlanTier.FREE.name)
  }
  var showPolicyDetails by remember(existingCompany) { mutableStateOf(existingCompany != null) }

  val businessCategories = listOf(
    "Construction & Contracting",
    "Retail Shop / Trading",
    "Service Company",
    "Manufacturing / Workshop",
    "Logistics & Transport",
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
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
        onValueChange = { name = it },
        label = { Text("Company Name *") },
        placeholder = { Text("e.g. Sharma Constructions") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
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
        onValueChange = { phone = it },
        label = { Text("Business Phone *") },
        placeholder = { Text("+91 9876543210") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("company_phone_input"),
      )

      if (existingCompany == null) {
        OutlinedTextField(
          value = branchName,
          onValueChange = { branchName = it },
          label = { Text("Primary Branch") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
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
          onValueChange = { whatsappBusiness = it },
          label = { Text("WhatsApp Business Number") },
          placeholder = { Text("Used for payslip sharing") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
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
            onValueChange = { workingDays = it.filter { ch -> ch.isDigit() } },
            label = { Text("Working Days/Mo") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = otMultiplier,
            onValueChange = { otMultiplier = it },
            label = { Text("OT Multiplier") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
        }

        OutlinedTextField(
          value = gstin,
          onValueChange = { gstin = it.uppercase() },
          label = { Text("GSTIN (Optional)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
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

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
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
            onSave(model, branchName.trim().ifBlank { "Head Office" })
          },
          enabled = name.isNotBlank() && phone.trim().length >= 5,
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
