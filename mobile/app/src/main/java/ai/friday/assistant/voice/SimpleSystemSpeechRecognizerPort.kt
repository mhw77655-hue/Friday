package ai.friday.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Main-process speech input backed directly by Android's regular recognizer.
 *
 * This intentionally does not touch FridayMic, Silero, Moonshine, model
 * admission, or the isolated :voice service. Network recognition is allowed
 * by using createSpeechRecognizer (not createOnDeviceSpeechRecognizer).
 */
class SimpleSystemSpeechRecognizerPort(
    context: Context,
    private val onErrorReported: (code: Int, description: String) -> Unit = { _, _ -> },
    private val onListeningStatus: (String) -> Unit = {}
) : SpeechRecognizerPort {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val generation = AtomicLong(0)
    @Volatile private var recognizer: SpeechRecognizer? = null
    @Volatile private var failure: String? = null

    override val requiresExclusiveMicrophone: Boolean = true
    override fun lastFailureMessage(): String? = failure

    override fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    override fun availabilityMessage(): String? =
        if (isRecognitionAvailable()) null else "Android has no installed speech recognition service."

    override fun recognize(
        locale: Locale,
        onPartial: (String?) -> Unit,
        onResult: (String?) -> Unit
    ) {
        cancel()
        failure = null
        val request = generation.incrementAndGet()
        if (!isRecognitionAvailable()) {
            failure = availabilityMessage()
            onPartial(null)
            onResult(null)
            return
        }
        main.post {
            if (request != generation.get()) return@post
            try {
                val active = SpeechRecognizer.createSpeechRecognizer(appContext)
                recognizer = active
                var completed = false
                fun finish() {
                    if (recognizer === active) recognizer = null
                    runCatching { active.cancel() }
                    runCatching { active.destroy() }
                }
                active.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: android.os.Bundle?) {
                        if (!completed && request == generation.get()) {
                            onListeningStatus("Android speech service ready · speak now")
                        }
                    }
                    override fun onBeginningOfSpeech() {
                        if (!completed && request == generation.get()) {
                            onListeningStatus("Speech detected · listening")
                        }
                    }
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        if (!completed && request == generation.get()) {
                            onListeningStatus("Speech ended · processing")
                        }
                    }
                    override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit

                    override fun onPartialResults(partialResults: android.os.Bundle?) {
                        if (completed || request != generation.get()) return
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull { it.isNotBlank() }
                        onPartial(text)
                    }

                    override fun onResults(results: android.os.Bundle?) {
                        if (completed || request != generation.get()) return
                        completed = true
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull { it.isNotBlank() }
                        if (text.isNullOrBlank()) {
                            failure = "Android speech recognition returned an empty result."
                        }
                        onPartial(null)
                        finish()
                        onResult(text)
                    }

                    override fun onError(error: Int) {
                        if (completed || request != generation.get()) return
                        completed = true
                        val description = speechErrorDescription(error)
                        failure = "SpeechRecognizer error $error ($description)"
                        onErrorReported(error, description)
                        onPartial(null)
                        finish()
                        onResult(null)
                    }
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    // Explicitly permit the system recognizer to use network services.
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                }
                active.startListening(intent)
            } catch (error: Throwable) {
                failure = "Could not start Android speech recognition: ${error.javaClass.simpleName}: ${error.message ?: "no detail"}"
                onPartial(null)
                onResult(null)
            }
        }
    }

    override fun cancel() {
        generation.incrementAndGet()
        main.post {
            val active = recognizer
            recognizer = null
            if (active != null) {
                runCatching { active.cancel() }
                runCatching { active.destroy() }
            }
        }
    }

    companion object {
        fun speechErrorDescription(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "network connection timed out"
            SpeechRecognizer.ERROR_NETWORK -> "network connection failed"
            SpeechRecognizer.ERROR_AUDIO -> "audio recording failed"
            SpeechRecognizer.ERROR_SERVER -> "recognition server failed"
            SpeechRecognizer.ERROR_CLIENT -> "recognizer client error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no speech was heard before timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "no recognition result matched; this does not establish whether speech was detected"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "recognizer is already busy"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "microphone permission is missing"
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "too many recognition requests"
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "recognition service disconnected"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "language is not supported"
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "language data is unavailable"
            SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT -> "language support could not be checked"
            SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS -> "language download status could not be monitored"
            else -> "unrecognized speech service error"
        }
    }
}
