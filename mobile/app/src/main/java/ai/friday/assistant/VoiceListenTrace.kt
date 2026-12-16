package ai.friday.assistant

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.Instant
import java.util.Locale

internal fun firstMissingListenStage(
    frames: Long,
    speechDetected: Boolean,
    utteranceEmitted: Boolean,
    wavWritten: Boolean,
    transcriptReceived: Boolean
): String? = when {
    transcriptReceived -> null
    frames <= 0L -> "capture.no_frames"
    !speechDetected -> "detection.no_speech"
    !utteranceEmitted -> "detection.no_completed_utterance"
    !wavWritten -> "wav.not_written"
    else -> "recognition.no_transcript"
}

/**
 * Content-free, single-attempt evidence for the owner's Listen trace action.
 * It records stage/timing/audio metadata only; raw PCM and recognized words are
 * never persisted or exported by this recorder.
 */
object VoiceListenTrace {
    private val lock = Any()
    private val mutableReport = MutableStateFlow("No Listen trace has been run.")
    val report: StateFlow<String> = mutableReport.asStateFlow()

    @Volatile private var active = false
    private var startedElapsedMs = 0L
    private var startedEpochMs = 0L
    private var localeTag = "unknown"
    private var configuredSttTimeoutMs = 0L
    private val events = mutableListOf<String>()
    private var frameCount = 0L
    private var readCalls = 0L
    private var rmsSum = 0.0
    private var rmsWindows = 0L
    private var peakRms = 0
    private var lastLevel = 0
    private var firstFrameEpochMs = 0L
    private var lastFrameEpochMs = 0L
    private var firstFrameElapsedMs = 0L
    private var lastFrameElapsedMs = 0L
    private var speechDetected = false
    private var utteranceEmitted = false
    private var wavWritten = false
    private var transcriptReceived = false
    private var firstFailure: String? = null
    private var timeoutFired: String? = null

    fun isActive(): Boolean = active

    fun begin(context: Context, locale: String, sttTimeoutMs: Long) {
        synchronized(lock) {
            events.clear()
            frameCount = 0L
            readCalls = 0L
            rmsSum = 0.0
            rmsWindows = 0L
            peakRms = 0
            lastLevel = 0
            firstFrameEpochMs = 0L
            lastFrameEpochMs = 0L
            firstFrameElapsedMs = 0L
            lastFrameElapsedMs = 0L
            speechDetected = false
            utteranceEmitted = false
            wavWritten = false
            transcriptReceived = false
            firstFailure = null
            timeoutFired = null
            startedElapsedMs = android.os.SystemClock.elapsedRealtime()
            startedEpochMs = System.currentTimeMillis()
            localeTag = locale
            configuredSttTimeoutMs = sttTimeoutMs
            active = true
            appendLocked("listen.begin", "locale=$locale; processPid=${Process.myPid()}; processUid=${Process.myUid()}; package=${context.packageName}")
            appendLocked("timeout.configuration", "micWaitMs=20000; BodyConfig.STT_TIMEOUT_MS=$sttTimeoutMs; sttTimeout8sArmed=false for this one-shot ListenTest path; local Moonshine request has a separate 6-minute service cap")
        }
        recordActiveRecordingClients(context, "listen.begin")
    }

    fun event(stage: String, detail: String = "") {
        synchronized(lock) {
            if (!active) return
            when (stage) {
                "detection.silero_speech", "detection.rms_fallback_speech" -> speechDetected = true
                "utterance.completed" -> utteranceEmitted = true
                "wav.written" -> wavWritten = true
                "recognition.transcript_received" -> transcriptReceived = true
            }
            appendLocked(stage, detail)
            publishLocked()
        }
    }

    fun eventOnce(stage: String, detail: String = "") {
        synchronized(lock) {
            if (!active || events.any { it.contains(" $stage ") }) return
            when (stage) {
                "detection.silero_speech", "detection.rms_fallback_speech" -> speechDetected = true
                "utterance.completed" -> utteranceEmitted = true
                "wav.written" -> wavWritten = true
                "recognition.transcript_received" -> transcriptReceived = true
            }
            appendLocked(stage, detail)
            publishLocked()
        }
    }

    fun fail(stage: String, detail: String) {
        synchronized(lock) {
            if (!active) return
            if (stage.contains("timeout", ignoreCase = true) || stage == "mic_wait_20s") {
                timeoutFired = (timeoutFired?.split(",").orEmpty() + stage).distinct().joinToString(",")
            }
            if (firstFailure == null) {
                firstFailure = if (stage == "mic_wait_20s") {
                    when {
                        frameCount == 0L -> "capture.no_frames"
                        !speechDetected -> "detection.no_speech"
                        !utteranceEmitted -> "detection.no_completed_utterance"
                        !wavWritten -> "wav.not_written"
                        else -> stage
                    }
                } else stage
            }
            appendLocked("failure.$stage", detail)
            publishLocked()
        }
    }

    fun onAudioFrame(frames: Int, rms: Int, currentLastLevel: Int) {
        synchronized(lock) {
            if (!active) return
            if (frames > 0) {
                val nowEpoch = System.currentTimeMillis()
                val nowElapsed = android.os.SystemClock.elapsedRealtime() - startedElapsedMs
                if (frameCount == 0L) {
                    firstFrameEpochMs = nowEpoch
                    firstFrameElapsedMs = nowElapsed
                    appendLocked("capture.first_frames", "firstReadFrames=$frames; rms=$rms; lastLevel=$currentLastLevel")
                }
                frameCount += frames
                readCalls++
                rmsSum += rms.coerceAtLeast(0)
                rmsWindows++
                peakRms = maxOf(peakRms, rms.coerceAtLeast(0))
                lastFrameEpochMs = nowEpoch
                lastFrameElapsedMs = nowElapsed
            }
            lastLevel = currentLastLevel
        }
    }

    fun recordActiveRecordingClients(context: Context, phase: String) {
        if (!active) return
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (manager == null) {
            event("capture.recording_clients", "phase=$phase; AudioManager unavailable")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            event("capture.recording_clients", "phase=$phase; active recording configurations require API 29+")
            return
        }
        val clients = runCatching { manager.activeRecordingConfigurations }.getOrElse {
            event("capture.recording_clients", "phase=$phase; query failed=${it.javaClass.simpleName}:${it.message}")
            return
        }
        event("capture.recording_clients", "phase=$phase; count=${clients.size}")
        clients.forEachIndexed { index, client ->
            val sampleRate = runCatching { client.clientFormat.sampleRate }.getOrDefault(0)
            val silenced = runCatching { client.isClientSilenced }.getOrDefault(false)
            event(
                "capture.recording_client",
                "phase=$phase; index=$index; session=${client.clientAudioSessionId}; clientAudioSource=${client.clientAudioSource}; activeAudioSource=${client.audioSource}; sampleRate=$sampleRate; channels=${runCatching { client.clientFormat.channelCount }.getOrDefault(0)}; encoding=${runCatching { client.clientFormat.encoding }.getOrDefault(0)}; clientSilenced=$silenced; thirdPartyProcessIdentity=not_exposed_by_public_AudioRecordingConfiguration"
            )
        }
    }

    fun finish(context: Context, transcriptLength: Int, failure: String? = null) {
        recordActiveRecordingClients(context, "listen.finish")
        synchronized(lock) {
            if (!active) return
            if (transcriptLength > 0) transcriptReceived = true
            if (transcriptLength <= 0 && firstFailure == null) {
                firstFailure = firstMissingListenStage(
                    frameCount,
                    speechDetected,
                    utteranceEmitted,
                    wavWritten,
                    transcriptReceived
                )
            }
            appendLocked(
                "listen.finished",
                "transcriptPresent=${transcriptLength > 0}; transcriptLength=$transcriptLength; failure=${failure ?: "none"}"
            )
            appendLocked(
                "capture.window_summary",
                "frames=$frameCount; readCalls=$readCalls; firstFrameEpochMs=$firstFrameEpochMs; firstFrameElapsedMs=$firstFrameElapsedMs; lastFrameEpochMs=$lastFrameEpochMs; lastFrameElapsedMs=$lastFrameElapsedMs; averageRms=${if (rmsWindows == 0L) 0 else (rmsSum / rmsWindows).toInt()}; peakRms=$peakRms; lastLevel=$lastLevel"
            )
            appendLocked(
                "listen.verdict",
                "firstStageProducingNothing=${firstFailure ?: "none"}; timeoutFired=${timeoutFired ?: "none"}; micWait20sFired=${timeoutFired?.split(",")?.contains("mic_wait_20s") == true}; sttTimeout8sConfigured=$configuredSttTimeoutMs; sttTimeout8sFired=${timeoutFired?.split(",")?.contains("stt_timeout_8s") == true}; platformTimeout30sFired=${timeoutFired?.split(",")?.contains("platform_timeout_30s") == true}; moonshineTimeout6mFired=${timeoutFired?.split(",")?.contains("moonshine_timeout_6m") == true}"
            )
            active = false
            publishLocked()
            runCatching {
                File(context.filesDir, "diagnostics").apply { mkdirs() }
                    .resolve("latest-listen-trace.txt")
                    .writeText(mutableReport.value, Charsets.UTF_8)
                context.getSharedPreferences("friday_voice_listen_trace", Context.MODE_PRIVATE)
                    .edit().putString("latest_report", mutableReport.value).apply()
            }
        }
    }

    fun cancel(context: Context, reason: String) {
        fail("cancelled", reason)
        finish(context, 0, reason)
    }

    fun captureStats(): String = synchronized(lock) {
        "frames=$frameCount; readCalls=$readCalls; firstFrameEpochMs=$firstFrameEpochMs; firstFrameElapsedMs=$firstFrameElapsedMs; lastFrameEpochMs=$lastFrameEpochMs; lastFrameElapsedMs=$lastFrameElapsedMs; averageRms=${if (rmsWindows == 0L) 0 else (rmsSum / rmsWindows).toInt()}; peakRms=$peakRms; lastLevel=$lastLevel"
    }

    private fun appendLocked(stage: String, detail: String) {
        val elapsed = (android.os.SystemClock.elapsedRealtime() - startedElapsedMs).coerceAtLeast(0L)
        events += "${Instant.ofEpochMilli(System.currentTimeMillis())} +${elapsed}ms $stage ${detail.filterNot(Char::isISOControl).take(700)}"
        if (events.size > 160) events.removeAt(0)
    }

    private fun publishLocked() {
        mutableReport.value = buildString {
            appendLine("FRIDAY LISTEN TRACE")
            appendLine("started=${Instant.ofEpochMilli(startedEpochMs)} locale=$localeTag")
            appendLine("source_revision=${BuildConfig.SOURCE_REVISION} versionCode=${BuildConfig.VERSION_CODE} versionName=${BuildConfig.VERSION_NAME}")
            appendLine("firstStageProducingNothing=${firstFailure ?: "not yet determined"}")
            appendLine("timeoutFired=${timeoutFired ?: "none"}")
            appendLine("capture=${captureStats()}")
            events.forEach(::appendLine)
        }
    }
}
