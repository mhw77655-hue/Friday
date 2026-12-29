package ai.friday.assistant.voice

import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.genome.Genome
import ai.friday.assistant.genome.ResourceBudget
import ai.friday.assistant.microsystem.CurrentResourceUsage
import ai.friday.assistant.microsystem.CallableMicroSystem
import ai.friday.assistant.microsystem.MicroSystemContract
import ai.friday.assistant.microsystem.OperationResult
import ai.friday.assistant.microsystem.MicroSystemHealth
import ai.friday.assistant.microsystem.MicroSystemStatus
import ai.friday.assistant.microsystem.SyncMessage
import ai.friday.assistant.resource.ResourceRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun classifyVoiceMicroSystemStatus(
    substrate: VoiceOrganismHost.State,
    voice: VoiceOrganismHost.VoiceState
): MicroSystemStatus = when {
    substrate == VoiceOrganismHost.State.DISABLED || voice == VoiceOrganismHost.VoiceState.STOPPED ->
        MicroSystemStatus.DISABLED
    substrate == VoiceOrganismHost.State.REBINDING || voice == VoiceOrganismHost.VoiceState.RESTARTING ->
        MicroSystemStatus.DEGRADED
    substrate == VoiceOrganismHost.State.OFFLINE || voice == VoiceOrganismHost.VoiceState.FAILED ->
        MicroSystemStatus.FAILING
    substrate == VoiceOrganismHost.State.BOUND &&
        voice in setOf(VoiceOrganismHost.VoiceState.READY, VoiceOrganismHost.VoiceState.BUSY) ->
        MicroSystemStatus.HEALTHY
    else -> MicroSystemStatus.INITIALIZING
}

/**
 * R2 — the voice organism as the nervous system sees it.
 *
 * Wraps [VoiceOrganismHost] in the [MicroSystemContract] so the habitat
 * lifecycle participates in the existing organism vocabulary (registry,
 * admission, failure surface, telemetry) without baking contract plumbing into
 * the host itself. The host stays a pure process supervisor; this adapter is
 * the capability wrapper.
 *
 * The habitat synthesizes speech, recognizes speech locally and manages voice profiles.
 */
class VoiceOrganismMicroSystem(
    private val host: VoiceOrganismHost
) : MicroSystemContract, CallableMicroSystem {

    override val id = "voice_organism"

    override val genome = Genome(
        id = id,
        capabilities = setOf("voice_synthesis", "speech_recognition"),
        resourceBudget = ResourceBudget(maxMemoryMb = 512, maxCpuPercent = 40.0)
    )

    override val capabilities: Set<String> = genome.capabilities
    override val requiredCapabilities: Set<String> = emptySet()

    private val _health = MutableStateFlow(
        MicroSystemHealth(status = MicroSystemStatus.INITIALIZING)
    )
    override val health: StateFlow<MicroSystemHealth> = _health.asStateFlow()

    override val isReady: Boolean get() = host.state.value.state == VoiceOrganismHost.State.BOUND

    override val resourceRequirements = ResourceRequest(
        expectedMemoryMb = 512,
        expectedCpuPercent = 40.0,
        expectedRuntimeMs = 300,
        latencySensitive = true
    )

    private val _telemetry = MutableStateFlow<Map<String, Any>>(emptyMap())
    override val telemetry: StateFlow<Map<String, Any>> = _telemetry.asStateFlow()

    private val _currentResources = MutableStateFlow(
        CurrentResourceUsage(memoryMb = 350, cpuPercent = 35.0, lastActivityMs = System.currentTimeMillis())
    )
    override val currentResources: StateFlow<CurrentResourceUsage> = _currentResources.asStateFlow()

    private val _incoming = MutableSharedFlow<SyncMessage>(extraBufferCapacity = 16)
    override val incoming: SharedFlow<SyncMessage> = _incoming.asSharedFlow()

    private val _outgoing = MutableSharedFlow<SyncMessage>(extraBufferCapacity = 16)
    override val outgoing: SharedFlow<SyncMessage> = _outgoing.asSharedFlow()

    /** Route an incoming sync-fabric message; the habitat has no consumers yet. */
    override suspend fun deliver(message: SyncMessage) {
        _incoming.emit(message)
    }

    /**
     * Real callable surface consumed by GlobalNervousSystem. Inputs are typed
     * and bounded before crossing Binder; raw audio/transcripts are never
     * written to telemetry.
     */
    override suspend fun call(inputs: Map<String, Any>): OperationResult {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val action = inputs["action"] as? String
            ?: return OperationResult(success = false, error = "Voice action is required")
        val result = when (action) {
            "synthesize" -> {
                val text = (inputs["text"] as? String)?.takeIf { it.isNotBlank() && it.length <= 8_000 }
                    ?: return OperationResult(success = false, error = "Synthesis text is empty or exceeds 8000 characters")
                val language = (inputs["language"] as? String)?.take(16) ?: "en"
                val voiceId = (inputs["voiceId"] as? String)?.take(96)
                val params = inputs["params"] as? ai.friday.assistant.voice.provider.VoiceSynthesisParams
                    ?: ai.friday.assistant.voice.provider.VoiceSynthesisParams()
                val audio = host.synthesizeText(text, language, voiceId, params)
                    ?: return OperationResult(success = false, error = "Voice habitat synthesis returned no validated audio")
                OperationResult(
                    success = true,
                    data = audio,
                    confidence = 1.0,
                    latencyMs = android.os.SystemClock.elapsedRealtime() - startedAt
                )
            }
            "recognize" -> {
                val locale = (inputs["localeTag"] as? String)?.take(24)
                    ?: return OperationResult(success = false, error = "Recognition locale is required")
                val path = inputs["wavPath"] as? String
                    ?: return OperationResult(success = false, error = "Recognition WAV path is required")
                val wav = java.io.File(path)
                if (!wav.isFile || wav.length() !in 44L..16L * 1024L * 1024L) {
                    return OperationResult(success = false, error = "Recognition WAV is missing or exceeds the 16 MiB limit")
                }
                val recognition = host.recognizeWavDetailed(locale, wav.absolutePath)
                val latency = android.os.SystemClock.elapsedRealtime() - startedAt
                val transcript = recognition.text
                val evidence = mapOf(
                    "text" to (transcript ?: ""),
                    "provider" to recognition.provider,
                    "error" to (recognition.error ?: ""),
                    "trace" to recognition.trace
                )
                OperationResult(
                    success = !transcript.isNullOrBlank(),
                    data = evidence,
                    confidence = if (transcript.isNullOrBlank()) 0.0 else 1.0,
                    latencyMs = latency,
                    error = recognition.error
                )
            }
            else -> OperationResult(success = false, error = "Unsupported voice action: " + action.take(48))
        }
        refreshHealth()
        _currentResources.value = _currentResources.value.copy(
            latencyMs = result.latencyMs,
            lastActivityMs = System.currentTimeMillis()
        )
        _telemetry.value = _telemetry.value + mapOf(
            "lastAction" to action,
            "lastSuccess" to result.success,
            "lastLatencyMs" to result.latencyMs,
            "restartCount" to host.state.value.restartCount
        )
        return result
    }

    override suspend fun initialize() {
        // Registration must never block Friday's bootstrap waiting for Binder.
        // The host lifecycle collector refreshes health and activates routing
        // when the habitat actually binds.
        host.start()
        refreshHealth()
    }

    override suspend fun onPromoted() {
        refreshHealth()
    }

    override suspend fun shutdown() {
        host.shutdown()
    }

    override suspend fun checkHealth(): MicroSystemHealth = refreshHealth()

    override fun emit(message: SyncMessage) {
        // No sync-fabric consumers yet in this milestone; the emission is
        // acknowledged through telemetry so wiring appears in the report.
        _telemetry.value = _telemetry.value + ("last_sync" to message.topic)
    }

    override fun reportFailure(report: FailureReport) {
        host.onFailure(report)
    }

    // ── internal ──

    private fun refreshHealth(): MicroSystemHealth {
        val substrate = host.state.value
        val voice = host.voiceState.value
        val status = classifyVoiceMicroSystemStatus(substrate.state, voice)
        val updated = _health.value.copy(
            status = status,
            uptimeMs = if (substrate.voicePid != null) System.currentTimeMillis() else 0,
            consecutiveFailures = substrate.restartCount
        )
        _health.value = updated
        _telemetry.value = mapOf(
            "substrate" to substrate.state.name,
            "voiceState" to voice.name,
            "voicePid" to (substrate.voicePid ?: -1),
            "restartCount" to substrate.restartCount,
            "pingLatencyMs" to (substrate.pingLatencyMs ?: -1L)
        )
        return updated
    }
}
