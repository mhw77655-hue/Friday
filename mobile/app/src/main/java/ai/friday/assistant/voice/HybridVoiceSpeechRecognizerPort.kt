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
    private val requestGeneration = AtomicLong(0)

    private fun localHost(): VoiceOrganismHost? =
        runCatching { hostProvider() }.getOrNull()
            ?.takeIf { it.state.value.state == VoiceOrganismHost.State.BOUND }

    override val requiresExclusiveMicrophone: Boolean get() = localHost() == null
    override fun isRecognitionAvailable(): Boolean = localHost() != null || platformFallback.isRecognitionAvailable()
    override fun availabilityMessage(): String? = if (localHost() != null) null else platformFallback.availabilityMessage()

    override fun recognize(locale: Locale, onPartial: (String?) -> Unit, onResult: (String?) -> Unit) {
        val host = localHost()
        val generation = requestGeneration.incrementAndGet()
        activeJob?.cancel()
        if (host == null) {
            FridayMic.stop()
            platformFallback.recognize(locale, onPartial, onResult)
            return
        }
        FridayMic.start(scope)
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var wav: java.io.File? = null
            try {
                val samples = withTimeoutOrNull(20_000) { FridayMic.completedUtterances.first() }
                if (samples == null) {
                    FridayMic.stop()
                    onPartial(null)
                    onResult(null)
                    return@launch
                }
                FridayMic.stop()
                wav = withContext(Dispatchers.IO) { Pcm16WavWriter.write(context.cacheDir, samples) }
                onPartial(null)
                val transcript = withContext(Dispatchers.IO) {
                    host.recognizeWav(locale.toLanguageTag(), wav!!.absolutePath)
                }
                if (transcript != null) {
                    onResult(transcript)
                } else {
                    // If local model admission/decode fails, retry with Android's
                    // explicitly on-device recognizer. Never use network STT.
                    dispatchOnDeviceFallback(
                        isAvailable = platformFallback.isRecognitionAvailable(),
                        fallback = { platformFallback.recognize(locale, onPartial, onResult) },
                        onUnavailable = { onResult(null) }
                    )
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                dispatchOnDeviceFallback(
                    isAvailable = platformFallback.isRecognitionAvailable(),
                    fallback = { platformFallback.recognize(locale, onPartial, onResult) },
                    onUnavailable = { onResult(null) }
                )
            } catch (_: LinkageError) {
                dispatchOnDeviceFallback(
                    isAvailable = platformFallback.isRecognitionAvailable(),
                    fallback = { platformFallback.recognize(locale, onPartial, onResult) },
                    onUnavailable = { onResult(null) }
                )
            } finally {
                wav?.delete()
                if (requestGeneration.get() == generation) activeJob = null
            }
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
