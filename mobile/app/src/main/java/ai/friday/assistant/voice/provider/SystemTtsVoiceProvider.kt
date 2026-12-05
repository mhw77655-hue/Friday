package ai.friday.assistant.voice.provider

import ai.friday.assistant.voice.isEligibleOfflineSystemVoice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "SystemTtsProvider"

/**
 * R2 — the Arabic + universal-fallback provider: the Android system
 * [TextToSpeech] service, running *inside* the `:voice` habitat.
 *
 * This is the only provider that covers Egyptian Arabic (ar-EG) in this
 * milestone — none of the sherpa-onnx Kokoro models ship Arabic (documented in
 * the milestone report; Piper-Arabic is the deferred R2b candidate). It is
 * deliberately secondary to the native Kokoro provider: Friday's English voice
 * is Kokoro, and system TTS picks up where the native provider can't.
 *
 * Non-crash-prone by nature (it is a system service), but it still lives in
 * the habitat so every voice path shares one process and one scheduler.
 */
class SystemTtsVoiceProvider(
    private val context: Context
) : VoiceProvider {

    override val id = "system"
    override val name = "Android system TTS"

    @Volatile private var tts: TextToSpeech? = null
    private val speakingUtterances = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var cancelledUtterance: String? = null

    override fun capabilities(): VoiceCapabilities {
        val offlineVoices = systemVoices()
        val languages = offlineVoices
            .mapNotNull { it.locale?.language }
            .toSet()
        return VoiceCapabilities(
            providerId = id,
            languages = languages,
            voices = voices(),
            streaming = false,
            cloning = false,
            offline = offlineVoices.isNotEmpty(),
            estimatedLatencyMs = 300,
            estimatedMemoryMb = 20,
            modelSizeMb = 0,
            startupCostMs = 800,
            quality = VoiceQuality.MEDIUM,
            interruptible = true,
            needsPhonemizer = false
        )
    }

    override fun voices(): List<VoiceInfo> = systemVoices().map { v ->
        VoiceInfo(
            id = v.name,
            name = v.name,
            language = v.locale?.toLanguageTag() ?: "en",
            quality = VoiceQuality.MEDIUM
        )
    }

    override suspend fun initialize(context: Context): VoiceInitResult {
        if (tts != null) return VoiceInitResult(ok = true)
        val existing = ai.friday.assistant.tts.ProcessTtsHolder.getRawEngine<TextToSpeech>()
        if (existing != null) {
            tts = existing
            return VoiceInitResult(ok = true)
        }

        val registered = ai.friday.assistant.tts.ProcessTtsHolder.registerOwner("ai.friday.assistant.voice.VoiceService", null)
        if (!registered) {
            // Another owner is registered in this process; reuse its engine
            val raw = ai.friday.assistant.tts.ProcessTtsHolder.getRawEngine<TextToSpeech>()
            if (raw != null) {
                tts = raw
                return VoiceInitResult(ok = true)
            }
        }

        ai.friday.assistant.tts.ProcessTtsHolder.gate.markInitializing()
        val completer = CompletableDeferred<Boolean>()
        // TextToSpeech must be constructed on a thread with a Looper.
        val engine = withContext(Dispatchers.Main) {
            TextToSpeech(context.applicationContext) { status ->
                // Must not reference `engine` here — it is still being constructed.
                val success = (status == TextToSpeech.SUCCESS)
                if (success) {
                    ai.friday.assistant.tts.ProcessTtsHolder.gate.markReady()
                } else {
                    ai.friday.assistant.tts.ProcessTtsHolder.gate.markFailed(IllegalStateException("TTS init failed: status $status"))
                }
                completer.complete(success)
            }
        }
        tts = engine
        ai.friday.assistant.tts.ProcessTtsHolder.setEngine("ai.friday.assistant.voice.VoiceService", engine)
        return withContext(Dispatchers.IO) {
            val ok = completer.await()
            if (ok) VoiceInitResult(ok = true)
            else {
                Log.w(TAG, "TTS init failed")
                VoiceInitResult(ok = false, error = "TTS init failed")
            }
        }
    }

    override suspend fun synthesize(
        text: String,
        language: String,
        voiceId: String?,
        params: VoiceSynthesisParams,
        outFile: File
    ): VoiceSynthesisResult = withContext(Dispatchers.IO) {
        val slot = ai.friday.assistant.tts.ProcessTtsHolder.gate.slot { tts }
        if (!slot.isReady || slot.value == null) {
            return@withContext VoiceSynthesisResult(success = false, error = "TTS not initialized")
        }
        val engine = slot.value
        val locale = localeFor(language, voiceId)
        val offlineVoices = systemVoices()
        val selectedVoice = voiceId?.let { requested -> offlineVoices.firstOrNull { it.name == requested } }
            ?: offlineVoices.firstOrNull {
                it.locale?.language == locale.language &&
                    (locale.country.isBlank() || it.locale?.country == locale.country)
            }
            ?: offlineVoices.firstOrNull { it.locale?.language == locale.language }
        if (selectedVoice == null) {
            return@withContext VoiceSynthesisResult(
                success = false,
                error = "no installed on-device TTS voice for language: $language"
            )
        }
        engine.voice = selectedVoice
        if (engine.voice?.isNetworkConnectionRequired() != false) {
            return@withContext VoiceSynthesisResult(
                success = false,
                error = "Android did not retain the selected on-device TTS voice"
            )
        }
        engine.setSpeechRate(params.speechRate)
        engine.setPitch(params.pitch)

        val utteranceId = params.utteranceId
        val bundle = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val done = CompletableDeferred<VoiceSynthesisResult>()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { speakingUtterances.add(id ?: "") }
            override fun onDone(id: String?) {
                speakingUtterances.remove(id ?: "")
                done.complete(
                    VoiceSynthesisResult(
                        success = true,
                        sampleRate = 24000,
                        channels = 1,
                        durationMs = (text.length * 50L / params.speechRate.toDouble()).toLong().coerceAtLeast(300),
                        audioFile = outFile.takeIf { it.exists() && it.length() > 44 }
                    )
                )
            }
            override fun onError(id: String?) {
                speakingUtterances.remove(id ?: "")
                done.complete(VoiceSynthesisResult(success = false, error = "TTS synthesis error"))
            }
        })

        val code = engine.synthesizeToFile(text, bundle, outFile, utteranceId)
        if (code != TextToSpeech.SUCCESS) {
            return@withContext VoiceSynthesisResult(success = false, error = "synthesizeToFile code $code")
        }
        done.await()
    }

    override fun cancel() {
        tts?.stop()
        speakingUtterances.clear()
    }

    override suspend fun healthCheck(): ProviderHealth {
        val engine = tts
        val healthy = engine != null && systemVoices().isNotEmpty()
        return ProviderHealth(healthy = healthy, providerId = id)
    }

    override fun release() {
        runCatching { tts?.shutdown() }
        tts = null
        speakingUtterances.clear()
    }

    // ───────────────────────────────────────────────── internal

    private val voiceCache = mutableListOf<android.speech.tts.Voice>()

    private fun systemVoices(): List<android.speech.tts.Voice> {
        val engine = tts ?: return emptyList()
        return voiceCache.ifEmpty {
            engine.voices?.filter { voice ->
                isEligibleOfflineSystemVoice(
                    networkRequired = voice.isNetworkConnectionRequired(),
                    notInstalled = voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                )
            }?.also { voiceCache.addAll(it) } ?: emptyList()
        }
    }

    private fun localeFor(language: String, voiceId: String?): Locale {
        voiceId?.let { id ->
            systemVoices().firstOrNull { it.name == id }?.locale?.let { return it }
        }
        return when {
            language.startsWith("ar") -> Locale.forLanguageTag("ar-EG")
            language.startsWith("en") -> Locale.US
            else -> Locale.forLanguageTag(language)
        }
    }
}
