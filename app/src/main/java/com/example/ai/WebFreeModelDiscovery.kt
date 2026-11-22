package com.example.ai

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

object WebFreeModelDiscovery {
  private const val TAG = "WebFreeModelDiscovery"
  const val POLLINATIONS_MODELS_URL = "https://text.pollinations.ai/models"
  const val POLLINATIONS_CHAT_URL = "https://text.pollinations.ai/openai"
  const val OPENROUTER_MODELS_URL = "https://openrouter.ai/api/v1/models"

  suspend fun discoverFreeModels(): WebDiscoveryResult = withContext(Dispatchers.IO) {
    withTimeout(20_000L) {
      val collected = mutableListOf<FreeWebModelCandidate>()
      val sources = mutableListOf<String>()
      val warnings = mutableListOf<String>()

      // 1. Live query to Pollinations Open Text Models (runnable free web inference without API keys)
      runCatching {
        val raw = httpGet(POLLINATIONS_MODELS_URL)
        val parsed = parsePollinationsModelsJson(raw)
        if (parsed.isNotEmpty()) {
          collected += parsed
          sources += POLLINATIONS_MODELS_URL
        }
      }.onFailure { e ->
        if (e is CancellationException) throw e
        Log.w(TAG, "Pollinations discovery failed: ${e.message}")
        warnings += "Pollinations registry unreachable (${e.message ?: "network error"})"
      }

      // 2. Live query to OpenRouter public model directory for :free / $0 pricing models
      runCatching {
        val raw = httpGet(OPENROUTER_MODELS_URL)
        val parsed = parseOpenRouterFreeModelsJson(raw)
        if (parsed.isNotEmpty()) {
          collected += parsed
          sources += OPENROUTER_MODELS_URL
        }
      }.onFailure { e ->
        if (e is CancellationException) throw e
        Log.w(TAG, "OpenRouter catalog lookup failed: ${e.message}")
        warnings += "OpenRouter catalog unreachable (${e.message ?: "network error"})"
      }

      val ranked = rankCandidates(collected)

      WebDiscoveryResult(
        candidates = ranked,
        sourcesQueried = sources,
        warnings = warnings,
      )
    }
  }

  /**
   * Deterministic quality scorer (0..100) so Jarvis automatically picks the strongest available model
   * for Indian regional languages, structured JSON automation, context size, and key-free runnability.
   */
  fun scoreCandidate(
    id: String,
    displayName: String,
    contextLength: Int,
    requiresApiKey: Boolean,
    apiUrl: String?,
    description: String = "",
    penalizedModelIds: Set<String> = emptySet(),
  ): Int {
    var score = 0
    // Key-free runnable endpoints are strongly preferred for instant zero-config switching
    if (!requiresApiKey && !apiUrl.isNullOrBlank()) {
      score += 45
    } else {
      score += 12
    }

    val combined = "$id $displayName $description".lowercase()
    // Model family strength & multilingual/Indian language capability
    score += when {
      combined.contains("gpt-4o") || combined.contains("openai-large") || combined.contains("gemini-2.5") || combined.contains("gemini-3") -> 32
      combined.contains("openai") || combined.contains("deepseek-r1") || combined.contains("claude") -> 29
      combined.contains("deepseek") || combined.contains("qwen") || combined.contains("gemini") -> 27
      combined.contains("llama-3.3") || combined.contains("llama-3.1") || combined.contains("mistral-large") -> 25
      combined.contains("mistral") || combined.contains("llama") || combined.contains("command") -> 21
      else -> 15
    }

    // Context window strength
    score += when {
      contextLength >= 128_000 -> 15
      contextLength >= 64_000 -> 12
      contextLength >= 32_000 -> 9
      contextLength >= 16_000 -> 6
      else -> 3
    }

    // Bonus for reasoning / multilingual / tool-calling capabilities
    if (combined.contains("multilingual") || combined.contains("reason") || combined.contains("instruct") || combined.contains("json")) {
      score += 5
    }

    // Penalize models that failed or rate-limited in this session
    if (id in penalizedModelIds) {
      score -= 55
    }

    return score.coerceIn(0, 100)
  }

  fun rankCandidates(
    candidates: List<FreeWebModelCandidate>,
    penalizedModelIds: Set<String> = emptySet(),
  ): List<FreeWebModelCandidate> {
    return candidates
      .distinctBy { "${it.provider}:${it.id}" }
      .map { cand ->
        cand.copy(
          qualityScore = scoreCandidate(
            id = cand.id,
            displayName = cand.displayName,
            contextLength = cand.contextLength,
            requiresApiKey = cand.requiresApiKey,
            apiUrl = cand.apiUrl,
            description = cand.description,
            penalizedModelIds = penalizedModelIds,
          ),
        )
      }
      .sortedWith(
        compareByDescending<FreeWebModelCandidate> { !it.requiresApiKey && it.apiUrl != null }
          .thenByDescending { it.qualityScore }
          .thenByDescending { it.contextLength }
          .thenBy { it.displayName },
      )
  }

  internal fun parsePollinationsModelsJson(rawJson: String): List<FreeWebModelCandidate> {
    if (rawJson.isBlank()) return emptyList()
    val arr = JSONArray(rawJson)
    val result = mutableListOf<FreeWebModelCandidate>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val name = obj.optString("name").trim()
      if (name.isBlank()) continue
      val outputModalities = obj.optJSONArray("output_modalities")
      if (outputModalities != null && outputModalities.length() > 0) {
        val hasTextOut = (0 until outputModalities.length()).any { outputModalities.optString(it) == "text" }
        if (!hasTextOut) continue
      }
      val tier = obj.optString("tier", "anonymous")
      if (tier.equals("seed", ignoreCase = true) || tier.equals("nectar", ignoreCase = true)) {
        continue
      }
      val description = obj.optString("description", "").trim()
      val maxContext = obj.optInt("maxInputChars", 32_000).coerceAtLeast(8_000)
      val friendly = description.ifBlank { name.replaceFirstChar { it.uppercase() } }
      val score = scoreCandidate(
        id = name,
        displayName = friendly,
        contextLength = maxContext,
        requiresApiKey = false,
        apiUrl = POLLINATIONS_CHAT_URL,
        description = description,
      )
      result += FreeWebModelCandidate(
        id = name,
        displayName = friendly.take(48),
        provider = "Pollinations Web",
        apiUrl = POLLINATIONS_CHAT_URL,
        sourceCatalogUrl = POLLINATIONS_MODELS_URL,
        contextLength = maxContext,
        requiresApiKey = false,
        description = description,
        qualityScore = score,
      )
    }
    return result
  }

  internal fun parseOpenRouterFreeModelsJson(rawJson: String): List<FreeWebModelCandidate> {
    if (rawJson.isBlank()) return emptyList()
    val root = JSONObject(rawJson)
    val data = root.optJSONArray("data") ?: return emptyList()
    val result = mutableListOf<FreeWebModelCandidate>()
    for (i in 0 until data.length()) {
      val item = data.optJSONObject(i) ?: continue
      val id = item.optString("id").trim()
      if (id.isBlank()) continue
      val pricing = item.optJSONObject("pricing")
      val promptPrice = pricing?.optString("prompt")?.toDoubleOrNull() ?: 1.0
      val completionPrice = pricing?.optString("completion")?.toDoubleOrNull() ?: 1.0
      val isZeroCost = (promptPrice == 0.0 && completionPrice == 0.0) || id.endsWith(":free")
      if (!isZeroCost) continue

      val name = item.optString("name", id).trim()
      val contextLen = item.optInt("context_length", 32_768)
      val desc = item.optString("description", "").take(140)
      val score = scoreCandidate(
        id = id,
        displayName = name,
        contextLength = contextLen,
        requiresApiKey = true,
        apiUrl = null,
        description = desc,
      )
      result += FreeWebModelCandidate(
        id = id,
        displayName = name.take(54),
        provider = "OpenRouter Free Directory",
        apiUrl = null,
        sourceCatalogUrl = OPENROUTER_MODELS_URL,
        contextLength = contextLen,
        requiresApiKey = true,
        description = desc,
        qualityScore = score,
      )
    }
    return result.take(15)
  }

  private fun httpGet(urlString: String): String {
    val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 8_000
      readTimeout = 12_000
      setRequestProperty("Accept", "application/json")
      setRequestProperty("User-Agent", "SalarySaathi-Android/1.0")
    }
    return try {
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val body = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
      if (code !in 200..299) {
        throw IllegalStateException("HTTP $code from $urlString")
      }
      body
    } finally {
      conn.disconnect()
    }
  }
}
