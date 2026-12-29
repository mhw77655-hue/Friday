package ai.friday.assistant.voice

import android.content.Context
import ai.friday.assistant.FridayMic
import ai.friday.assistant.VoiceListenTrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

internal fun recordLocalSttFallbackFailure(
    message: String,
    recordFailure: (String) -> Unit,
    recordFallbackWarning: (String) -> Unit
) {
    val safe = message.filterNot(Char::isISOControl).take(240)
        .ifBlank { "Local speech recognition failed without a reported cause." }
    recordFailure(safe)
    recordFallbackWarning(safe)
}

internal fun dispatchOnDeviceFallback(
    isAvailable: Boolean,
    fallback: () -> Unit,
    onUnavailable: () -> Unit
) {
    if (!isAvailable) {
        onUnavailable()
        return
    }
    try {
        fallback()
    } catch (_: Exception) {
        onUnavailable()
    } catch (_: LinkageError) {
        onUnavailable()
    }
}

class HybridVoiceSpeechRecognizerPort(
    private val context: Context,
    private val scope: CoroutineScope,
    private val hostProvider: () -> VoiceOrganismHost?,
    private val platformFallback: SpeechRecognizerPort,
    private val recognitionRouter: (suspend (String, String) -> VoiceOrganismHost.SpeechRecognitionResult)? = null
) : SpeechRecognizerPort {
    @Volatile private var activeJob: Job? = null
    @Volatile private var lastFailure: String? = null
    @Volatile private var lastFallbackWarning: String? = null
    private val requestGeneration = AtomicLong(0)

    override fun lastFailureMessage(): String? = lastFailure ?: platformFallback.lastFailureMessage()
    override fun lastFallbackWarningMessage(): String? = lastFallbackWarning

    private fun localHost(): VoiceOrganismHost? =
        runCatching { hostProvider() }.getOrNull()
            ?.takeIf { it.state.value.state == VoiceOrganismHost.State.BOUND }

    override val requiresExclusiveMicrophone: Boolean get() = localHost() == null
    override fun isRecognitionAvailable(): Boolean = localHost() != null || platformFallback.isRecognitionAvailable()
    override fun availabilityMessage(): String? = if (localHost() != null) null else platformFallback.availabilityMessage()

    override fun recognize(locale: Locale, onPartial: (String?) -> Unit, onResult: (String?) -> Unit) {
        val host = localHost()
        VoiceListenTrace.event("recognition.hybrid_started", "locale=${locale.toLanguageTag()}; localHostBound=${host != null}")
        val generation = requestGeneration.incrementAndGet()
        lastFailure = null
        lastFallbackWarning = null
        activeJob?.cancel()
        if (host == null) {
            VoiceListenTrace.fail("moonshine_not_attempted", "Local voice service is not bound; local Moonshine recognition was skipped.")
            FridayMic.stop()
            recordLocalSttFallbackFailure(
                "Local voice service is not bound; Moonshine STT was not attempted.",
                recordFailure = { lastFailure = it },
                recordFallbackWarning = { lastFallbackWarning = it }
            )
            runPlatformFallback(locale, onPartial, onResult)
            return
        }
        FridayMic.start(scope)
        FridayMic.recordListenTraceSnapshot(context, "local_capture_start")
        VoiceListenTrace.event("capture.mic_wait_started", "timeoutMs=20000")
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var wav: java.io.File? = null
            if (!FridayMic.isRecording.value) {
                VoiceListenTrace.fail("capture.not_recording", "FridayMic.isRecording=false after start request; ${VoiceListenTrace.captureStats()}")
                recordLocalSttFallbackFailure(
                    "Friday microphone capture could not start. Check RECORD_AUDIO permission and Android AudioRecord availability.",
                    recordFailure = { lastFailure = it },
                    recordFallbackWarning = { lastFallbackWarning = it }
                )
                runPlatformFallback(locale, onPartial, onResult)
                return@launch
            }
            try {
                val micWaitStarted = android.os.SystemClock.elapsedRealtime()
                val samples = withTimeoutOrNull(20_000) { FridayMic.completedUtterances.first() }
                val micWaitElapsed = android.os.SystemClock.elapsedRealtime() - micWaitStarted
                VoiceListenTrace.event("capture.mic_wait_finished", "elapsedMs=$micWaitElapsed; completedUtterance=${samples != null}; ${VoiceListenTrace.captureStats()}")
                FridayMic.recordListenTraceSnapshot(context, "after_mic_wait")
                if (samples == null) {
                    VoiceListenTrace.fail("mic_wait_20s", "No completed utterance within 20000ms; ${VoiceListenTrace.captureStats()}")
                    FridayMic.stop()
                    recordLocalSttFallbackFailure(
                        "No completed speech utterance was captured within 20 seconds. Check microphone capture and speak clearly.",
                        recordFailure = { lastFailure = it },
                        recordFallbackWarning = { lastFallbackWarning = it }
                    )
                    runPlatformFallback(locale, onPartial, onResult)
                    return@launch
                }
                VoiceListenTrace.event("utterance.received_by_stt", "samples=${samples.size}; durationMs=${samples.size * 1000L / VoiceCaptureLimits.SAMPLE_RATE}")
                FridayMic.stop()
                try {
                    wav = withContext(Dispatchers.IO) { Pcm16WavWriter.write(context.cacheDir, samples) }
                } catch (failure: Exception) {
                    VoiceListenTrace.fail("wav_write_failed", failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
                    throw failure
                }
                VoiceListenTrace.event("wav.written", "exists=${wav!!.isFile}; bytes=${wav!!.length()}; sampleRate=${Pcm16WavWriter.SAMPLE_RATE}; channels=1; pcmSamples=${samples.size}")
                onPartial(null)
                VoiceListenTrace.event("moonshine.request_started", "locale=${locale.toLanguageTag()}; wavBytes=${wav!!.length()}")
                val local = withContext(Dispatchers.IO) {
                    if (recognitionRouter != null) {
                        recognitionRouter.invoke(locale.toLanguageTag(), wav!!.absolutePath)
                    } else {
                        host.recognizeWavDetailed(locale.toLanguageTag(), wav!!.absolutePath)
                    }
                }
                local.trace.forEach { raw ->
                    VoiceListenTrace.event("moonshine.voice_process_stage", raw)
                    val item = runCatching { JSONObject(raw) }.getOrNull()
                    val stage = item?.optString("stage").orEmpty()
                    val detail = item?.optJSONObject("detail")
                    when {
                        stage == "moonshine.admission" && detail?.optBoolean("allowed", true) == false ->
                            VoiceListenTrace.fail("moonshine_admission_denied", detail?.optString("reason", "Model admission denied") ?: "Model admission denied")
                        stage == "moonshine.load_failed" ->
                            VoiceListenTrace.fail("moonshine_load_failed", detail?.optString("error", "Model acquisition failed") ?: "Model acquisition failed")
                        stage == "moonshine.decode_completed" && detail?.optBoolean("transcriptPresent", true) == false ->
                            VoiceListenTrace.fail("moonshine_decode_empty_result", "Decode completed without text; decodeMs=${detail?.optLong("decodeMs", -1L) ?: -1L}")
                        stage == "moonshine.exception" -> {
                            val previousStages = local.trace.takeWhile { it != raw }
                            val failureStage = when {
                                previousStages.any { it.contains("moonshine.decode_started") } -> "moonshine_decode_failed"
                                previousStages.any { it.contains("moonshine.native_load_started") } -> "moonshine_native_load_failed"
                                else -> "moonshine_load_or_validation_failed"
                            }
                            VoiceListenTrace.fail(failureStage, (detail?.optString("type", "exception") ?: "exception") + ": " + (detail?.optString("message") ?: "no message"))
                        }
                    }
                }
                if (local.text != null) {
                    VoiceListenTrace.event("moonshine.transcript_received", "characters=${local.text.length}")
                    lastFailure = null
                    onResult(local.text)
                } else {
                    val localError = local.error ?: "local recognition failed"
                    VoiceListenTrace.fail(
                        if (localError.contains("timed out after 6 minutes", ignoreCase = true)) "moonshine_timeout_6m" else "moonshine_failed",
                        "provider=${local.provider}; cause=$localError"
                    )
                    recordLocalSttFallbackFailure(
                        local.provider + ": " + localError,
                        recordFailure = { lastFailure = it },
                        recordFallbackWarning = { lastFallbackWarning = it }
                    )
                    runPlatformFallback(locale, onPartial, onResult)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                VoiceListenTrace.fail("local_path_exception", failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
                recordLocalSttFallbackFailure(
                    "Local microphone/recognition path failed: " + (failure.message ?: failure::class.java.simpleName),
                    recordFailure = { lastFailure = it },
                    recordFallbackWarning = { lastFallbackWarning = it }
                )
                runPlatformFallback(locale, onPartial, onResult)
            } catch (failure: LinkageError) {
                VoiceListenTrace.fail("local_runtime_linkage_error", failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
                recordLocalSttFallbackFailure(
                    "Local speech runtime is unavailable: " + (failure.message ?: failure::class.java.simpleName),
                    recordFailure = { lastFailure = it },
                    recordFallbackWarning = { lastFallbackWarning = it }
                )
                runPlatformFallback(locale, onPartial, onResult)
            } finally {
                wav?.delete()
                if (requestGeneration.get() == generation) activeJob = null
            }
        }
    }

    private fun runPlatformFallback(locale: Locale, onPartial: (String?) -> Unit, onResult: (String?) -> Unit) {
        VoiceListenTrace.event("platform_fallback.started", "locale=${locale.toLanguageTag()}; reason=${lastFailure ?: "not supplied"}")
        FridayMic.recordListenTraceSnapshot(context, "platform_fallback_start")
        val localFailure = lastFailure
        if (!platformFallback.isRecognitionAvailable()) {
            VoiceListenTrace.fail("platform_fallback_unavailable", platformFallback.availabilityMessage() ?: "platform recognizer unavailable")
            lastFailure = listOfNotNull(localFailure, platformFallback.availabilityMessage()).joinToString("; ")
            onPartial(null)
            onResult(null)
            return
        }
        platformFallback.recognize(locale, onPartial) { transcript ->
            VoiceListenTrace.event(
                if (transcript.isNullOrBlank()) "platform_fallback.empty_result" else "platform_fallback.transcript_received",
                "characters=${transcript?.length ?: 0}; exactFailure=${platformFallback.lastFailureMessage() ?: "none"}"
            )
            if (transcript.isNullOrBlank()) {
                VoiceListenTrace.fail("platform_fallback_failed", platformFallback.lastFailureMessage() ?: "On-device fallback returned no transcript.")
                lastFailure = listOfNotNull(localFailure, platformFallback.lastFailureMessage() ?: "On-device fallback returned no transcript.").joinToString("; ")
            } else {
                lastFailure = null
            }
            onResult(transcript)
        }
    }

    override fun cancel() {
        requestGeneration.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        FridayMic.stop()
        platformFallback.cancel()
        localHost()?.cancelVoice()
    }
}
