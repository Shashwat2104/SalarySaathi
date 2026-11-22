package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

enum class JarvisLanguage(
  val localeTag: String,
  val speechLocaleTag: String,
  val nativeLabel: String,
  val englishName: String,
) {
  AUTO("auto", "hi-IN", "Auto", "Auto-Detect (Any Indian Language)"),
  ENGLISH_IN("en-IN", "en-IN", "English", "English (India)"),
  HINDI("hi-IN", "hi-IN", "हिन्दी", "Hindi"),
  MARATHI("mr-IN", "mr-IN", "मराठी", "Marathi"),
  GUJARATI("gu-IN", "gu-IN", "ગુજરાતી", "Gujarati"),
  TAMIL("ta-IN", "ta-IN", "தமிழ்", "Tamil"),
  TELUGU("te-IN", "te-IN", "తెలుగు", "Telugu"),
  KANNADA("kn-IN", "kn-IN", "ಕನ್ನಡ", "Kannada"),
  BENGALI("bn-IN", "bn-IN", "বাংলা", "Bengali"),
  PUNJABI("pa-IN", "pa-IN", "ਪੰਜਾਬੀ", "Punjabi"),
  MALAYALAM("ml-IN", "ml-IN", "മലയാളം", "Malayalam");

  fun buildSystemLanguageRule(): String = if (this == AUTO) {
    "Understand ANY regional Indian language, native script, or romanized transliteration (Hindi, Hinglish, Marathi, Gujarati, Tamil, Tanglish, Telugu, Kannada, Bengali, Punjabi, Malayalam, Urdu, Odia, English). Reply naturally in the SAME language the user spoke or wrote, while keeping all JSON field names and enum values strictly in English."
  } else {
    "The user selected ${englishName} ($nativeLabel, locale $localeTag). Understand voice/text commands in $englishName, Hinglish, or English, and write your 'replyText' naturally in $englishName ($nativeLabel) while keeping all JSON field names and enum values strictly in English."
  }

  companion object {
    fun fromTag(tag: String?): JarvisLanguage =
      entries.firstOrNull { it.localeTag.equals(tag, ignoreCase = true) } ?: AUTO
  }
}

class JarvisVoiceController(private val appContext: Context) {
  private var speechRecognizer: SpeechRecognizer? = null
  private var tts: TextToSpeech? = null
  private var ttsReady: Boolean = false

  init {
    runCatching {
      tts = TextToSpeech(appContext) { status ->
        ttsReady = (status == TextToSpeech.SUCCESS)
      }
    }.onFailure { e ->
      Log.w(TAG, "TTS initialization unavailable", e)
    }
  }

  fun canUseInlineSpeechRecognizer(): Boolean =
    runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

  fun buildRecognizerIntent(language: JarvisLanguage): Intent {
    val locale = if (language == JarvisLanguage.AUTO) {
      Locale.getDefault().toLanguageTag().ifBlank { "en-IN" }
    } else {
      language.speechLocaleTag
    }
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      putExtra(
        RecognizerIntent.EXTRA_PROMPT,
        "Speak command to SalarySaathi Jarvis (${language.nativeLabel})",
      )
    }
  }

  fun startInlineListening(
    language: JarvisLanguage,
    onPartialText: (String) -> Unit,
    onFinalText: (String) -> Unit,
    onError: (String, Boolean) -> Unit, // message, shouldFallbackToSystemIntent
    onListeningStateChanged: (Boolean) -> Unit,
  ) {
    stopListening()
    if (!canUseInlineSpeechRecognizer()) {
      onError("Using system voice input...", true)
      return
    }
    runCatching {
      val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
      speechRecognizer = recognizer
      recognizer.setRecognitionListener(
        object : RecognitionListener {
          override fun onReadyForSpeech(params: Bundle?) {
            onListeningStateChanged(true)
          }

          override fun onBeginningOfSpeech() {}
          override fun onRmsChanged(rmsdB: Float) {}
          override fun onBufferReceived(buffer: ByteArray?) {}
          override fun onEndOfSpeech() {
            onListeningStateChanged(false)
          }

          override fun onError(error: Int) {
            onListeningStateChanged(false)
            val fallback = error == SpeechRecognizer.ERROR_CLIENT ||
              error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
              error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
              error == SpeechRecognizer.ERROR_SERVER
            val msg = when (error) {
              SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic and speak clearly."
              SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice detected. Tap mic to try again."
              SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice recognition needs internet connection."
              SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed; opening voice dialog."
              else -> "Voice input paused (code $error)."
            }
            onError(msg, fallback)
          }

          override fun onResults(results: Bundle?) {
            onListeningStateChanged(false)
            val spoken = results
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              ?.trim()
              .orEmpty()
            if (spoken.isNotBlank()) {
              onFinalText(spoken)
            } else {
              onError("No speech recognized. Please try again.", false)
            }
          }

          override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              ?.trim()
              .orEmpty()
            if (partial.isNotBlank()) onPartialText(partial)
          }

          override fun onEvent(eventType: Int, params: Bundle?) {}
        },
      )
      recognizer.startListening(buildRecognizerIntent(language))
      onListeningStateChanged(true)
    }.onFailure { err ->
      Log.w(TAG, "Inline SpeechRecognizer failed, requesting intent fallback", err)
      onListeningStateChanged(false)
      onError(err.localizedMessage ?: "Opening system voice dialog...", true)
    }
  }

  fun stopListening() {
    runCatching {
      speechRecognizer?.stopListening()
      speechRecognizer?.cancel()
      speechRecognizer?.destroy()
    }
    speechRecognizer = null
  }

  fun speak(text: String, language: JarvisLanguage) {
    if (!ttsReady || text.isBlank()) return
    val engine = tts ?: return
    val locale = if (language == JarvisLanguage.AUTO) {
      detectBestTtsLocale(text)
    } else {
      Locale.forLanguageTag(language.speechLocaleTag)
    }
    runCatching {
      val avail = engine.setLanguage(locale)
      if (avail == TextToSpeech.LANG_MISSING_DATA || avail == TextToSpeech.LANG_NOT_SUPPORTED) {
        engine.setLanguage(Locale("en", "IN"))
      }
      val cleanSpeech = text
        .replace("**", "")
        .replace("₹", "rupees ")
        .replace("->", " to ")
        .take(500)
      engine.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }.onFailure { e ->
      Log.w(TAG, "TTS speak failed", e)
    }
  }

  fun stopSpeaking() {
    runCatching { tts?.stop() }
  }

  fun release() {
    stopListening()
    stopSpeaking()
    runCatching { tts?.shutdown() }
    tts = null
    ttsReady = false
  }

  private fun detectBestTtsLocale(text: String): Locale {
    return when {
      text.any { it in '\u0900'..'\u097F' } -> Locale.forLanguageTag("hi-IN")
      text.any { it in '\u0A80'..'\u0AFF' } -> Locale.forLanguageTag("gu-IN")
      text.any { it in '\u0B80'..'\u0BFF' } -> Locale.forLanguageTag("ta-IN")
      text.any { it in '\u0C00'..'\u0C7F' } -> Locale.forLanguageTag("te-IN")
      text.any { it in '\u0C80'..'\u0CFF' } -> Locale.forLanguageTag("kn-IN")
      text.any { it in '\u0980'..'\u09FF' } -> Locale.forLanguageTag("bn-IN")
      text.any { it in '\u0A00'..'\u0A7F' } -> Locale.forLanguageTag("pa-IN")
      text.any { it in '\u0D00'..'\u0D7F' } -> Locale.forLanguageTag("ml-IN")
      else -> Locale.forLanguageTag("en-IN")
    }
  }

  private companion object {
    const val TAG = "JarvisVoiceController"
  }
}
