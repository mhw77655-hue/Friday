package ai.friday.assistant

import android.content.Context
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

    fun restoreFailure(context: Context) {
        _failureMessage.value = context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
            .getString("last_stt_failure", "").orEmpty()
    }

    fun recordFailure(context: Context, message: String) {
        val safe = message.filterNot(Char::isISOControl).take(240).ifBlank { "Speech recognition failed without a reported cause." }
        _failureMessage.value = safe
        _status.value = "recognition failed: " + safe
        context.applicationContext.getSharedPreferences("friday_voice_diagnostics", Context.MODE_PRIVATE)
            .edit().putString("last_stt_failure", safe).putLong("last_stt_failure_at", System.currentTimeMillis()).apply()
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
