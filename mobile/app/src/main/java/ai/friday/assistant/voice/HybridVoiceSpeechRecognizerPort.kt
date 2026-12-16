package ai.friday.assistant.voice

import android.content.Context
import ai.friday.assistant.FridayMic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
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
    private val platformFallback: SpeechRecognizerPort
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
        val generation = requestGeneration.incrementAndGet()
        lastFailure = null
        lastFallbackWarning = null
        activeJob?.cancel()
        if (host == null) {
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
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var wav: java.io.File? = null
            if (!FridayMic.isRecording.value) {
                recordLocalSttFallbackFailure(
                    "Friday microphone capture could not start. Check RECORD_AUDIO permission and Android AudioRecord availability.",
                    recordFailure = { lastFailure = it },
                    recordFallbackWarning = { lastFallbackWarning = it }
                )
                runPlatformFallback(locale, onPartial, onResult)
                return@launch
            }
            try {
                val samples = withTimeoutOrNull(20_000) { FridayMic.completedUtterances.first() }
                if (samples == null) {
                    FridayMic.stop()
                    recordLocalSttFallbackFailure(
                        "No completed speech utterance was captured within 20 seconds. Check microphone capture and speak clearly.",
                        recordFailure = { lastFailure = it },
                        recordFallbackWarning = { lastFallbackWarning = it }
                    )
                    runPlatformFallback(locale, onPartial, onResult)
                    return@launch
                }
                FridayMic.stop()
                wav = withContext(Dispatchers.IO) { Pcm16WavWriter.write(context.cacheDir, samples) }
                onPartial(null)
                val local = withContext(Dispatchers.IO) {
                    host.recognizeWavDetailed(locale.toLanguageTag(), wav!!.absolutePath)
                }
                if (local.text != null) {
                    lastFailure = null
                    onResult(local.text)
                } else {
                    recordLocalSttFallbackFailure(
                        local.provider + ": " + (local.error ?: "local recognition failed"),
                        recordFailure = { lastFailure = it },
                        recordFallbackWarning = { lastFallbackWarning = it }
                    )
                    runPlatformFallback(locale, onPartial, onResult)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                recordLocalSttFallbackFailure(
                    "Local microphone/recognition path failed: " + (failure.message ?: failure::class.java.simpleName),
                    recordFailure = { lastFailure = it },
                    recordFallbackWarning = { lastFallbackWarning = it }
                )
                runPlatformFallback(locale, onPartial, onResult)
            } catch (failure: LinkageError) {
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
        val localFailure = lastFailure
        if (!platformFallback.isRecognitionAvailable()) {
            lastFailure = listOfNotNull(localFailure, platformFallback.availabilityMessage()).joinToString("; ")
            onPartial(null)
            onResult(null)
            return
        }
        platformFallback.recognize(locale, onPartial) { transcript ->
            if (transcript.isNullOrBlank()) {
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
