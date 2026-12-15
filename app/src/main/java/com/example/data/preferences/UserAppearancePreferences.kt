package com.example.data.preferences

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.domain.FormValidators
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class BuiltInThemePreset(
  val id: String,
  val displayName: String,
  val subtitle: String,
  val isDark: Boolean?,
  val previewBgHex: String,
  val previewSurfaceHex: String,
  val previewPrimaryHex: String,
  val previewAccentHex: String,
) {
  FIELD_INK("field_ink", "Field Ink", "App default, light and easy to read", false, "#F4F5F7", "#FFFFFF", "#2B2A8C", "#004436"),
  SYSTEM_AUTO("system_auto", "System Auto", "Follows device light/dark", null, "#FAFAFA", "#FFFFFF", "#111827", "#2563EB"),
  QUIET_PAPER("quiet_paper", "Quiet Paper", "Crisp minimalist light", false, "#FAFAFA", "#FFFFFF", "#111827", "#059669"),
  MIDNIGHT_GRAPHITE("midnight_graphite", "Midnight Graphite", "Calm dark workspace", true, "#0B0F17", "#131924", "#60A5FA", "#34D399"),
  WARM_SAND("warm_sand", "Warm Sand", "Soft ledger paper & terracotta", false, "#FBF7F0", "#FFFDF9", "#7C2D12", "#B45309"),
  FOREST_LEDGER("forest_ledger", "Forest Ledger", "Fresh emerald & sage", false, "#F3F8F5", "#FFFFFF", "#065F46", "#0D9488"),
  OCEAN_SLATE("ocean_slate", "Ocean Slate", "Deep maritime navy dark", true, "#071321", "#0F2138", "#38BDF8", "#2DD4BF"),
  HIGH_CONTRAST("high_contrast", "High Contrast", "WCAG AAA crisp readability", false, "#FFFFFF", "#F8FAFC", "#000000", "#1D4ED8");

  companion object {
    fun fromId(id: String?): BuiltInThemePreset? = entries.firstOrNull { it.id == id }
  }
}

data class CustomThemeDefinition(
  val id: String = "custom_${UUID.randomUUID().toString().take(8)}",
  val name: String,
  val isDark: Boolean = false,
  val primaryHex: String = "#1D4ED8",
  val secondaryHex: String = "#059669",
  val backgroundHex: String = "#F8FAFC",
  val surfaceHex: String = "#FFFFFF",
  val textHex: String = "#0F172A",
  val borderHex: String = "#CBD5E1",
  val accentHex: String = "#D97706",
) {
  fun toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("isDark", isDark)
    put("primaryHex", primaryHex)
    put("secondaryHex", secondaryHex)
    put("backgroundHex", backgroundHex)
    put("surfaceHex", surfaceHex)
    put("textHex", textHex)
    put("borderHex", borderHex)
    put("accentHex", accentHex)
  }

  companion object {
    fun fromJson(obj: JSONObject): CustomThemeDefinition? {
      val id = obj.optString("id").trim()
      val name = obj.optString("name").trim()
      if (id.isBlank() || name.isBlank()) return null
      return CustomThemeDefinition(
        id = id,
        name = name,
        isDark = obj.optBoolean("isDark", false),
        primaryHex = safeHex(obj.optString("primaryHex"), "#1D4ED8"),
        secondaryHex = safeHex(obj.optString("secondaryHex"), "#059669"),
        backgroundHex = safeHex(obj.optString("backgroundHex"), "#F8FAFC"),
        surfaceHex = safeHex(obj.optString("surfaceHex"), "#FFFFFF"),
        textHex = safeHex(obj.optString("textHex"), "#0F172A"),
        borderHex = safeHex(obj.optString("borderHex"), "#CBD5E1"),
        accentHex = safeHex(obj.optString("accentHex"), "#D97706"),
      )
    }

    private fun safeHex(raw: String?, fallback: String): String {
      val trimmed = raw?.trim().orEmpty()
      return if (FormValidators.validateHexColor("Color", trimmed).isValid) trimmed.uppercase(Locale.US) else fallback
    }
  }
}

enum class BuiltInFontOption(
  val id: String,
  val displayName: String,
  val styleTag: String,
) {
  DEFAULT_PLUS_JAKARTA("builtin_jakarta", "Plus Jakarta & Inter", "Default"),
  ROBOTO("builtin_roboto", "Roboto", "Clean Sans"),
  MERRIWEATHER("builtin_merriweather", "Merriweather", "Editorial Serif"),
  NUNITO("builtin_nunito", "Nunito", "Soft Rounded"),
  JETBRAINS_MONO("builtin_mono", "JetBrains Mono", "Ledger Mono");

  companion object {
    fun fromId(id: String?): BuiltInFontOption? = entries.firstOrNull { it.id == id }
  }
}

data class CustomFontRecord(
  val id: String,
  val displayName: String,
  val fileName: String,
  val format: String,
  val sizeBytes: Long,
  val addedAtMs: Long = System.currentTimeMillis(),
) {
  fun toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("displayName", displayName)
    put("fileName", fileName)
    put("format", format)
    put("sizeBytes", sizeBytes)
    put("addedAtMs", addedAtMs)
  }

  companion object {
    fun fromJson(obj: JSONObject): CustomFontRecord? {
      val id = obj.optString("id").trim()
      val name = obj.optString("displayName").trim()
      val file = obj.optString("fileName").trim()
      if (id.isBlank() || name.isBlank() || file.isBlank()) return null
      return CustomFontRecord(
        id = id,
        displayName = name,
        fileName = file,
        format = obj.optString("format", "TTF"),
        sizeBytes = obj.optLong("sizeBytes", 0L),
        addedAtMs = obj.optLong("addedAtMs", 0L),
      )
    }
  }
}

enum class FontSizePreset(val label: String, val scale: Float) {
  SMALL("Small", 0.88f),
  DEFAULT("Default", 1.00f),
  LARGE("Large", 1.15f),
  EXTRA_LARGE("Extra large", 1.30f);

  companion object {
    const val MIN_SCALE = 0.85f
    const val MAX_SCALE = 1.45f
  }
}

data class UserAppearanceConfig(
  val selectedThemeId: String = BuiltInThemePreset.FIELD_INK.id,
  val customThemes: List<CustomThemeDefinition> = emptyList(),
  val selectedFontId: String = BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id,
  val customFonts: List<CustomFontRecord> = emptyList(),
  val fontScale: Float = FontSizePreset.DEFAULT.scale,
  val onboardingCompleted: Boolean = false,
) {
  fun activeCustomTheme(): CustomThemeDefinition? =
    customThemes.firstOrNull { it.id == selectedThemeId }

  fun activeCustomFont(): CustomFontRecord? =
    customFonts.firstOrNull { it.id == selectedFontId }

  fun toJsonString(): String {
    val obj = JSONObject()
    obj.put("selectedThemeId", selectedThemeId)
    obj.put("selectedFontId", selectedFontId)
    obj.put("fontScale", fontScale.coerceIn(FontSizePreset.MIN_SCALE, FontSizePreset.MAX_SCALE).toDouble())
    obj.put("onboardingCompleted", onboardingCompleted)
    obj.put("customThemes", JSONArray().apply { customThemes.forEach { put(it.toJson()) } })
    obj.put("customFonts", JSONArray().apply { customFonts.forEach { put(it.toJson()) } })
    return obj.toString()
  }

  companion object {
    fun fromJsonString(raw: String?): UserAppearanceConfig {
      if (raw.isNullOrBlank()) return UserAppearanceConfig()
      return runCatching {
        val obj = JSONObject(raw)
        val themes = mutableListOf<CustomThemeDefinition>()
        val themesArr = obj.optJSONArray("customThemes")
        if (themesArr != null) {
          for (i in 0 until themesArr.length()) {
            themesArr.optJSONObject(i)?.let { CustomThemeDefinition.fromJson(it) }?.let { themes.add(it) }
          }
        }
        val fonts = mutableListOf<CustomFontRecord>()
        val fontsArr = obj.optJSONArray("customFonts")
        if (fontsArr != null) {
          for (i in 0 until fontsArr.length()) {
            fontsArr.optJSONObject(i)?.let { CustomFontRecord.fromJson(it) }?.let { fonts.add(it) }
          }
        }
        val rawThemeId = obj.optString("selectedThemeId", BuiltInThemePreset.FIELD_INK.id)
        val validThemeId = if (
          BuiltInThemePreset.fromId(rawThemeId) != null || themes.any { it.id == rawThemeId }
        ) rawThemeId else BuiltInThemePreset.FIELD_INK.id

        val rawFontId = obj.optString("selectedFontId", BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id)
        val validFontId = if (
          BuiltInFontOption.fromId(rawFontId) != null || fonts.any { it.id == rawFontId }
        ) rawFontId else BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id

        val rawScale = obj.optDouble("fontScale", FontSizePreset.DEFAULT.scale.toDouble()).toFloat()
        val safeScale = if (rawScale.isFinite()) {
          rawScale.coerceIn(FontSizePreset.MIN_SCALE, FontSizePreset.MAX_SCALE)
        } else {
          FontSizePreset.DEFAULT.scale
        }

        UserAppearanceConfig(
          selectedThemeId = validThemeId,
          customThemes = themes,
          selectedFontId = validFontId,
          customFonts = fonts,
          fontScale = safeScale,
          onboardingCompleted = obj.optBoolean("onboardingCompleted", false),
        )
      }.getOrElse {
        UserAppearanceConfig()
      }
    }
  }
}

object ColorContrastUtils {
  fun parseHexOrDefault(hex: String, fallback: Color): Color {
    return runCatching {
      val clean = hex.trim().removePrefix("#")
      require(clean.length == 6)
      val rgb = clean.toLong(16)
      Color(0xFF000000L or rgb)
    }.getOrElse { fallback }
  }

  fun relativeLuminance(color: Color): Double {
    fun channel(c: Float): Double {
      val v = c.toDouble()
      return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
  }

  fun contrastRatio(fgHex: String, bgHex: String): Double {
    val fg = parseHexOrDefault(fgHex, Color.Black)
    val bg = parseHexOrDefault(bgHex, Color.White)
    val l1 = relativeLuminance(fg)
    val l2 = relativeLuminance(bg)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
  }

  fun readableOnColor(background: Color): Color {
    val lum = relativeLuminance(background)
    return if (lum > 0.42) Color(0xFF0F172A) else Color(0xFFFFFFFF)
  }
}

/**
 * Per-user isolated persistence store backed by Android SharedPreferences and app-private font storage.
 * Zero extra dependencies, instant initialization, and strict isolation across different user UIDs.
 */
class UserPreferencesStore(private val context: Context) {

  private fun sanitizeUid(userId: String?): String {
    val raw = userId?.trim().orEmpty().ifBlank { "guest" }
    return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
  }

  private fun prefsFor(userId: String?) =
    context.getSharedPreferences("salarysaathi_prefs_${sanitizeUid(userId)}", Context.MODE_PRIVATE)

  private fun userFontsDir(userId: String?): File =
    File(File(context.filesDir, "user_fonts"), sanitizeUid(userId)).apply {
      if (!exists()) mkdirs()
    }

  fun load(userId: String?): UserAppearanceConfig {
    val raw = prefsFor(userId).getString(KEY_CONFIG_JSON, null)
    return UserAppearanceConfig.fromJsonString(raw)
  }

  fun save(userId: String?, config: UserAppearanceConfig) {
    val sanitized = config.copy(
      fontScale = config.fontScale.coerceIn(FontSizePreset.MIN_SCALE, FontSizePreset.MAX_SCALE),
    )
    prefsFor(userId).edit().putString(KEY_CONFIG_JSON, sanitized.toJsonString()).apply()
  }

  fun setOnboardingCompleted(userId: String?, completed: Boolean): UserAppearanceConfig {
    val updated = load(userId).copy(onboardingCompleted = completed)
    save(userId, updated)
    return updated
  }

  /** True after this user saw the in-app "turn on notices" question once (finding A4). */
  fun isNotificationPromptDone(userId: String?): Boolean =
    prefsFor(userId).getBoolean(KEY_NOTIFICATION_PROMPT_DONE, false)

  fun setNotificationPromptDone(userId: String?) {
    prefsFor(userId).edit().putBoolean(KEY_NOTIFICATION_PROMPT_DONE, true).apply()
  }

  // Per install, not per user: Android grants the notification permission to the whole app.
  fun isFirstLaunchNotificationAsked(): Boolean =
    prefsFor(null).getBoolean(KEY_FIRST_LAUNCH_NOTIFICATION_ASKED, false)

  fun setFirstLaunchNotificationAsked() {
    prefsFor(null).edit().putBoolean(KEY_FIRST_LAUNCH_NOTIFICATION_ASKED, true).apply()
  }

  fun resetAppearanceToDefaults(userId: String?, keepOnboardingCompleted: Boolean = true): UserAppearanceConfig {
    val current = load(userId)
    val reset = UserAppearanceConfig(
      selectedThemeId = BuiltInThemePreset.FIELD_INK.id,
      customThemes = current.customThemes,
      selectedFontId = BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id,
      customFonts = current.customFonts,
      fontScale = FontSizePreset.DEFAULT.scale,
      onboardingCompleted = if (keepOnboardingCompleted) current.onboardingCompleted else false,
    )
    save(userId, reset)
    return reset
  }

  /**
   * Validates and copies a user-selected font file (.ttf / .otf) into app-private per-user storage.
   * Rejects unsupported formats, executables, oversized files (>5MB), or unreadable typefaces.
   */
  fun importCustomFontFromBytes(
    userId: String?,
    originalFileName: String,
    bytes: ByteArray,
    displayNameOverride: String? = null,
    verifyTypeface: Boolean = true,
  ): Result<CustomFontRecord> = runCatching {
    val validation = FormValidators.validateFontFileUpload(
      fileName = originalFileName,
      sizeBytes = bytes.size.toLong(),
      magicHeader = bytes.take(4).toByteArray(),
    )
    require(validation.isValid) { validation.errorMessage ?: context.getString(R.string.font_error_unsupported) }

    val ext = originalFileName.substringAfterLast('.', "ttf").lowercase(Locale.US)
      .let { if (it in setOf("ttf", "otf")) it else "ttf" }
    val id = "cfont_${UUID.randomUUID().toString().take(8)}"
    val targetFile = File(userFontsDir(userId), "$id.$ext")
    targetFile.writeBytes(bytes)

    if (verifyTypeface) {
      val loaded = runCatching { Typeface.createFromFile(targetFile) }.getOrNull()
      if (loaded == null) {
        targetFile.delete()
        throw IllegalArgumentException(
          context.getString(R.string.font_error_cannot_load)
        )
      }
    }

    val cleanTitle = displayNameOverride?.trim()?.takeIf { it.isNotBlank() }
      ?: originalFileName.substringBeforeLast('.').replace(Regex("[_-]+"), " ").trim().take(40).ifBlank { context.getString(R.string.font_default_name) }

    val record = CustomFontRecord(
      id = id,
      displayName = cleanTitle,
      fileName = targetFile.name,
      format = ext.uppercase(Locale.US),
      sizeBytes = bytes.size.toLong(),
    )
    val current = load(userId)
    save(userId, current.copy(customFonts = (current.customFonts + record).distinctBy { it.id }))
    record
  }

  fun importCustomFontFromUri(
    userId: String?,
    uri: Uri,
  ): Result<CustomFontRecord> = runCatching {
    val fileName = resolveDisplayName(uri) ?: "custom_font.ttf"
    val maxReadBytes = 5L * 1024L * 1024L + 1L
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
      val buffer = ByteArray(8192)
      val out = java.io.ByteArrayOutputStream()
      var total = 0L
      while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxReadBytes) {
          throw IllegalArgumentException(
            "The selected font file exceeds the maximum supported size of 5MB. Choose a smaller font file and try again."
          )
        }
        out.write(buffer, 0, read)
      }
      out.toByteArray()
    } ?: throw IllegalStateException(context.getString(R.string.font_error_cannot_open))

    importCustomFontFromBytes(userId, fileName, bytes, verifyTypeface = true).getOrThrow()
  }

  fun deleteCustomFont(userId: String?, fontId: String): UserAppearanceConfig {
    val current = load(userId)
    val target = current.customFonts.firstOrNull { it.id == fontId }
    if (target != null) {
      runCatching { File(userFontsDir(userId), target.fileName).delete() }
    }
    val nextFonts = current.customFonts.filterNot { it.id == fontId }
    val nextSelected = if (current.selectedFontId == fontId) {
      BuiltInFontOption.DEFAULT_PLUS_JAKARTA.id
    } else {
      current.selectedFontId
    }
    val updated = current.copy(customFonts = nextFonts, selectedFontId = nextSelected)
    save(userId, updated)
    return updated
  }

  /**
   * Loads the selected custom FontFamily lazily for the given user.
   * Returns null (triggering clean fallback to built-in InterBody) if the file is missing or fails to load.
   */
  fun loadCustomFontFamily(userId: String?, fontRecord: CustomFontRecord?): FontFamily? {
    if (fontRecord == null) return null
    val file = File(userFontsDir(userId), fontRecord.fileName)
    if (!file.exists() || file.length() <= 0L) return null
    return runCatching {
      val tf = Typeface.createFromFile(file)
      FontFamily(tf)
    }.onFailure { err ->
      Log.w(TAG, "Failed to load custom font ${fontRecord.displayName}; falling back to default font.", err)
    }.getOrNull()
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
  }

  private companion object {
    const val KEY_CONFIG_JSON = "appearance_config_json_v1"
    const val KEY_NOTIFICATION_PROMPT_DONE = "notification_prompt_done_v1"
    const val KEY_FIRST_LAUNCH_NOTIFICATION_ASKED = "first_launch_notification_asked_v1"
    const val TAG = "UserPrefsStore"
  }
}
