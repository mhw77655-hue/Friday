package ai.friday.assistant

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "FridayTts"

internal enum class TtsErrorRecovery { RETRY_PLAIN_TEXT, FALLBACK_FAILED, UNRELATED }

internal fun dispatchTtsErrorFallback(
    utteranceId: String?,
    activeUtteranceId: String?,
    activeIsFallback: Boolean,
    text: String?,
    successResult: Int,
    submitPlainText: (String, String) -> Int
): TtsErrorRecovery {
    if (utteranceId == null || utteranceId != activeUtteranceId) return TtsErrorRecovery.UNRELATED
    if (activeIsFallback || text.isNullOrBlank()) return TtsErrorRecovery.FALLBACK_FAILED
    val fallbackId = "$utteranceId-plain"
    return if (submitPlainText(text, fallbackId) == successResult) {
        TtsErrorRecovery.RETRY_PLAIN_TEXT
    } else {
        TtsErrorRecovery.FALLBACK_FAILED
    }
}

internal fun createTtsSpeechFailureReport(
    cause: String,
    fallbackSucceeded: Boolean
): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "TTS",
        operation = if (fallbackSucceeded) "speak_fallback" else "speak",
        severity = if (fallbackSucceeded)
            ai.friday.assistant.failure.FailureSeverity.DEGRADED
        else ai.friday.assistant.failure.FailureSeverity.ERROR,
        category = ai.friday.assistant.failure.FailureCategory.TTS,
        message = if (fallbackSucceeded)
            "Android system TTS SSML failed; plain-text fallback was accepted"
        else "Android system TTS speech failed after plain-text fallback",
        source = "FridayTts",
        cause = cause.filterNot(Char::isISOControl).take(240),
        dependency = "android-system-tts",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
    )

/**
 * Text-to-speech via Android's configured system TextToSpeech engine. The
 * system default is used deliberately so the path works with the engine the
 * owner actually has installed, rather than hard-coding Google's package.
 * Friday still selects an installed English voice and wraps speech in SSML
 * with explicit pauses.
 */
class FridayTts(
    context: Context,
    private val onStatusChanged: (String) -> Unit = {},
    private val onFailure: (ai.friday.assistant.failure.FailureReport) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private var engine: TextToSpeech? = null
    @Volatile private var lastSpeechText: String? = null
    @Volatile private var activeSpeechUtteranceId: String? = null
    @Volatile private var activeSpeechIsFallback: Boolean = false

    /** Preload completions keyed by utterance id (routed by the listener). */
    private val pendingPreloads = java.util.concurrent.ConcurrentHashMap<String, (File?) -> Unit>()

    @Volatile var status: String = "not started"
        private set(value) {
            field = value
            onStatusChanged(value)
        }

    fun start(): Boolean {
        // Enforce one TTS owner per process: if another component has already registered
        // or is initializing the process TTS engine (e.g. VoiceService in :voice), reuse it or stay lazy.
        val holder = ai.friday.assistant.tts.ProcessTtsHolder
        val existingEngine = holder.getRawEngine<TextToSpeech>()
        if (existingEngine != null) {
            val readiness = holder.currentReadiness
            if (readiness is ai.friday.assistant.tts.TtsReadinessState.Ready ||
                readiness is ai.friday.assistant.tts.TtsReadinessState.Initializing
            ) {
                engine = existingEngine
                status = if (readiness is ai.friday.assistant.tts.TtsReadinessState.Ready) "ready" else "initializing"
                attachProgressListener()
                return true
            }
            // A failed/stopped engine owned by Friday can be replaced. Never
            // shut down an engine owned by another process component.
            if (holder.getPrimaryOwnerId() == OWNER_ID) {
                runCatching { existingEngine.stop() }
                runCatching { existingEngine.shutdown() }
                holder.setEngine(OWNER_ID, null)
                engine = null
            } else {
                engine = existingEngine
                status = "primary TTS owner is not healthy"
                return false
            }
        }

        val registered = holder.registerOwner(OWNER_ID, null)
        if (!registered) {
            status = "primary TTS owner is unavailable"
            return false
        }

        status = "initializing"
        ai.friday.assistant.tts.ProcessTtsHolder.gate.markInitializing()

        val initListener = TextToSpeech.OnInitListener { initStatus ->
            if (initStatus != TextToSpeech.SUCCESS) {
                status = "init failed: engine status $initStatus"
                val report = ai.friday.assistant.failure.FailureReport(
                    subsystem = "TTS",
                    operation = "init",
                    severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                    category = ai.friday.assistant.failure.FailureCategory.TTS,
                    message = "TTS engine failed to initialize",
                    source = "FridayTts",
                    cause = "engine status $initStatus",
                    dependency = "android-system-tts",
                    recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY_WITH_BACKOFF
                )
                ai.friday.assistant.tts.ProcessTtsHolder.gate.markFailed(IllegalStateException("TTS init failed: status $initStatus"))
                onFailure(report)
                return@OnInitListener
            }
            val result = engine?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                status = "init failed: language unavailable"
                val report = ai.friday.assistant.failure.FailureReport(
                    subsystem = "TTS",
                    operation = "init",
                    severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                    category = ai.friday.assistant.failure.FailureCategory.TTS,
                    message = "TTS language unavailable",
                    source = "FridayTts",
                    cause = "language unavailable (en-US)",
                    dependency = "en-US",
                    recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.USER_ACTION_REQUIRED
                )
                ai.friday.assistant.tts.ProcessTtsHolder.gate.markFailed(IllegalStateException("TTS language unavailable"))
                onFailure(report)
                return@OnInitListener
            }
            selectBestVoice()
            ai.friday.assistant.tts.ProcessTtsHolder.gate.markReady()
        }

        // Use Android's configured default engine. Forcing a specific vendor
        // package made Friday fail even when another working system TTS engine
        // was installed on the phone.
        val systemEngine = TextToSpeech(appContext, initListener)
        engine = systemEngine
        ai.friday.assistant.tts.ProcessTtsHolder.setEngine(OWNER_ID, systemEngine)
        attachProgressListener()
        return true
    }

    private fun attachProgressListener() {
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Pre-synthesis (cache WAV) starts too, but must not flip the
                // status to "speaking" — only live speech does.
                if (!isPreloadId(utteranceId) && utteranceId != null && utteranceId == activeSpeechUtteranceId) status = "speaking"
            }
            override fun onDone(utteranceId: String?) {
                val callback = utteranceId?.let { pendingPreloads.remove(it) }
                if (callback != null) {
                    // A pre-synthesized cache WAV finished — hand the file back.
                    callback(fileForId(utteranceId)?.takeIf { it.exists() })
                } else {
                    if (utteranceId != null && utteranceId == activeSpeechUtteranceId) {
                        activeSpeechUtteranceId = null
                        activeSpeechIsFallback = false
                        lastSpeechText = null
                        status = "ready (${engine?.defaultVoice?.name ?: "voice unknown"})"
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val callback = utteranceId?.let { pendingPreloads.remove(it) }
                if (callback != null) {
                    callback(null)
                    return
                }
                val recovery = dispatchTtsErrorFallback(
                    utteranceId = utteranceId,
                    activeUtteranceId = activeSpeechUtteranceId,
                    activeIsFallback = activeSpeechIsFallback,
                    text = lastSpeechText,
                    successResult = TextToSpeech.SUCCESS
                ) { plainText, fallbackId ->
                    activeSpeechUtteranceId = fallbackId
                    activeSpeechIsFallback = true
                    val result = engine?.speak(plainText, TextToSpeech.QUEUE_FLUSH, null, fallbackId) ?: TextToSpeech.ERROR
                    if (result != TextToSpeech.SUCCESS && activeSpeechUtteranceId == fallbackId) {
                        activeSpeechUtteranceId = null
                        activeSpeechIsFallback = false
                    }
                    result
                }
                when (recovery) {
                    TtsErrorRecovery.RETRY_PLAIN_TEXT -> {
                        status = "SSML speech failed; retrying plain text"
                        onFailure(createTtsSpeechFailureReport(
                            "Android system TTS onError for SSML utterance; plain-text fallback was accepted.",
                            fallbackSucceeded = true
                        ))
                    }
                    TtsErrorRecovery.FALLBACK_FAILED -> {
                        lastSpeechText = null
                        status = "speech failed: Android system TTS plain-text fallback failed"
                        onFailure(createTtsSpeechFailureReport(
                            "Android system TTS plain-text fallback failed after SSML failure.",
                            fallbackSucceeded = false
                        ))
                    }
                    TtsErrorRecovery.UNRELATED -> Unit // stale or unrelated callback; never interrupt the active utterance
                }
            }
        })
    }

    private fun selectBestVoice() {
        val eng = engine ?: return
        val voices = try {
            eng.voices
        } catch (e: Exception) {
            null
        }

        if (voices.isNullOrEmpty()) {
            status = "ready (default voice, no voice list available)"
            return
        }

        // Prefer: English locale, highest declared quality, and not
        // flagged as a "legacy"/low-footprint voice. Network-required
        // voices are allowed — this device has wifi, and "best possible"
        // means picking quality over guaranteed offline availability.
        val best = voices
            .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired.let { req -> req && false } }
            .filter { !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .maxByOrNull { it.quality }

        if (best != null) {
            val setResult = eng.setVoice(best)
            status = if (setResult == TextToSpeech.SUCCESS) {
                Log.i(TAG, "Selected voice: ${best.name}, quality=${best.quality}, network=${best.isNetworkConnectionRequired}")
                "ready (${best.name}, quality ${qualityLabel(best.quality)})"
            } else {
                "ready (voice select failed, using default)"
            }
        } else {
            status = "ready (no better voice found, using default)"
        }
    }

    private fun qualityLabel(q: Int): String = when {
        q >= Voice.QUALITY_VERY_HIGH -> "very high"
        q >= Voice.QUALITY_HIGH -> "high"
        q >= Voice.QUALITY_NORMAL -> "normal"
        else -> "low"
    }

    /**
     * Wraps plain text in SSML: a real pause after sentence-ending
     * punctuation, a shorter pause after commas, so multi-sentence replies
     * don't run together the way raw TTS output does by default.
     */
    private fun toSsml(text: String): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val paced = escaped
            .replace(Regex("([.!?])(\\s+)"), "$1<break time=\"350ms\"/>$2")
            .replace(Regex(",(\\s+)"), ",<break time=\"150ms\"/>$1")
        return "<speak>$paced</speak>"
    }

    fun speak(text: String) {
        val slot = ai.friday.assistant.tts.ProcessTtsHolder.gate.slot { engine }
        if (!slot.isReady || slot.value == null) {
            status = "speak called before engine ready"
            onFailure(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "TTS",
                    operation = "speak",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.TTS,
                    message = "TTS speak called before engine ready",
                    source = "FridayTts",
                    recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.REINITIALIZE
                )
            )
            return
        }
        val eng = slot.value
        val utteranceId = "friday-utterance-${UUID.randomUUID()}"
        lastSpeechText = text
        activeSpeechUtteranceId = utteranceId
        activeSpeechIsFallback = false
        val ssml = toSsml(text)
        val result = eng.speak(ssml, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result != TextToSpeech.SUCCESS && activeSpeechUtteranceId == utteranceId && !activeSpeechIsFallback) {
            // Immediate SSML rejection uses the same one-shot fallback as an
            // asynchronous onError callback.
            val fallbackId = "$utteranceId-plain"
            activeSpeechUtteranceId = fallbackId
            activeSpeechIsFallback = true
            val retry = eng.speak(text, TextToSpeech.QUEUE_FLUSH, null, fallbackId)
            if (retry != TextToSpeech.SUCCESS) {
                if (activeSpeechUtteranceId == fallbackId) {
                    activeSpeechUtteranceId = null
                    activeSpeechIsFallback = false
                    lastSpeechText = null
                }
                status = "speech failed: SSML and plain-text requests were rejected ($result, $retry)"
                onFailure(createTtsSpeechFailureReport(
                    "Android TextToSpeech rejected SSML ($result) and plain-text fallback ($retry).",
                    fallbackSucceeded = false
                ))
            } else {
                onFailure(createTtsSpeechFailureReport(
                    "Android TextToSpeech rejected SSML ($result); plain-text fallback was accepted.",
                    fallbackSucceeded = true
                ))
            }
        }
    }

    fun interrupt() {
        activeSpeechUtteranceId = null
        activeSpeechIsFallback = false
        lastSpeechText = null
        engine?.stop()
    }

    /**
     * Pre-synthesize a phrase to a cache WAV (latency layer preload). The
     * result is reported on [onResult] when synthesis finishes — immediately
     * when the file is already cached, or null when the engine is unavailable
     * or synthesis fails. Safe to call on the engine thread; TextToSpeech
     * serializes synthesis internally, so a burst of preload calls queued here
     * render one at a time without racing the live `speak()` path.
     *
     * `synthesizeToFile` reports completion through the single global
     * [UtteranceProgressListener], so the pending callback is registered under
     * the utterance id and the listener routes the completion back to it.
     */
    fun synthesizeToCacheFile(text: String, onResult: (File?) -> Unit) {
        val slot = ai.friday.assistant.tts.ProcessTtsHolder.gate.slot { engine }
        if (!slot.isReady || slot.value == null) {
            onResult(null)
            return
        }
        val eng = slot.value
        val dir = File(appContext.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, cacheNameFor(text))
        if (file.exists()) { onResult(file); return }

        val id = preloadIdFor(text)
        pendingPreloads[id] = onResult
        val result = eng.synthesizeToFile(text, Bundle(), file, id)
        if (result != TextToSpeech.SUCCESS) {
            pendingPreloads.remove(id)?.invoke(null)
        }
    }

    /** Stable cache file name for a phrase: length + hash avoids collisions. */
    private fun cacheNameFor(text: String): String = "${text.length}_${text.hashCode().toUInt()}.wav"

    private fun preloadIdFor(text: String): String =
        "$PRELOAD_ID_PREFIX${cacheNameFor(text).removeSuffix(".wav")}"

    private fun isPreloadId(utteranceId: String?): Boolean =
        utteranceId?.startsWith(PRELOAD_ID_PREFIX) == true

    private fun fileForId(id: String): File? {
        if (!isPreloadId(id)) return null
        val name = id.removePrefix(PRELOAD_ID_PREFIX) + ".wav"
        return File(appContext.cacheDir, "$CACHE_DIR_NAME/$name")
    }

    private companion object {
        const val OWNER_ID = "ai.friday.assistant.FridayTts"
        const val CACHE_DIR_NAME = "friday_tts_cache"
        const val PRELOAD_ID_PREFIX = "friday-preload-"
    }

    fun stop() {
        activeSpeechUtteranceId = null
        activeSpeechIsFallback = false
        lastSpeechText = null
        val holder = ai.friday.assistant.tts.ProcessTtsHolder
        if (holder.getPrimaryOwnerId() == OWNER_ID) {
            runCatching { engine?.stop() }
            runCatching { engine?.shutdown() }
            holder.setEngine(OWNER_ID, null)
            holder.gate.markNotStarted()
        }
        // A secondary client must never shut down the process owner's engine.
        engine = null
        status = "stopped"
    }
}
