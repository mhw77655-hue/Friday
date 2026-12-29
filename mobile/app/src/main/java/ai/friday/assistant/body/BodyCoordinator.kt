package ai.friday.assistant.body

import android.content.Context
import android.util.Log
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.FridayMic
import ai.friday.assistant.VoiceListenTrace
import ai.friday.assistant.FridayTts
import ai.friday.assistant.SpeechBridge
import ai.friday.assistant.TtsBridge
import ai.friday.assistant.voice.HotwordAvailability
import ai.friday.assistant.voice.HotwordAvailabilityProbe
import ai.friday.assistant.voice.FridaySpeechRecognizer
import ai.friday.assistant.voice.PlatformHotwordSupportPort
import ai.friday.assistant.voice.HybridVoiceSpeechRecognizerPort
import ai.friday.assistant.voice.PlatformSpeechRecognizerPort
import ai.friday.assistant.voice.SimpleSystemSpeechRecognizerPort
import ai.friday.assistant.voice.SelectableSpeechRecognizerPort
import ai.friday.assistant.voice.VoiceInputSettings
import ai.friday.assistant.voice.VoiceTurnLifecycleDiagnostics
import ai.friday.assistant.voice.VoiceTurnStage
import ai.friday.assistant.latency.LatencyLayer
import ai.friday.assistant.companioncore.engine.FridayRuntimeIntegration
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.body.LanguageRouter
import ai.friday.assistant.voice.VoiceOutputPath
import ai.friday.assistant.voice.Pcm16WavWriter
import ai.friday.assistant.model.OrganRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "BodyCoordinator"

internal fun createSystemTtsTestFailureReport(
    cause: String
): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "TTS",
        operation = "speak_test",
        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
        category = ai.friday.assistant.failure.FailureCategory.TTS,
        message = "Android system TTS test could not start",
        source = "BodyCoordinator",
        cause = cause.filterNot(Char::isISOControl).take(240),
        dependency = "android-system-tts",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
    )


/**
 * Android interaction coordinator for microphone capture, platform speech
 * recognition, playback interruption and presence events. Its finite
 * transport lifecycle is an adapter for Android I/O only; it is not Friday's
 * identity, cognition, personality or model of inner life.
 *
 * State events and routed user inputs each have a single consumer. Events remain
 * responsive to interruption while routed commands execute sequentially.
 */
class BodyCoordinator(
    private val context: Context,
    private val modelManager: ModelManager,
    private val languageRouter: LanguageRouter,
    private val companionIntegration: FridayRuntimeIntegration,
    private val failureSurface: ai.friday.assistant.failure.FailureSurface,
    private val recoveryController: ai.friday.assistant.failure.RecoveryController,
    private val scope: CoroutineScope,
    private val phoneDecisionTool: ai.friday.assistant.voice.FridayPhoneDecisionTool? = null
) {

    // Child scopes keep coordinator-owned collectors from leaking into the
    // application scope. Queue consumers use a separate job so shutdown can
    // close and drain their mailboxes after background producers stop.
    private val backgroundJob = SupervisorJob(scope.coroutineContext[Job])
    private val backgroundScope = CoroutineScope(scope.coroutineContext + backgroundJob)
    private val queueJob = SupervisorJob(scope.coroutineContext[Job])
    private val queueScope = CoroutineScope(scope.coroutineContext + queueJob)
    private val shutdownStarted = AtomicBoolean(false)
    private val eventConsumerJob: Job
    private val inputConsumerJob: Job

    // ── State ──
    private val _state = MutableStateFlow(BodyState.IDLE)
    val state: StateFlow<BodyState> = _state.asStateFlow()

    private val _visualState = MutableStateFlow(VisualState(bodyState = BodyState.IDLE))
    val visualState: StateFlow<VisualState> = _visualState.asStateFlow()

    private val _conversationContext = MutableStateFlow(ConversationContext())
    val conversationContext: StateFlow<ConversationContext> = _conversationContext.asStateFlow()

    private val _turnIndex = AtomicLong(0)
    private val _sessionStartMs = System.currentTimeMillis()

    // ── Event bus ──
    private val eventQueue = SerializedMailbox<BodyEvent>(capacity = 512) { event, cause ->
        reportQueueFailure("event", event::class.simpleName ?: "unknown", cause)
        if (event is BodyEvent.UserInput && event.text.isNotBlank()) {
            runCatching {
                LatencyLayer.ackOnly(event.text, "I couldn't accept that request because the input queue is full. Please try again.")
            }
        }
    }
    private val inputQueue = SerializedMailbox<String>(capacity = 128) { text, cause ->
        reportQueueFailure("input", text.take(80), cause)
        runCatching {
            LatencyLayer.ackOnly(text, "I couldn't process that request because Friday's input queue is full. Please try again.")
        }
    }
    private val _events = MutableSharedFlow<BodyEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BodyEvent> = _events.asSharedFlow()

    // ── Subsystem references ──
    private var micJob: Job? = null
    private var speechRecognizer: FridaySpeechRecognizer? = null
    private var tts: FridayTts? = null
    private val voiceTurnLifecycleRecorder = VoiceTurnLifecycleDiagnostics.recorder
    private val voiceTurnStateLock = Any()
    private var activeVoiceTurnId: String? = null
    private var voiceTurnReplyDelivered = false
    private var voiceTurnTtsActive = false
    private var ttsRetryCount = 0
    private var modelRetryCount = 0
    private val phoneActionPlanner by lazy {
        ai.friday.assistant.voice.PhoneActionPlanner(modelManager)
    }
    private val phoneCommandOrchestrator by lazy {
        ai.friday.assistant.voice.PhoneCommandOrchestrator(
            decisionTool = {
                // Friday's local policy remains available without a Jev credential.
                // The optional remote judge is consulted only when configured.
                phoneDecisionTool ?: ai.friday.assistant.voice.FridayPhoneDecisionTool { utterance, description, risk ->
                    val key = ai.friday.assistant.voice.JevApiKeyStore(context).read()
                    if (key == null) null else {
                        ai.friday.assistant.voice.JevDecisionClient(
                            ai.friday.assistant.voice.JevApiKeyProvider { key }
                        ).judgePhoneAction(utterance, description, risk)
                    }
                }
            },
            remoteConfigured = { ai.friday.assistant.voice.JevApiKeyStore(context).read() != null },
            execute = { command ->
                when (command) {
                    ai.friday.assistant.voice.PhoneControlCommand.TabletStatus,
                    ai.friday.assistant.voice.PhoneControlCommand.TabletCancel,
                    is ai.friday.assistant.voice.PhoneControlCommand.TabletOpenApp,
                    is ai.friday.assistant.voice.PhoneControlCommand.TabletTapText,
                    is ai.friday.assistant.voice.PhoneControlCommand.TabletTypeText,
                    is ai.friday.assistant.voice.PhoneControlCommand.TabletScroll,
                    is ai.friday.assistant.voice.PhoneControlCommand.TabletSwipe,
                    ai.friday.assistant.voice.PhoneControlCommand.TabletBack ->
                        executeRemoteTabletVoiceCommand(command)
                    else -> withContext(Dispatchers.Main.immediate) {
                        ai.friday.assistant.voice.PhoneCommandInterpreter.dispatch(command)
                    }
                }
            }
        )
    }

    /** Result of the always-on-hotword availability probe (AC1); drives the
     *  wake strategy. [HotwordAvailability.UNKNOWN]/[UNSUPPORTED] → the manual
     *  tap-to-trigger STT path is used. */
    @Volatile var hotwordAvailability: HotwordAvailability = HotwordAvailability.UNKNOWN
        private set

    /** Get the vocabulary store for pronunciation hints. */
    val vocabularyStore: VocabularyStore
        get() = _vocabularyStore

    // Vocabulary store is internal to the body; STT failures surface through
    // the shared nervous-system failure surface.
    private val _vocabularyStore = VocabularyStore(context, backgroundScope,
        onFailure = { r -> failureSurface.report(r) })

    // ── Model lifecycle ──
    private val reasoningLastUsedAtMs = AtomicLong(0)
    private val isReasoningWarm = AtomicBoolean(false)
    private val warmupExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "friday-model-warmup").apply { isDaemon = true }
    }

    // ── Presence ──
    private var presenceMonitor: PresenceMonitor? = null

    // ── Current utterance buffer for interruption ──
    private var currentUtteranceAudio: ShortArray? = null

    init {
        VoiceTurnLifecycleDiagnostics.initialize(context)
        // One consumer per queue preserves event and command ordering. Platform
        // callbacks never suspend, and queued inputs are not discarded under load.
        eventConsumerJob = queueScope.launch { eventLoop() }
        inputConsumerJob = queueScope.launch { inputLoop() }
        observeFridayReplies()

        // Initialize subsystems
        initializeSubsystems()
    }

    /**
     * Reflect replies from Friday's one turn pipeline into the body activity
     * state. The body never starts a second model request or post-processes
     * reply content.
     */
    private fun observeFridayReplies() {
        backgroundScope.launch {
            var observedAssistantTurns = LatencyLayer.turns.value.count { it.fromFriday }
            LatencyLayer.turns.collect { turns ->
                val assistantTurns = turns.filter { it.fromFriday }
                if (assistantTurns.size < observedAssistantTurns) {
                    observedAssistantTurns = assistantTurns.size
                }
                if (assistantTurns.size > observedAssistantTurns) {
                    assistantTurns.drop(observedAssistantTurns).forEach { turn ->
                        if (turn.text.isNotBlank()) {
                            recordVoiceTurnReplyDelivered(turn.voiceTurnId, turn.cognitionCompleted)
                            _conversationContext.value = _conversationContext.value.copy(
                                recentFridayTexts = (_conversationContext.value.recentFridayTexts + turn.text).takeLast(10)
                            )
                            emitEvent(BodyEvent.ResponseGenerated(turn.text))
                            emitEvent(BodyEvent.ResponseChunk(turn.text, isFinal = true))
                        }
                    }
                    observedAssistantTurns = assistantTurns.size
                }
            }
        }
    }

    /** Attach voice output state to the body activity machine and content-free turn evidence. */
    fun attachVoiceOutput(output: VoiceOutputPath) {
        backgroundScope.launch {
            var wasSpeaking = false
            var speakingTurnId: String? = null
            output.isSpeaking.collect { speaking ->
                if (speaking && !wasSpeaking) {
                    val turnId = synchronized(voiceTurnStateLock) {
                        activeVoiceTurnId.also { current ->
                            if (current != null) {
                                voiceTurnLifecycleRecorder.record(current, VoiceTurnStage.TTS_STARTED, "voice-output")
                                voiceTurnTtsActive = true
                            }
                        }
                    }
                    speakingTurnId = turnId
                } else if (!speaking && wasSpeaking) {
                    val completedTurnId = speakingTurnId
                    if (completedTurnId != null) {
                        synchronized(voiceTurnStateLock) {
                            if (activeVoiceTurnId == completedTurnId && voiceTurnTtsActive) {
                                voiceTurnLifecycleRecorder.record(
                                    completedTurnId,
                                    VoiceTurnStage.TTS_COMPLETED,
                                    "voice-output"
                                )
                                voiceTurnTtsActive = false
                                // Reply delivery may be observed on a separate collector after
                                // a very short TTS completes. Retain the turn until both sides
                                // have been recorded.
                                if (voiceTurnReplyDelivered) clearVoiceTurnTracking(completedTurnId)
                            }
                        }
                    }
                    speakingTurnId = null
                }
                wasSpeaking = speaking
                if (!speaking && _state.value == BodyState.SPEAKING) emitEvent(BodyEvent.TtsEnd)
            }
        }
    }

    private fun recordVoiceTurnReplyDelivered(
        voiceTurnId: String?,
        cognitionCompleted: Boolean
    ) = synchronized(voiceTurnStateLock) {
        val turnId = voiceTurnId ?: return@synchronized
        val alreadyDelivered = voiceTurnLifecycleRecorder.snapshot(turnId)
            .any { it.stage == VoiceTurnStage.REPLY_DELIVERED }
        if (alreadyDelivered) return@synchronized
        if (cognitionCompleted) {
            voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.COGNITION_COMPLETED, "cognition")
        }
        voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.REPLY_DELIVERED, "turn-path")
        if (activeVoiceTurnId == turnId) {
            voiceTurnReplyDelivered = true
            if (!voiceTurnTtsActive && _state.value == BodyState.IDLE) {
                clearVoiceTurnTracking(turnId)
            }
        }
    }

    private fun currentVoiceTurnId(): String? = synchronized(voiceTurnStateLock) {
        activeVoiceTurnId
    }

    private fun clearVoiceTurnTracking(turnId: String?) = synchronized(voiceTurnStateLock) {
        if (turnId == null || activeVoiceTurnId != turnId) return@synchronized
        activeVoiceTurnId = null
        voiceTurnReplyDelivered = false
        voiceTurnTtsActive = false
    }

    /** Initialize all voice subsystems and wire them. */
    private fun initializeSubsystems() {
        // Always-on wake-word / SoundTrigger availability probe (AC1). The probe
        // reports the device's REAL support (never assumed); the result drives
        // the wake strategy below. UNKNOWN/UNSUPPORTED collapses to manual
        // tap-to-trigger STT so the phone always has a voice-input path.
        hotwordAvailability = HotwordAvailabilityProbe.queryAndLog(PlatformHotwordSupportPort(context))
        Log.i(TAG, "Hotword availability: $hotwordAvailability")

        // Android system speech is the default. The old local stack is retained
        // and selected only when the owner enables Advanced local voice.
        val simplePort = SimpleSystemSpeechRecognizerPort(
            context = context,
            onErrorReported = { code, description ->
                val message = "Speech recognition error $code: $description"
                SpeechBridge.recordFailure(context, message)
                SpeechBridge.updateStatus(message)
                failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "STT_PLATFORM",
                        operation = "recognize",
                        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                        category = ai.friday.assistant.failure.FailureCategory.STT,
                        message = message,
                        source = "SimpleSystemSpeechRecognizerPort",
                        cause = "SpeechRecognizer.ERROR_$code",
                        dependency = languageRouter.currentLanguage.value.code,
                        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
            },
            onListeningStatus = { status -> SpeechBridge.updateStatus(status) },
            onLevelChanged = { level -> SpeechBridge.updateInputLevel(level) },
            onAttemptTimeline = { timeline -> SpeechBridge.updateListenTimeline(timeline) },
            onFallbackRequested = { locale, result ->
                if (!SpeechBridge.launchSystemSpeechDialog(locale, result)) result(null)
            }
        )
        val advancedPort = HybridVoiceSpeechRecognizerPort(
            context = context,
            scope = backgroundScope,
            hostProvider = { runCatching { FridayEngine.getVoiceOrganismHost() }.getOrNull() },
            platformFallback = PlatformSpeechRecognizerPort(context) { r -> failureSurface.report(r) },
            recognitionRouter = { localeTag, wavPath ->
                val nervous = runCatching { FridayEngine.getGlobalNervousSystem() }.getOrNull()
                if (nervous == null) {
                    ai.friday.assistant.voice.VoiceOrganismHost.SpeechRecognitionResult(
                        text = null,
                        provider = "resident-fallback",
                        error = "Friday nervous system is not initialized"
                    )
                } else {
                    val admission = nervous.admissionView(
                        organRole = "voice",
                        tier = ai.friday.assistant.model.ModelTier.VOICE,
                        essential = true
                    )
                    if (admission != ai.friday.assistant.model.AdmissionDecision.ALLOW) {
                        ai.friday.assistant.voice.VoiceOrganismHost.SpeechRecognitionResult(
                            text = null,
                            provider = "resident-fallback",
                            error = "VOICE-tier admission degraded to resident speech recognition"
                        )
                    } else {
                        val routed = nervous.route(
                            capability = "speech_recognition",
                            inputs = mapOf(
                                "action" to "recognize",
                                "localeTag" to localeTag,
                                "wavPath" to wavPath
                            )
                        )
                        val data = routed.result?.data as? Map<*, *>
                        val transcript = data?.get("text") as? String
                        val provider = data?.get("provider") as? String ?: "nervous-system"
                        val trace = (data?.get("trace") as? List<*>)?.filterIsInstance<String>().orEmpty()
                        ai.friday.assistant.voice.VoiceOrganismHost.SpeechRecognitionResult(
                            text = transcript,
                            provider = provider,
                            error = if (transcript.isNullOrBlank()) {
                                routed.lastError
                                ?: (data?.get("error") as? String)?.takeIf { it.isNotBlank() }
                                ?: "Nervous-system speech recognition did not return text"
                            } else null,
                            trace = trace
                        )
                    }
                }
            }
        )
        val recognizerPort = SelectableSpeechRecognizerPort(
            isAdvancedEnabled = { VoiceInputSettings.isAdvancedLocalEnabled(context) },
            simple = simplePort,
            advanced = advancedPort
        )
        speechRecognizer = FridaySpeechRecognizer(
            recognizerPort,
            onStatusChanged = { s -> SpeechBridge.updateStatus(s) },
            lifecycleRecorder = voiceTurnLifecycleRecorder,
            onTurnIdCreated = { turnId ->
                synchronized(voiceTurnStateLock) {
                    activeVoiceTurnId?.let { previousTurnId ->
                        if (voiceTurnTtsActive) {
                            voiceTurnLifecycleRecorder.record(previousTurnId, VoiceTurnStage.TTS_INTERRUPTED, "voice-output")
                        } else if (!voiceTurnReplyDelivered) {
                            voiceTurnLifecycleRecorder.record(previousTurnId, VoiceTurnStage.TURN_CANCELLED, "turn-path")
                        }
                        clearVoiceTurnTracking(previousTurnId)
                    }
                    activeVoiceTurnId = turnId
                    voiceTurnReplyDelivered = false
                    voiceTurnTtsActive = false
                }
            }
        )
        val sttAvailable = speechRecognizer?.isAvailable() ?: false
        SpeechBridge.updateStatus(if (sttAvailable) "ready; waiting for an explicit listening request" else "unavailable")
        Log.i(TAG, "Platform STT: ${if (sttAvailable) "available" else "UNAVAILABLE"}")
        if (!sttAvailable) {
            // Honest degradation: the local habitat and its on-device fallback are both unavailable.
            SpeechBridge.recordFailure(context, speechRecognizer?.failureMessage ?: "No local or on-device speech recognizer is available.")
            failureSurface.report(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM",
                    operation = "recognize",
                    severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                    category = ai.friday.assistant.failure.FailureCategory.LANGUAGE,
                    message = "Platform speech recognizer unavailable — voice input degraded",
                    source = "BodyCoordinator",
                    recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
                )
            )
        }

        // TTS (re-enabled, unchanged) — pure android.speech.tts.TextToSpeech
        // with zero native/JNI code. Never implicated in the crash; speech
        // output is safe to enable and does actually fire on a real turn.
        tts = FridayTts(context, onStatusChanged = { status ->
            TtsBridge.updateStatus(status)
            SpeechBridge.updateStatus("Android system TTS · " + status)
        },
            onFailure = { r ->
                SpeechBridge.updateStatus("Android system TTS error · " + (r.cause ?: r.message))
                recoveryController.handle(r)
            })
        // Register before starting: Android may deliver the asynchronous init
        // callback before start() returns.
        recoveryController.register(
            ai.friday.assistant.failure.RecoveryController.RetrySpec(
                subsystem = "TTS",
                operation = "init",
                action = {
                    val current = tts
                    if (current == null) false else {
                        current.stop()
                        current.start()
                    }
                },
                verify = {
                    ai.friday.assistant.tts.ProcessTtsHolder.currentReadiness is
                        ai.friday.assistant.tts.TtsReadinessState.Ready
                },
                verificationTimeoutMs = 10_000,
                verificationPollMs = 100
            )
        )
        val ttsStarted = tts?.start() ?: false
        if (ttsStarted) TtsBridge.attach(tts!!)
        Log.i(TAG, "TTS: ${if (ttsStarted) "started" else "FAILED"}")

        // Start mic capture
        startMic()

        // Presence monitor
        presenceMonitor = PresenceMonitor(context, backgroundScope) { present ->
            emitEvent(BodyEvent.UserPresenceChanged(present))
        }
        presenceMonitor?.start()

        // Warm the model
        warmModel()

        // SpeechRecognizer owns the microphone during LISTENING and performs
        // its own end-of-speech detection. FridayMic is stopped for that lease;
        // running AudioRecord beside SpeechRecognizer causes competing capture
        // and can mute or starve the actual transcript.
        // Emit ready
        emitEvent(BodyEvent.Reset)
    }

    private fun startMic() {
        if (!VoiceInputSettings.isAdvancedLocalEnabled(context)) return
        micJob = backgroundScope.launch(Dispatchers.Default) {
            try {
                FridayMic.start(backgroundScope)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Log.e(TAG, "Mic start failed: ${t.message}")
                failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "MIC",
                        operation = "start",
                        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                        category = ai.friday.assistant.failure.FailureCategory.VOICE_INPUT,
                        message = "Mic capture failed to start — voice input unavailable",
                        source = "BodyCoordinator",
                        cause = t.message,
                        recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.USER_ACTION_REQUIRED
                    )
                )
            }
        }
    }

    /** Main event loop — single-threaded coordination. */
    private suspend fun eventLoop() {
        try {
            eventQueue.consume { event ->
                if (!_events.tryEmit(event)) {
                    reportQueueFailure(
                        "observer",
                        event::class.simpleName ?: "unknown",
                        IllegalStateException("body event observer flow is full")
                    )
                }
                try {
                    handleEvent(event)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    runCatching {
                        failureSurface.report(
                            ai.friday.assistant.failure.FailureReport(
                                subsystem = "BODY_EVENT_LOOP",
                                operation = "handle",
                                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                                category = ai.friday.assistant.failure.FailureCategory.LATENCY,
                                message = "Body event could not be handled; the event was recorded as a failure.",
                                source = "BodyCoordinator",
                                cause = failure.message,
                                recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                            )
                        )
                    }
                }
            }
        } finally {
            // Even a broken reporter must not leave the downstream input queue open.
            inputQueue.close()
        }
    }

    /** Emit an event to the coordinator without silently dropping it. */
    fun emitEvent(event: BodyEvent) {
        eventQueue.enqueue(event)
    }

    /** User commands are processed in arrival order through one route owner. */
    private suspend fun inputLoop() {
        inputQueue.consume { text ->
            try {
                routeInputText(text)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                runCatching { failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "BODY_INPUT_ROUTER",
                        operation = "route",
                        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                        category = ai.friday.assistant.failure.FailureCategory.LATENCY,
                        message = "Friday could not route an input; the failure was recorded.",
                        source = "BodyCoordinator",
                        cause = failure.message,
                        recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                ) }
                runCatching { LatencyLayer.ackOnly(text, "I couldn't complete that request. The failure has been recorded.") }
            }
        }
    }

    private fun reportQueueFailure(queue: String, item: String, cause: Throwable?) {
        runCatching { failureSurface.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = "BODY_${queue.uppercase()}_QUEUE",
                operation = "enqueue",
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.LATENCY,
                message = "A body $queue item was rejected because its bounded queue is full or closed.",
                source = "BodyCoordinator",
                cause = cause?.message,
                recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY,
                metadata = mapOf("item" to item.take(120))
            )
        ) }
    }

    /**
     * Typed conversation input enters the same body-owned routing path as
     * recognized speech. This keeps phone actions, confirmation, and ordinary
     * cognition consistent across input modalities.
     */
    fun submitText(text: String) {
        val normalized = text.trim()
        if (normalized.isNotEmpty()) emitEvent(BodyEvent.UserInput(normalized))
    }

    /**
     * Toggle the Android microphone interaction without exposing the body's
     * transport lifecycle as Friday's identity or inner state.
     *
     * A second tap ends recognition. A tap during output/processing interrupts
     * the current interaction, resets the transport, and begins a fresh capture.
     */
    fun toggleListening() {
        when (_state.value) {
            BodyState.LISTENING, BodyState.WAKE, BodyState.HEARING -> {
                speechRecognizer?.cancel()
                SpeechBridge.clearPartialTranscript()
                emitEvent(BodyEvent.Reset)
            }
            BodyState.SPEAKING, BodyState.RESPONDING, BodyState.THINKING, BodyState.RETRIEVING -> {
                emitEvent(BodyEvent.BargeIn(""))
                emitEvent(BodyEvent.Reset)
                emitEvent(BodyEvent.SpeechStart)
            }
            BodyState.IDLE -> emitEvent(BodyEvent.SpeechStart)
            else -> {
                emitEvent(BodyEvent.Reset)
                emitEvent(BodyEvent.SpeechStart)
            }
        }
    }

    @Volatile private var listenTestActive = false
    private val listenTestOwnsRecognizer = AtomicBoolean(false)

    /** Stop all Friday-owned speech playback before Android acquires the microphone. */
    private fun stopSpeechOutputBeforeListening() {
        runCatching { TtsBridge.stopSpeaking() }
        runCatching { tts?.interrupt() }
        runCatching { FridayEngine.getVoiceOutputPath()?.interrupt() }
        runCatching { FridayEngine.getStreamingTts().interrupt() }
    }

    /** Starts exactly one content-free capture/recognition trace for the owner. */
    fun listenTrace() {
        val locale = when (languageRouter.currentLanguage.value) {
            LanguageRouter.Language.EGYPTIAN_ARABIC -> java.util.Locale("ar", "EG")
            LanguageRouter.Language.ENGLISH -> java.util.Locale.US
        }
        VoiceListenTrace.begin(context, locale.toLanguageTag(), BodyConfig.STT_TIMEOUT_MS)
        VoiceListenTrace.event("recognition.listen_trace_action", "one-shot STT-only attempt; cognition and response generation are not invoked")
        if (_state.value == BodyState.LISTENING || _state.value == BodyState.THINKING || _state.value == BodyState.SPEAKING) {
            VoiceListenTrace.fail("listen_busy", "A conversation is already active; no listen attempt was started.")
            VoiceListenTrace.finish(context, 0, "Conversation already active")
            return
        }
        if (listenTestActive) {
            listenTest()
            return
        }
        val recognizer = speechRecognizer
        if (recognizer == null || !recognizer.isAvailable()) {
            val cause = recognizer?.availabilityFailureMessage() ?: "No local or on-device speech recognizer is available."
            runCaptureOnlyListenTrace(cause)
            return
        }
        listenTest()
    }

    /**
     * Even when STT is unavailable, still prove whether PCM reaches FridayMic.
     * This is diagnostic-only: it captures one utterance, writes a temporary
     * WAV for file validation, deletes it, and never attempts cognition.
     */
    private fun runCaptureOnlyListenTrace(recognizerFailure: String) {
        VoiceListenTrace.event("recognition.unavailable", recognizerFailure)
        VoiceListenTrace.event("platform_fallback.skipped", "The on-device recognizer is unavailable: $recognizerFailure")
        FridayMic.start(backgroundScope)
        FridayMic.recordListenTraceSnapshot(context, "capture_only_start")
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val samples = withTimeoutOrNull(20_000) { FridayMic.completedUtterances.first() }
            if (samples == null) {
                VoiceListenTrace.fail("mic_wait_20s", "No completed utterance within 20000ms while STT was unavailable; ${VoiceListenTrace.captureStats()}")
                VoiceListenTrace.finish(context, 0, recognizerFailure)
                return@launch
            }
            VoiceListenTrace.event("utterance.received_by_stt", "capture-only; samples=${samples.size}; durationMs=${samples.size * 1000L / Pcm16WavWriter.SAMPLE_RATE}")
            val wav = runCatching {
                withContext(Dispatchers.IO) { Pcm16WavWriter.write(context.cacheDir, samples) }
            }.getOrElse {
                VoiceListenTrace.fail("wav_write_failed", it.javaClass.simpleName + ": " + (it.message ?: "no message"))
                VoiceListenTrace.finish(context, 0, recognizerFailure)
                return@launch
            }
            try {
                VoiceListenTrace.event("wav.written", "capture-only; exists=${wav.isFile}; bytes=${wav.length()}; sampleRate=${Pcm16WavWriter.SAMPLE_RATE}; channels=1; pcmSamples=${samples.size}")
                VoiceListenTrace.fail("recognizer_unavailable", recognizerFailure)
            } finally {
                wav.delete()
            }
            VoiceListenTrace.finish(context, 0, recognizerFailure)
        }
    }

    /** One-shot end-to-end voice test: transcript enters cognition and the reply uses the normal TTS path. */
    fun listenTest() {
        val advancedLocalVoice = VoiceInputSettings.isAdvancedLocalEnabled(context)
        if (_state.value == BodyState.LISTENING || _state.value == BodyState.THINKING || _state.value == BodyState.SPEAKING) {
            if (advancedLocalVoice) {
                VoiceListenTrace.fail("listen_busy", "A conversation is already active; no listen attempt was started.")
                VoiceListenTrace.finish(context, 0, "Conversation already active")
            }
            SpeechBridge.updateStatus("Listen test unavailable while a conversation is active")
            return
        }
        val recognizer = speechRecognizer
        if (listenTestActive) {
            if (advancedLocalVoice) VoiceListenTrace.cancel(context, "Owner cancelled the in-progress listen test.")
            listenTestActive = false
            recognizer?.cancel()
            if (advancedLocalVoice) FridayMic.start(backgroundScope)
            SpeechBridge.updateStatus("Listen test cancelled")
            return
        }
        if (recognizer == null || !recognizer.isAvailable()) {
            val cause = recognizer?.availabilityFailureMessage() ?: "No Android speech recognition service is available."
            if (advancedLocalVoice) {
                VoiceListenTrace.fail("recognizer_unavailable", cause)
                VoiceListenTrace.finish(context, 0, cause)
            }
            SpeechBridge.recordFailure(context, cause)
            failureSurface.report(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM", operation = "listen_test",
                    severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                    category = ai.friday.assistant.failure.FailureCategory.STT,
                    message = "Listen test unavailable: " + cause,
                    source = "BodyCoordinator", cause = cause,
                    recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
                )
            )
            return
        }
        listenTestActive = true
        stopSpeechOutputBeforeListening()
        val locale = when (languageRouter.currentLanguage.value) {
            LanguageRouter.Language.EGYPTIAN_ARABIC -> java.util.Locale("ar", "EG")
            LanguageRouter.Language.ENGLISH -> java.util.Locale.US
        }
        if (advancedLocalVoice) {
            VoiceListenTrace.event("recognition.listen_test_started", "requiresExclusiveMicrophone=${recognizer.requiresExclusiveMicrophone}")
            FridayMic.recordListenTraceSnapshot(context, "before_recognizer_handoff")
        }
        if (recognizer.requiresExclusiveMicrophone) FridayMic.stop()
        else if (advancedLocalVoice) FridayMic.start(backgroundScope)
        SpeechBridge.clearPartialTranscript()
        SpeechBridge.updateInputLevel(0f)
        SpeechBridge.updateListenTimeline("Attempt started · waiting for Android speech callbacks")
        listenTestOwnsRecognizer.set(true)
        emitEvent(BodyEvent.WakeDetected(1.0f))
        emitEvent(BodyEvent.SpeechStart)
        SpeechBridge.updateStatus(
            if (advancedLocalVoice) "Listen test active · speak now · " + locale.toLanguageTag()
            else "Connecting to Android speech service · wait for tone + vibration · " + locale.toLanguageTag()
        )
        recognizer.recognize(
            locale = locale,
            onPartial = { partial -> SpeechBridge.updatePartialTranscript(partial) }
        ) { text ->
            listenTestActive = false
            val clean = text?.trim().orEmpty()
            if (advancedLocalVoice) {
                VoiceListenTrace.event("recognition.final_callback", "transcriptPresent=${clean.isNotBlank()}; characters=${clean.length}; recognizerStatus=${recognizer.status}")
            }
            SpeechBridge.clearPartialTranscript()
            if (clean.isNotBlank()) {
                SpeechBridge.recordResult(clean)
                SpeechBridge.clearFailure(context)
                val fallbackWarning = recognizer.fallbackWarningMessage
                if (!fallbackWarning.isNullOrBlank()) {
                    SpeechBridge.recordFallbackWarning(context, fallbackWarning)
                    failureSurface.report(
                        ai.friday.assistant.failure.FailureReport(
                            subsystem = "STT_LOCAL", operation = "listen_test_fallback",
                            severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                            category = ai.friday.assistant.failure.FailureCategory.STT,
                            message = "Local STT failed; Android on-device Listen-test fallback succeeded.",
                            source = "BodyCoordinator", cause = fallbackWarning,
                            dependency = locale.toLanguageTag(),
                            recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                            recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
                        )
                    )
                    SpeechBridge.updateStatus("Listen test passed · system recognizer fallback · " + fallbackWarning)
                } else if (SpeechBridge.status.value.contains("system speech dialog fallback", ignoreCase = true)) {
                    SpeechBridge.updateStatus("Listen test passed · system speech dialog fallback")
                } else {
                    SpeechBridge.updateStatus("Listen test passed · Android SpeechRecognizer · " + locale.toLanguageTag())
                }
                emitEvent(BodyEvent.SttResult(clean, 0.9f, locale.toLanguageTag()))
            } else {
                val cause = recognizer.failureMessage ?: recognizer.status.takeIf { it.isNotBlank() } ?: "Speech recognition returned no transcript."
                SpeechBridge.recordFailure(context, cause)
                emitEvent(BodyEvent.SttResult("", 0f, locale.toLanguageTag()))
                failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "STT_PLATFORM", operation = "listen_test",
                        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                        category = ai.friday.assistant.failure.FailureCategory.STT,
                        message = "Listen test failed: " + cause,
                        source = "BodyCoordinator", cause = cause,
                        dependency = locale.toLanguageTag(),
                        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
            }
            if (advancedLocalVoice) VoiceListenTrace.finish(context, clean.length, recognizer.failureMessage)
            if (advancedLocalVoice) FridayMic.start(backgroundScope)
        }
    }

    /** Direct Android system-TTS check: no cognition, neural model or microphone. */
    fun testSpeechOutput() {
        val engine = tts
        if (engine == null) {
            val cause = "FridayTts is not initialized."
            failureSurface.report(createSystemTtsTestFailureReport(cause))
            SpeechBridge.updateStatus("SYSTEM TTS TEST FAILED: " + cause)
            return
        }
        val currentStatus = engine.status
        if (!currentStatus.startsWith("ready", ignoreCase = true) && currentStatus != "speaking") {
            failureSurface.report(createSystemTtsTestFailureReport(currentStatus))
            SpeechBridge.updateStatus("SYSTEM TTS TEST FAILED: " + currentStatus)
            return
        }
        SpeechBridge.updateStatus("Android system TTS test submitted")
        runCatching { engine.speak("This is Friday's system speech test.") }
            .onFailure { failure ->
                val cause = failure.javaClass.simpleName + ": " + (failure.message ?: "no detail")
                SpeechBridge.updateStatus("ANDROID SYSTEM TTS SPEAK ERROR: " + cause)
                failureSurface.report(createSystemTtsTestFailureReport(cause))
            }
    }

    /** Tag the in-flight turn so failures during it correlate to one TURN-id. */
    private fun beginTurn(text: String) {
        failureSurface.currentTurnId = failureSurface.newTurnId()
    }

    /** Core state transition logic — delegates to the pure table + side effects. */
    private fun handleEvent(event: BodyEvent) {
        val currentState = _state.value
        val newState = BodyStateMachine.next(currentState, event)
        var inputTextToRoute: String? = null

        // All text modalities enter one router. Phone actions are intercepted
        // before the cognitive/chat path; ordinary text enters LatencyLayer.
        when (event) {
            is BodyEvent.SttResult -> {
                if (event.text.isNotBlank() && newState == BodyState.THINKING) {
                    synchronized(voiceTurnStateLock) {
                        activeVoiceTurnId?.let { turnId ->
                            voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.TURN_ACCEPTED, "turn-path", event.language)
                        }
                    }
                    inputTextToRoute = event.text.trim()
                } else if (event.text.isBlank()) {
                    synchronized(voiceTurnStateLock) {
                        clearVoiceTurnTracking(activeVoiceTurnId)
                    }
                }
            }
            is BodyEvent.UserInput -> {
                if (currentState == BodyState.SPEAKING) {
                    emitEvent(BodyEvent.BargeIn(event.text))
                } else if (event.text.isNotBlank()) {
                    if (currentState == BodyState.LISTENING || currentState == BodyState.HEARING ||
                        currentState == BodyState.WAKE
                    ) {
                        speechRecognizer?.cancel()
                        synchronized(voiceTurnStateLock) {
                            clearVoiceTurnTracking(activeVoiceTurnId)
                        }
                    } else {
                        synchronized(voiceTurnStateLock) {
                            activeVoiceTurnId?.let { turnId ->
                                voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.TURN_CANCELLED, "turn-path")
                                clearVoiceTurnTracking(turnId)
                            }
                        }
                    }
                    // Also route while already THINKING: a second typed turn
                    // must not disappear merely because the transport state
                    // did not change.
                    inputTextToRoute = event.text.trim()
                }
            }
            else -> {}
        }

        if (newState != currentState) {
            transitionTo(newState, event)
        }
        // Route after committing the transport transition so an immediate
        // action acknowledgment cannot race the state/visual update.
        inputTextToRoute?.let(inputQueue::enqueue)
    }

    private suspend fun routeInputText(text: String) {
        if (text.isBlank()) return
        val voiceTurnId = currentVoiceTurnId()
        val parsedPhoneCommand = ai.friday.assistant.voice.PhoneCommandInterpreter.parse(text)
        if (parsedPhoneCommand == ai.friday.assistant.voice.PhoneControlCommand.TabletCancel) {
            val cancelled = ai.friday.assistant.remoteadb.RemoteAdbRuntime.get(context).cancelActiveBatch()
            beginTurn(text)
            handlePhoneFeedback(
                text,
                if (cancelled) "Cancellation requested. The active tablet batch is stopping."
                else "There is no active tablet action to cancel.",
                voiceTurnId
            )
            return
        }
        beginTurn(text)

        val hasPhoneIntent = parsedPhoneCommand != null || phoneCommandOrchestrator.hasPendingConfirmation()
        if (hasPhoneIntent) {
            handlePhoneOutcome(phoneCommandOrchestrator.handle(text), text, voiceTurnId)
            return
        }

        if (ai.friday.assistant.voice.PhoneCommandInterpreter.isTabletCommandIntent(text)) {
            handlePhoneFeedback(
                text,
                "I couldn't safely parse that tablet command. Use tablet status, tablet open package <package.name>, tablet tap <label>, tablet type <text>, tablet scroll up/down, tablet swipe left/right/up/down, or tablet back.",
                voiceTurnId
            )
            return
        }

        if (phoneActionPlanner.shouldHandle(text)) {
            val accessibilityScreen = withContext(Dispatchers.Main.immediate) {
                ai.friday.assistant.voice.FridayAccessibilityService.activeScreenSummary()
            }
            // Shizuku is a real screen-observation backend, not a connection
            // indicator. If Friday's Accessibility service is unavailable,
            // capture the current UI hierarchy through the verified shell
            // UserService on IO and feed its semantic nodes to the same planner.
            val screen = if (
                accessibilityScreen == "Friday Accessibility service is not connected." ||
                accessibilityScreen == "No accessible active window."
            ) {
                withContext(Dispatchers.IO) {
                    val captured = ai.friday.assistant.ScreenBridge.captureScreenSummary()
                    captured.takeIf { it.isNotBlank() && it != "not bound" }
                        ?: accessibilityScreen
                }
            } else accessibilityScreen
            when (val plan = phoneActionPlanner.plan(text, screen)) {
                is ai.friday.assistant.voice.PhoneActionPlanner.Result.Action ->
                    handlePhoneOutcome(phoneCommandOrchestrator.handlePlanned(text, plan.command), text, voiceTurnId)
                is ai.friday.assistant.voice.PhoneActionPlanner.Result.Clarification ->
                    handlePhoneFeedback(text, plan.question, voiceTurnId)
                ai.friday.assistant.voice.PhoneActionPlanner.Result.NotPhoneAction ->
                    generateResponse(text, voiceTurnId)
                is ai.friday.assistant.voice.PhoneActionPlanner.Result.Unavailable ->
                    handlePhoneFeedback(text, plan.reason, voiceTurnId)
            }
            return
        }

        generateResponse(text, voiceTurnId)
    }

    private suspend fun executeRemoteTabletVoiceCommand(
        command: ai.friday.assistant.voice.PhoneControlCommand
    ): ai.friday.assistant.voice.PhoneControlResult {
        if (!ai.friday.assistant.livecontrol.FridayLiveControlStore(context)
                .isVoiceRemoteTabletControlEnabled()
        ) {
            return ai.friday.assistant.voice.PhoneControlResult.Unavailable(
                "Friday voice tablet control is disabled. Enable its separate owner grant in Live Control settings."
            )
        }

        return try {
            val result = when (command) {
                ai.friday.assistant.voice.PhoneControlCommand.TabletStatus ->
                    ai.friday.assistant.remoteadb.RemoteTabletOperations.execute(
                        context, "remote_tablet.status", org.json.JSONObject()
                    )
                ai.friday.assistant.voice.PhoneControlCommand.TabletCancel ->
                    return if (ai.friday.assistant.remoteadb.RemoteAdbRuntime.get(context).cancelActiveBatch()) {
                        ai.friday.assistant.voice.PhoneControlResult.Success
                    } else {
                        ai.friday.assistant.voice.PhoneControlResult.Unavailable("There is no active tablet action to cancel.")
                    }
                is ai.friday.assistant.voice.PhoneControlCommand.TabletOpenApp ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "launch_app")
                        .put("package_name", command.packageName))
                is ai.friday.assistant.voice.PhoneControlCommand.TabletTapText ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "tap_label")
                        .put("label", command.text))
                is ai.friday.assistant.voice.PhoneControlCommand.TabletTypeText ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "type_focused")
                        .put("text", command.text))
                is ai.friday.assistant.voice.PhoneControlCommand.TabletScroll ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "scroll_auto")
                        .put("direction", command.direction))
                is ai.friday.assistant.voice.PhoneControlCommand.TabletSwipe ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "swipe_auto")
                        .put("direction", command.direction))
                ai.friday.assistant.voice.PhoneControlCommand.TabletBack ->
                    tabletVoiceBatch(org.json.JSONObject().put("kind", "back"))
                else -> return ai.friday.assistant.voice.PhoneControlResult.Unavailable(
                    "That is not a tablet voice command."
                )
            }
            if (command == ai.friday.assistant.voice.PhoneControlCommand.TabletStatus) {
                return if (result.optBoolean("connected", false)) {
                    ai.friday.assistant.voice.PhoneControlResult.Success
                } else {
                    ai.friday.assistant.voice.PhoneControlResult.Unavailable(
                        "Galaxy Tab A7 is not connected. Pair it in Friday's Remote Tablet settings."
                    )
                }
            }
            if (result.optString("status") == "completed") {
                ai.friday.assistant.voice.PhoneControlResult.Success
            } else {
                val receipts = result.optJSONArray("receipts")
                val failure = receipts?.let { array ->
                    (0 until array.length()).asSequence()
                        .mapNotNull { array.optJSONObject(it)?.optString("failure_code") }
                        .firstOrNull { it.isNotBlank() && it != "null" }
                } ?: "remote_adb_action_not_verified"
                ai.friday.assistant.voice.PhoneControlResult.Unavailable(
                    "Tablet action was not verified: $failure"
                )
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            ai.friday.assistant.voice.PhoneControlResult.Unavailable(
                "Tablet action failed safely: ${failure.message.orEmpty()}"
            )
        }
    }

    private suspend fun tabletVoiceBatch(step: org.json.JSONObject): org.json.JSONObject =
        ai.friday.assistant.remoteadb.RemoteTabletOperations.execute(
            context,
            "remote_tablet.batch",
            org.json.JSONObject().put("steps", org.json.JSONArray().put(step))
        )

    private fun handlePhoneFeedback(commandText: String, feedback: String, voiceTurnId: String?) {
        LatencyLayer.ackOnly(commandText, feedback, voiceTurnId = voiceTurnId)
        emitEvent(BodyEvent.Reset)
    }

    /** Execute state transition with side effects. */
    private fun transitionTo(newState: BodyState, trigger: BodyEvent) {
        val oldState = _state.value
        _state.value = newState
        updateVisualState(newState)
        Log.d(TAG, "State: $oldState → $newState (trigger: ${trigger::class.simpleName})")

        // Side effects per transition
        when (newState) {
            BodyState.WAKE -> {
                // Visual: listening pulse
                companionIntegration.setAlertOverride(ai.friday.assistant.companioncore.contract.AlertLevel.NONE)
            }
            BodyState.LISTENING -> {
                companionIntegration.onUserSubmitted()
                // Listen test starts its own one-shot recognizer; do not start a
                // second platform session from the generic state transition.
                if (!listenTestOwnsRecognizer.compareAndSet(true, false)) {
                    startPlatformRecognition()
                }
            }
            BodyState.HEARING -> {
                // Speech captured while a turn was in flight — with platform
                // STT there is no separate Vosk/sherpa transcript to fetch, so
                // HEARING simply holds until the autonomous result (or the
                // timeout) closes the recognition session.
            }
            // Input is routed once in handleEvent so phone actions can be
            // intercepted before the ordinary cognition path.
            BodyState.THINKING -> Unit
            BodyState.RETRIEVING -> {
                // Memory retrieval in progress - wait for MemoryRetrieved event
            }
            BodyState.RESPONDING -> {
                // LatencyLayer already owns reply delivery and speech.
            }
            BodyState.SPEAKING -> Unit
            BodyState.INTERRUPTED -> {
                handleInterruption(trigger)
            }
            BodyState.LEARNING -> {
                // Vocabulary teaching mode
            }
            BodyState.ERROR -> {
                handleError(trigger as? BodyEvent.ErrorOccurred)
            }
            BodyState.IDLE -> {
                synchronized(voiceTurnStateLock) {
                    if (voiceTurnReplyDelivered && !voiceTurnTtsActive) clearVoiceTurnTracking(activeVoiceTurnId)
                }
                // The platform recognizer has released its microphone lease.
                // Resume local capture only after the interaction returns idle.
                startMic()
                scheduleReasoningRelease()
            }
            BodyState.USER_PRESENT -> {
                companionIntegration.sendUserPresenceEvent(
                    ai.friday.assistant.companioncore.contract.UserPresenceEvent(
                        eventType = ai.friday.assistant.companioncore.contract.UserPresenceEvent.EventType.USER_PRESENT,
                        timestamp = System.currentTimeMillis(),
                        confidence = 0.9
                    )
                )
            }
            BodyState.USER_ABSENT -> {
                companionIntegration.sendUserPresenceEvent(
                    ai.friday.assistant.companioncore.contract.UserPresenceEvent(
                        eventType = ai.friday.assistant.companioncore.contract.UserPresenceEvent.EventType.USER_ABSENT,
                        timestamp = System.currentTimeMillis(),
                        confidence = 0.9
                    )
                )
            }
        }
    }

    /** Start the Android platform speech recognizer using Friday's current language route. */
    private fun startPlatformRecognition() {
        listenTestActive = false
        val recognizer = speechRecognizer
        if (recognizer == null || !recognizer.isAvailable()) {
            SpeechBridge.recordFailure(
                context,
                recognizer?.availabilityFailureMessage() ?: "No on-device speech recognizer is available."
            )
            failureSurface.report(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STT_PLATFORM",
                    operation = "recognize",
                    severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                    category = ai.friday.assistant.failure.FailureCategory.LANGUAGE,
                    message = "Platform recognizer unavailable — tap-to-trigger degraded",
                    source = "BodyCoordinator",
                    dependency = languageRouter.currentLanguage.value.code,
                    recoverability = ai.friday.assistant.failure.Recoverability.PERMANENT,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
                )
            )
            // Close the transport cleanly instead of leaving the UI stuck in
            // LISTENING when no platform recognizer exists.
            emitEvent(BodyEvent.SttResult("", 0f, languageRouter.currentLanguage.value.code))
            return
        }

        // The local habitat path consumes FridayMic's already captured utterance.
        // Only the Android on-device fallback needs to take the microphone lease itself.
        if (recognizer.requiresExclusiveMicrophone) FridayMic.stop()
        else if (VoiceInputSettings.isAdvancedLocalEnabled(context)) FridayMic.start(backgroundScope)

        val locale = when (languageRouter.currentLanguage.value) {
            LanguageRouter.Language.EGYPTIAN_ARABIC -> java.util.Locale("ar", "EG")
            LanguageRouter.Language.ENGLISH -> java.util.Locale.US
        }
        stopSpeechOutputBeforeListening()
        SpeechBridge.clearPartialTranscript()
        recognizer.recognize(
            locale = locale,
            onPartial = { partial -> SpeechBridge.updatePartialTranscript(partial) }
        ) { text ->
            val clean = text?.trim().orEmpty()
            SpeechBridge.clearPartialTranscript()
            if (clean.isNotBlank()) {
                SpeechBridge.recordResult(clean)
                SpeechBridge.clearFailure(context)
                recognizer.fallbackWarningMessage?.let { warning ->
                    SpeechBridge.recordFallbackWarning(context, warning)
                    failureSurface.report(
                        ai.friday.assistant.failure.FailureReport(
                            subsystem = "STT_LOCAL", operation = "fallback",
                            severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
                            category = ai.friday.assistant.failure.FailureCategory.STT,
                            message = "Local STT failed; Android on-device fallback succeeded.",
                            source = "BodyCoordinator", cause = warning,
                            dependency = languageRouter.currentLanguage.value.code,
                            recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                            recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
                        )
                    )
                }
            } else {
                val cause = recognizer.failureMessage ?: recognizer.status.takeIf { it.isNotBlank() } ?: "Speech recognition returned no transcript."
                SpeechBridge.recordFailure(context, cause)
                failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "STT_PLATFORM",
                        operation = "recognize",
                        severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                        category = ai.friday.assistant.failure.FailureCategory.STT,
                        message = "Voice recognition failed: " + cause,
                        source = "BodyCoordinator",
                        cause = cause,
                        dependency = languageRouter.currentLanguage.value.code,
                        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
            }
            // Deliver success OR failure. A null/blank result must close the
            // listening state and release the mic lease rather than strand it.
            emitEvent(
                BodyEvent.SttResult(
                    clean,
                    if (clean.isNotBlank()) 0.9f else 0f,
                    languageRouter.currentLanguage.value.code
                )
            )
        }
    }

    private fun handlePhoneOutcome(
        outcome: ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome?,
        spoken: String,
        voiceTurnId: String?
    ) {
        val feedback = when (outcome) {
            is ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome.ActionResult ->
                phoneActionFeedback(outcome.result)
            is ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome.ConfirmationNeeded ->
                "I need your confirmation to ${outcome.description}. Say yes to proceed, or say cancel."
            ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome.Cancelled ->
                "Cancelled."
            is ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome.Rejected ->
                "I won't perform that phone action. ${outcome.explanation}"
            is ai.friday.assistant.voice.PhoneCommandOrchestrator.Outcome.Unavailable ->
                outcome.explanation
            null -> {
                generateResponse(spoken, voiceTurnId)
                return
            }
        }
        // Record the action and its honest outcome in the same conversation
        // stream as ordinary replies; never speak an invisible side-channel ack.
        LatencyLayer.ackOnly(spoken, feedback, voiceTurnId = voiceTurnId)
        emitEvent(BodyEvent.Reset)
    }

    private fun phoneActionFeedback(result: ai.friday.assistant.voice.PhoneControlResult): String = when (result) {
        ai.friday.assistant.voice.PhoneControlResult.Success -> "Done."
        is ai.friday.assistant.voice.PhoneControlResult.NotFound -> "I couldn't find ${result.target} on the current screen."
        is ai.friday.assistant.voice.PhoneControlResult.Ambiguous ->
            "I found ${result.matches} controls labelled ${result.target}. Which one do you mean?"
        is ai.friday.assistant.voice.PhoneControlResult.Unavailable -> result.reason
        is ai.friday.assistant.voice.PhoneControlResult.UserActionRequired -> result.reason
    }

    /**
     * Spoken text enters the same installed Friday turn pipeline as typed text.
     * The BodyCoordinator owns capture, interruption and presence only; it
     * does not create a second reasoning, Human Core or reply-styling route.
     */
    private fun generateResponse(text: String, voiceTurnId: String? = currentVoiceTurnId()) {
        LatencyLayer.onUserInput(text, voiceTurnId = voiceTurnId)
    }

    /** Handle interruption (barge-in). */
    private fun handleInterruption(trigger: BodyEvent) {
        synchronized(voiceTurnStateLock) {
            activeVoiceTurnId?.let { turnId ->
                if (voiceTurnTtsActive) {
                    voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.TTS_INTERRUPTED, "voice-output")
                } else if (!voiceTurnReplyDelivered) {
                    voiceTurnLifecycleRecorder.record(turnId, VoiceTurnStage.TURN_CANCELLED, "turn-path")
                }
                clearVoiceTurnTracking(turnId)
            }
        }
        // Stop both sides of the response: output playback and the actual
        // in-flight model generation, including the isolated worker's CANCEL.
        modelManager.cancelCurrentGeneration()
        // Stop TTS immediately (habitat output path, ack/full path, streaming path)
        runCatching { ai.friday.assistant.FridayEngine.getVoiceOutputPath()?.interrupt() }
        tts?.interrupt()
        TtsBridge.stopSpeaking()
        try {
            ai.friday.assistant.FridayEngine.getStreamingTts().interrupt()
        } catch (e: IllegalStateException) {
            // Streaming TTS not wired yet — nothing to cut. This is expected at
            // boot only; report it so repeated occurrences surface as a real gap.
            failureSurface.report(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "STREAMING_TTS",
                    operation = "interrupt",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.TTS,
                    message = "Streaming TTS not available during interrupt",
                    source = "BodyCoordinator",
                    cause = e.message,
                    recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.REINITIALIZE
                )
            )
        }

        // Stop any live tap-to-trigger recognition
        speechRecognizer?.cancel()
        SpeechBridge.clearPartialTranscript()

        // Re-route the interrupting utterance as the new turn. From INTERRUPTED,
        // the re-emitted UserInput transitions straight to THINKING, so the
        // barge-in text is never lost.
        val interruptingText = when (trigger) {
            is BodyEvent.UserInput -> trigger.text
            is BodyEvent.BargeIn -> trigger.userText
            else -> null
        }
        if (!interruptingText.isNullOrBlank()) {
            emitEvent(BodyEvent.UserInput(interruptingText))
        }
    }

    /** Handle error with recovery. */
    private fun handleError(error: BodyEvent.ErrorOccurred?) {
        Log.e(TAG, "Error: ${error?.message}")
        failureSurface.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = "BODY",
                operation = "turn",
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.LATENCY,
                message = error?.message ?: "Body error state entered",
                source = "BodyCoordinator",
                recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
            )
        )
        backgroundScope.launch {
            delay(2000)
            emitEvent(BodyEvent.Reset)
        }
    }

    /** Update visual state for Orb renderer. */
    private fun updateVisualState(bodyState: BodyState) {
        // Do not fabricate an affect estimate when no validated source exists.
        val emotion = 0f
        val arousal = 0f
        val alert = companionIntegration.alertLevel()
        val userPresent = bodyState in setOf(BodyState.USER_PRESENT, BodyState.WAKE, BodyState.LISTENING)

        _visualState.value = VisualState(
            bodyState = bodyState,
            emotionValence = emotion,
            emotionArousal = arousal,
            speaking = bodyState == BodyState.SPEAKING,
            listening = bodyState in setOf(BodyState.LISTENING, BodyState.WAKE, BodyState.HEARING),
            thinking = bodyState in setOf(BodyState.THINKING, BodyState.RETRIEVING, BodyState.RESPONDING),
            alertLevel = alert,
            userPresent = userPresent,
            // Failure overlay: active WARNING+ failures ride on top of the
            // body state so a degraded system reads as degraded in the orb.
            failureLevel = failureSurface.worstSeverity.value
        )
    }

    /** Warm up the model for fast first response. */
    private fun warmModel() {
        warmupExecutor.execute {
            try {
                modelManager.send("") // Warm ping
                isReasoningWarm.set(true)
                reasoningLastUsedAtMs.set(System.currentTimeMillis())
                Log.i(TAG, "Model warmed")
            } catch (e: Exception) {
                Log.w(TAG, "Model warm failed: ${e.message}")
                failureSurface.report(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "MODEL",
                        operation = "warm",
                        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                        category = ai.friday.assistant.failure.FailureCategory.MODEL,
                        message = "Model warm-up ping failed",
                        source = "BodyCoordinator",
                        cause = e.message,
                        dependency = modelManager.activeProvider.value.providerType.name,
                        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY_WITH_BACKOFF
                    )
                )
            }
        }
    }

    /** Start a resource grace period for the on-demand reasoning organ; Friday remains present on the resident anchor. */
    private fun scheduleReasoningRelease() {
        reasoningLastUsedAtMs.set(System.currentTimeMillis())
        backgroundScope.launch {
            delay(BodyConfig.REASONING_RELEASE_GRACE_MS)
            releaseReasoningIfQuiet()
        }
    }

    /**
     * Release only the on-demand reasoning organ after its grace period.
     * The RESIDENT organ remains anchored, so Friday's continuous identity and
     * lightweight cognition are not unloaded. ModelManager owns the actual cooldown/unload.
     */
    private fun releaseReasoningIfQuiet() {
        if (System.currentTimeMillis() - reasoningLastUsedAtMs.get() >= BodyConfig.REASONING_RELEASE_GRACE_MS) {
            if (isReasoningWarm.getAndSet(false)) {
                modelManager.release(OrganRole.REASONING)
                Log.i(TAG, "Reasoning organ released after quiet grace period; resident anchor remains loaded")
            }
        }
    }

    /** Shutdown all subsystems. */
    fun shutdown() {
        if (!shutdownStarted.compareAndSet(false, true)) return

        // Stop producers first. Closing the event mailbox lets its consumer
        // drain accepted events; eventLoop closes the input mailbox in finally,
        // and the input consumer then drains accepted commands. Only after both
        // consumers finish is their child job cancelled.
        backgroundJob.cancel()
        eventQueue.close()
        micJob?.cancel()
        if (VoiceInputSettings.isAdvancedLocalEnabled(context)) FridayMic.stopAsync()
        speechRecognizer?.cancel()
        SpeechBridge.clearPartialTranscript()
        tts?.stop()
        presenceMonitor?.stop()
        warmupExecutor.shutdown()

        scope.launch {
            eventConsumerJob.join()
            inputConsumerJob.join()
            queueJob.cancel()
        }
    }
}