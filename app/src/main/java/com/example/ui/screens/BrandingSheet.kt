package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Company
import com.example.domain.DocumentBranding
import com.example.ui.components.FieldValidationText
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandingSheet(
  company: Company,
  onSave: (header: String, footer: String, logoBytes: ByteArray?, removeLogo: Boolean, done: (String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var header by remember { mutableStateOf(company.brandHeader.orEmpty()) }
  var footer by remember { mutableStateOf(company.brandFooter.orEmpty()) }
  var newLogo by remember { mutableStateOf<ByteArray?>(null) }
  var removeLogo by remember { mutableStateOf(false) }
  var logoError by remember { mutableStateOf<String?>(null) }
  var saving by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      scope.launch {
        runCatching { withContext(Dispatchers.IO) { prepareLogo(context, uri) } }
          .onSuccess { bytes ->
            logoError = DocumentBranding.validateLogo(bytes)
            if (logoError == null) {
              newLogo = bytes
              removeLogo = false
            }
          }
          .onFailure { logoError = "Could not read this image. Choose a PNG or JPEG file." }
      }
    }
  }

  val previewLogo = when {
    newLogo != null -> Base64.encodeToString(newLogo, Base64.NO_WRAP)
    removeLogo -> null
    else -> company.brandLogoBase64
  }
  // Same function the PDF generator uses, so the preview matches the generated statement.
  val branding = DocumentBranding.forCompany(
    company.copy(brandHeader = header, brandFooter = footer, brandLogoBase64 = previewLogo)
  )
  val textError = DocumentBranding.validateText(header, footer)

  ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Salary Statement Branding", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Applies to salary statements generated from now on for ${company.name}. Paid salary data is not changed.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedTextField(
        value = header,
        onValueChange = { header = it.take(DocumentBranding.MAX_HEADER) },
        label = { Text("Header (leave empty to use company name)") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("branding_header_input"),
      )
      OutlinedTextField(
        value = footer,
        onValueChange = { footer = it.take(DocumentBranding.MAX_FOOTER) },
        label = { Text("Footer") },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("branding_footer_input"),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("branding_pick_logo"),
        ) { Text(if (previewLogo == null) "Upload logo" else "Replace logo") }
        if (previewLogo != null) {
          TextButton(onClick = { newLogo = null; removeLogo = true }) { Text("Remove logo") }
        }
      }
      Text(
        "PNG or JPEG, up to ${DocumentBranding.MAX_LOGO_BYTES / 1024} KB. Large images are resized automatically.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FieldValidationText(logoError ?: textError ?: saveError)

      Text("Preview", style = MaterialTheme.typography.labelLarge)
      MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("branding_preview")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          branding.logoBase64?.let { b64 ->
            val bmp = remember(b64) {
              runCatching { Base64.decode(b64, Base64.DEFAULT).let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull()
            }
            bmp?.let { Image(it.asImageBitmap(), contentDescription = "Company logo", modifier = Modifier.size(44.dp)) }
          }
          Column {
            Text(branding.headerTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (branding.headerSubtitle.isNotBlank()) {
              Text(branding.headerSubtitle, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
        HairlineDivider()
        Text("SALARY SLIP • Sample Employee • Net Payable ₹25,000", style = MaterialTheme.typography.bodySmall)
        HairlineDivider()
        Text(branding.footer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }

      Row(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        Button(
          onClick = {
            saving = true
            saveError = null
            // The caller closes the sheet on success; on failure the input stays for a retry.
            onSave(header, footer, newLogo, removeLogo) { err -> saving = false; saveError = err }
          },
          enabled = !saving && textError == null && logoError == null,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("branding_save_button"),
        ) { Text(if (saving) "Saving..." else "Save Branding") }
      }
    }
  }
}

/** Reads the picked image, scales it to at most 512 px, and re-encodes it as PNG (or JPEG if still too big). */
private fun prepareLogo(context: Context, uri: Uri): ByteArray {
  // Read at most 10 MB, so a huge file cannot exhaust memory before it is scaled down.
  val maxSource = 10 * 1024 * 1024
  val raw = context.contentResolver.openInputStream(uri)?.use { it.readNBytesCompat(maxSource + 1) } ?: error("Empty image")
  require(raw.size <= maxSource) { "Choose an image smaller than 10 MB." }
  val src = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: error("Not an image")
  val scale = minOf(1f, 512f / maxOf(src.width, src.height))
  val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
  val png = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
  if (png.size <= DocumentBranding.MAX_LOGO_BYTES) return png
  return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
  val out = java.io.ByteArrayOutputStream()
  val buf = ByteArray(8192)
  while (out.size() < limit) {
    val n = read(buf, 0, minOf(buf.size, limit - out.size()))
    if (n < 0) break
    out.write(buf, 0, n)
  }
  return out.toByteArray()
}
