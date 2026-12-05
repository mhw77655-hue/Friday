package ai.friday.assistant.voice

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class MoonshineSpeechInput(private val modelManager: VoiceModelManager) {
    suspend fun transcribeWav(file: File, entry: VoiceModelEntry): Result<String> =
        withContext(Dispatchers.IO) {
            var acquired = false
            var recognizer: OfflineRecognizer? = null
            try {
                require(entry == VoiceModelManifest.moonshineArabicV2 || entry == VoiceModelManifest.moonshineEnglishV2)
                require(file.isFile && file.length() in 44..VoiceCaptureLimits.MAX_WAV_BYTES)
                val directory = modelManager.acquire(entry).getOrElse { throw it }
                acquired = true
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
                val activeRecognizer = OfflineRecognizer(config = config)
                recognizer = activeRecognizer
                val stream = activeRecognizer.createStream()
                try {
                    stream.acceptWaveform(samples, Pcm16WavWriter.SAMPLE_RATE)
                    activeRecognizer.decode(stream)
                    Result.success(activeRecognizer.getResult(stream).text.trim())
                } finally {
                    runCatching { stream.release() }
                }
            } catch (failure: Throwable) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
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
