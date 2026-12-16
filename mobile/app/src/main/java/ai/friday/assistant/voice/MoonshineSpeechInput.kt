package ai.friday.assistant.voice

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File
import org.json.JSONObject
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class MoonshineSpeechInput(private val modelManager: VoiceModelManager) {
    suspend fun transcribeWav(
        file: File,
        entry: VoiceModelEntry,
        onStage: (String, JSONObject) -> Unit = { _, _ -> }
    ): Result<String> =
        withContext(Dispatchers.IO) {
            fun stage(name: String, detail: JSONObject = JSONObject()) {
                runCatching {
                    onStage(name, detail.put("elapsedRealtimeMs", SystemClock.elapsedRealtime()))
                }
            }
            val startedAt = SystemClock.elapsedRealtime()
            stage("moonshine.request_received", JSONObject()
                .put("modelId", entry.id)
                .put("expectedRamMb", entry.expectedRamMb)
                .put("modelSizeMb", entry.sizeMb)
                .put("wavExists", file.isFile)
                .put("wavBytes", file.length())
            )
            var acquired = false
            var recognizer: OfflineRecognizer? = null
            try {
                require(entry == VoiceModelManifest.moonshineArabicV2 || entry == VoiceModelManifest.moonshineEnglishV2)
                require(file.isFile && file.length() in 44..VoiceCaptureLimits.MAX_WAV_BYTES)
                stage("moonshine.load_started", JSONObject()
                    .put("modelId", entry.id)
                    .put("expectedRamMb", entry.expectedRamMb)
                    .put("modelSizeMb", entry.sizeMb)
                    .put("elapsedMs", SystemClock.elapsedRealtime() - startedAt)
                )
                val acquiredResult = modelManager.acquire(entry)
                val directory = acquiredResult.getOrElse {
                    stage("moonshine.load_failed", JSONObject()
                        .put("modelId", entry.id)
                        .put("error", it.message ?: it.javaClass.simpleName)
                        .put("modelState", modelManager.statusFlow(entry.id).value.state.name)
                        .put("modelPresent", modelManager.statusFlow(entry.id).value.present)
                    )
                    throw it
                }
                acquired = true
                stage("moonshine.load_succeeded", JSONObject()
                    .put("modelId", entry.id)
                    .put("expectedRamMb", entry.expectedRamMb)
                    .put("modelState", modelManager.statusFlow(entry.id).value.state.name)
                    .put("modelPresent", modelManager.statusFlow(entry.id).value.present)
                    .put("loadElapsedMs", SystemClock.elapsedRealtime() - startedAt)
                )
                val encoder = File(directory, "encoder_model.ort")
                val decoder = File(directory, "decoder_model_merged.ort")
                val tokens = File(directory, "tokens.txt")
                require(encoder.isFile && decoder.isFile && tokens.isFile) { "Moonshine model pack is incomplete." }
                val pcm = Pcm16WavReader.read(file, expectedChannels = 1)
                    ?: throw IllegalArgumentException("Expected a mono PCM16 WAV utterance.")
                require(pcm.size >= 3_200) { "Utterance is too short for recognition." }
                val samples = FloatArray(pcm.size / 2) { index ->
                    val low = pcm[index * 2].toInt() and 0xff
                    val high = pcm[index * 2 + 1].toInt()
                    ((low or (high shl 8)).toShort().toInt() / 32768.0f)
                }
                val config = OfflineRecognizerConfig(
                    featConfig = FeatureConfig(sampleRate = Pcm16WavWriter.SAMPLE_RATE, featureDim = 80),
                    modelConfig = OfflineModelConfig(
                        moonshine = OfflineMoonshineModelConfig(
                            encoder = encoder.absolutePath,
                            mergedDecoder = decoder.absolutePath
                        ),
                        tokens = tokens.absolutePath,
                        numThreads = 2,
                        provider = "cpu"
                    )
                )
                stage("moonshine.native_load_started", JSONObject()
                    .put("encoderBytes", encoder.length())
                    .put("decoderBytes", decoder.length())
                    .put("tokensBytes", tokens.length())
                    .put("sampleCount", samples.size)
                )
                val nativeLoadStarted = SystemClock.elapsedRealtime()
                val activeRecognizer = OfflineRecognizer(config = config)
                recognizer = activeRecognizer
                stage("moonshine.native_load_succeeded", JSONObject()
                    .put("nativeLoadMs", SystemClock.elapsedRealtime() - nativeLoadStarted)
                )
                val stream = activeRecognizer.createStream()
                try {
                    stream.acceptWaveform(samples, Pcm16WavWriter.SAMPLE_RATE)
                    stage("moonshine.decode_started", JSONObject()
                        .put("sampleCount", samples.size)
                        .put("durationMs", samples.size * 1000L / Pcm16WavWriter.SAMPLE_RATE)
                    )
                    val decodeStarted = SystemClock.elapsedRealtime()
                    activeRecognizer.decode(stream)
                    val text = activeRecognizer.getResult(stream).text.trim()
                    stage("moonshine.decode_completed", JSONObject()
                        .put("decodeMs", SystemClock.elapsedRealtime() - decodeStarted)
                        .put("transcriptPresent", text.isNotBlank())
                        .put("transcriptCharacters", text.length)
                    )
                    Result.success(text)
                } finally {
                    runCatching { stream.release() }
                }
            } catch (failure: Throwable) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                stage("moonshine.exception", JSONObject()
                    .put("type", failure.javaClass.name)
                    .put("message", failure.message ?: "no message")
                    .put("elapsedMs", SystemClock.elapsedRealtime() - startedAt)
                )
                Result.failure(failure)
            } finally {
                runCatching { recognizer?.release() }
                if (acquired) {
                    modelManager.release(entry)
                    modelManager.unload(entry)
                }
            }
        }
}
