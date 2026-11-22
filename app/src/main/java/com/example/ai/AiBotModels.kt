package com.example.ai

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ModelBackendType {
  FIREBASE_AI_LOGIC,
  WEB_FREE_ENDPOINT,
}

data class AiModelSpec(
  val id: String,
  val displayName: String,
  val backendType: ModelBackendType,
  val providerName: String,
  val requestThreshold: Int = DEFAULT_REQUEST_THRESHOLD,
  val tokenThreshold: Int = DEFAULT_TOKEN_THRESHOLD,
  val endpointUrl: String? = null,
  val isFreeWebModel: Boolean = false,
  val contextWindow: Int = 128_000,
  val qualityScore: Int = 85,
  val supportsMultimodal: Boolean = false,
) {
  companion object {
    const val DEFAULT_REQUEST_THRESHOLD = 5
    const val DEFAULT_TOKEN_THRESHOLD = 12_000

    val GEMINI_PRIMARY = AiModelSpec(
      id = "gemini-3.8-flash",
      displayName = "Gemini 3.8 Flash",
      backendType = ModelBackendType.FIREBASE_AI_LOGIC,
      providerName = "Firebase AI Logic",
      requestThreshold = DEFAULT_REQUEST_THRESHOLD,
      tokenThreshold = DEFAULT_TOKEN_THRESHOLD,
      isFreeWebModel = false,
      contextWindow = 1_000_000,
      qualityScore = 98,
      supportsMultimodal = true,
    )

    val GEMINI_FREE_LITE = AiModelSpec(
      id = "gemini-3.5-flash-lite",
      displayName = "Gemini 3.5 Flash-Lite (Free Tier)",
      backendType = ModelBackendType.FIREBASE_AI_LOGIC,
      providerName = "Firebase AI Logic (Free)",
      requestThreshold = 8,
      tokenThreshold = 16_000,
      isFreeWebModel = false,
      contextWindow = 1_000_000,
      qualityScore = 91,
      supportsMultimodal = true,
    )
  }
}

data class FreeWebModelCandidate(
  val id: String,
  val displayName: String,
  val provider: String,
  val apiUrl: String?,
  val sourceCatalogUrl: String,
  val contextLength: Int,
  val requiresApiKey: Boolean,
  val description: String = "",
  val qualityScore: Int = 0,
) {
  fun toAiModelSpec(requestThreshold: Int = 8): AiModelSpec = AiModelSpec(
    id = id,
    displayName = displayName,
    backendType = ModelBackendType.WEB_FREE_ENDPOINT,
    providerName = "$provider (Free Web)",
    requestThreshold = requestThreshold,
    tokenThreshold = 12_000,
    endpointUrl = apiUrl,
    isFreeWebModel = true,
    contextWindow = contextLength,
    qualityScore = qualityScore,
    supportsMultimodal = false,
  )
}

enum class BotActionType(val label: String) {
  REGISTER_COMPANY("Register Company"),
  UPDATE_COMPANY_SETTINGS("Update Company Settings"),
  JOIN_COMPANY_BY_CODE("Join Company by Code"),
  APPROVE_JOIN_REQUEST("Approve Staff Join Request"),
  REJECT_JOIN_REQUEST("Reject Staff Join Request"),
  ADD_EMPLOYEE("Add Staff"),
  UPDATE_EMPLOYEE_SALARY("Update Salary / Profile"),
  DELETE_EMPLOYEE("Delete Staff"),
  MARK_ATTENDANCE("Mark Attendance"),
  REVIEW_ATTENDANCE_REQUEST("Review Selfie Attendance"),
  ADD_EXPENSE("Add Expense"),
  REVIEW_EXPENSE("Review Expense Claim"),
  ADD_ADVANCE("Salary Advance"),
  REVIEW_ADVANCE_REQUEST("Review Advance Request"),
  RECORD_ADVANCE_REPAYMENT("Record Advance Repayment"),
  ADD_BRANCH("Add Branch / Site"),
  CALCULATE_PAYROLL("Calculate Salary Payroll"),
  ADJUST_PAYROLL("Bonus / Salary Adjustment"),
  APPROVE_PAYROLL("Approve & Lock Payroll"),
  REVERSE_PAYROLL("Reverse Payroll Record"),
  MARK_SALARY_PAID("Record Salary Payout"),
  GENERATE_PAYSLIP("Send PDF / WhatsApp Payslip"),
  SWITCH_RAZORPAY_MODE("Switch Razorpay Mode"),
  NAVIGATE_SCREEN("Open App Section"),
}

enum class JarvisScreenTarget(val label: String) {
  DASHBOARD("Home Dashboard"),
  STAFF("Staff Directory"),
  ATTENDANCE("Attendance"),
  FINANCE("Advances & Expenses"),
  PAYROLL("Payroll & Payslips"),
  REPORTS("Reports & Logs"),
  RAZORPAY("Razorpay Billing"),
  APPROVALS("Manager Approvals"),
}

enum class ActionExecutionStatus {
  PENDING,
  APPLIED,
  FAILED,
}

data class ParsedBotAction(
  val id: String = UUID.randomUUID().toString(),
  val type: BotActionType,
  val title: String,
  val summary: String,
  val missingFields: List<String> = emptyList(),
  val params: Map<String, String> = emptyMap(),
  val status: ActionExecutionStatus = ActionExecutionStatus.PENDING,
  val resultMessage: String? = null,
)

data class ModelContextSnapshot(
  val sourceModelId: String = AiModelSpec.GEMINI_PRIMARY.id,
  val rollingSummary: String = "",
  val pendingFacts: List<String> = emptyList(),
  val appliedActions: List<String> = emptyList(),
  val recentTurns: List<Pair<String, String>> = emptyList(),
  val totalTokenEstimate: Int = 0,
  val updatedAtMs: Long = System.currentTimeMillis(),
) {
  fun buildHandoffPromptBlock(): String = buildString {
    appendLine("### CARRIED CONTEXT FROM PREVIOUS MODEL ($sourceModelId)")
    if (rollingSummary.isNotBlank()) {
      appendLine("Rolling Summary: $rollingSummary")
    }
    if (appliedActions.isNotEmpty()) {
      appendLine("Already Added/Executed in This Session:")
      appliedActions.takeLast(8).forEach { appendLine("- $it") }
    }
    if (pendingFacts.isNotEmpty()) {
      appendLine("Pending Details / Open Questions:")
      pendingFacts.takeLast(6).forEach { appendLine("- $it") }
    }
    if (recentTurns.isNotEmpty()) {
      appendLine("Recent Conversation Turns:")
      recentTurns.takeLast(8).forEach { (role, text) ->
        appendLine("[$role]: ${text.take(400)}")
      }
    }
  }

  fun toJsonString(): String = JSONObject().apply {
    put("sourceModelId", sourceModelId)
    put("rollingSummary", rollingSummary)
    put("pendingFacts", JSONArray(pendingFacts))
    put("appliedActions", JSONArray(appliedActions))
    put(
      "recentTurns",
      JSONArray().apply {
        recentTurns.takeLast(10).forEach { (r, t) ->
          put(JSONObject().apply { put("role", r); put("text", t) })
        }
      },
    )
    put("totalTokenEstimate", totalTokenEstimate)
    put("updatedAtMs", updatedAtMs)
  }.toString()

  companion object {
    fun fromJsonString(raw: String?): ModelContextSnapshot? {
      if (raw.isNullOrBlank()) return null
      return runCatching {
        val obj = JSONObject(raw)
        val pendingArr = obj.optJSONArray("pendingFacts")
        val appliedArr = obj.optJSONArray("appliedActions")
        val turnsArr = obj.optJSONArray("recentTurns")
        ModelContextSnapshot(
          sourceModelId = obj.optString("sourceModelId", AiModelSpec.GEMINI_PRIMARY.id),
          rollingSummary = obj.optString("rollingSummary", ""),
          pendingFacts = List(pendingArr?.length() ?: 0) { pendingArr!!.optString(it) }.filter { it.isNotBlank() },
          appliedActions = List(appliedArr?.length() ?: 0) { appliedArr!!.optString(it) }.filter { it.isNotBlank() },
          recentTurns = List(turnsArr?.length() ?: 0) { idx ->
            val item = turnsArr!!.getJSONObject(idx)
            item.optString("role") to item.optString("text")
          }.filter { it.first.isNotBlank() && it.second.isNotBlank() },
          totalTokenEstimate = obj.optInt("totalTokenEstimate", 0),
          updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
        )
      }.getOrNull()
    }
  }
}

data class ModelHandoffEvent(
  val id: String = UUID.randomUUID().toString(),
  val fromModelId: String,
  val toModelId: String,
  val reason: String,
  val carriedSummary: String,
  val carriedTurnCount: Int,
  val carriedTokenEstimate: Int,
  val discoveredFromUrl: String? = null,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class AiChatTurn(
  val id: String = UUID.randomUUID().toString(),
  val role: String, // "user", "assistant", "handoff"
  val text: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val modelUsed: String? = null,
  val parsedActions: List<ParsedBotAction> = emptyList(),
  val handoffEvent: ModelHandoffEvent? = null,
  val isError: Boolean = false,
  val attachedPhotoLabel: String? = null,
)

data class AiBotSessionState(
  val activeModel: AiModelSpec = AiModelSpec.GEMINI_PRIMARY,
  val requestThreshold: Int = AiModelSpec.DEFAULT_REQUEST_THRESHOLD,
  val requestsOnActiveModel: Int = 0,
  val tokensOnActiveModel: Int = 0,
  val preferWebDiscoveryOnSwitch: Boolean = true,
  val autoSelectBestModel: Boolean = true,
  val autoExecuteActions: Boolean = true,
  val selectedLanguageTag: String = JarvisLanguage.AUTO.localeTag,
  val voiceReplyEnabled: Boolean = false,
  val bestModelReason: String? = null,
  val isSending: Boolean = false,
  val isDiscoveringWebModels: Boolean = false,
  val turns: List<AiChatTurn> = emptyList(),
  val handoffHistory: List<ModelHandoffEvent> = emptyList(),
  val discoveredWebModels: List<FreeWebModelCandidate> = emptyList(),
  val contextSnapshot: ModelContextSnapshot = ModelContextSnapshot(),
  val lastDiscoverySource: String? = null,
  val lastError: String? = null,
)

data class WebDiscoveryResult(
  val candidates: List<FreeWebModelCandidate>,
  val sourcesQueried: List<String>,
  val warnings: List<String> = emptyList(),
)

data class BotExecutionOutcome(
  val actionId: String,
  val status: ActionExecutionStatus,
  val message: String,
)
