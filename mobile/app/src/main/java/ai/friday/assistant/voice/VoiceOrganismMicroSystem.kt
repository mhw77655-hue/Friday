package ai.friday.assistant.voice

import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.genome.Genome
import ai.friday.assistant.genome.ResourceBudget
import ai.friday.assistant.microsystem.CurrentResourceUsage
import ai.friday.assistant.microsystem.MicroSystemContract
import ai.friday.assistant.microsystem.CallableMicroSystem
import ai.friday.assistant.microsystem.OperationResult
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.first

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
        capabilities = setOf("voice_synthesis", "speech_recognition", "voice_profile"),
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

    override suspend fun initialize() {
        host.start()
        host.state.first { it.state == VoiceOrganismHost.State.BOUND || it.state == VoiceOrganismHost.State.DISABLED }
        refreshHealth()
    }

    override suspend fun onPromoted() {
        refreshHealth()
    }

    override suspend fun shutdown() {
        host.shutdown()
    }

    override suspend fun checkHealth(): MicroSystemHealth = refreshHealth()

    /**
     * The nervous system can invoke voice synthesis as a real capability.
     * Inputs are deliberately typed and bounded; arbitrary paths/options are
     * never accepted from a routed request.
     */
    override suspend fun call(inputs: Map<String, Any>): OperationResult {
        val text = inputs["text"] as? String
            ?: return OperationResult(success = false, error = "voice_synthesis requires a text string")
        if (text.isBlank()) {
            return OperationResult(success = false, error = "voice_synthesis text must not be blank")
        }
        if (text.length > MAX_SYNTHESIS_CHARS) {
            return OperationResult(success = false, error = "voice_synthesis text exceeds the $MAX_SYNTHESIS_CHARS character limit")
        }
        val language = (inputs["language"] as? String)?.takeIf { it.length in 2..16 } ?: "en"
        val startedAt = System.currentTimeMillis()
        val audio = try {
            host.synthesizeText(text = text, language = language)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            refreshHealth()
            reportFailure(
                FailureReport(
                    subsystem = "VOICE",
                    operation = "synthesize",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.TTS,
                    message = "Voice synthesis failed (${failure.javaClass.simpleName})",
                    source = id
                )
            )
            return OperationResult(
                success = false,
                latencyMs = System.currentTimeMillis() - startedAt,
                error = "voice synthesis failed"
            )
        }

        val file = audio?.audioFile
        if (audio == null || file == null || !file.isFile || file.length() <= WAV_HEADER_BYTES) {
            refreshHealth()
            reportFailure(
                FailureReport(
                    subsystem = "VOICE",
                    operation = "synthesize",
                    severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                    category = ai.friday.assistant.failure.FailureCategory.PROVIDER,
                    message = "Voice provider returned no verified audio artifact",
                    source = id
                )
            )
            return OperationResult(
                success = false,
                latencyMs = System.currentTimeMillis() - startedAt,
                error = "voice provider did not produce a valid audio file"
            )
        }

        refreshHealth()
        val latency = System.currentTimeMillis() - startedAt
        _currentResources.value = _currentResources.value.copy(
            latencyMs = latency,
            lastActivityMs = System.currentTimeMillis()
        )
        _telemetry.value = _telemetry.value + mapOf(
            "synthesisCalls" to ((_telemetry.value["synthesisCalls"] as? Long ?: 0L) + 1L),
            "lastSynthesisLatencyMs" to latency,
            "lastAudioBytes" to file.length()
        )
        return OperationResult(
            success = true,
            data = mapOf(
                "audioFile" to file.absolutePath,
                "durationMs" to audio.durationMs,
                "sampleRate" to audio.sampleRate,
                "channels" to audio.channels,
                "providerId" to audio.providerId
            ),
            confidence = 1.0,
            latencyMs = latency
        )
    }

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
        val status = when {
            substrate.state == VoiceOrganismHost.State.DISABLED -> MicroSystemStatus.DISABLED
            substrate.state == VoiceOrganismHost.State.BOUND && voice == VoiceOrganismHost.VoiceState.READY ->
                MicroSystemStatus.HEALTHY
            substrate.state == VoiceOrganismHost.State.REBINDING -> MicroSystemStatus.DEGRADED
            substrate.state == VoiceOrganismHost.State.OFFLINE -> MicroSystemStatus.FAILING
            voice == VoiceOrganismHost.VoiceState.FAILED || voice == VoiceOrganismHost.VoiceState.STOPPED ->
                MicroSystemStatus.FAILING
            else -> MicroSystemStatus.INITIALIZING
        }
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

private const val MAX_SYNTHESIS_CHARS = 8192
private const val WAV_HEADER_BYTES = 44L
