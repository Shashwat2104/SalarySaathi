package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AdvanceStatus
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

data class AiRouteResult(
  val replyText: String,
  val parsedActions: List<ParsedBotAction>,
  val updatedContextSnapshot: ModelContextSnapshot,
  val activeModel: AiModelSpec,
  val requestsUsedOnActiveModel: Int,
  val tokensUsedOnActiveModel: Int,
  val handoffEvent: ModelHandoffEvent? = null,
  val discoveredWebModels: List<FreeWebModelCandidate> = emptyList(),
  val discoverySourceSummary: String? = null,
  val bestModelReason: String? = null,
)

class AiBotGateway(
  private val webDiscoveryProvider: suspend () -> WebDiscoveryResult = { WebFreeModelDiscovery.discoverFreeModels() },
  private val customModelInvoker: (suspend (
    modelSpec: AiModelSpec,
    systemInstructions: String,
    snapshot: ModelContextSnapshot,
    userPrompt: String,
    attachedBitmap: Bitmap?,
  ) -> String)? = null,
) {
  private val sessionPenalizedModelIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
  @Volatile
  private var firebaseAppCheckUnavailableInSession: Boolean = false

  private val structuredSchema by lazy {
    Schema.obj(
      properties = mapOf(
        "replyText" to Schema.string(description = "Helpful response in the user's preferred/detected Indian regional language or English."),
        "updatedContextSummary" to Schema.string(description = "Compact cumulative summary in English so any future model retains full context."),
        "pendingFacts" to Schema.array(
          items = Schema.string(),
          description = "Short bullet strings listing unresolved questions or pending details.",
        ),
        "actions" to Schema.array(
          items = Schema.obj(
            properties = mapOf(
              "type" to Schema.enumeration(
                values = BotActionType.entries.map { it.name },
                description = "Target SalarySaathi Jarvis in-app action.",
              ),
              "title" to Schema.string(description = "Short action title, e.g. 'Add Raju Kumar (₹750/day)' or 'Approve Priya Expense'."),
              "summary" to Schema.string(description = "One-line preview showing key amounts, dates, or targets."),
              "missingFields" to Schema.array(
                items = Schema.string(),
                description = "Mandatory fields still missing before execution; empty when ready.",
              ),
              "companyName" to Schema.string(nullable = true),
              "businessType" to Schema.string(nullable = true),
              "workingDaysPerMonth" to Schema.integer(nullable = true),
              "overtimeHourlyMultiplier" to Schema.double(nullable = true),
              "epfEnabled" to Schema.boolean(nullable = true),
              "joinCode" to Schema.string(nullable = true),
              "assignedRole" to Schema.enumeration(listOf("MANAGER", "STAFF"), nullable = true),
              "employeeName" to Schema.string(nullable = true),
              "mobile" to Schema.string(nullable = true),
              "employmentType" to Schema.enumeration(listOf("DAILY", "MONTHLY"), nullable = true),
              "dailyWage" to Schema.double(nullable = true),
              "monthlySalary" to Schema.double(nullable = true),
              "overtimeHourlyRate" to Schema.double(nullable = true),
              "epfApplicable" to Schema.boolean(nullable = true),
              "keepFinancialHistory" to Schema.boolean(nullable = true),
              "approve" to Schema.boolean(nullable = true),
              "upiId" to Schema.string(nullable = true),
              "department" to Schema.string(nullable = true),
              "designation" to Schema.string(nullable = true),
              "attendanceStatus" to Schema.enumeration(
                listOf("PRESENT", "ABSENT", "HALF_DAY", "PAID_LEAVE", "UNPAID_LEAVE", "WEEKLY_OFF", "HOLIDAY"),
                nullable = true,
              ),
              "date" to Schema.string(description = "YYYY-MM-DD format", nullable = true),
              "overtimeHours" to Schema.double(nullable = true),
              "expenseCategory" to Schema.enumeration(
                listOf("TRAVEL", "MATERIALS", "FOOD", "FUEL", "TOOLS", "MISCELLANEOUS", "OTHER"),
                nullable = true,
              ),
              "amount" to Schema.double(nullable = true),
              "description" to Schema.string(nullable = true),
              "recoveryMode" to Schema.enumeration(
                listOf("FULL_NEXT_PAYROLL", "FIXED_INSTALLMENT", "MANUAL"),
                nullable = true,
              ),
              "installmentAmount" to Schema.double(nullable = true),
              "branchName" to Schema.string(nullable = true),
              "branchAddress" to Schema.string(nullable = true),
              "branchPhone" to Schema.string(nullable = true),
              "periodKey" to Schema.string(description = "YYYY-MM month key", nullable = true),
              "paymentMethod" to Schema.enumeration(listOf("CASH", "UPI", "BANK_TRANSFER", "RAZORPAY"), nullable = true),
              "razorpayEnvironment" to Schema.enumeration(listOf("TEST", "LIVE"), nullable = true),
              "bonusAmount" to Schema.double(nullable = true),
              "incentiveAmount" to Schema.double(nullable = true),
              "otherDeductions" to Schema.double(nullable = true),
              "targetScreen" to Schema.enumeration(
                listOf("DASHBOARD", "STAFF", "ATTENDANCE", "FINANCE", "PAYROLL", "REPORTS", "RAZORPAY", "APPROVALS"),
                nullable = true,
              ),
            ),
            optionalProperties = ACTION_PARAM_KEYS,
          ),
          description = "Ordered list of SalarySaathi workspace operations to execute.",
        ),
      ),
      optionalProperties = listOf("pendingFacts"),
    )
  }

  private val primaryGeminiModel by lazy {
    Firebase.ai.generativeModel(
      modelName = AiModelSpec.GEMINI_PRIMARY.id,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = structuredSchema
        temperature = 0.2f
      },
    )
  }

  private val freeLiteGeminiModel by lazy {
    Firebase.ai.generativeModel(
      modelName = AiModelSpec.GEMINI_FREE_LITE.id,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = structuredSchema
        temperature = 0.2f
      },
    )
  }

  suspend fun sendMessageWithRouting(
    userPrompt: String,
    attachedBitmap: Bitmap?,
    workspaceData: CompanyWorkspaceData,
    sessionState: AiBotSessionState,
  ): AiRouteResult {
    var activeModel = sessionState.activeModel
    var requestsOnModel = sessionState.requestsOnActiveModel
    var tokensOnModel = sessionState.tokensOnActiveModel
    var discoveredModels = sessionState.discoveredWebModels
    var discoverySummary = sessionState.lastDiscoverySource
    var bestModelReason = sessionState.bestModelReason
    var snapshot = sessionState.contextSnapshot
    var handoffEvent: ModelHandoffEvent? = null

    val promptTokensEstimate = estimateTokens(userPrompt) + estimateTokens(snapshot.rollingSummary) + 450
    val thresholdReachedBeforeCall =
      requestsOnModel >= sessionState.requestThreshold ||
        (tokensOnModel + promptTokensEstimate) >= activeModel.tokenThreshold

    // If App Check already failed in this session and activeModel is Firebase AI Logic, proactively route to healthy free web model
    if (firebaseAppCheckUnavailableInSession && activeModel.backendType == ModelBackendType.FIREBASE_AI_LOGIC) {
      val transition = prepareBestModelSwitch(
        previousModel = activeModel,
        reason = "Routing to free web model (App Check unavailable on this device)",
        snapshot = snapshot,
        userPrompt = userPrompt,
        preferWebDiscovery = true,
        autoSelectBestModel = sessionState.autoSelectBestModel,
        needsMultimodal = false,
        cachedWebModels = discoveredModels,
        requestThreshold = sessionState.requestThreshold,
        excludeModelIds = sessionPenalizedModelIds + activeModel.id + setOf(AiModelSpec.GEMINI_PRIMARY.id, AiModelSpec.GEMINI_FREE_LITE.id),
      )
      activeModel = transition.nextModel
      snapshot = transition.preservedSnapshot
      handoffEvent = transition.event
      discoveredModels = transition.discoveredWebModels
      discoverySummary = transition.discoverySummary
      bestModelReason = transition.bestModelReason
      requestsOnModel = 0
      tokensOnModel = estimateTokens(snapshot.rollingSummary)
    }

    // Auto-Best Multimodal Upgrade: if a photo is attached and active model lacks vision, switch to best multimodal model seamlessly
    if (attachedBitmap != null && !activeModel.supportsMultimodal && sessionState.autoSelectBestModel && !firebaseAppCheckUnavailableInSession) {
      val visionModel = if (AiModelSpec.GEMINI_PRIMARY.id !in sessionPenalizedModelIds) {
        AiModelSpec.GEMINI_PRIMARY.copy(requestThreshold = sessionState.requestThreshold)
      } else {
        AiModelSpec.GEMINI_FREE_LITE.copy(requestThreshold = sessionState.requestThreshold)
      }
      handoffEvent = ModelHandoffEvent(
        fromModelId = activeModel.id,
        toModelId = visionModel.id,
        reason = "Auto-Best Vision upgrade for attached photo",
        carriedSummary = snapshot.rollingSummary.ifBlank { "Full session context carried over" },
        carriedTurnCount = snapshot.recentTurns.size,
        carriedTokenEstimate = snapshot.totalTokenEstimate,
      )
      activeModel = visionModel
      requestsOnModel = 0
      tokensOnModel = estimateTokens(snapshot.rollingSummary)
      bestModelReason = "Auto-picked ${visionModel.displayName} (Score ${visionModel.qualityScore}/100, Vision)"
    } else if (thresholdReachedBeforeCall) {
      val transition = prepareBestModelSwitch(
        previousModel = activeModel,
        reason = if (requestsOnModel >= sessionState.requestThreshold) {
          "Request threshold reached ($requestsOnModel/${sessionState.requestThreshold})"
        } else {
          "Context token threshold reached (${tokensOnModel + promptTokensEstimate}/${activeModel.tokenThreshold})"
        },
        snapshot = snapshot,
        userPrompt = userPrompt,
        preferWebDiscovery = sessionState.preferWebDiscoveryOnSwitch || firebaseAppCheckUnavailableInSession,
        autoSelectBestModel = sessionState.autoSelectBestModel,
        needsMultimodal = attachedBitmap != null && !firebaseAppCheckUnavailableInSession,
        cachedWebModels = discoveredModels,
        requestThreshold = sessionState.requestThreshold,
        excludeModelIds = currentExclusions(setOf(activeModel.id)),
      )
      activeModel = transition.nextModel
      snapshot = transition.preservedSnapshot
      handoffEvent = transition.event
      discoveredModels = transition.discoveredWebModels
      discoverySummary = transition.discoverySummary
      bestModelReason = transition.bestModelReason
      requestsOnModel = 0
      tokensOnModel = estimateTokens(snapshot.rollingSummary)
    } else if (sessionState.autoSelectBestModel && discoveredModels.isEmpty() && activeModel.backendType == ModelBackendType.WEB_FREE_ENDPOINT) {
      // Refresh catalog if sitting on an unverified web model
      val res = runCatching { webDiscoveryProvider() }.getOrNull()
      if (res != null && res.candidates.isNotEmpty()) {
        discoveredModels = WebFreeModelDiscovery.rankCandidates(res.candidates, sessionPenalizedModelIds)
      }
    }

    val language = JarvisLanguage.fromTag(sessionState.selectedLanguageTag)
    val systemPrompt = buildSystemInstructions(workspaceData, snapshot, activeModel, language)
    val attemptResult = runCatching {
      invokeModel(
        modelSpec = activeModel,
        systemInstructions = systemPrompt,
        snapshot = snapshot,
        userPrompt = userPrompt,
        attachedBitmap = attachedBitmap,
      )
    }

    val rawReplyJson = if (attemptResult.isSuccess) {
      sessionPenalizedModelIds.remove(activeModel.id)
      attemptResult.getOrThrow()
    } else {
      val err = attemptResult.exceptionOrNull()!!
      if (err is CancellationException) throw err
      if (activeModel.backendType == ModelBackendType.FIREBASE_AI_LOGIC && isAppCheckOrAuthFailure(err)) {
        firebaseAppCheckUnavailableInSession = true
        sessionPenalizedModelIds.add(AiModelSpec.GEMINI_PRIMARY.id)
        sessionPenalizedModelIds.add(AiModelSpec.GEMINI_FREE_LITE.id)
      }
      if (!isThresholdOrQuotaFailure(err) && activeModel.backendType == ModelBackendType.FIREBASE_AI_LOGIC) {
        if (!shouldFailoverOnError(err)) throw err
      }
      sessionPenalizedModelIds.add(activeModel.id)
      Log.w(TAG, "Model ${activeModel.id} hit threshold/quota/failure: ${err.message}. Auto-selecting best healthy alternative.", err)

      val failover = prepareBestModelSwitch(
        previousModel = activeModel,
        reason = "Auto-Best failover from ${activeModel.id}: ${err.localizedMessage?.take(85) ?: "Threshold reached"}",
        snapshot = snapshot,
        userPrompt = userPrompt,
        preferWebDiscovery = true,
        autoSelectBestModel = sessionState.autoSelectBestModel,
        needsMultimodal = attachedBitmap != null && !firebaseAppCheckUnavailableInSession,
        cachedWebModels = discoveredModels,
        requestThreshold = sessionState.requestThreshold,
        excludeModelIds = currentExclusions(setOf(activeModel.id)),
      )
      activeModel = failover.nextModel
      snapshot = failover.preservedSnapshot
      handoffEvent = failover.event
      discoveredModels = failover.discoveredWebModels
      discoverySummary = failover.discoverySummary
      bestModelReason = failover.bestModelReason
      requestsOnModel = 0
      tokensOnModel = estimateTokens(snapshot.rollingSummary)

      // Try the primary failover model, then up to 2 additional healthy ranked free web models
      var lastErr: Throwable? = null
      var succeededText: String? = null
      val attemptedFailoverIds = mutableSetOf<String>()

      for (retryIdx in 0..2) {
        if (retryIdx > 0) {
          val nextCandidate = WebFreeModelDiscovery.rankCandidates(
            discoveredModels.ifEmpty { defaultFallbackWebCandidates() },
            sessionPenalizedModelIds,
          ).firstOrNull {
            it.id !in attemptedFailoverIds &&
              it.id !in sessionPenalizedModelIds &&
              !it.requiresApiKey &&
              it.apiUrl != null
          } ?: break

          val nextModel = nextCandidate.toAiModelSpec(sessionState.requestThreshold)
          handoffEvent = ModelHandoffEvent(
            fromModelId = activeModel.id,
            toModelId = nextModel.id,
            reason = "Auto-Best retry (${activeModel.id} unavailable) -> ${nextModel.displayName} (Score ${nextCandidate.qualityScore})",
            carriedSummary = snapshot.rollingSummary.ifBlank { "Full session context carried over" },
            carriedTurnCount = snapshot.recentTurns.size,
            carriedTokenEstimate = snapshot.totalTokenEstimate,
            discoveredFromUrl = nextCandidate.sourceCatalogUrl,
          )
          activeModel = nextModel
          bestModelReason = "Auto-Best fallback: ${nextModel.displayName} (Score ${nextCandidate.qualityScore}/100)"
        }

        attemptedFailoverIds.add(activeModel.id)
        val failoverPrompt = buildSystemInstructions(workspaceData, snapshot, activeModel, language)
        val tryRes = runCatching {
          invokeModel(
            modelSpec = activeModel,
            systemInstructions = failoverPrompt,
            snapshot = snapshot,
            userPrompt = userPrompt,
            attachedBitmap = attachedBitmap,
          )
        }
        if (tryRes.isSuccess) {
          sessionPenalizedModelIds.remove(activeModel.id)
          succeededText = tryRes.getOrThrow()
          break
        } else {
          val retryErr = tryRes.exceptionOrNull()!!
          if (retryErr is CancellationException) throw retryErr
          if (activeModel.backendType == ModelBackendType.FIREBASE_AI_LOGIC && isAppCheckOrAuthFailure(retryErr)) {
            firebaseAppCheckUnavailableInSession = true
            sessionPenalizedModelIds.add(AiModelSpec.GEMINI_PRIMARY.id)
            sessionPenalizedModelIds.add(AiModelSpec.GEMINI_FREE_LITE.id)
          }
          sessionPenalizedModelIds.add(activeModel.id)
          lastErr = retryErr
        }
      }

      succeededText ?: throw (lastErr ?: err)
    }

    val parsed = parseBotReplyJson(
      rawText = rawReplyJson,
      fallbackModelId = activeModel.id,
      previousSnapshot = snapshot,
      userPrompt = userPrompt,
    )

    val newRequestsCount = requestsOnModel + 1
    val newTokensCount = tokensOnModel + promptTokensEstimate + estimateTokens(parsed.replyText)
    val updatedTurns = (snapshot.recentTurns + ("user" to userPrompt) + ("assistant" to parsed.replyText)).takeLast(10)
    val nextSnapshot = ModelContextSnapshot(
      sourceModelId = activeModel.id,
      rollingSummary = parsed.updatedSummary.ifBlank {
        buildDeterministicSummary(snapshot, userPrompt, parsed.replyText)
      },
      pendingFacts = parsed.pendingFacts,
      appliedActions = snapshot.appliedActions,
      recentTurns = updatedTurns,
      totalTokenEstimate = newTokensCount,
    )

    return AiRouteResult(
      replyText = parsed.replyText,
      parsedActions = parsed.actions,
      updatedContextSnapshot = nextSnapshot,
      activeModel = activeModel,
      requestsUsedOnActiveModel = newRequestsCount,
      tokensUsedOnActiveModel = newTokensCount,
      handoffEvent = handoffEvent,
      discoveredWebModels = discoveredModels,
      discoverySourceSummary = discoverySummary,
      bestModelReason = bestModelReason ?: "Active: ${activeModel.displayName} (Score ${activeModel.qualityScore}/100)",
    )
  }

  suspend fun discoverAndSwitchManually(
    sessionState: AiBotSessionState,
  ): SwitchTransition {
    return prepareBestModelSwitch(
      previousModel = sessionState.activeModel,
      reason = "Manual search for best free web model",
      snapshot = sessionState.contextSnapshot,
      userPrompt = null,
      preferWebDiscovery = true,
      autoSelectBestModel = true,
      needsMultimodal = false,
      cachedWebModels = emptyList(),
      requestThreshold = sessionState.requestThreshold,
      excludeModelIds = currentExclusions(setOf(sessionState.activeModel.id)),
    )
  }

  suspend fun discoverAndSelectBestOverall(
    sessionState: AiBotSessionState,
  ): SwitchTransition {
    return prepareBestModelSwitch(
      previousModel = sessionState.activeModel,
      reason = "Auto-Best Model scan across Firebase AI & free web catalogs",
      snapshot = sessionState.contextSnapshot,
      userPrompt = null,
      preferWebDiscovery = sessionState.preferWebDiscoveryOnSwitch || firebaseAppCheckUnavailableInSession,
      autoSelectBestModel = true,
      needsMultimodal = false,
      cachedWebModels = emptyList(),
      requestThreshold = sessionState.requestThreshold,
      excludeModelIds = currentExclusions(emptySet()),
    )
  }

  data class SwitchTransition(
    val nextModel: AiModelSpec,
    val preservedSnapshot: ModelContextSnapshot,
    val event: ModelHandoffEvent,
    val discoveredWebModels: List<FreeWebModelCandidate>,
    val discoverySummary: String?,
    val bestModelReason: String,
  )

  internal fun pickBestModel(
    previousModel: AiModelSpec,
    rankedWebCandidates: List<FreeWebModelCandidate>,
    preferWebDiscovery: Boolean,
    autoSelectBestModel: Boolean,
    needsMultimodal: Boolean,
    requestThreshold: Int,
    excludeModelIds: Set<String>,
  ): Pair<AiModelSpec, String?> {
    val bestRunnableWeb = rankedWebCandidates.firstOrNull {
      !it.requiresApiKey && it.apiUrl != null && it.id !in excludeModelIds
    }

    if (needsMultimodal) {
      val geminiChoices = listOf(AiModelSpec.GEMINI_PRIMARY, AiModelSpec.GEMINI_FREE_LITE)
        .filter { it.id !in excludeModelIds }
      val chosen = geminiChoices.firstOrNull()
      if (chosen != null) {
        return chosen.copy(requestThreshold = requestThreshold) to null
      }
      if (bestRunnableWeb != null) {
        return bestRunnableWeb.toAiModelSpec(requestThreshold) to bestRunnableWeb.sourceCatalogUrl
      }
      return AiModelSpec.GEMINI_PRIMARY.copy(requestThreshold = requestThreshold) to null
    }

    if (preferWebDiscovery && bestRunnableWeb != null) {
      // When switching because of threshold or web preference, pick the highest-scored runnable free web model
      return bestRunnableWeb.toAiModelSpec(requestThreshold) to bestRunnableWeb.sourceCatalogUrl
    }

    if (autoSelectBestModel) {
      val pool = mutableListOf<Pair<AiModelSpec, String?>>()
      if (AiModelSpec.GEMINI_PRIMARY.id !in excludeModelIds) {
        pool += AiModelSpec.GEMINI_PRIMARY.copy(requestThreshold = requestThreshold) to null
      }
      if (AiModelSpec.GEMINI_FREE_LITE.id !in excludeModelIds) {
        pool += AiModelSpec.GEMINI_FREE_LITE.copy(requestThreshold = requestThreshold) to null
      }
      if (bestRunnableWeb != null) {
        pool += bestRunnableWeb.toAiModelSpec(requestThreshold) to bestRunnableWeb.sourceCatalogUrl
      }
      val winner = pool.maxByOrNull { it.first.qualityScore }
      if (winner != null) return winner
    }

    return if (previousModel.id == AiModelSpec.GEMINI_PRIMARY.id && AiModelSpec.GEMINI_FREE_LITE.id !in excludeModelIds) {
      AiModelSpec.GEMINI_FREE_LITE.copy(requestThreshold = requestThreshold) to null
    } else if (bestRunnableWeb != null) {
      bestRunnableWeb.toAiModelSpec(requestThreshold) to bestRunnableWeb.sourceCatalogUrl
    } else {
      val fallback = if (previousModel.id == AiModelSpec.GEMINI_PRIMARY.id) {
        AiModelSpec.GEMINI_FREE_LITE
      } else {
        AiModelSpec.GEMINI_PRIMARY
      }
      fallback.copy(requestThreshold = requestThreshold) to null
    }
  }

  private suspend fun prepareBestModelSwitch(
    previousModel: AiModelSpec,
    reason: String,
    snapshot: ModelContextSnapshot,
    userPrompt: String?,
    preferWebDiscovery: Boolean,
    autoSelectBestModel: Boolean,
    needsMultimodal: Boolean,
    cachedWebModels: List<FreeWebModelCandidate>,
    requestThreshold: Int,
    excludeModelIds: Set<String> = setOf(previousModel.id),
  ): SwitchTransition {
    val enrichedSummary = if (previousModel.backendType == ModelBackendType.FIREBASE_AI_LOGIC &&
      !firebaseAppCheckUnavailableInSession &&
      snapshot.recentTurns.isNotEmpty() &&
      !reason.startsWith("Auto-Best failover") &&
      !reason.startsWith("Firebase App Check")
    ) {
      summarizeContextBeforeHandoff(previousModel, snapshot, userPrompt) ?: snapshot.rollingSummary
    } else {
      snapshot.rollingSummary
    }

    val preserved = snapshot.copy(
      sourceModelId = previousModel.id,
      rollingSummary = enrichedSummary.ifBlank {
        buildDeterministicSummary(snapshot, userPrompt.orEmpty(), "")
      },
      updatedAtMs = System.currentTimeMillis(),
    )

    val webDiscovery = if (cachedWebModels.isEmpty() || preferWebDiscovery || autoSelectBestModel) {
      runCatching { webDiscoveryProvider() }.getOrElse {
        if (it is CancellationException) throw it
        WebDiscoveryResult(cachedWebModels, emptyList(), listOf(it.localizedMessage ?: "Discovery failed"))
      }
    } else {
      WebDiscoveryResult(cachedWebModels, listOf("Cached web discovery"))
    }

    val effectiveWebPool = webDiscovery.candidates.ifEmpty {
      if (firebaseAppCheckUnavailableInSession) defaultFallbackWebCandidates() else emptyList()
    }
    val rankedCandidates = WebFreeModelDiscovery.rankCandidates(
      effectiveWebPool,
      penalizedModelIds = sessionPenalizedModelIds,
    )

    val (nextModel, discoveredUrl) = pickBestModel(
      previousModel = previousModel,
      rankedWebCandidates = rankedCandidates,
      preferWebDiscovery = preferWebDiscovery,
      autoSelectBestModel = autoSelectBestModel,
      needsMultimodal = needsMultimodal,
      requestThreshold = requestThreshold,
      excludeModelIds = excludeModelIds,
    )

    val bestReason = "Auto-selected ${nextModel.displayName} (Score ${nextModel.qualityScore}/100)"
    val event = ModelHandoffEvent(
      fromModelId = previousModel.id,
      toModelId = nextModel.id,
      reason = "$reason • Score ${nextModel.qualityScore}/100",
      carriedSummary = preserved.rollingSummary.ifBlank { "Context state transferred seamlessly" },
      carriedTurnCount = preserved.recentTurns.size,
      carriedTokenEstimate = preserved.totalTokenEstimate,
      discoveredFromUrl = discoveredUrl,
    )

    val sourceDesc = buildString {
      if (webDiscovery.sourcesQueried.isNotEmpty()) {
        append("Ranked ${rankedCandidates.size} free web models from ${webDiscovery.sourcesQueried.size} live registries")
      } else if (rankedCandidates.isNotEmpty()) {
        append("Ranked ${rankedCandidates.size} cached web free models")
      } else {
        append("Web discovery offline; using Firebase AI Logic best tier")
      }
    }

    return SwitchTransition(
      nextModel = nextModel,
      preservedSnapshot = preserved,
      event = event,
      discoveredWebModels = rankedCandidates,
      discoverySummary = sourceDesc,
      bestModelReason = bestReason,
    )
  }

  private suspend fun summarizeContextBeforeHandoff(
    modelSpec: AiModelSpec,
    snapshot: ModelContextSnapshot,
    pendingUserPrompt: String?,
  ): String? = runCatching {
    withTimeout(15_000L) {
      val compactModel = Firebase.ai.generativeModel(modelSpec.id)
      val prompt = buildString {
        appendLine("Produce a compact 2-4 sentence context handoff brief in English so the next AI model seamlessly continues helping this user.")
        appendLine("Include: company entities discussed, already-added records, user's language, and unfinished details.")
        appendLine("Previous summary: ${snapshot.rollingSummary}")
        appendLine("Applied actions: ${snapshot.appliedActions.joinToString("; ")}")
        snapshot.recentTurns.takeLast(6).forEach { (role, msg) -> appendLine("$role: ${msg.take(250)}") }
        if (!pendingUserPrompt.isNullOrBlank()) appendLine("Incoming prompt: $pendingUserPrompt")
      }
      compactModel.generateContent(prompt).text?.trim()
    }
  }.onFailure { if (it is CancellationException) throw it }.getOrNull()

  private suspend fun invokeModel(
    modelSpec: AiModelSpec,
    systemInstructions: String,
    snapshot: ModelContextSnapshot,
    userPrompt: String,
    attachedBitmap: Bitmap?,
  ): String {
    customModelInvoker?.let { invoker ->
      return invoker(modelSpec, systemInstructions, snapshot, userPrompt, attachedBitmap)
    }
    return when (modelSpec.backendType) {
      ModelBackendType.FIREBASE_AI_LOGIC -> {
        val model = if (modelSpec.id == AiModelSpec.GEMINI_FREE_LITE.id) freeLiteGeminiModel else primaryGeminiModel
        try {
          withTimeout(60_000L) {
            val chatHistory = listOf(
              content("user") { text(systemInstructions) },
              content("model") {
                text("""{"replyText":"Ready with full SalarySaathi workspace and handoff context.","updatedContextSummary":"${escapeJson(snapshot.rollingSummary)}","pendingFacts":[],"actions":[]}""")
              },
            )
            val chat = model.startChat(history = chatHistory)
            val msgContent = content {
              if (attachedBitmap != null) {
                image(attachedBitmap)
              }
              text(userPrompt)
            }
            val resp = chat.sendMessage(msgContent)
            resp.text ?: throw IllegalStateException("Model ${modelSpec.id} returned empty text.")
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Firebase AI generation timed out on ${modelSpec.id}", e)
          throw IllegalStateException("AI request timed out after 60 seconds on ${modelSpec.displayName}.", e)
        }
      }

      ModelBackendType.WEB_FREE_ENDPOINT -> {
        val endpoint = modelSpec.endpointUrl ?: WebFreeModelDiscovery.POLLINATIONS_CHAT_URL
        invokeWebOpenAiEndpoint(
          endpointUrl = endpoint,
          modelId = modelSpec.id,
          systemInstructions = systemInstructions,
          snapshot = snapshot,
          userPrompt = userPrompt,
        )
      }
    }
  }

  private suspend fun invokeWebOpenAiEndpoint(
    endpointUrl: String,
    modelId: String,
    systemInstructions: String,
    snapshot: ModelContextSnapshot,
    userPrompt: String,
  ): String = withContext(Dispatchers.IO) {
    withTimeout(45_000L) {
      val messages = JSONArray().apply {
        put(
          JSONObject().apply {
            put("role", "system")
            put("content", systemInstructions + "\n\nRespond ONLY with a single raw JSON object matching the exact schema keys: replyText, updatedContextSummary, pendingFacts, actions.")
          },
        )
        snapshot.recentTurns.takeLast(6).forEach { (role, text) ->
          put(
            JSONObject().apply {
              put("role", if (role == "user") "user" else "assistant")
              put("content", text.take(500))
            },
          )
        }
        put(
          JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
          },
        )
      }

      val payload = JSONObject().apply {
        put("model", modelId)
        put("messages", messages)
        put("temperature", 0.2)
      }

      val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10_000
        readTimeout = 35_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "SalarySaathi-Android/1.0")
      }
      try {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
          writer.write(payload.toString())
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
          ?.bufferedReader()
          ?.use(BufferedReader::readText)
          .orEmpty()
        if (code !in 200..299) {
          throw IllegalStateException("Free web model ($modelId) returned HTTP $code: ${body.take(140)}")
        }
        extractOpenAiMessageContent(body)
      } finally {
        conn.disconnect()
      }
    }
  }

  internal fun extractOpenAiMessageContent(rawHttpBody: String): String {
    val trimmed = rawHttpBody.trim()
    if (trimmed.startsWith("{")) {
      val root = JSONObject(trimmed)
      val choices = root.optJSONArray("choices")
      if (choices != null && choices.length() > 0) {
        val content = choices.getJSONObject(0)
          .optJSONObject("message")
          ?.optString("content")
        if (!content.isNullOrBlank()) return content
      }
      if (root.has("replyText")) return trimmed
    }
    return trimmed
  }

  internal fun buildSystemInstructions(
    data: CompanyWorkspaceData,
    snapshot: ModelContextSnapshot,
    activeModel: AiModelSpec,
    language: JarvisLanguage = JarvisLanguage.AUTO,
  ): String = buildString {
    val comp = data.selectedCompany
    appendLine("You are **SalarySaathi Jarvis** (active model: ${activeModel.id}, score ${activeModel.qualityScore}/100), the voice-first, multilingual in-app workforce & payroll copilot built ONLY for SalarySaathi.")
    appendLine()
    appendLine("### LANGUAGE & VOICE RULE")
    appendLine(language.buildSystemLanguageRule())
    appendLine("Keep replyText clear, concise, and easy to read or hear spoken aloud via TTS.")
    appendLine()
    appendLine("### STRICT SCOPE & FULL IN-APP AUTOMATION")
    appendLine("1. You exist exclusively for SalarySaathi. Politely decline unrelated requests in the user's language and steer back to company, staff, attendance, expenses, advances, payroll, Razorpay, or payslips.")
    appendLine("2. You can execute ALL in-app operations:")
    appendLine("   - Company & Team: REGISTER_COMPANY, UPDATE_COMPANY_SETTINGS, JOIN_COMPANY_BY_CODE, APPROVE_JOIN_REQUEST, REJECT_JOIN_REQUEST, ADD_BRANCH")
    appendLine("   - Staff Lifecycle: ADD_EMPLOYEE, UPDATE_EMPLOYEE_SALARY, DELETE_EMPLOYEE (set keepFinancialHistory=true to keep previous finance or false to delete fully)")
    appendLine("   - Attendance: MARK_ATTENDANCE (single employee or 'ALL'), REVIEW_ATTENDANCE_REQUEST (approve=true/false for pending selfie attendance)")
    appendLine("   - Expenses & Advances: ADD_EXPENSE, REVIEW_EXPENSE (approve=true/false), ADD_ADVANCE, REVIEW_ADVANCE_REQUEST (approve=true/false), RECORD_ADVANCE_REPAYMENT")
    appendLine("   - Payroll, Payouts & Billing: CALCULATE_PAYROLL, ADJUST_PAYROLL, APPROVE_PAYROLL, REVERSE_PAYROLL, MARK_SALARY_PAID, GENERATE_PAYSLIP, SWITCH_RAZORPAY_MODE (TEST/LIVE), NAVIGATE_SCREEN")
    appendLine("3. Always emit ordered ready actions with empty missingFields when the user gives enough info (e.g. ADD_EMPLOYEE -> MARK_ATTENDANCE -> CALCULATE_PAYROLL).")
    appendLine("   - For ADD_EMPLOYEE: ONLY employeeName and either dailyWage (if DAILY) or monthlySalary (if MONTHLY) are required! mobile, department, designation, overtimeHourlyRate, and upiId are ALL OPTIONAL — NEVER include them in missingFields.")
    appendLine("   - Understand noisy Indian voice-to-text phrasing naturally (e.g., 'nashta set karo' = add new staff, 'daily use'/'delivery ₹500 per din' = DAILY wage ₹500, 'oti ₹30'/'OT ₹30' = overtimeHourlyRate 30, spaced digits '993 430 9053' = '9934309053').")
    appendLine("   - For DELETE_EMPLOYEE, only emit with empty missingFields if user stated whether to keep previous payments or delete fully; otherwise ask and put 'keepFinancialHistory' in missingFields.")
    appendLine()
    appendLine("### LIVE WORKSPACE STATE")
    appendLine("Today: ${currentDateIso()} | Selected Month: ${data.selectedMonthKey} (Current month: ${currentMonthKey()}) | User Role: ${data.myRole.name}")
    if (comp != null) {
      val activeStaff = data.employees.filter { it.status == "ACTIVE" }
      val todayAttIds = data.attendance.filter { it.date == currentDateIso() }.map { it.employeeId }.toSet()
      val missingToday = activeStaff.count { it.id !in todayAttIds }
      val period = data.payrollPeriods.firstOrNull { it.periodKey == data.selectedMonthKey }
      val periodRecs = data.payrollRecords.filter { it.periodKey == data.selectedMonthKey }
      val activeAdvances = data.advances.filter { it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0 }

      appendLine("Company: ${comp.name} (${comp.businessType}) | Working Days/Mo: ${comp.defaultWorkingDaysPerMonth} | OT Multiplier: ${comp.overtimeHourlyMultiplier}x | EPF: ${if (comp.epfEnabled) "${comp.epfEmployeeRate}%" else "Off"} | Invite Code: ${comp.joinCode} | Razorpay Mode: ${comp.razorpayEnvironment} | Plan: ${comp.planTier}")
      appendLine("Pending Attention: JoinRequests=${data.pendingJoinRequests.size}, PendingAttendance=${data.pendingAttendanceForApproval.size}, PendingExpenses=${data.pendingExpensesForMyReview.size}, PendingAdvances=${data.pendingAdvancesForOwner.size}, MissingTodayAttendance=$missingToday/${activeStaff.size}")
      if (data.pendingJoinRequests.isNotEmpty()) {
        appendLine("Pending Join Requests: " + data.pendingJoinRequests.take(8).joinToString("; ") { "${it.requesterName} (${it.requesterPhone})" })
      }
      if (data.pendingAttendanceForApproval.isNotEmpty()) {
        appendLine("Pending Selfie Attendance: " + data.pendingAttendanceForApproval.take(8).joinToString("; ") { "${it.employeeName} ${it.date} ${it.status} @ ${it.checkInTime ?: "N/A"}" })
      }
      if (data.pendingExpensesForMyReview.isNotEmpty()) {
        appendLine("Pending Expenses: " + data.pendingExpensesForMyReview.take(8).joinToString("; ") { "${it.employeeName} ${formatInr(it.amount)} ${it.category} (${it.description})" })
      }
      if (data.pendingAdvancesForOwner.isNotEmpty()) {
        appendLine("Pending Advance Requests: " + data.pendingAdvancesForOwner.take(8).joinToString("; ") { "${it.employeeName} ${formatInr(it.amount)} (${it.reason ?: "advance"})" })
      }
      if (activeAdvances.isNotEmpty()) {
        appendLine("Active Advances: " + activeAdvances.take(10).joinToString("; ") { "${it.employeeName} Bal=${formatInr(it.remainingBalance)}" })
      }
      appendLine("Branches (${data.branches.size}): ${data.branches.take(8).joinToString(", ") { it.name }}")
      appendLine("Employees (${data.employees.size}):")
      data.employees.take(30).forEach { e ->
        val rate = if (e.isDaily) "${formatInr(e.dailyWage)}/day" else "${formatInr(e.monthlySalary)}/mo"
        appendLine("  - ${e.name} [${e.employeeCode}] ${e.employmentType} $rate, AdvDue=${formatInr(e.outstandingAdvance)}, Status=${e.status}, Role=${e.designation ?: "Staff"}")
      }
      if (period != null || periodRecs.isNotEmpty()) {
        appendLine("Payroll for ${data.selectedMonthKey}: PeriodStatus=${period?.status ?: "DRAFT"}, Records=${periodRecs.size}, TotalNet=${formatInr(period?.totalNetPayable ?: periodRecs.sumOf { it.netPayable })}")
        periodRecs.take(25).forEach { r ->
          appendLine("  * ${r.employeeName}: PayDays=${r.payableDays}, Gross=${formatInr(r.grossEarnings)}, Reimb=+${formatInr(r.reimbursements)}, AdvRec=-${formatInr(r.advanceRecovery)}, Net=${formatInr(r.netPayable)}, PayStatus=${r.paymentStatus}, WA=${r.whatsappStatus}")
        }
      } else {
        appendLine("Payroll for ${data.selectedMonthKey}: NOT CALCULATED YET.")
      }
    } else {
      appendLine("No company registered yet. You can emit REGISTER_COMPANY or JOIN_COMPANY_BY_CODE.")
    }
    if (data.myRole == WorkspaceRole.MANAGER) {
      appendLine("RBAC: User is MANAGER. Allowed actions: ADD_EXPENSE, ADD_ADVANCE, REVIEW_ATTENDANCE_REQUEST (others' same-day), REVIEW_EXPENSE (Step-1), JOIN_COMPANY_BY_CODE, NAVIGATE_SCREEN.")
    } else if (data.myRole == WorkspaceRole.STAFF) {
      appendLine("RBAC: User is STAFF. Allowed actions: ADD_EXPENSE, ADD_ADVANCE, JOIN_COMPANY_BY_CODE, NAVIGATE_SCREEN.")
    }
    appendLine()
    appendLine(snapshot.buildHandoffPromptBlock())
    appendLine()
    appendLine(
      """
      Return ONE raw JSON object strictly matching:
      {
        "replyText": "clear response in the customer's language",
        "updatedContextSummary": "compact English summary for next model handoff",
        "pendingFacts": ["optional strings"],
        "actions": [
          {
            "type": "${BotActionType.entries.joinToString("|") { it.name }}",
            "title": "short action title",
            "summary": "1-line summary",
            "missingFields": ["empty array when ready"],
            "companyName": null, "businessType": null, "workingDaysPerMonth": null, "overtimeHourlyMultiplier": null, "epfEnabled": null,
            "joinCode": null, "assignedRole": "MANAGER|STAFF or null",
            "employeeName": "string or 'ALL' or null", "mobile": null, "employmentType": "DAILY|MONTHLY or null",
            "dailyWage": null, "monthlySalary": null, "overtimeHourlyRate": null, "epfApplicable": null,
            "keepFinancialHistory": true/false or null, "approve": true/false or null,
            "upiId": null, "department": null, "designation": null,
            "attendanceStatus": "PRESENT|ABSENT|HALF_DAY|PAID_LEAVE|UNPAID_LEAVE|WEEKLY_OFF|HOLIDAY or null",
            "date": "YYYY-MM-DD or null", "overtimeHours": null,
            "expenseCategory": "TRAVEL|MATERIALS|FOOD|FUEL|TOOLS|MISCELLANEOUS|OTHER or null",
            "amount": null, "description": null, "recoveryMode": "FULL_NEXT_PAYROLL|FIXED_INSTALLMENT|MANUAL or null", "installmentAmount": null,
            "branchName": null, "branchAddress": null, "branchPhone": null,
            "periodKey": "YYYY-MM or null", "paymentMethod": "CASH|UPI|BANK_TRANSFER|RAZORPAY or null", "razorpayEnvironment": "TEST|LIVE or null",
            "bonusAmount": null, "incentiveAmount": null, "otherDeductions": null,
            "targetScreen": "DASHBOARD|STAFF|ATTENDANCE|FINANCE|PAYROLL|REPORTS|RAZORPAY|APPROVALS or null"
          }
        ]
      }
      """.trimIndent(),
    )
  }

  internal data class DecodedReply(
    val replyText: String,
    val updatedSummary: String,
    val pendingFacts: List<String>,
    val actions: List<ParsedBotAction>,
  )

  internal fun parseBotReplyJson(
    rawText: String,
    fallbackModelId: String,
    previousSnapshot: ModelContextSnapshot,
    userPrompt: String,
  ): DecodedReply {
    val jsonObj = runCatching { JSONObject(rawText.trim()) }.getOrElse {
      val start = rawText.indexOf('{')
      val end = rawText.lastIndexOf('}')
      if (start >= 0 && end > start) {
        runCatching { JSONObject(rawText.substring(start, end + 1)) }.getOrNull()
      } else {
        null
      }
    }

    if (jsonObj == null) {
      val cleanText = rawText.trim().ifBlank { "Processed with $fallbackModelId." }
      return DecodedReply(
        replyText = cleanText,
        updatedSummary = buildDeterministicSummary(previousSnapshot, userPrompt, cleanText),
        pendingFacts = previousSnapshot.pendingFacts,
        actions = emptyList(),
      )
    }

    val replyText = jsonObj.optString("replyText").trim().ifBlank {
      "Ready to process via $fallbackModelId."
    }
    val updatedSummary = jsonObj.optString("updatedContextSummary").trim()
    val pendingArr = jsonObj.optJSONArray("pendingFacts")
    val pendingFacts = List(pendingArr?.length() ?: 0) { pendingArr!!.optString(it) }.filter { it.isNotBlank() }

    val actionsArr = jsonObj.optJSONArray("actions")
    val parsedActions = buildList {
      if (actionsArr != null) {
        for (i in 0 until actionsArr.length()) {
          val a = actionsArr.optJSONObject(i) ?: continue
          val type = runCatching { BotActionType.valueOf(a.optString("type")) }.getOrNull() ?: continue
          val missArr = a.optJSONArray("missingFields")
          val rawMissing = List(missArr?.length() ?: 0) { missArr!!.optString(it) }.filter { it.isNotBlank() }
          val params = buildMap<String, String> {
            ACTION_PARAM_KEYS.forEach { key ->
              if (a.has(key) && !a.isNull(key)) {
                val value = a.opt(key)?.toString()?.trim().orEmpty()
                if (value.isNotBlank() && value != "null") put(key, value)
              }
            }
          }
          val missing = sanitizeMissingFields(type, rawMissing, params)
          add(
            ParsedBotAction(
              type = type,
              title = a.optString("title").ifBlank { type.label },
              summary = a.optString("summary").ifBlank { params.values.joinToString(" • ") },
              missingFields = missing,
              params = params,
            ),
          )
        }
      }
    }

    return DecodedReply(
      replyText = replyText,
      updatedSummary = updatedSummary,
      pendingFacts = pendingFacts,
      actions = parsedActions,
    )
  }

  private fun buildDeterministicSummary(
    previous: ModelContextSnapshot,
    userPrompt: String,
    replyText: String,
  ): String = buildString {
    if (previous.rollingSummary.isNotBlank()) {
      append(previous.rollingSummary.take(450))
      append(" | ")
    }
    if (userPrompt.isNotBlank()) {
      append("Last user ask: ")
      append(userPrompt.take(180))
    }
    if (replyText.isNotBlank()) {
      append(" -> Bot: ")
      append(replyText.take(160))
    }
  }

  internal fun isThresholdOrQuotaFailure(error: Throwable): Boolean {
    val msg = generateSequence(error) { it.cause }
      .mapNotNull { it.message }
      .joinToString(" ")
      .lowercase()
    return msg.contains("quota") ||
      msg.contains("resource_exhausted") ||
      msg.contains("429") ||
      msg.contains("rate limit") ||
      msg.contains("threshold") ||
      msg.contains("too many requests") ||
      msg.contains("limit exceeded")
  }

  internal fun isAppCheckOrAuthFailure(error: Throwable): Boolean {
    val msg = generateSequence(error) { it.cause }
      .mapNotNull { it.message }
      .joinToString(" ")
      .lowercase()
    return msg.contains("app check") ||
      msg.contains("appcheck") ||
      msg.contains("token is invalid") ||
      msg.contains("attestation") ||
      msg.contains("permission_denied") ||
      msg.contains("unauthenticated") ||
      msg.contains("unauthorized") ||
      msg.contains("403") ||
      msg.contains("401")
  }

  private fun shouldFailoverOnError(error: Throwable): Boolean {
    if (isThresholdOrQuotaFailure(error) || isAppCheckOrAuthFailure(error)) return true
    val msg = generateSequence(error) { it.cause }
      .mapNotNull { it.message }
      .joinToString(" ")
      .lowercase()
    return msg.contains("unavailable") ||
      msg.contains("500") ||
      msg.contains("502") ||
      msg.contains("503") ||
      msg.contains("504") ||
      msg.contains("timeout") ||
      msg.contains("timed out")
  }

  private fun currentExclusions(extra: Set<String>): Set<String> {
    val all = mutableSetOf<String>()
    all.addAll(sessionPenalizedModelIds)
    all.addAll(extra)
    if (firebaseAppCheckUnavailableInSession) {
      all.add(AiModelSpec.GEMINI_PRIMARY.id)
      all.add(AiModelSpec.GEMINI_FREE_LITE.id)
    }
    return all
  }

  private fun defaultFallbackWebCandidates(): List<FreeWebModelCandidate> = listOf(
    FreeWebModelCandidate(
      id = "openai",
      displayName = "OpenAI Free Web",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 64_000,
      requiresApiKey = false,
      description = "General purpose multilingual assistant",
      qualityScore = 86,
    ),
    FreeWebModelCandidate(
      id = "openai-fast",
      displayName = "OpenAI Fast Web",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 32_000,
      requiresApiKey = false,
      description = "Fast multilingual assistant",
      qualityScore = 83,
    ),
    FreeWebModelCandidate(
      id = "mistral",
      displayName = "Mistral Free Web",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 32_000,
      requiresApiKey = false,
      description = "Mistral instruct multilingual model",
      qualityScore = 78,
    ),
  )

  private fun sanitizeMissingFields(
    type: BotActionType,
    rawMissing: List<String>,
    params: Map<String, String>,
  ): List<String> {
    val optionalForAddEmployee = setOf(
      "mobile", "phone", "whatsappnumber", "department", "designation",
      "upiid", "overtimehourlyrate", "epfapplicable", "date", "joiningdate", "role",
    )
    val hasDailyWage = (params["dailyWage"]?.toDoubleOrNull() ?: 0.0) > 0.0
    val hasMonthlySalary = (params["monthlySalary"]?.toDoubleOrNull() ?: 0.0) > 0.0

    return rawMissing.filter { field ->
      val normalized = field.trim().lowercase().replace("_", "").replace(" ", "")
      if (params.keys.any { it.lowercase() == normalized && !params[it].isNullOrBlank() }) {
        return@filter false
      }
      if (type == BotActionType.ADD_EMPLOYEE) {
        if (normalized in optionalForAddEmployee) return@filter false
        if ((normalized == "dailywage" || normalized == "monthlysalary") && (hasDailyWage || hasMonthlySalary)) {
          return@filter false
        }
      }
      true
    }
  }

  internal fun estimateTokens(text: String): Int = (text.length / 4).coerceAtLeast(1)

  private fun escapeJson(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")

  private companion object {
    const val TAG = "AiBotGateway"

    val ACTION_PARAM_KEYS = listOf(
      "companyName", "businessType", "workingDaysPerMonth", "overtimeHourlyMultiplier", "epfEnabled",
      "joinCode", "assignedRole",
      "employeeName", "mobile", "employmentType", "dailyWage", "monthlySalary",
      "overtimeHourlyRate", "epfApplicable", "keepFinancialHistory", "approve",
      "upiId", "department", "designation",
      "attendanceStatus", "date", "overtimeHours",
      "expenseCategory", "amount", "description", "recoveryMode", "installmentAmount",
      "branchName", "branchAddress", "branchPhone",
      "periodKey", "paymentMethod", "razorpayEnvironment",
      "bonusAmount", "incentiveAmount", "otherDeductions", "targetScreen",
    )
  }
}
