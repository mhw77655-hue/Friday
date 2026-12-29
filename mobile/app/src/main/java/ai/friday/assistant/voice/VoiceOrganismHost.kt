package ai.friday.assistant.voice

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Process
import android.os.RemoteException
import android.os.SystemClock
import android.util.Log
import java.io.File
import ai.friday.assistant.failure.FailureCategory
import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.failure.FailureSeverity
import ai.friday.assistant.failure.Recoverability
import ai.friday.assistant.failure.RecoveryAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "VoiceOrganismHost"

/**
 * R1 substrate — the app-process supervisor of the `:voice` capability habitat.
 *
 * The microkernel/Chromium pattern applied to voice: the crash-prone native
 * work lives in a separate process; this host watches that process and
 * rebuilds it from its [VoiceEnvironment] recipe on death. The app process is
 * never at risk — process death is opaque to Binder, so a native SIGSEGV in the
 * voice process walks the exact same death path as the deliberate
 * [IVoiceService.crashNow] demo.
 *
 * State: OFFLINE → BINDING → BOUND ⇄ REBINDING → DISABLED (after the recipe's
 * maxConsecutiveRestarts, no infinite loop).
 */
class VoiceOrganismHost(
    private val context: Context,
    private val environment: VoiceEnvironment = VoiceEnvironment(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
    internal val onFailure: (FailureReport) -> Unit = {}
) {

    enum class State { OFFLINE, BINDING, BOUND, REBINDING, DISABLED }

    /** Capability-level voice state surfaced to the nervous system. */
    enum class VoiceState { CREATED, STARTING, READY, BUSY, DEGRADED, FAILED, RESTARTING, STOPPED }

    data class SubstrateState(
        val state: State = State.OFFLINE,
        val appPid: Int = Process.myPid(),
        val voicePid: Int? = null,
        val pingLatencyMs: Long? = null,
        val restartCount: Int = 0,
        val lastRestartMs: Long? = null,
        val lastStatus: String = ""
    )

    private val _state = MutableStateFlow(SubstrateState())
    val state: StateFlow<SubstrateState> = _state.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceState.CREATED)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    @Volatile private var service: IVoiceService? = null
    @Volatile private var binder: IBinder? = null
    @Volatile private var bound = false
    private var consecutiveDeaths = 0
    @Volatile private var restartStartRealtime: Long? = null
    private val restarting = java.util.concurrent.atomic.AtomicBoolean(false)

    private val deathRecipient = IBinder.DeathRecipient { restartFromDeath("binder died") }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = IVoiceService.Stub.asInterface(binder)
            if (svc == null) {
                failBind("asInterface returned null for $name")
                return
            }
            this@VoiceOrganismHost.binder = binder
            this@VoiceOrganismHost.service = svc
            try {
                binder?.linkToDeath(deathRecipient, 0)
            } catch (e: RemoteException) {
                restartFromDeath("linkToDeath failed: ${e.message}")
                return
            }
            val status = runCatching { svc.getStatus() }.getOrDefault("")
            val voicePid = Regex("pid=(\\d+)").find(status)?.groupValues?.get(1)?.toIntOrNull()
            val rebuiltMs = restartStartRealtime?.let { SystemClock.elapsedRealtime() - it }
            restartStartRealtime = null
            restarting.set(false)
            consecutiveDeaths = 0
            _state.update {
                it.copy(
                    state = State.BOUND,
                    voicePid = voicePid,
                    appPid = Process.myPid(),
                    lastStatus = status,
                    lastRestartMs = rebuiltMs ?: it.lastRestartMs
                )
            }
            _voiceState.value = VoiceState.READY
            measurePing()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            restartFromDeath("service disconnected")
        }

        override fun onBindingDied(name: ComponentName?) {
            restartFromDeath("binding died")
        }
    }

    /** Bind the voice habitat (idempotent). */
    fun start() {
        if (bound) return
        _voiceState.value = VoiceState.STARTING
        _state.update { it.copy(state = State.BINDING) }
        bound = context.bindService(environment.bindIntent(context), connection, environment.bindFlags)
        if (!bound) failBind("bindService returned false")
    }

    /** Report current round-trip latency for the health surface. */
    fun pingAsync() = measurePing()

    /**
     * R2 — synthesize [text] through the habitat. Returns the produced audio
     * (WAV at [audioFile]) or null when the habitat is unreachable / failed.
     * [params] are serialized across the contract; [voiceId] is provider-local.
     */
    suspend fun synthesizeText(
        text: String,
        language: String = "en",
        voiceId: String? = null,
        params: ai.friday.assistant.voice.provider.VoiceSynthesisParams = ai.friday.assistant.voice.provider.VoiceSynthesisParams(),
        outPath: String? = null
    ): VoiceAudio? = withContext(Dispatchers.IO) {
        val svc = service ?: run {
            _voiceState.value = VoiceState.DEGRADED
            report(createVoiceHabitatSynthesisFailureReport())
            return@withContext null
        }
        val path = outPath ?: File(context.cacheDir, "voice_${System.currentTimeMillis()}.wav").absolutePath
        _voiceState.value = VoiceState.BUSY
        val resultJson = try {
            svc.synthesize(text, language, voiceId ?: "", encodeOptions(params), path)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: RemoteException) {
            _voiceState.value = VoiceState.FAILED
            null
        } catch (_: LinkageError) {
            _voiceState.value = VoiceState.FAILED
            null
        } catch (_: Exception) {
            // Binder wrappers can surface security/state/runtime failures as
            // exceptions other than RemoteException. Never leave the voice
            // habitat stuck BUSY or let a failed call look like a live provider.
            _voiceState.value = VoiceState.FAILED
            null
        }
        val audio = decodeAudioResult(resultJson, path)
        // A successful Binder call is not a successful synthesis. Only a
        // validated, non-empty WAV artifact restores READY; malformed provider
        // output must remain visible to health routing and fallback.
        _voiceState.value = classifyVoiceSynthesisResult(audio)
        val fallbackUsed = runCatching {
            resultJson?.let { org.json.JSONObject(it).optBoolean("fallbackUsed", false) } ?: false
        }.getOrDefault(false)
        if (audio != null && fallbackUsed) {
            val provider = runCatching {
                resultJson?.let { org.json.JSONObject(it).optString("primaryProvider").takeIf { value -> value.isNotBlank() } }
            }.getOrNull()
            report(createVoiceHabitatFallbackReport(provider))
        } else if (audio == null) {
            val provider = runCatching {
                resultJson?.let { org.json.JSONObject(it).optString("provider").takeIf { value -> value.isNotBlank() } }
            }.getOrNull()
            report(createVoiceHabitatSynthesisFailureReport(provider))
        }
        audio
    }

    data class SpeechRecognitionResult(
        val text: String?,
        val provider: String,
        val error: String?,
        val trace: List<String> = emptyList()
    )

    suspend fun recognizeWavDetailed(localeTag: String, wavPath: String): SpeechRecognitionResult = withContext(Dispatchers.IO) {
        val svc = service ?: run {
            report(createVoiceHabitatRecognitionFailureReport())
            return@withContext SpeechRecognitionResult(null, "sherpa-onnx-moonshine-v2", "Voice service is not bound.")
        }
        val response = runCatching { svc.recognizeWav(localeTag, wavPath) }.getOrElse {
            report(createVoiceHabitatRecognitionFailureReport())
            return@withContext SpeechRecognitionResult(null, "sherpa-onnx-moonshine-v2", "Voice service request failed: " + it::class.java.simpleName)
        }
        val json = runCatching { org.json.JSONObject(response) }.getOrElse {
            report(createVoiceHabitatRecognitionFailureReport())
            return@withContext SpeechRecognitionResult(null, "sherpa-onnx-moonshine-v2", "Voice service returned an invalid recognition response.")
        }
        val provider = json.optString("provider", "sherpa-onnx-moonshine-v2").take(64)
        val traceJson = json.optJSONArray("trace")
        val trace = buildList {
            if (traceJson != null) {
                for (index in 0 until traceJson.length()) {
                    val item = traceJson.optJSONObject(index) ?: continue
                    add(item.toString().take(1200))
                }
            }
        }
        if (!json.optBoolean("success", false)) {
            val error = json.optString("error", "Local speech recognition failed.").take(240)
            Log.w(TAG, "Local ASR failed: " + error)
            report(createVoiceHabitatRecognitionFailureReport(provider))
            return@withContext SpeechRecognitionResult(null, provider, error, trace)
        }
        val text = json.optString("text").trim().takeIf { it.isNotBlank() }
        SpeechRecognitionResult(
            text,
            provider,
            if (text == null) "Local speech recognition returned an empty transcript." else null,
            trace
        )
    }

    suspend fun recognizeWav(localeTag: String, wavPath: String): String? =
        recognizeWavDetailed(localeTag, wavPath).text

    /** Acquire the pinned VAD model inside :voice and return its shared app-data path. */
    suspend fun ensureVadModelPath(timeoutMs: Long = 20_000): String? = withContext(Dispatchers.IO) {
        val svc = service ?: withTimeoutOrNull(timeoutMs) {
            state.first { it.state == State.BOUND }
            service
        } ?: return@withContext null
        val path = runCatching { svc.ensureVadModel() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        File(path).takeIf { it.isFile }?.absolutePath
    }

    /** Ask the habitat to stop the in-flight synthesis or invalidate active ASR results. */
    fun cancelVoice() {
        runCatching { service?.cancel() }
    }

    /** Capability snapshot as JSON from the habitat (or null when unreachable). */
    fun capabilitiesJson(): String? = runCatching { service?.getCapabilities() }.getOrNull()

    /** Synthesized audio delivered across the contract. */
    data class VoiceAudio(
        val sampleRate: Int,
        val channels: Int,
        val durationMs: Long,
        val audioFile: java.io.File,
        val providerId: String = "unknown"
    )

    private fun encodeOptions(p: ai.friday.assistant.voice.provider.VoiceSynthesisParams): String = runCatching {
        org.json.JSONObject()
            .put("speechRate", p.speechRate.toDouble())
            .put("pitch", p.pitch.toDouble())
            .put("utteranceId", p.utteranceId)
            .put("referenceAudioPath", p.referenceAudioPath ?: org.json.JSONObject.NULL)
            .put("preferredProvider", p.preferredProvider ?: org.json.JSONObject.NULL)
            .toString()
    }.getOrDefault("{}")

    private fun decodeAudioResult(json: String?, path: String): VoiceAudio? {
        if (json == null) return null
        val o = runCatching { org.json.JSONObject(json) }.getOrNull() ?: return null
        if (!o.optBoolean("success", false)) return null
        val file = File(path)
        if (!hasValidWaveHeader(file)) return null
        val sampleRate = o.optInt("sampleRate", 0)
        val channels = o.optInt("channels", 1)
        val durationMs = o.optLong("durationMs", 0)
        if (sampleRate !in MIN_TTS_SAMPLE_RATE..MAX_TTS_SAMPLE_RATE ||
            channels !in 1..MAX_TTS_CHANNELS || durationMs <= 0L
        ) return null
        return VoiceAudio(
            sampleRate = sampleRate,
            channels = channels,
            durationMs = durationMs,
            audioFile = file,
            providerId = o.optString("providerId", "unknown").take(64)
        )
    }

    /**
     * The on-device isolation proof: crash the voice process, wait for the
     * supervised rebuild, return the measured rebuild time (ms) or -1 on timeout.
     */
    suspend fun runCrashRestartCycle(timeoutMs: Long = 5000): Long {
        val current = _state.value
        val currentPid = current.voicePid
        if (current.state != State.BOUND || currentPid == null) return -1L
        val svc = service ?: return -1L
        val t0 = SystemClock.elapsedRealtime()
        svc.crashNow()
        val rebuilt = withTimeoutOrNull(timeoutMs) {
            state.first { it.state == State.BOUND && it.voicePid != null && it.voicePid != currentPid }
        }
        return if (rebuilt != null) SystemClock.elapsedRealtime() - t0 else -1L
    }

    /** Tear down the habitat (app shutdown / capability suspend). */
    fun shutdown() {
        _voiceState.value = VoiceState.STOPPED
        cleanupBinding()
        scope.cancel()
    }

    // ───────────────────────────────────────────────────────────── internal

    private fun measurePing() {
        val svc = service ?: return
        val t0 = SystemClock.elapsedRealtime()
        scope.launch {
            val latency = withContext(Dispatchers.IO) {
                val ok = try {
                    svc.ping()
                    true
                } catch (e: RemoteException) {
                    false
                }
                if (ok) SystemClock.elapsedRealtime() - t0 else null
            }
            if (latency != null) {
                _state.update { it.copy(pingLatencyMs = latency) }
                if (latency > environment.pingTimeoutMs) reportDegraded(latency)
            } else {
                restartFromDeath("ping failed (voice process unreachable)")
            }
        }
    }

    private fun restartFromDeath(reason: String) {
        // One process death can surface as binderDied + onBindingDied +
        // onServiceDisconnected (plus a stale ping race). Atomic guard:
        // only the first caller runs the restart path.
        if (!restarting.compareAndSet(false, true)) return
        val deadPid = _state.value.voicePid
        consecutiveDeaths++
        restartStartRealtime = SystemClock.elapsedRealtime()
        val report = FailureReport(
            subsystem = "VOICE_SUBSTRATE",
            operation = "bind_voice_process",
            severity = if (consecutiveDeaths >= environment.maxConsecutiveRestarts)
                FailureSeverity.ERROR else FailureSeverity.RECOVERABLE,
            category = FailureCategory.AUDIO,
            message = "voice process died ($reason, pid=$deadPid), restarting",
            recoverability = Recoverability.RECOVERABLE,
            recoveryAction = RecoveryAction.RETRY_WITH_BACKOFF,
            attempt = consecutiveDeaths,
            metadata = mapOf("pid" to "$deadPid", "appPid" to "${Process.myPid()}")
        )
        report(report)
        _voiceState.value = VoiceState.RESTARTING
        _state.update { it.copy(state = State.REBINDING, restartCount = it.restartCount + 1) }

        if (consecutiveDeaths > environment.maxConsecutiveRestarts) {
            Log.e(TAG, "Voice substrate DISABLED after ${consecutiveDeaths} consecutive deaths")
            _voiceState.value = VoiceState.FAILED
            _state.update { it.copy(state = State.DISABLED) }
            return
        }
        scope.launch {
            delay(environment.restartBackoffMs)
            if (_state.value.state == State.DISABLED) return@launch
            // Unbind the dead connection here (not inside a binder callback —
            // unbinding from within onServiceDisconnected is an Android gotcha).
            // Releasing the registration also cancels the system's own
            // auto-reconnect so bindAgain() starts from a clean slate.
            cleanupBinding()
            bindAgain()
        }
    }

    private fun bindAgain() {
        _state.update { it.copy(state = State.BINDING) }
        bound = context.bindService(environment.bindIntent(context), connection, environment.bindFlags)
        if (!bound) failBind("rebind returned false")
    }

    private fun failBind(reason: String) {
        report(
            FailureReport(
                subsystem = "VOICE_SUBSTRATE",
                operation = "bind_voice_process",
                severity = FailureSeverity.DEGRADED,
                category = FailureCategory.AUDIO,
                message = "voice substrate bind failed: $reason",
                recoverability = Recoverability.RETRYABLE,
                recoveryAction = RecoveryAction.RETRY_WITH_BACKOFF
            )
        )
        _voiceState.value = VoiceState.DEGRADED
        _state.update { it.copy(state = State.OFFLINE) }
    }

    private fun reportDegraded(latencyMs: Long) {
        report(
            FailureReport(
                subsystem = "VOICE_SUBSTRATE",
                operation = "ping_voice_process",
                severity = FailureSeverity.WARNING,
                category = FailureCategory.AUDIO,
                message = "voice substrate ping over budget: ${latencyMs}ms",
                recoverability = Recoverability.RETRYABLE,
                recoveryAction = RecoveryAction.NONE
            )
        )
    }

    private fun report(r: FailureReport) {
        Log.w(TAG, r.message)
        onFailure(r)
    }

    private fun cleanupBinding() {
        try {
            binder?.unlinkToDeath(deathRecipient, 0)
        } catch (failure: Exception) {
            reportCleanupFailure("unlink_voice_death_recipient", failure)
        }
        try {
            if (bound) context.unbindService(connection)
        } catch (failure: Exception) {
            reportCleanupFailure("unbind_voice_service", failure)
        } finally {
            service = null
            binder = null
            bound = false
        }
    }

    private fun reportCleanupFailure(operation: String, failure: Exception) {
        // Cleanup must continue even if the diagnostic listener itself is faulty.
        runCatching {
            report(
                FailureReport(
                    subsystem = "VOICE_SUBSTRATE",
                    operation = operation,
                    severity = FailureSeverity.WARNING,
                    category = FailureCategory.AUDIO,
                    message = "voice service cleanup failed",
                    source = "VoiceOrganismHost",
                    cause = failure::class.java.simpleName,
                    recoverability = Recoverability.RETRYABLE,
                    recoveryAction = RecoveryAction.NONE
                )
            )
        }
    }
}

/** A successful transport call is not a successful synthesis without a validated artifact. */
internal fun hasValidWaveHeader(file: File): Boolean {
    if (!file.isFile || file.length() <= 44L) return false
    return runCatching {
        val header = ByteArray(12)
        file.inputStream().use { input ->
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count <= 0) return@use false
                offset += count
            }
            header.copyOfRange(0, 4).contentEquals(byteArrayOf(0x52, 0x49, 0x46, 0x46)) &&
                header.copyOfRange(8, 12).contentEquals(byteArrayOf(0x57, 0x41, 0x56, 0x45))
        }
    }.getOrDefault(false)
}

internal fun classifyVoiceSynthesisResult(audio: VoiceOrganismHost.VoiceAudio?): VoiceOrganismHost.VoiceState =
    if (audio != null &&
        audio.sampleRate in MIN_TTS_SAMPLE_RATE..MAX_TTS_SAMPLE_RATE &&
        audio.channels in 1..MAX_TTS_CHANNELS &&
        audio.durationMs > 0L &&
        hasValidWaveHeader(audio.audioFile)
    ) {
        VoiceOrganismHost.VoiceState.READY
    } else {
        VoiceOrganismHost.VoiceState.FAILED
    }

private const val MIN_TTS_SAMPLE_RATE = 8_000
private const val MAX_TTS_SAMPLE_RATE = 192_000
private const val MAX_TTS_CHANNELS = 2
