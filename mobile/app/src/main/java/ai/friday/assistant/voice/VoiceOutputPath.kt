package ai.friday.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import ai.friday.assistant.SpeechBridge
import ai.friday.assistant.body.StreamingTts
import ai.friday.assistant.body.VocabularyStore
import ai.friday.assistant.voice.provider.VoiceSynthesisParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

private const val TAG = "VoiceOutputPath"

internal fun createVoiceHabitatSynthesisFailureReport(providerId: String? = null): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "VOICE_SYNTH",
        operation = "synthesize",
        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
        category = ai.friday.assistant.failure.FailureCategory.TTS,
        message = "Isolated voice synthesis did not produce validated audio.",
        source = "VoiceOrganismHost",
        cause = providerId?.filter { it.isLetterOrDigit() || it in "-_." }?.take(64),
        dependency = "voice-habitat",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
    )

internal fun createVoiceHabitatFallbackReport(providerId: String? = null): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "VOICE_SYNTH",
        operation = "synthesize_fallback",
        severity = ai.friday.assistant.failure.FailureSeverity.DEGRADED,
        category = ai.friday.assistant.failure.FailureCategory.TTS,
        message = "Preferred voice provider failed; offline system TTS fallback produced audio.",
        source = "VoiceOrganismHost",
        cause = providerId?.filter { it.isLetterOrDigit() || it in "-_." }?.take(64),
        dependency = "voice-habitat",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = ai.friday.assistant.failure.RecoveryAction.FALLBACK
    )

internal fun createVoiceHabitatRecognitionFailureReport(providerId: String? = null): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "VOICE_ASR",
        operation = "recognize",
        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
        category = ai.friday.assistant.failure.FailureCategory.MODEL,
        message = "Isolated speech recognition failed to return a valid transcript.",
        source = "VoiceOrganismHost",
        cause = providerId?.filter { it.isLetterOrDigit() || it in "-_." }?.take(64),
        dependency = "voice-habitat",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
    )


internal fun shouldPropagateVoiceOutputError(error: Throwable): Boolean =
    error is VirtualMachineError || error is ThreadDeath

internal fun audioTrackPlaybackCompleted(
    totalFrames: Int,
    playedFrames: Int,
    utteranceStillCurrent: Boolean
): Boolean = !utteranceStillCurrent || (totalFrames > 0 && playedFrames >= totalFrames)


internal fun createVoiceOutputFailureReport(
    cause: String,
    fallbackUsed: Boolean
): ai.friday.assistant.failure.FailureReport =
    ai.friday.assistant.failure.FailureReport(
        subsystem = "TTS",
        operation = if (fallbackUsed) "speak_fallback" else "speak",
        severity = if (fallbackUsed)
            ai.friday.assistant.failure.FailureSeverity.DEGRADED
        else ai.friday.assistant.failure.FailureSeverity.ERROR,
        category = ai.friday.assistant.failure.FailureCategory.TTS,
        message = if (fallbackUsed)
            "Voice habitat synthesis failed; legacy streaming TTS fallback was selected"
        else "Voice output failed and no safe fallback completed",
        source = "VoiceOutputPath",
        cause = cause.filterNot(Char::isISOControl).take(240),
        dependency = "voice-habitat",
        recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
        recoveryAction = if (fallbackUsed)
            ai.friday.assistant.failure.RecoveryAction.FALLBACK
        else ai.friday.assistant.failure.RecoveryAction.RETRY
    )


/**
 * R2 — the app-side voice output path.
 *
 * This is where the nervous system actually *speaks*: text is segmented per
 * sentence, each sentence is synthesized by the `:voice` habitat (the
 * isolated process that owns the native models), and the returned WAV is
 * played through [AudioTrack]. The legacy in-process [StreamingTts] remains
 * as the per-sentence fallback — the body still answers even if the habitat
 * is not yet ready. The default provider is Android's existing
 * SystemTtsVoiceProvider; neural providers remain available only through an
 * explicitly selected voice profile.
 *
 * The habitat and the app share a UID, so the WAV crosses the boundary as a
 * file read from [VoiceOrganismHost.VoiceAudio.audioFile] — no Binder size cap.
 */
class VoiceOutputPath(
    private val host: VoiceOrganismHost,
    private val context: Context,
    private val scope: CoroutineScope,
    private val fallback: StreamingTts? = null,
    private val profileStore: VoiceProfileStore,
    private val onFailure: (ai.friday.assistant.failure.FailureReport) -> Unit = {}
) {

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    // Normalized RMS from the PCM window currently reaching AudioTrack. This is
    // presentation telemetry, not speech recognition or a phoneme/viseme claim.
    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    @Volatile private var nativePlaybackActive = false
    @Volatile private var activeUtteranceToken: Any? = null
    @Volatile private var activeStream: StreamSession? = null
    @Volatile private var job: Job? = null
    @Volatile private var lastHabitatFailure: String? = null

    class StreamSession internal constructor(
        internal val token: Any,
        internal val channel: Channel<String>,
        internal val segmenter: IncrementalSentenceSegmenter
    )

    init {
        // The legacy fallback queues TTS asynchronously. Mirror its actual
        // playback callback state rather than the speak() enqueue call.
        fallback?.let { fallbackPath ->
            scope.launch {
                fallbackPath.isSpeaking.collect { active ->
                    if (!nativePlaybackActive) _isSpeaking.value = active
                }
            }
        }
    }

    /** Speak [text] through the habitat, per sentence, with legacy fallback. */
    @Synchronized
    fun speak(text: String, language: String? = null, voiceId: String? = null, vocabulary: VocabularyStore? = null) {
        if (text.isBlank()) return
        interrupt()
        val profile = systemTtsReplyProfile(profileStore.get(DefaultFridayVoiceProfile.id) ?: DefaultFridayVoiceProfile)
        val lang = language ?: profile.language
        val utteranceToken = Any()
        activeUtteranceToken = utteranceToken
        lastHabitatFailure = null
        val myJob = scope.launch(start = CoroutineStart.LAZY) {
            if (!isCurrentUtterance(utteranceToken)) return@launch
            _isSpeaking.value = true
            try {
                for (segment in segment(text)) {
                    if (!isCurrentUtterance(utteranceToken)) break
                    val segmentLanguage = if (containsArabic(segment)) "ar-EG" else lang
                    val spoken = habitatSpeak(
                        segment, segmentLanguage, voiceId ?: profile.preferredVoice,
                        profile, vocabulary, utteranceToken
                    )
                    if (!isCurrentUtterance(utteranceToken)) break
                    if (!spoken && fallback != null && profile.referenceAudioPath.isNullOrBlank()) {
                        reportHabitatFailure(lastHabitatFailure ?: "Voice habitat returned no playable audio.", fallbackUsed = true)
                        SpeechBridge.updateStatus("audible speech fallback provider: legacy StreamingTts")
                        fallback.speakStreaming(segment, vocabulary ?: emptyVocabulary())
                    } else if (!spoken) {
                        val cause = lastHabitatFailure ?: "Voice habitat returned no playable audio."
                        reportHabitatFailure(
                            if (!profile.referenceAudioPath.isNullOrBlank())
                                "$cause; identity-preserving fallback was withheld."
                            else "$cause; no fallback provider is configured.",
                            fallbackUsed = false
                        )
                        SpeechBridge.updateStatus("VOICE OUTPUT FAILED: " + cause)
                        Log.w(TAG, "Voice habitat speech failed: $cause")
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Throwable) {
                if (shouldPropagateVoiceOutputError(e)) throw e
                val cause = e.message ?: e::class.java.simpleName
                reportHabitatFailure("Voice output pipeline threw: " + cause, fallbackUsed = false)
                SpeechBridge.updateStatus("VOICE OUTPUT FAILED: " + cause)
                Log.w(TAG, "voice output failed: " + cause)
            } finally {
                if (isCurrentUtterance(utteranceToken)) {
                    activeUtteranceToken = null
                    job = null
                    _isSpeaking.value = fallback?.isSpeaking?.value ?: false
                    _audioLevel.value = 0f
                }
            }
        }
        job = myJob
        myJob.start()
    }

    /**
     * Begin an incremental reply. Model token deltas are segmented into complete
     * speech chunks and queued while inference continues in the other process.
     */
    @Synchronized
    fun beginStream(
        language: String? = null,
        voiceId: String? = null,
        vocabulary: VocabularyStore? = null
    ): StreamSession {
        interrupt()
        val profile = profileStore.get(DefaultFridayVoiceProfile.id) ?: DefaultFridayVoiceProfile
        val lang = language ?: profile.language
        val token = Any()
        val session = StreamSession(token, Channel(Channel.UNLIMITED), IncrementalSentenceSegmenter())
        activeStream = session
        activeUtteranceToken = token
        lastHabitatFailure = null
        val myJob = scope.launch(start = CoroutineStart.LAZY) {
            if (!isCurrentUtterance(token)) return@launch
            _isSpeaking.value = true
            try {
                for (segment in session.channel) {
                    if (!isCurrentUtterance(token)) break
                    val segmentLanguage = if (containsArabic(segment)) "ar-EG" else lang
                    val spoken = habitatSpeak(
                        segment, segmentLanguage, voiceId ?: profile.preferredVoice,
                        profile, vocabulary, token
                    )
                    if (!isCurrentUtterance(token)) break
                    if (!spoken && fallback != null && profile.referenceAudioPath.isNullOrBlank()) {
                        reportHabitatFailure(lastHabitatFailure ?: "Voice habitat returned no playable audio.", fallbackUsed = true)
                        SpeechBridge.updateStatus("audible speech fallback provider: legacy StreamingTts")
                        fallback.speakStreaming(segment, vocabulary ?: emptyVocabulary())
                    } else if (!spoken) {
                        val cause = lastHabitatFailure ?: "Voice habitat returned no playable audio."
                        reportHabitatFailure(
                            if (!profile.referenceAudioPath.isNullOrBlank())
                                "$cause; identity-preserving fallback was withheld."
                            else "$cause; no fallback provider is configured.",
                            fallbackUsed = false
                        )
                        SpeechBridge.updateStatus("VOICE OUTPUT FAILED: " + cause)
                        Log.w(TAG, "Voice habitat speech failed: $cause")
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Throwable) {
                if (shouldPropagateVoiceOutputError(e)) throw e
                val cause = e.message ?: e::class.java.simpleName
                reportHabitatFailure("Streaming voice output pipeline threw: " + cause, fallbackUsed = false)
                SpeechBridge.updateStatus("VOICE OUTPUT FAILED: " + cause)
                Log.w(TAG, "streaming voice output failed: " + cause)
            } finally {
                if (isCurrentUtterance(token)) {
                    activeUtteranceToken = null
                    if (activeStream === session) activeStream = null
                    job = null
                    _isSpeaking.value = fallback?.isSpeaking?.value ?: false
                    _audioLevel.value = 0f
                }
            }
        }
        job = myJob
        myJob.start()
        return session
    }

    /** Append a model text delta; only complete sentences/clause chunks reach TTS. */
    @Synchronized
    fun appendStreamText(session: StreamSession, delta: String) {
        if (activeStream !== session || delta.isEmpty()) return
        session.segmenter.append(delta).forEach { session.channel.trySend(it) }
    }

    /** Flush the final incomplete sentence and let the speech queue drain. */
    @Synchronized
    fun finishStream(session: StreamSession) {
        if (activeStream !== session) return
        session.segmenter.finish()?.let { session.channel.trySend(it) }
        session.channel.close()
    }

    /** Cancel only the currently active stream session. */
    @Synchronized
    fun cancelStream(session: StreamSession) {
        if (activeStream === session) interrupt()
        else session.channel.close()
    }

    /** Stop playback and ask the habitat to cancel in-flight synthesis. */
    @Synchronized
    fun interrupt() {
        activeStream?.channel?.close()
        activeStream = null
        activeUtteranceToken = null
        nativePlaybackActive = false
        _isSpeaking.value = false
        _audioLevel.value = 0f
        runCatching { host.cancelVoice() }
        runCatching { fallback?.interrupt() }
        job?.cancel()
        job = null
    }

    private fun reportHabitatFailure(cause: String, fallbackUsed: Boolean) {
        runCatching { onFailure(createVoiceOutputFailureReport(cause, fallbackUsed)) }
    }

    private suspend fun habitatSpeak(
        segment: String,
        language: String,
        voiceId: String?,
        profile: VoiceProfile,
        vocabulary: VocabularyStore?,
        utteranceToken: Any
    ): Boolean {
        if (!isCurrentUtterance(utteranceToken)) return true
        // Only route through the habitat when it is bound and not failed; else
        // the caller falls through to the legacy path without blocking.
        val substrate = host.state.value
        if (substrate.state != VoiceOrganismHost.State.BOUND) {
            lastHabitatFailure = "Voice habitat is not bound (state=${substrate.state.name})."
            return false
        }
        if (host.voiceState.value == VoiceOrganismHost.VoiceState.FAILED) {
            lastHabitatFailure = "Voice habitat supervisor is in FAILED state."
            return false
        }

        val params = VoiceSynthesisParams(
            speechRate = profile.speechRate,
            pitch = profile.pitch,
            pronunciationHints = pronunciationHintsOf(segment, vocabulary),
            utteranceId = "utter_${System.currentTimeMillis()}",
            referenceAudioPath = profile.referenceAudioPath,
            preferredProvider = profile.preferredProvider
        )
        val audio = try {
            withContext(Dispatchers.IO) {
                host.synthesizeText(
                    text = segment,
                    language = language,
                    voiceId = voiceId,
                    params = params
                )
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lastHabitatFailure = "Voice habitat synthesis failed: " + (failure.message ?: failure::class.java.simpleName)
            return false
        } catch (failure: LinkageError) {
            lastHabitatFailure = "Voice habitat runtime is unavailable: " + (failure.message ?: failure::class.java.simpleName)
            return false
        } ?: run {
            lastHabitatFailure = "Voice habitat returned no synthesized audio."
            return false
        }

        if (!isCurrentUtterance(utteranceToken)) return true
        SpeechBridge.updateStatus("audible speech provider: " + audio.providerId)
        val played = try {
            withContext(Dispatchers.IO) {
                playWav(audio.audioFile, audio.sampleRate, audio.channels, utteranceToken)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lastHabitatFailure = "AudioTrack playback failed: " + (failure.message ?: failure::class.java.simpleName)
            false
        } catch (failure: LinkageError) {
            lastHabitatFailure = "AudioTrack runtime is unavailable: " + (failure.message ?: failure::class.java.simpleName)
            false
        }
        if (played) {
            lastHabitatFailure = null
            SpeechBridge.updateStatus("audible speech complete · provider: " + audio.providerId)
        } else {
            lastHabitatFailure = "AudioTrack playback failed for provider " + audio.providerId + "."
            SpeechBridge.updateStatus("audible speech failed · provider: " + audio.providerId)
        }
        return played
    }

    // ───────────────────────────────────────────────── playback

    private fun playWav(file: File, sampleRate: Int, channels: Int, utteranceToken: Any): Boolean {
        if (!isCurrentUtterance(utteranceToken)) return true
        val pcm = Pcm16WavReader.read(file, channels) ?: return false
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val channelMask = if (channels >= 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val bytesPerFrame = channels.coerceAtLeast(1) * 2
        val totalFrames = pcm.size / bytesPerFrame
        if (sampleRate <= 0 || totalFrames <= 0) return false
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding).coerceAtLeast(pcm.size)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(encoding)
                .setChannelMask(channelMask)
                .build())
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        return try {
            if (!isCurrentUtterance(utteranceToken)) return true
            var offset = 0
            while (offset < pcm.size) {
                val written = track.write(pcm, offset, pcm.size - offset)
                if (written <= 0) return false
                offset += written
            }
            track.play()
            nativePlaybackActive = true
            _isSpeaking.value = true
            val windowFrames = (sampleRate / 25).coerceAtLeast(1)
            val deadlineMs = android.os.SystemClock.elapsedRealtime() +
                (totalFrames.toLong() * 1000L / sampleRate) + 5_000L
            while (track.playState == AudioTrack.PLAYSTATE_PLAYING && isCurrentUtterance(utteranceToken)) {
                val playedFrames = track.playbackHeadPosition.coerceAtLeast(0).coerceAtMost(totalFrames)
                val firstFrame = (playedFrames - windowFrames).coerceAtLeast(0)
                val firstByte = firstFrame * bytesPerFrame
                val endByte = playedFrames * bytesPerFrame
                _audioLevel.value = pcmWindowLevel(pcm, firstByte, endByte)
                if (android.os.SystemClock.elapsedRealtime() > deadlineMs) return false
                Thread.sleep(20)
            }
            _audioLevel.value = 0f
            if (!isCurrentUtterance(utteranceToken)) return true
            val finalPlayedFrames = track.playbackHeadPosition.coerceAtLeast(0).coerceAtMost(totalFrames)
            if (!audioTrackPlaybackCompleted(totalFrames, finalPlayedFrames, utteranceStillCurrent = true)) {
                return false
            }
            try {
                track.stop()
            } catch (cleanup: Throwable) {
                if (shouldPropagateVoiceOutputError(cleanup)) throw cleanup
            }
            true
        } catch (e: Throwable) {
            if (shouldPropagateVoiceOutputError(e)) throw e
            Log.w(TAG, "playback failed: " + (e.message ?: e::class.java.simpleName))
            false
        } finally {
            try {
                track.release()
            } catch (cleanup: Throwable) {
                if (shouldPropagateVoiceOutputError(cleanup)) throw cleanup
            }
            if (isCurrentUtterance(utteranceToken)) {
                nativePlaybackActive = false
                _isSpeaking.value = fallback?.isSpeaking?.value ?: false
                _audioLevel.value = 0f
            }
        }
    }

    // ───────────────────────────────────────────────── segmentation + hints

    private fun isCurrentUtterance(token: Any): Boolean = activeUtteranceToken === token

    private fun containsArabic(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' || it in '\u08A0'..'\u08FF' }

    private fun segment(text: String): List<String> =
        text.trim()
            .split(Regex("(?<=[.!?。！？؟؛،])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private fun pronunciationHintsOf(segment: String, vocabulary: VocabularyStore?): Map<String, String> {
        if (vocabulary == null) return emptyMap()
        val hints = mutableMapOf<String, String>()
        for (word in segment.split(Regex("\\W+")).filter { it.isNotBlank() }) {
            vocabulary.getPronunciation(word, "en")?.let { hints[word] = it }
        }
        return hints
    }

    private fun emptyVocabulary(): VocabularyStore = VocabularyStore(context)
}


/** RMS amplitude for a little-endian PCM16 byte window, normalized for UI motion. */
internal fun pcmWindowLevel(pcm: ByteArray, startByte: Int, endByte: Int): Float {
    val start = startByte.coerceIn(0, pcm.size).let { if (it % 2 == 0) it else it - 1 }
    val end = endByte.coerceIn(start, pcm.size).let { if (it % 2 == 0) it else it - 1 }
    if (end <= start) return 0f
    var sumSquares = 0.0
    var count = 0
    var index = start
    while (index + 1 < end) {
        val sample = (((pcm[index + 1].toInt() shl 8) or (pcm[index].toInt() and 0xFF))).toShort().toInt()
        val normalized = sample / 32768.0
        sumSquares += normalized * normalized
        count++
        index += 2
    }
    if (count == 0) return 0f
    return (sqrt(sumSquares / count) * 3.5).toFloat().coerceIn(0f, 1f)
}
