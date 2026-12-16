package ai.friday.assistant.voice

import ai.friday.assistant.VoiceListenTrace
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Injectable platform seam for speech recognition. Partial hypotheses are
 * ephemeral UI feedback; only the final result is returned to Friday's turn
 * pipeline. The platform adapter owns Android SpeechRecognizer lifecycle.
 */
interface SpeechRecognizerPort {
    val requiresExclusiveMicrophone: Boolean get() = true
    fun isRecognitionAvailable(): Boolean

    /** Optional local-only availability explanation for the UI. */
    fun availabilityMessage(): String? = null
    fun lastFailureMessage(): String? = null
    fun lastFallbackWarningMessage(): String? = null

    /** Begin one locale-specific session. A new call replaces the prior session. */
    fun recognize(
        locale: Locale,
        onPartial: (String?) -> Unit,
        onResult: (String?) -> Unit
    )

    fun cancel()
}

private fun platformSpeechErrorName(code: Int): String = when (code) {
    1 -> "ERROR_NETWORK_TIMEOUT"
    2 -> "ERROR_NETWORK"
    3 -> "ERROR_AUDIO"
    4 -> "ERROR_SERVER"
    5 -> "ERROR_CLIENT"
    6 -> "ERROR_SPEECH_TIMEOUT"
    7 -> "ERROR_NO_MATCH"
    8 -> "ERROR_RECOGNIZER_BUSY"
    9 -> "ERROR_INSUFFICIENT_PERMISSIONS"
    10 -> "ERROR_TOO_MANY_REQUESTS"
    11 -> "ERROR_SERVER_DISCONNECTED"
    12 -> "ERROR_LANGUAGE_NOT_SUPPORTED"
    13 -> "ERROR_LANGUAGE_UNAVAILABLE"
    14 -> "ERROR_CANNOT_CHECK_SUPPORT"
    else -> "UNKNOWN_SPEECH_RECOGNIZER_ERROR"
}

/** Production adapter over Android's platform SpeechRecognizer API. */
class PlatformSpeechRecognizerPort(
    private val context: android.content.Context,
    private val onFailure: (ai.friday.assistant.failure.FailureReport) -> Unit = {}
) : SpeechRecognizerPort {

    @Volatile private var activeRecognizer: android.speech.SpeechRecognizer? = null
    @Volatile private var lastFailure: String? = null
    private val timeoutHandler = android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var timeoutRunnable: Runnable? = null

    override fun lastFailureMessage(): String? = lastFailure

    override fun isRecognitionAvailable(): Boolean = availabilityMessage() == null

    override fun availabilityMessage(): String? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
            return "On-device speech recognition requires Android 12 or later. Friday will not use network recognition."
        }
        return if (android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            null
        } else {
            "No on-device speech recognition service is available. Network recognition is disabled for Friday."
        }.also { lastFailure = it }
    }

    override fun recognize(
        locale: Locale,
        onPartial: (String?) -> Unit,
        onResult: (String?) -> Unit
    ) {
        cancel()
        lastFailure = null
        val unavailable = availabilityMessage()
        if (unavailable != null) {
            VoiceListenTrace.fail("platform_recognizer_unavailable", unavailable)
            lastFailure = unavailable
            onFailure(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM",
                    operation = "create_local_recognizer",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.VOICE_INPUT,
                    message = unavailable,
                    source = "PlatformSpeechRecognizerPort",
                    dependency = locale.toLanguageTag(),
                    recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.USER_ACTION_REQUIRED
                )
            )
            onPartial(null)
            onResult(null)
            return
        }
        val sr = try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                throw IllegalStateException(
                    "On-device speech recognition requires Android 12 or later."
                )
            }
        } catch (failure: Throwable) {
            VoiceListenTrace.fail("platform_recognizer_create_failed", failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
            lastFailure = "Android could not create an on-device speech recognizer: " + (failure.message ?: failure::class.java.simpleName)
            onFailure(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM",
                    operation = "create_recognizer",
                    severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                    category = ai.friday.assistant.failure.FailureCategory.VOICE_INPUT,
                    message = "Android could not create a speech recognizer",
                    source = "PlatformSpeechRecognizerPort",
                    cause = failure.message,
                    dependency = locale.toLanguageTag(),
                    recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                )
            )
            onPartial(null)
            onResult(null)
            return
        }
        activeRecognizer = sr
        var delivered = false

        val listener = object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                VoiceListenTrace.eventOnce("platform.ready_for_speech", "Android SpeechRecognizer is ready")
                // Snapshot FridayMic and Android's active recording clients at the same instant.
                // This proves whether Friday's AudioRecord overlaps the platform recognizer.
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_ready_for_speech")
            }
            override fun onBeginningOfSpeech() {
                VoiceListenTrace.eventOnce("platform.beginning_of_speech", "Android platform recognizer detected speech")
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_beginning_of_speech")
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {
                VoiceListenTrace.event("platform.audio_buffer_callback", "bufferPresent=${buffer != null}; bytes=${buffer?.size ?: 0}")
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_audio_buffer_callback")
            }
            override fun onEndOfSpeech() {
                VoiceListenTrace.event("platform.end_of_speech", "Android recognizer ended speech input")
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_end_of_speech")
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {
                if (delivered || activeRecognizer !== sr) return
                val matches = partialResults
                    ?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                onPartial(matches.firstOrNull { it.isNotBlank() })
            }

            override fun onResults(results: android.os.Bundle?) {
                if (delivered || activeRecognizer !== sr) return
                delivered = true
                val matches = results
                    ?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val text = matches.firstOrNull { it.isNotBlank() }
                VoiceListenTrace.event("platform.results", "matchCount=${matches.size}; transcriptPresent=${!text.isNullOrBlank()}; characters=${text?.length ?: 0}")
                lastFailure = if (text.isNullOrBlank()) "On-device recognizer completed without a transcript for " + locale.toLanguageTag() else null
                onPartial(null)
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_results")
                finish(sr)
                onResult(text)
            }

            override fun onError(error: Int) {
                if (delivered || activeRecognizer !== sr) return
                delivered = true
                VoiceListenTrace.fail("platform_error", "code=$error; name=${platformSpeechErrorName(error)}; locale=${locale.toLanguageTag()}")
                lastFailure = "On-device speech recognition failed for " + locale.toLanguageTag() + ": SpeechRecognizer.ERROR_" + error
                onFailure(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "STT_PLATFORM",
                        operation = "recognize",
                        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                        category = ai.friday.assistant.failure.FailureCategory.LANGUAGE,
                        message = "Platform recognizer error",
                        source = "PlatformSpeechRecognizerPort",
                        cause = "SpeechRecognizer.ERROR_$error",
                        dependency = locale.toLanguageTag(),
                        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
                onPartial(null)
                ai.friday.assistant.FridayMic.recordListenTraceSnapshot(context, "platform_error")
                finish(sr)
                onResult(null)
            }

            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        }
        sr.setRecognitionListener(listener)

        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
            putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        val timeout = Runnable {
            if (delivered || activeRecognizer !== sr) return@Runnable
            delivered = true
            VoiceListenTrace.fail("platform_timeout_30s", "Android on-device SpeechRecognizer timeout after 30000ms for ${locale.toLanguageTag()}")
            lastFailure = "On-device speech recognition timed out after 30 seconds for " + locale.toLanguageTag() + "."
            onFailure(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM", operation = "recognize_timeout",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.STT,
                    message = "On-device speech recognition timed out",
                    source = "PlatformSpeechRecognizerPort", cause = lastFailure,
                    dependency = locale.toLanguageTag(),
                    recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                )
            )
            onPartial(null)
            finish(sr)
            onResult(null)
        }
        timeoutRunnable = timeout
        timeoutHandler.postDelayed(timeout, 30_000L)

        VoiceListenTrace.event("platform.start_listening", "intent=ACTION_RECOGNIZE_SPEECH; offline=true; locale=${locale.toLanguageTag()}; timeoutMs=30000")
        runCatching { sr.startListening(intent) }
            .onFailure { t ->
                VoiceListenTrace.fail("platform_start_failed", t.javaClass.simpleName + ": " + (t.message ?: "no message"))
                if (delivered || activeRecognizer !== sr) return@onFailure
                delivered = true
                lastFailure = "On-device speech recognition could not start: " + (t.message ?: t::class.java.simpleName)
                onFailure(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "STT_PLATFORM",
                        operation = "recognize",
                        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                        category = ai.friday.assistant.failure.FailureCategory.VOICE_INPUT,
                        message = "Platform recognition failed to start",
                        source = "PlatformSpeechRecognizerPort",
                        cause = t.message,
                        recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.USER_ACTION_REQUIRED
                    )
                )
                onPartial(null)
                finish(sr)
                onResult(null)
            }
    }

    override fun cancel() {
        timeoutRunnable?.let(timeoutHandler::removeCallbacks)
        timeoutRunnable = null
        val sr = activeRecognizer ?: return
        activeRecognizer = null
        runCatching { sr.cancel() }
        runCatching { sr.destroy() }
    }

    private fun finish(sr: android.speech.SpeechRecognizer) {
        if (activeRecognizer !== sr) return
        timeoutRunnable?.let(timeoutHandler::removeCallbacks)
        timeoutRunnable = null
        activeRecognizer = null
        runCatching { sr.stopListening() }
        runCatching { sr.destroy() }
    }
}

/**
 * Friday's single STT entry point. Session generations reject late callbacks
 * from a cancelled/replaced recognizer so stale speech cannot enter a later turn.
 */
class FridaySpeechRecognizer(
    private val port: SpeechRecognizerPort,
    private val onStatusChanged: (String) -> Unit = {},
    private val lifecycleRecorder: VoiceTurnLifecycleRecorder? = null,
    private val onTurnIdCreated: (String) -> Unit = {}
) {
    @Volatile var status: String = "not started"
        private set

    private val generation = AtomicLong(0)
    @Volatile private var clearPartial: (() -> Unit)? = null
    @Volatile private var activeLifecycleTurnId: String? = null
    @Volatile var failureMessage: String? = null
        private set
    @Volatile var fallbackWarningMessage: String? = null
        private set

    fun availabilityFailureMessage(): String? = port.availabilityMessage()

    val requiresExclusiveMicrophone: Boolean get() = port.requiresExclusiveMicrophone
    fun isAvailable(): Boolean = port.isRecognitionAvailable()

    fun recognize(
        locale: Locale,
        onPartial: (String?) -> Unit = {},
        onResult: (String?) -> Unit
    ) {
        val previousTurn = activeLifecycleTurnId
        if (previousTurn != null) {
            lifecycleRecorder?.record(previousTurn, VoiceTurnStage.TURN_CANCELLED, "stt")
        }
        val session = generation.incrementAndGet()
        failureMessage = null
        fallbackWarningMessage = null
        val turnId = lifecycleRecorder?.newTurnId()
        activeLifecycleTurnId = turnId
        if (turnId != null) {
            runCatching { onTurnIdCreated(turnId) }
            lifecycleRecorder.record(turnId, VoiceTurnStage.RECOGNIZER_CREATED, "stt", locale.toLanguageTag())
        }
        clearPartial = { onPartial(null) }
        if (!isAvailable()) {
            if (turnId != null) {
                lifecycleRecorder?.record(turnId, VoiceTurnStage.RECOGNIZER_FAILED, "stt", locale.toLanguageTag())
                activeLifecycleTurnId = null
            }
            clearPartial?.invoke()
            clearPartial = null
            failureMessage = port.availabilityMessage() ?: port.lastFailureMessage()
            status = failureMessage ?: "unavailable"
            onStatusChanged(status)
            onResult(null)
            return
        }
        status = "listening"
        onStatusChanged(status)
        if (turnId != null) {
            lifecycleRecorder?.record(turnId, VoiceTurnStage.SPEECH_SESSION_STARTED, "stt", locale.toLanguageTag())
        }
        var completed = false
        port.recognize(
            locale,
            onPartial = { text ->
                if (session == generation.get() && !completed) {
                    val clean = text?.trim().orEmpty()
                    onPartial(clean.ifBlank { null })
                    status = "listening"
                    onStatusChanged(status)
                }
            },
            onResult = { text ->
                if (session == generation.get() && !completed) {
                    completed = true
                    onPartial(null)
                    clearPartial = null
                    val clean = text?.trim().orEmpty()
                    if (turnId != null) {
                        lifecycleRecorder?.record(
                            turnId,
                            if (clean.isNotBlank()) VoiceTurnStage.FINAL_TRANSCRIPT_RECEIVED
                            else VoiceTurnStage.EMPTY_RECOGNITION_RESULT,
                            "stt",
                            locale.toLanguageTag()
                        )
                        activeLifecycleTurnId = null
                    }
                    failureMessage = if (clean.isBlank()) port.lastFailureMessage() ?: "Speech recognition returned no transcript." else null
                    fallbackWarningMessage = port.lastFallbackWarningMessage()
                    status = if (clean.isNotBlank()) "heard: $clean" else "no result: " + failureMessage
                    onStatusChanged(status)
                    onResult(clean.ifBlank { null })
                }
            }
        )
    }

    fun cancel() {
        generation.incrementAndGet()
        clearPartial?.invoke()
        clearPartial = null
        activeLifecycleTurnId?.let { turnId ->
            lifecycleRecorder?.record(turnId, VoiceTurnStage.TURN_CANCELLED, "stt")
        }
        activeLifecycleTurnId = null
        port.cancel()
        status = "idle"
        onStatusChanged(status)
    }
}
