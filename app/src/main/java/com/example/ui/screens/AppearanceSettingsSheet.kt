package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.BuiltInFontOption
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.ColorContrastUtils
import com.example.data.preferences.CustomFontRecord
import com.example.data.preferences.CustomThemeDefinition
import com.example.data.preferences.FontSizePreset
import com.example.data.preferences.UserAppearanceConfig
import com.example.data.preferences.UserPreferencesStore
import com.example.domain.FormValidators
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.buildCustomColorScheme
import com.example.ui.theme.resolveFontPair
import com.example.utils.ActionableError
import com.example.utils.AppErrorHandler
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsSheet(
  userId: String?,
  config: UserAppearanceConfig,
  prefsStore: UserPreferencesStore,
  onUpdateConfig: (UserAppearanceConfig) -> Unit,
  onRestartOnboarding: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedSection by remember { mutableIntStateOf(0) } // 0 = Theme, 1 = Font, 2 = Text Size
  var showThemeEditor by remember { mutableStateOf(false) }
  var editingTheme by remember { mutableStateOf<CustomThemeDefinition?>(null) }
  var pendingDeleteTheme by remember { mutableStateOf<CustomThemeDefinition?>(null) }
  var pendingDeleteFont by remember { mutableStateOf<CustomFontRecord?>(null) }
  var showResetConfirm by remember { mutableStateOf(false) }
  var fontImportError by remember { mutableStateOf<ActionableError?>(null) }
  var previewFontId by remember(config.selectedFontId) { mutableStateOf(config.selectedFontId) }

  val fontPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val result = prefsStore.importCustomFontFromUri(userId, uri)
      result.onSuccess { record ->
        fontImportError = null
        val refreshed = prefsStore.load(userId)
        previewFontId = record.id
        onUpdateConfig(refreshed)
      }.onFailure { err ->
        fontImportError = AppErrorHandler.handle("import custom font", err, "AppearanceSettings")
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Appearance & Help", style = MaterialTheme.typography.headlineSmall)
          Text(
            "Saved on this device only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_appearance_button")) {
          Text("Done")
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedSection == 0,
          onClick = { selectedSection = 0 },
          shape = SegmentedButtonDefaults.itemShape(0, 3),
          icon = { Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("appearance_tab_themes"),
        ) {
          Text("Themes", maxLines = 1)
        }
        SegmentedButton(
          selected = selectedSection == 1,
          onClick = { selectedSection = 1 },
          shape = SegmentedButtonDefaults.itemShape(1, 3),
          icon = { Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("appearance_tab_fonts"),
        ) {
          Text("Fonts", maxLines = 1)
        }
        SegmentedButton(
          selected = selectedSection == 2,
          onClick = { selectedSection = 2 },
          shape = SegmentedButtonDefaults.itemShape(2, 3),
          icon = { Icon(Icons.Outlined.FormatSize, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("appearance_tab_size"),
        ) {
          Text("Size", maxLines = 1)
        }
      }

      when (selectedSection) {
        0 -> {
          // Built-in Themes
          MinimalSectionHeader("Built-in Themes")
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BuiltInThemePreset.entries.forEach { preset ->
              val isSelected = config.selectedThemeId == preset.id
              Surface(
                onClick = {
                  val next = config.copy(selectedThemeId = preset.id)
                  prefsStore.save(userId, next)
                  onUpdateConfig(next)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("theme_preset_${preset.id}"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ThemeSwatchPreview(
                    bgHex = preset.previewBgHex,
                    surfaceHex = preset.previewSurfaceHex,
                    primaryHex = preset.previewPrimaryHex,
                    accentHex = preset.previewAccentHex,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(preset.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(
                      preset.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (isSelected) {
                    Icon(
                      Icons.Default.Check,
                      contentDescription = "Selected",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }

          // Custom Themes
          MinimalSectionHeader(
            title = "Your Custom Themes",
            actionLabel = "Create Theme",
            onActionClick = {
              editingTheme = null
              showThemeEditor = true
            },
          )

          if (config.customThemes.isEmpty()) {
            MinimalCard(contentPadding = 14.dp) {
              Text(
                "Create a personal color palette with custom background, surface, primary, text, border, and accent colors.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(
                onClick = {
                  editingTheme = null
                  showThemeEditor = true
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("create_custom_theme_button"),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Custom Theme")
              }
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              config.customThemes.forEach { custom ->
                val isSelected = config.selectedThemeId == custom.id
                Surface(
                  onClick = {
                    val next = config.copy(selectedThemeId = custom.id)
                    prefsStore.save(userId, next)
                    onUpdateConfig(next)
                  },
                  shape = RoundedCornerShape(14.dp),
                  color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                  border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_theme_item_${custom.id}"),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    ThemeSwatchPreview(
                      bgHex = custom.backgroundHex,
                      surfaceHex = custom.surfaceHex,
                      primaryHex = custom.primaryHex,
                      accentHex = custom.accentHex,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(custom.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(
                        if (custom.isDark) "Dark custom theme" else "Light custom theme",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(onClick = {
                      editingTheme = custom
                      showThemeEditor = true
                    }) {
                      Icon(Icons.Outlined.Edit, contentDescription = "Edit ${custom.name}", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { pendingDeleteTheme = custom }) {
                      Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete ${custom.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        1 -> {
          // Live Font Preview Card
          val previewCustomRecord = config.customFonts.firstOrNull { it.id == previewFontId }
          val previewCustomFamily = remember(previewCustomRecord, userId) {
            prefsStore.loadCustomFontFamily(userId, previewCustomRecord)
          }
          val (previewHeadFont, previewBodyFont) = remember(previewFontId, previewCustomFamily) {
            resolveFontPair(previewFontId, previewCustomFamily)
          }

          MinimalCard(contentPadding = 16.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Live Font Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (previewFontId != config.selectedFontId) {
                Button(
                  onClick = {
                    val next = config.copy(selectedFontId = previewFontId)
                    prefsStore.save(userId, next)
                    onUpdateConfig(next)
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("apply_preview_font_button"),
                ) {
                  Text("Apply Font")
                }
              } else {
                StatusPill(text = "Active", tone = PillTone.SUCCESS)
              }
            }
            Text(
              text = "Sharma Constructions — ₹42,500",
              style = MaterialTheme.typography.titleLarge.copy(fontFamily = previewHeadFont),
            )
            Text(
              text = "Daily attendance, advances, and instant PDF payslips stay crisp and readable across phones and tablets.",
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = previewBodyFont),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          MinimalSectionHeader("Built-in Fonts")
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BuiltInFontOption.entries.forEach { option ->
              val isPreviewing = previewFontId == option.id
              val isApplied = config.selectedFontId == option.id
              Surface(
                onClick = { previewFontId = option.id },
                shape = RoundedCornerShape(12.dp),
                color = if (isPreviewing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                  if (isPreviewing) 1.5.dp else 1.dp,
                  if (isPreviewing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("font_option_${option.id}"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(option.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(option.styleTag, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  if (isApplied) {
                    StatusPill(text = "Applied", tone = PillTone.SUCCESS)
                  } else if (isPreviewing) {
                    StatusPill(text = "Previewing", tone = PillTone.INFO)
                  }
                }
              }
            }
          }

          MinimalSectionHeader("Custom Uploaded Fonts (.ttf / .otf)")
          if (fontImportError != null) {
            ActionableErrorBanner(
              error = fontImportError!!,
              onDismiss = { fontImportError = null },
            )
          }
          OutlinedButton(
            onClick = {
              fontImportError = null
              fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*"))
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("upload_custom_font_button"),
          ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Import Font File (.ttf or .otf, max 5MB)")
          }

          if (config.customFonts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              config.customFonts.forEach { rec ->
                val isPreviewing = previewFontId == rec.id
                val isApplied = config.selectedFontId == rec.id
                Surface(
                  onClick = { previewFontId = rec.id },
                  shape = RoundedCornerShape(12.dp),
                  color = if (isPreviewing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                  border = BorderStroke(
                    if (isPreviewing) 1.5.dp else 1.dp,
                    if (isPreviewing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  ),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(rec.displayName, style = MaterialTheme.typography.titleSmall)
                      Text(
                        "${rec.format} • ${(rec.sizeBytes / 1024L).coerceAtLeast(1L)} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (isApplied) {
                      StatusPill(text = "Applied", tone = PillTone.SUCCESS)
                    }
                    IconButton(onClick = { pendingDeleteFont = rec }) {
                      Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Remove ${rec.displayName}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          // Adjustable Font Size
          val percent = (config.fontScale * 100f).roundToInt()
          MinimalSectionHeader("Text Size Presets")
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FontSizePreset.entries.forEach { preset ->
              val selected = kotlin.math.abs(config.fontScale - preset.scale) < 0.02f
              FilterChip(
                selected = selected,
                onClick = {
                  val next = config.copy(fontScale = preset.scale)
                  prefsStore.save(userId, next)
                  onUpdateConfig(next)
                },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("font_size_${preset.name.lowercase(Locale.US)}"),
              )
            }
          }

          MinimalCard(contentPadding = 16.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Fine-Tune Scale", style = MaterialTheme.typography.titleSmall)
              StatusPill(text = "$percent%", tone = PillTone.INFO)
            }
            Slider(
              value = config.fontScale,
              onValueChange = { newScale ->
                val snapped = (newScale * 20f).roundToInt() / 20f
                val next = config.copy(
                  fontScale = snapped.coerceIn(FontSizePreset.MIN_SCALE, FontSizePreset.MAX_SCALE)
                )
                prefsStore.save(userId, next)
                onUpdateConfig(next)
              },
              valueRange = FontSizePreset.MIN_SCALE..FontSizePreset.MAX_SCALE,
              steps = 11,
              modifier = Modifier.testTag("font_scale_slider"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("85%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("100%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("145%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HairlineDivider()
            Text("Live Readability Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Net Salary Payable: ₹18,450", style = MaterialTheme.typography.titleMedium)
            Text(
              "All labels, buttons, attendance calendars, and forms scale smoothly without clipping.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      HairlineDivider()

      // Onboarding Tour & Reset Defaults
      MinimalSectionHeader("Guided Tour & Defaults")
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            onDismiss()
            onRestartOnboarding()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("restart_onboarding_button"),
        ) {
          Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("App Tour", maxLines = 1)
        }
        OutlinedButton(
          onClick = { showResetConfirm = true },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("reset_appearance_button"),
        ) {
          Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Reset Defaults", maxLines = 1)
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }

  if (showThemeEditor) {
    CustomThemeEditorSheet(
      existing = editingTheme,
      onDismiss = { showThemeEditor = false },
      onSave = { saved ->
        val updatedThemes = (config.customThemes.filterNot { it.id == saved.id } + saved)
        val next = config.copy(customThemes = updatedThemes, selectedThemeId = saved.id)
        prefsStore.save(userId, next)
        onUpdateConfig(next)
        showThemeEditor = false
      },
    )
  }

  pendingDeleteTheme?.let { themeToDelete ->
    ConfirmActionDialog(
      title = "Delete custom theme",
      affectedItemLabel = themeToDelete.name,
      message = "Are you sure you want to permanently delete this custom theme? If it is currently active, SalarySaathi will switch back to System Auto.",
      confirmLabel = "Delete",
      confirmTestTag = "confirm_delete_theme_button",
      onConfirm = {
        val nextThemes = config.customThemes.filterNot { it.id == themeToDelete.id }
        val nextSelected = if (config.selectedThemeId == themeToDelete.id) {
          BuiltInThemePreset.SYSTEM_AUTO.id
        } else {
          config.selectedThemeId
        }
        val next = config.copy(customThemes = nextThemes, selectedThemeId = nextSelected)
        prefsStore.save(userId, next)
        onUpdateConfig(next)
        pendingDeleteTheme = null
      },
      onDismiss = { pendingDeleteTheme = null },
    )
  }

  pendingDeleteFont?.let { fontToDelete ->
    ConfirmActionDialog(
      title = "Remove custom font",
      affectedItemLabel = fontToDelete.displayName,
      message = "Are you sure you want to remove this uploaded font from your account? If it is active, typography will revert to the default font.",
      confirmLabel = "Remove",
      confirmTestTag = "confirm_delete_font_button",
      onConfirm = {
        val updated = prefsStore.deleteCustomFont(userId, fontToDelete.id)
        previewFontId = updated.selectedFontId
        onUpdateConfig(updated)
        pendingDeleteFont = null
      },
      onDismiss = { pendingDeleteFont = null },
    )
  }

  if (showResetConfirm) {
    ConfirmActionDialog(
      title = "Reset appearance settings",
      message = "Restore theme, font family, and text size back to SalarySaathi defaults? Your saved custom themes and uploaded fonts will remain available.",
      confirmLabel = "Reset",
      isDestructive = false,
      confirmTestTag = "confirm_reset_appearance_button",
      onConfirm = {
        val reset = prefsStore.resetAppearanceToDefaults(userId, keepOnboardingCompleted = true)
        previewFontId = reset.selectedFontId
        onUpdateConfig(reset)
        showResetConfirm = false
      },
      onDismiss = { showResetConfirm = false },
    )
  }
}

@Composable
private fun ThemeSwatchPreview(
  bgHex: String,
  surfaceHex: String,
  primaryHex: String,
  accentHex: String,
) {
  val bg = ColorContrastUtils.parseHexOrDefault(bgHex, Color.White)
  val surface = ColorContrastUtils.parseHexOrDefault(surfaceHex, Color.White)
  val primary = ColorContrastUtils.parseHexOrDefault(primaryHex, Color.Black)
  val accent = ColorContrastUtils.parseHexOrDefault(accentHex, Color.Blue)

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bg,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.size(width = 48.dp, height = 36.dp),
  ) {
    Row(
      modifier = Modifier.padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(3.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .height(24.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(surface),
      )
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(primary))
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accent))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomThemeEditorSheet(
  existing: CustomThemeDefinition?,
  onDismiss: () -> Unit,
  onSave: (CustomThemeDefinition) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var isDark by remember(existing) { mutableStateOf(existing?.isDark ?: false) }
  var primaryHex by remember(existing) { mutableStateOf(existing?.primaryHex ?: "#1D4ED8") }
  var secondaryHex by remember(existing) { mutableStateOf(existing?.secondaryHex ?: "#059669") }
  var backgroundHex by remember(existing) { mutableStateOf(existing?.backgroundHex ?: "#F8FAFC") }
  var surfaceHex by remember(existing) { mutableStateOf(existing?.surfaceHex ?: "#FFFFFF") }
  var textHex by remember(existing) { mutableStateOf(existing?.textHex ?: "#0F172A") }
  var borderHex by remember(existing) { mutableStateOf(existing?.borderHex ?: "#CBD5E1") }
  var accentHex by remember(existing) { mutableStateOf(existing?.accentHex ?: "#D97706") }
  var showValidation by remember { mutableStateOf(false) }

  val nameErr = if (showValidation) FormValidators.validateRequiredText("Theme Name", name, 2, 40, "Royal Indigo").errorMessage else null
  val primaryErr = FormValidators.validateHexColor("Primary Color", primaryHex).errorMessage
  val secondaryErr = FormValidators.validateHexColor("Secondary Color", secondaryHex).errorMessage
  val bgErr = FormValidators.validateHexColor("Background Color", backgroundHex).errorMessage
  val surfaceErr = FormValidators.validateHexColor("Surface Color", surfaceHex).errorMessage
  val textErr = FormValidators.validateHexColor("Text Color", textHex).errorMessage
  val borderErr = FormValidators.validateHexColor("Border Color", borderHex).errorMessage
  val accentErr = FormValidators.validateHexColor("Accent Color", accentHex).errorMessage

  val allValid = FormValidators.validateRequiredText("Theme Name", name, 2, 40).isValid &&
    listOf(primaryErr, secondaryErr, bgErr, surfaceErr, textErr, borderErr, accentErr).all { it == null }

  val draft = CustomThemeDefinition(
    id = existing?.id ?: "custom_${java.util.UUID.randomUUID().toString().take(8)}",
    name = name.trim().ifBlank { "Preview Theme" },
    isDark = isDark,
    primaryHex = primaryHex,
    secondaryHex = secondaryHex,
    backgroundHex = backgroundHex,
    surfaceHex = surfaceHex,
    textHex = textHex,
    borderHex = borderHex,
    accentHex = accentHex,
  )
  val previewScheme = remember(draft) { buildCustomColorScheme(draft) }
  val contrast = remember(textHex, surfaceHex) { ColorContrastUtils.contrastRatio(textHex, surfaceHex) }

  val quickSwatches = listOf("#111827", "#1D4ED8", "#059669", "#7C3AED", "#B45309", "#BE123C", "#0F172A", "#FFFFFF", "#F8FAFC", "#131924")

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(if (existing == null) "Create Custom Theme" else "Edit Custom Theme", style = MaterialTheme.typography.headlineSmall)

      // Live Mini App Preview
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = previewScheme.background,
        border = BorderStroke(1.dp, previewScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Live Theme Preview", style = MaterialTheme.typography.titleSmall, color = previewScheme.onBackground)
            val aaLabel = String.format(Locale.US, "Contrast %.1f:1 %s", contrast, if (contrast >= 4.5) "✓ AA" else "Low")
            StatusPill(text = aaLabel, tone = if (contrast >= 4.5) PillTone.SUCCESS else PillTone.WARNING)
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = previewScheme.surface,
            border = BorderStroke(1.dp, previewScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Monthly Payroll", style = MaterialTheme.typography.labelMedium, color = previewScheme.onSurfaceVariant)
                Text("₹64,200", style = MaterialTheme.typography.titleMedium, color = previewScheme.onSurface)
              }
              Surface(shape = RoundedCornerShape(8.dp), color = previewScheme.primary) {
                Text(
                  "Pay",
                  style = MaterialTheme.typography.labelLarge,
                  color = previewScheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
              }
            }
          }
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Theme Name *") },
        placeholder = { Text("e.g. Royal Indigo") },
        isError = nameErr != null,
        supportingText = { FieldValidationText(nameErr) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("custom_theme_name_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Dark Theme Base", style = MaterialTheme.typography.titleSmall)
          Text(
            "Adjusts error/container tones for dark backgrounds",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = isDark,
          onCheckedChange = { dark ->
            isDark = dark
            if (dark && backgroundHex == "#F8FAFC") {
              backgroundHex = "#0B0F17"
              surfaceHex = "#131924"
              textHex = "#F9FAFB"
              borderHex = "#232C3D"
            } else if (!dark && backgroundHex == "#0B0F17") {
              backgroundHex = "#F8FAFC"
              surfaceHex = "#FFFFFF"
              textHex = "#0F172A"
              borderHex = "#CBD5E1"
            }
          },
        )
      }

      ColorTokenField("Primary Color", primaryHex, primaryErr, quickSwatches) { primaryHex = it }
      ColorTokenField("Secondary Color", secondaryHex, secondaryErr, quickSwatches) { secondaryHex = it }
      ColorTokenField("Background Color", backgroundHex, bgErr, quickSwatches) { backgroundHex = it }
      ColorTokenField("Surface / Card Color", surfaceHex, surfaceErr, quickSwatches) { surfaceHex = it }
      ColorTokenField("Text Color", textHex, textErr, quickSwatches) { textHex = it }
      ColorTokenField("Border Color", borderHex, borderErr, quickSwatches) { borderHex = it }
      ColorTokenField("Accent Color", accentHex, accentErr, quickSwatches) { accentHex = it }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            showValidation = true
            if (allValid) {
              onSave(draft.copy(name = name.trim()))
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("save_custom_theme_button"),
        ) {
          Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Save & Apply")
        }
      }
    }
  }
}

@Composable
private fun ColorTokenField(
  label: String,
  hexValue: String,
  errorMessage: String?,
  swatches: List<String>,
  onValueChange: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(ColorContrastUtils.parseHexOrDefault(hexValue, Color.Gray)),
      )
      OutlinedTextField(
        value = hexValue,
        onValueChange = { onValueChange(it.uppercase(Locale.US).take(7)) },
        label = { Text(label) },
        isError = errorMessage != null,
        supportingText = { FieldValidationText(errorMessage) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f),
      )
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      swatches.forEach { swatchHex ->
        val c = ColorContrastUtils.parseHexOrDefault(swatchHex, Color.Gray)
        val isSelected = hexValue.equals(swatchHex, ignoreCase = true)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onValueChange(swatchHex) })
            .semantics { contentDescription = "Colour $swatchHex" },
        ) {
          Surface(
            shape = CircleShape,
            color = c,
            border = BorderStroke(
              width = if (isSelected) 2.dp else 1.dp,
              color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.size(28.dp),
            content = {},
          )
        }
      }
    }
  }
}
