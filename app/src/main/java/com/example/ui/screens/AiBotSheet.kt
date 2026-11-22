package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.ActionExecutionStatus
import com.example.ai.AiBotSessionState
import com.example.ai.AiChatTurn
import com.example.ai.AiModelSpec
import com.example.ai.FreeWebModelCandidate
import com.example.ai.JarvisLanguage
import com.example.ai.JarvisVoiceController
import com.example.ai.ModelBackendType
import com.example.ai.ParsedBotAction
import com.example.data.model.WorkspaceRole
import com.example.data.model.monthLabel
import com.example.ui.components.HairlineDivider
import com.example.ui.components.MinimalCard
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiBotSheet(
  sessionState: AiBotSessionState,
  workspaceData: CompanyWorkspaceData,
  onSendMessage: (prompt: String, photoUri: Uri?) -> Unit,
  onExecuteAction: (ParsedBotAction) -> Unit,
  onExecuteAllPending: (turnId: String) -> Unit,
  onDiscoverWebModels: (switchImmediately: Boolean) -> Unit,
  onAutoSelectBestModelNow: () -> Unit = {},
  onSwitchToCandidate: (FreeWebModelCandidate) -> Unit,
  onSwitchToBuiltInGemini: (AiModelSpec) -> Unit,
  onSetThreshold: (Int) -> Unit,
  onTogglePreferWebDiscovery: (Boolean) -> Unit,
  onToggleAutoBestModel: (Boolean) -> Unit = {},
  onToggleAutoExecute: (Boolean) -> Unit,
  onSelectLanguage: (JarvisLanguage) -> Unit = {},
  onToggleVoiceReply: (Boolean) -> Unit = {},
  onResetConversation: () -> Unit,
  onDismissError: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var inputPrompt by remember { mutableStateOf("") }
  var attachedPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var showSettingsDrawer by remember { mutableStateOf(false) }
  var isListening by remember { mutableStateOf(false) }
  var livePartialSpeech by remember { mutableStateOf("") }
  var voiceStatusMessage by remember { mutableStateOf<String?>(null) }
  var lastSpokenTurnId by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  val selectedLanguage = remember(sessionState.selectedLanguageTag) {
    JarvisLanguage.fromTag(sessionState.selectedLanguageTag)
  }

  val voiceController = remember(context.applicationContext) {
    JarvisVoiceController(context.applicationContext)
  }
  DisposableEffect(voiceController) {
    onDispose { voiceController.release() }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) attachedPhotoUri = uri
  }

  // Zero-permission fallback voice dialog
  val systemVoiceLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    isListening = false
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()
      if (spoken.isNotBlank()) {
        voiceStatusMessage = null
        val uriToSend = attachedPhotoUri
        attachedPhotoUri = null
        inputPrompt = ""
        onSendMessage(spoken, uriToSend)
      }
    }
  }

  fun launchSystemVoiceFallback() {
    runCatching {
      systemVoiceLauncher.launch(voiceController.buildRecognizerIntent(selectedLanguage))
    }.onFailure { err ->
      voiceStatusMessage = err.localizedMessage ?: "Voice recognition is not available on this device."
    }
  }

  fun startVoiceListeningNow() {
    voiceStatusMessage = null
    livePartialSpeech = ""
    voiceController.stopSpeaking()
    voiceController.startInlineListening(
      language = selectedLanguage,
      onPartialText = { partial -> livePartialSpeech = partial },
      onFinalText = { spoken ->
        livePartialSpeech = ""
        isListening = false
        val uriToSend = attachedPhotoUri
        attachedPhotoUri = null
        inputPrompt = ""
        onSendMessage(spoken, uriToSend)
      },
      onError = { msg, shouldFallback ->
        livePartialSpeech = ""
        isListening = false
        if (shouldFallback) {
          launchSystemVoiceFallback()
        } else {
          voiceStatusMessage = msg
        }
      },
      onListeningStateChanged = { listening -> isListening = listening },
    )
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      startVoiceListeningNow()
    } else {
      launchSystemVoiceFallback()
    }
  }

  LaunchedEffect(sessionState.turns.size, sessionState.isSending) {
    if (sessionState.turns.isNotEmpty()) {
      listState.animateScrollToItem(sessionState.turns.lastIndex)
    }
  }

  LaunchedEffect(sessionState.turns.lastOrNull()?.id, sessionState.voiceReplyEnabled) {
    val latest = sessionState.turns.lastOrNull()
    if (sessionState.voiceReplyEnabled && latest != null && latest.role == "assistant" && !latest.isError && latest.id != lastSpokenTurnId) {
      lastSpokenTurnId = latest.id
      voiceController.speak(latest.text, selectedLanguage)
    }
  }

  val comp = workspaceData.selectedCompany
  val quickPrompts = remember(comp?.id, workspaceData.myRole, workspaceData.employees.size, workspaceData.selectedMonthKey) {
    when {
      comp == null -> listOf(
        "Register my company Sharma Builders (Construction, phone 9876543210)",
        "How does SalarySaathi calculate daily wage and monthly salary?",
      )
      workspaceData.myRole == WorkspaceRole.OWNER && workspaceData.employees.isEmpty() -> listOf(
        "Add Raju Kumar ₹750 daily wage Mason and Priya Verma ₹22000 monthly Accountant",
        "Add branch Sector 62 Site",
        "How can my staff join using code ${comp.joinCode}?",
      )
      workspaceData.myRole == WorkspaceRole.OWNER -> {
        val empName = workspaceData.employees.firstOrNull()?.name ?: "Raju"
        val mLabel = monthLabel(workspaceData.selectedMonthKey)
        listOf(
          "आज सभी स्टाफ को Present मार्क करो और $mLabel की सैलरी कैलकुलेट करो",
          "Approve all pending selfie attendance and expenses",
          "Give ₹500 bonus to $empName in $mLabel payroll",
          "Explain $mLabel salary breakdown for my team",
        )
      }
      else -> listOf(
        "मेरी सैलरी, अटेंडेंस और एडवांस रिकवरी समझाओ",
        "Add ₹350 miscellaneous site expense for today",
        "Request ₹1500 salary advance for next month",
      )
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.92f)
        .navigationBarsPadding()
        .imePadding(),
    ) {
      // Minimalist Chat-First Header
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.AutoAwesome,
                  contentDescription = "Jarvis",
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Column {
              Text("Jarvis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                text = "${sessionState.activeModel.displayName} • ${selectedLanguage.nativeLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Row {
            IconButton(
              onClick = {
                val next = !sessionState.voiceReplyEnabled
                if (!next) voiceController.stopSpeaking()
                onToggleVoiceReply(next)
              },
              modifier = Modifier.testTag("jarvis_tts_toggle"),
            ) {
              Icon(
                imageVector = if (sessionState.voiceReplyEnabled) {
                  Icons.AutoMirrored.Filled.VolumeUp
                } else {
                  Icons.AutoMirrored.Filled.VolumeOff
                },
                contentDescription = if (sessionState.voiceReplyEnabled) "Disable spoken replies" else "Enable spoken replies",
                tint = if (sessionState.voiceReplyEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { showSettingsDrawer = !showSettingsDrawer },
              modifier = Modifier.testTag("ai_bot_toggle_settings"),
            ) {
              Icon(
                Icons.Default.Tune,
                contentDescription = "Model and automation settings",
                tint = if (showSettingsDrawer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onResetConversation,
              modifier = Modifier.testTag("ai_bot_reset"),
            ) {
              Icon(
                Icons.Default.Refresh,
                contentDescription = "Reset Jarvis conversation",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("ai_bot_close"),
            ) {
              Icon(
                Icons.Default.Close,
                contentDescription = "Close Jarvis",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Compact Regional Language Strip
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Default.Translate,
            contentDescription = "Jarvis language",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          JarvisLanguage.entries.forEach { lang ->
            FilterChip(
              selected = selectedLanguage == lang,
              onClick = { onSelectLanguage(lang) },
              label = { Text(lang.nativeLabel, maxLines = 1) },
              modifier = Modifier.testTag("jarvis_lang_${lang.localeTag}"),
            )
          }
        }
      }

      // Technical Controls & Model Switcher cleanly tucked inside Settings Drawer
      AnimatedVisibility(visible = showSettingsDrawer) {
        val activeModel = sessionState.activeModel
        val progress = (sessionState.requestsOnActiveModel.toFloat() / sessionState.requestThreshold.coerceAtLeast(1)).coerceIn(0f, 1f)

        MinimalCard(
          containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          contentPadding = 14.dp,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          // Model meter
          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.testTag("active_model_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = if (activeModel.backendType == ModelBackendType.WEB_FREE_ENDPOINT) {
                    Icons.Default.Public
                  } else {
                    Icons.Default.Memory
                  },
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "${activeModel.displayName} • ${activeModel.qualityScore}/100",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${sessionState.requestsOnActiveModel}/${sessionState.requestThreshold}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Auto-run in-app actions",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = sessionState.autoExecuteActions,
              onCheckedChange = onToggleAutoExecute,
              modifier = Modifier.testTag("auto_execute_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Auto-pick best model",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = sessionState.autoSelectBestModel,
              onCheckedChange = onToggleAutoBestModel,
              modifier = Modifier.testTag("auto_best_model_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Prefer free web model on switch",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = sessionState.preferWebDiscoveryOnSwitch,
              onCheckedChange = onTogglePreferWebDiscovery,
              modifier = Modifier.testTag("prefer_web_switch"),
            )
          }

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Switch after:", style = MaterialTheme.typography.bodySmall)
            listOf(3, 5, 8, 15).forEach { count ->
              FilterChip(
                selected = sessionState.requestThreshold == count,
                onClick = { onSetThreshold(count) },
                label = { Text("$count req") },
                modifier = Modifier.testTag("threshold_chip_$count"),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onAutoSelectBestModelNow,
              enabled = !sessionState.isDiscoveringWebModels,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .testTag("auto_best_model_now_button"),
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Find Best", maxLines = 1)
            }
            OutlinedButton(
              onClick = { onDiscoverWebModels(true) },
              enabled = !sessionState.isDiscoveringWebModels,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .testTag("search_web_and_switch_button"),
            ) {
              Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Web Switch", maxLines = 1)
            }
          }

          if (sessionState.isDiscoveringWebModels) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
          sessionState.bestModelReason?.let { reason ->
            Text(reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          sessionState.lastDiscoverySource?.let { src ->
            Text(src, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(AiModelSpec.GEMINI_PRIMARY, AiModelSpec.GEMINI_FREE_LITE).forEach { builtIn ->
              FilterChip(
                selected = sessionState.activeModel.id == builtIn.id,
                onClick = { onSwitchToBuiltInGemini(builtIn) },
                label = { Text("${builtIn.displayName} (${builtIn.qualityScore})") },
              )
            }
            sessionState.discoveredWebModels.filter { !it.requiresApiKey }.take(6).forEach { cand ->
              FilterChip(
                selected = sessionState.activeModel.id == cand.id,
                onClick = { onSwitchToCandidate(cand) },
                label = { Text("${cand.displayName} (${cand.qualityScore})") },
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("carried_context_inspector"),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "Carried Context • ${sessionState.contextSnapshot.recentTurns.size} turns, ${sessionState.contextSnapshot.appliedActions.size} applied",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = sessionState.contextSnapshot.rollingSummary.ifBlank {
                  "Conversation context is automatically preserved across model switches."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      sessionState.lastError?.let { err ->
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text(
              err,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismissError) { Text("Dismiss") }
          }
        }
      }

      HairlineDivider()

      // Spacious Chat Feed
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (sessionState.turns.isEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Spacer(Modifier.height(6.dp))
              Text(
                "How can I help today?",
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                "Speak in your language, type a request, or attach a register/bill photo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(4.dp))
              quickPrompts.forEach { sample ->
                MinimalCard(
                  onClick = { inputPrompt = sample },
                  contentPadding = 14.dp,
                ) {
                  Text(
                    text = sample,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }

        items(sessionState.turns, key = { it.id }) { turn ->
          ChatTurnItem(
            turn = turn,
            onExecuteAction = onExecuteAction,
            onExecuteAllPending = { onExecuteAllPending(turn.id) },
          )
        }

        if (sessionState.isSending) {
          item {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 4.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text(
                "Jarvis is working…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Clean Bottom Composer
      HairlineDivider()
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isListening || livePartialSpeech.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("jarvis_listening_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
              Text(
                text = livePartialSpeech.ifBlank { "Listening (${selectedLanguage.nativeLabel})…" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = {
                  voiceController.stopListening()
                  isListening = false
                  livePartialSpeech = ""
                },
              ) {
                Text("Stop")
              }
            }
          }
        }
        if (!voiceStatusMessage.isNullOrBlank()) {
          Text(
            text = voiceStatusMessage!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        if (attachedPhotoUri != null) {
          AssistChip(
            onClick = { attachedPhotoUri = null },
            label = { Text("Photo attached (tap to remove)") },
            leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp)) },
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          IconButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            modifier = Modifier.testTag("ai_bot_attach_photo"),
          ) {
            Icon(
              Icons.Default.AddPhotoAlternate,
              contentDescription = "Attach staff register or bill photo",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalIconButton(
            onClick = {
              if (isListening) {
                voiceController.stopListening()
                isListening = false
                if (livePartialSpeech.isNotBlank()) {
                  val spoken = livePartialSpeech
                  livePartialSpeech = ""
                  onSendMessage(spoken, attachedPhotoUri)
                  attachedPhotoUri = null
                }
              } else {
                val hasMic = ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                  startVoiceListeningNow()
                } else {
                  micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              }
            },
            enabled = !sessionState.isSending,
            colors = if (isListening) {
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
              )
            } else {
              IconButtonDefaults.filledTonalIconButtonColors()
            },
            modifier = Modifier
              .size(48.dp)
              .testTag("jarvis_voice_button"),
          ) {
            Icon(
              imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
              contentDescription = if (isListening) "Stop voice command" else "Speak voice command in ${selectedLanguage.englishName}",
            )
          }
          OutlinedTextField(
            value = inputPrompt,
            onValueChange = { inputPrompt = it },
            placeholder = { Text("Speak or type…") },
            maxLines = 3,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("ai_bot_input"),
          )
          FilledIconButton(
            onClick = {
              val promptToSend = inputPrompt
              val uriToSend = attachedPhotoUri
              if (promptToSend.isNotBlank() || uriToSend != null) {
                inputPrompt = ""
                attachedPhotoUri = null
                onSendMessage(promptToSend, uriToSend)
              }
            },
            enabled = !sessionState.isSending && (inputPrompt.isNotBlank() || attachedPhotoUri != null),
            modifier = Modifier
              .size(48.dp)
              .testTag("ai_bot_send_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Jarvis")
          }
        }
      }
    }
  }
}

@Composable
private fun ChatTurnItem(
  turn: AiChatTurn,
  onExecuteAction: (ParsedBotAction) -> Unit,
  onExecuteAllPending: () -> Unit,
) {
  when (turn.role) {
    "handoff" -> {
      val evt = turn.handoffEvent
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("model_handoff_banner"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Default.SwapHoriz,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (evt != null) "Switched to ${evt.toModelId}" else turn.text,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
            if (evt != null) {
              Text(
                "Context carried (${evt.carriedTurnCount} turns)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    "user" -> {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
          shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.widthIn(max = 310.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            turn.attachedPhotoLabel?.let { label ->
              Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold,
              )
            }
            Text(
              turn.text,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }
      }
    }

    else -> {
      val readyPendingCount = turn.parsedActions.count {
        it.status == ActionExecutionStatus.PENDING && it.missingFields.isEmpty()
      }
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
          shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
          color = if (turn.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
          border = if (turn.isError) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 330.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              turn.text,
              style = MaterialTheme.typography.bodyMedium,
              color = if (turn.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        if (readyPendingCount > 1) {
          FilledTonalButton(
            onClick = onExecuteAllPending,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("run_all_ready_steps_button"),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Automate All $readyPendingCount Ready Steps")
          }
        }

        turn.parsedActions.forEach { action ->
          ParsedActionPreviewCard(action = action, onExecuteAction = onExecuteAction)
        }
      }
    }
  }
}

@Composable
private fun ParsedActionPreviewCard(
  action: ParsedBotAction,
  onExecuteAction: (ParsedBotAction) -> Unit,
) {
  MinimalCard(
    contentPadding = 14.dp,
    modifier = Modifier.testTag("bot_action_card_${action.type.name.lowercase()}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = action.type.label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      StatusPill(
        text = action.status.name.lowercase().replaceFirstChar { it.uppercase() },
        tone = when (action.status) {
          ActionExecutionStatus.APPLIED -> PillTone.SUCCESS
          ActionExecutionStatus.FAILED -> PillTone.DANGER
          ActionExecutionStatus.PENDING -> PillTone.NEUTRAL
        },
      )
    }

    Text(action.title, style = MaterialTheme.typography.titleSmall)
    if (action.summary.isNotBlank()) {
      Text(action.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (action.missingFields.isNotEmpty() && action.status == ActionExecutionStatus.PENDING) {
      Text(
        "Needs: ${action.missingFields.joinToString(", ")}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    when (action.status) {
      ActionExecutionStatus.PENDING -> {
        Button(
          onClick = { onExecuteAction(action) },
          enabled = action.missingFields.isEmpty(),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .testTag("confirm_action_${action.id}"),
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (action.missingFields.isEmpty()) "Run Step" else "Provide Missing Details")
        }
      }

      ActionExecutionStatus.APPLIED -> {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
          Text(
            action.resultMessage ?: "Completed by Jarvis",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      ActionExecutionStatus.FAILED -> {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(action.resultMessage ?: "Step failed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          OutlinedButton(
            onClick = { onExecuteAction(action) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 46.dp),
          ) {
            Text("Retry Step")
          }
        }
      }
    }
  }
}
