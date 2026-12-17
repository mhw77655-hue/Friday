package ai.friday.assistant

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import ai.friday.assistant.voice.SimpleSystemSpeechRecognizerPort
import android.app.Activity
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ephemeral process-wide STT state shared by the body coordinator and conversation UI. */
object SpeechBridge {

    private val _status = MutableStateFlow("idle")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _lastResult = MutableStateFlow("")
    val lastResult: StateFlow<String> = _lastResult.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _failureMessage = MutableStateFlow("")
    val failureMessage: StateFlow<String> = _failureMessage.asStateFlow()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private val _listenTimeline = MutableStateFlow("No listen attempt yet.")
    val listenTimeline: StateFlow<String> = _listenTimeline.asStateFlow()

    @Volatile private var systemSpeechDialogLauncher: ((Intent) -> Unit)? = null
    @Volatile private var pendingSystemSpeechResult: ((String?) -> Unit)? = null

    fun updateInputLevel(level: Float) { _inputLevel.value = level.coerceIn(0f, 1f) }
    fun updateListenTimeline(value: String) { _listenTimeline.value = value }

    fun installSystemSpeechDialogLauncher(launcher: ((Intent) -> Unit)?) {
        systemSpeechDialogLauncher = launcher
    }

    fun launchSystemSpeechDialog(locale: Locale, onResult: (String?) -> Unit): Boolean {
        val launcher = systemSpeechDialogLauncher ?: return false
        if (pendingSystemSpeechResult != null) return false
        pendingSystemSpeechResult = onResult
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Friday")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Match the primary recognizer so natural pauses do not prematurely end fallback speech.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SimpleSystemSpeechRecognizerPort.COMPLETE_SILENCE_LENGTH_MS)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SimpleSystemSpeechRecognizerPort.POSSIBLY_COMPLETE_SILENCE_LENGTH_MS)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1_500)
        }
        return runCatching { launcher(intent); true }.getOrElse {
            pendingSystemSpeechResult = null
            false
        }
    }

    fun completeSystemSpeechDialog(resultCode: Int, data: Intent?) {
        val callback = pendingSystemSpeechResult
        pendingSystemSpeechResult = null
        val transcript = if (resultCode == Activity.RESULT_OK) {
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
        } else null
        callback?.invoke(transcript)
    }

    fun restoreFailure(context: Context) {
        _failureMessage.value = context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
            .getString("last_stt_failure", "").orEmpty()
    }

    fun recordFailure(context: Context, message: String) {
        val safe = message.filterNot(Char::isISOControl).take(240).ifBlank { "Speech recognition failed without a reported cause." }
        val prefs = context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
        val code = failureCode(safe)
        _failureMessage.value = safe
        _status.value = "recognition failed: " + safe
        prefs.edit()
            .putString("last_stt_failure", safe)
            .putString("last_stt_failure_code", code)
            .putInt("stt_failure_count", prefs.getInt("stt_failure_count", 0) + 1)
            .putLong("last_stt_failure_at", System.currentTimeMillis())
            .apply()
    }

    internal fun failureCode(message: String): String = when {
        message.contains("isOnDeviceRecognitionAvailable", ignoreCase = true) || message.contains("No on-device speech recognition service", ignoreCase = true) -> "ON_DEVICE_UNAVAILABLE"
        message.contains("SpeechRecognizer.ERROR_", ignoreCase = true) ||
            Regex("""\bSpeechRecognizer error\s+\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(message) ||
            Regex("""\bSpeech recognition error\s+\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(message) -> "PLATFORM_RECOGNIZER_ERROR"
        message.contains("timed out", ignoreCase = true) || message.contains("20 seconds", ignoreCase = true) || message.contains("30 seconds", ignoreCase = true) -> "STT_TIMEOUT"
        message.contains("sherpa-onnx-moonshine", ignoreCase = true) || message.contains("local speech", ignoreCase = true) || message.contains("local voice service", ignoreCase = true) || message.contains("model admission", ignoreCase = true) -> "LOCAL_STT_FAILURE"
        message.contains("microphone capture", ignoreCase = true) || message.contains("AudioRecord", ignoreCase = true) -> "MIC_CAPTURE_FAILURE"
        else -> "STT_FAILURE"
    }

    fun recordFallbackWarning(context: Context, message: String) {
        val safe = message.filterNot(Char::isISOControl).take(240).ifBlank { "Local speech recognition failed; fallback was used." }
        val prefs = context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("last_stt_warning", safe)
            .putString("last_stt_failure_code", failureCode(safe))
            .putInt("stt_failure_count", prefs.getInt("stt_failure_count", 0) + 1)
            .putLong("last_stt_warning_at", System.currentTimeMillis())
            .apply()
        _status.value = "local STT fallback used: " + safe
    }

    fun clearFailure(context: Context) {
        _failureMessage.value = ""
        context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
            .edit().remove("last_stt_failure").remove("last_stt_failure_at").apply()
    }

    fun updateStatus(value: String) {
        _status.value = value
    }

    fun recordResult(text: String) {
        if (text.isNotBlank()) _lastResult.value = text
    }

    /** Partial hypotheses are transient and are never written to persistent storage. */
    fun updatePartialTranscript(text: String?) {
        _partialTranscript.value = text.orEmpty().take(500)
    }

    fun clearPartialTranscript() {
        _partialTranscript.value = ""
    }
}
