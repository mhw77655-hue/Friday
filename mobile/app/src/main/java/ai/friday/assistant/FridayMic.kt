package ai.friday.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import ai.friday.assistant.voice.VoiceProsodyEvidence
import ai.friday.assistant.voice.VoiceProsodyExtractor
import ai.friday.assistant.voice.VoiceCaptureLimits
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt
import java.util.concurrent.Executors



/**
 * True when RMS endpointing must remain available alongside the optional VAD.
 * A loaded VAD that has not detected speech is not evidence that the input is
 * silence; retaining RMS fallback prevents a false-negative VAD from starving
 * the local and platform recognizers.
 */
internal fun shouldUseRmsEndpointing(
    vadAvailable: Boolean,
    vadDetectedSpeech: Boolean,
    completedSegmentsPending: Boolean
): Boolean = !vadAvailable || (!vadDetectedSpeech && !completedSegmentsPending)

/**
 * Raw microphone capture. Also keeps a rolling buffer of raw samples so the
 * tap-to-trigger / platform-STT path can re-attempt an utterance if the first
 * recognition session yields nothing.
 *
 * utteranceSamples() replaces a blind "last N seconds" window with real
 * energy-based endpointing: it marks where speech actually began (after a
 * period of silence) and returns audio from that point forward, instead of
 * a fixed trailing window that silently truncates the front of anything
 * longer than the window -- which is what was happening to any command
 * longer than ~3 seconds.
 */
object FridayMic {
    private const val SAMPLE_RATE = VoiceCaptureLimits.SAMPLE_RATE
    private const val BUFFER_SECONDS = VoiceCaptureLimits.MAX_UTTERANCE_SECONDS // bounded full-utterance capture
    private val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
    private val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

    // Energy-based endpointing thresholds. SPEECH_RMS_THRESHOLD is deliberately
    // conservative -- tune against real observed levels (diagnostics screen
    // showed idle-room levels around 4-20 and active speech around 50-80+).
    private const val SPEECH_RMS_THRESHOLD = 35
    private const val SILENCE_HANG_MS = 700L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _lastLevel = MutableStateFlow(0)
    val lastLevel: StateFlow<Int> = _lastLevel.asStateFlow()

    /**
     * Fired once per closed utterance: after a speech burst, SILENCE_HANG_MS
     * of quiet closes the utterance and this emits. Consumers use it as the
     * end-of-speech signal (e.g. BodyCoordinator SpeechEnd → platform STT). */
    private val _speechEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val speechEnded: SharedFlow<Unit> = _speechEnded.asSharedFlow()
    private val _completedUtterances = MutableSharedFlow<ShortArray>(extraBufferCapacity = 2)
    val completedUtterances: SharedFlow<ShortArray> = _completedUtterances.asSharedFlow()
    private val _latestProsodyEvidence = MutableStateFlow<VoiceProsodyEvidence?>(null)

    /** Consume one recent acoustic summary so it cannot leak into a later typed turn. */
    @Synchronized
    fun consumeLatestProsodyEvidence(maxAgeMs: Long = 15_000L): VoiceProsodyEvidence? {
        val evidence = _latestProsodyEvidence.value ?: return null
        _latestProsodyEvidence.value = null
        val age = System.currentTimeMillis() - evidence.capturedAtMs
        return evidence.takeIf { age in 0..maxAgeMs }
    }

    private fun emitCompletedUtterance(samples: ShortArray, detector: String) {
        VoiceListenTrace.event("utterance.completed", "detector=$detector; samples=${samples.size}; durationMs=${samples.size * 1000L / SAMPLE_RATE}")
        _latestProsodyEvidence.value = VoiceProsodyExtractor.extract(
            samples = samples,
            sampleRateHz = SAMPLE_RATE,
            capturedAtMs = System.currentTimeMillis()
        )
        _completedUtterances.tryEmit(samples)
        _speechEnded.tryEmit(Unit)
    }
    @Volatile private var vad: Vad? = null
    @Volatile private var vadModelPath: String? = null
    private val vadLock = Any()

    /** Load the checksum-verified Silero model; false keeps the RMS fallback active. */
    fun configureVad(modelPath: String?): Boolean {
        if (modelPath.isNullOrBlank()) return false
        val file = runCatching { File(modelPath).canonicalFile }.getOrNull()
            ?.takeIf { it.isFile && it.length() > 0L } ?: return false
        if (vadModelPath == file.absolutePath && vad != null) return true
        val candidate = runCatching {
            Vad(
                config = VadModelConfig(
                    sileroVadModelConfig = SileroVadModelConfig(
                        model = file.absolutePath,
                        threshold = 0.45f,
                        minSilenceDuration = 0.45f,
                        minSpeechDuration = 0.20f,
                        windowSize = 512,
                        maxSpeechDuration = VoiceCaptureLimits.MAX_UTTERANCE_SECONDS.toFloat()
                    ),
                    sampleRate = SAMPLE_RATE,
                    numThreads = 1,
                    provider = "cpu",
                    debug = false
                )
            )
        }.getOrElse {
            android.util.Log.w("FridayMic", "Silero VAD initialization failed; retaining RMS endpointing: ${it.message}")
            return false
        }
        synchronized(vadLock) {
            val previous = vad
            vad = candidate
            vadModelPath = file.absolutePath
            runCatching { previous?.release() }
        }
        android.util.Log.i("FridayMic", "Silero VAD ready (${file.length()} bytes, 16 kHz)")
        return true
    }

    private var job: Job? = null
    private val releaseExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FridayMicRelease").apply { isDaemon = true }
    }
    private var audioRecord: AudioRecord? = null

    /** Snapshot the live recorder and Android's competing recording clients for one Listen trace. */
    fun recordListenTraceSnapshot(context: Context, phase: String) {
        val record = synchronized(this) { audioRecord }
        VoiceListenTrace.event(
            "capture.audio_record_snapshot",
            "phase=$phase; fridayMicRecording=${_isRecording.value}; audioRecordPresent=${record != null}; state=${record?.state ?: -1}; recordingState=${record?.recordingState ?: -1}; audioSessionId=${record?.audioSessionId ?: -1}; sampleRate=${record?.sampleRate ?: SAMPLE_RATE}; lastLevel=${_lastLevel.value}"
        )
        VoiceListenTrace.recordActiveRecordingClients(context, phase)
    }

    private val bufferLock = Any()
    private val ringBuffer = ShortArray(SAMPLE_RATE * BUFFER_SECONDS)
    private var writePos = 0
    private var filled = false

    private var speechStartPos: Int? = null
    private var lastSpeechAtMs = 0L

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(scope: CoroutineScope) {
        VoiceListenTrace.event(
            "capture.friday_mic_start",
            "recording=${_isRecording.value}; recorderPresent=${audioRecord != null}"
        )
        // MainActivity and BodyCoordinator may both request the same process
        // microphone during startup. Serialize acquisition so they can never
        // open competing AudioRecord instances.
        if (_isRecording.value || audioRecord != null) return

        val minBufSize = runCatching {
            AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        }.getOrDefault(-1)
        if (minBufSize <= 0) {
            VoiceListenTrace.fail("audio_record_min_buffer_failed", "AudioRecord.getMinBufferSize returned $minBufSize")
            _lastLevel.value = -1
            return
        }

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                minBufSize * 2
            )
        } catch (failure: SecurityException) {
            VoiceListenTrace.fail("audio_record_create_denied", failure.message ?: failure.javaClass.simpleName)
            _lastLevel.value = -1
            return
        } catch (failure: IllegalStateException) {
            VoiceListenTrace.fail("audio_record_create_failed", failure.message ?: failure.javaClass.simpleName)
            _lastLevel.value = -1
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            VoiceListenTrace.fail("audio_record_not_initialized", "AudioRecord.state=${record.state}; expected=${AudioRecord.STATE_INITIALIZED}")
            runCatching { record.release() }
            _lastLevel.value = -1
            return
        }

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                VoiceListenTrace.fail("audio_record_start_state_failed", "recordingState=${record.recordingState}; expected=${AudioRecord.RECORDSTATE_RECORDING}")
                runCatching { record.stop() }
                runCatching { record.release() }
                _lastLevel.value = -1
                return
            }
        } catch (failure: SecurityException) {
            VoiceListenTrace.fail("audio_record_start_denied", failure.message ?: failure.javaClass.simpleName)
            runCatching { record.release() }
            _lastLevel.value = -1
            return
        } catch (failure: IllegalStateException) {
            VoiceListenTrace.fail("audio_record_start_failed", failure.message ?: failure.javaClass.simpleName)
            runCatching { record.release() }
            _lastLevel.value = -1
            return
        }

        audioRecord = record
        _isRecording.value = true
        VoiceListenTrace.event(
            "capture.audio_record_started",
            "state=${record.state}; recordingState=${record.recordingState}; sampleRate=${record.sampleRate}; requestedSampleRate=$SAMPLE_RATE; bufferBytes=${minBufSize * 2}"
        )

        job = scope.launch(Dispatchers.Default, start = CoroutineStart.ATOMIC) {
            try {
                // Sherpa Silero's recommended window is 512 samples at 16 kHz.
                val buffer = ShortArray(512)
                while (isActive) {
                    val read = try {
                        record.read(buffer, 0, buffer.size)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        VoiceListenTrace.fail("audio_record_read_exception", failure.javaClass.simpleName + ": " + (failure.message ?: "no message"))
                        -1
                    }
                    if (read < 0) {
                        VoiceListenTrace.fail("audio_record_read_failed", "AudioRecord.read returned $read")
                        _lastLevel.value = -1
                        break
                    }
                    if (read == 0) continue

                    var sum = 0.0
                    for (i in 0 until read) {
                        sum += buffer[i] * buffer[i].toDouble()
                    }
                    val rms = sqrt(sum / read)
                    _lastLevel.value = rms.toInt()
                    VoiceListenTrace.onAudioFrame(read, rms.toInt(), _lastLevel.value)

                    val now = System.currentTimeMillis()
                    val activeVad = synchronized(vadLock) { vad }
                    var usedVad = false
                    if (activeVad != null) {
                        try {
                            val normalized = FloatArray(read) { index -> buffer[index] / 32768.0f }
                            synchronized(vadLock) {
                                if (vad === activeVad) {
                                    activeVad.acceptWaveform(normalized)
                                    val vadDetectedSpeech = activeVad.isSpeechDetected()
                                    val completedSegmentsPending = !activeVad.empty()
                                    if (vadDetectedSpeech) {
                                        VoiceListenTrace.eventOnce("detection.silero_speech", "Silero isSpeechDetected=true")
                                        synchronized(bufferLock) {
                                            if (speechStartPos == null) speechStartPos = writePos
                                            lastSpeechAtMs = now
                                        }
                                    }
                                    while (!activeVad.empty()) {
                                        val segment = activeVad.front()
                                        val utterance = ShortArray(segment.samples.size) { index ->
                                            (segment.samples[index].coerceIn(-1.0f, 1.0f) * Short.MAX_VALUE)
                                                .toInt().toShort()
                                        }
                                        if (utterance.size >= SAMPLE_RATE / 5) {
                                            emitCompletedUtterance(utterance, "silero")
                                        } else {
                                            VoiceListenTrace.event("utterance.discarded_too_short", "detector=silero; samples=${utterance.size}; minimum=${SAMPLE_RATE / 5}")
                                        }
                                        activeVad.pop()
                                        synchronized(bufferLock) {
                                            speechStartPos = null
                                            lastSpeechAtMs = 0L
                                        }
                                    }
                                    // A constructed VAD is not proof that it detected speech.
                                    // Keep the measured RMS endpointing path alive while Silero
                                    // is idle or has not produced a segment; otherwise a healthy
                                    // but non-triggering VAD silently starves every STT provider.
                                    usedVad = !shouldUseRmsEndpointing(
                                        vadAvailable = true,
                                        vadDetectedSpeech = vadDetectedSpeech,
                                        completedSegmentsPending = completedSegmentsPending
                                    )
                                }
                            }
                        } catch (failure: Throwable) {
                            synchronized(vadLock) {
                                if (vad === activeVad) {
                                    vad = null
                                    vadModelPath = null
                                    runCatching { activeVad.release() }
                                }
                            }
                            VoiceListenTrace.eventOnce("detection.silero_failed", failure.javaClass.simpleName + ": " + (failure.message ?: "no message") + "; RMS fallback retained")
                            android.util.Log.w("FridayMic", "Silero VAD runtime failed; switching to RMS endpointing: ${failure.message}")
                        }
                    }
                    synchronized(bufferLock) {
                        if (!usedVad) {
                            if (rms > SPEECH_RMS_THRESHOLD) {
                                VoiceListenTrace.eventOnce("detection.rms_fallback_speech", "rms=${rms.toInt()}; threshold=$SPEECH_RMS_THRESHOLD")
                                if (speechStartPos == null) speechStartPos = writePos
                                lastSpeechAtMs = now
                            } else if (speechStartPos != null && now - lastSpeechAtMs > SILENCE_HANG_MS) {
                                val start = speechStartPos!!
                                val length = if (writePos >= start) writePos - start else ringBuffer.size - start + writePos
                                val utterance = ShortArray(minOf(length, ringBuffer.size))
                                for (i in utterance.indices) utterance[i] = ringBuffer[(start + i) % ringBuffer.size]
                                if (utterance.size >= SAMPLE_RATE / 5) {
                                    emitCompletedUtterance(utterance, "rms_fallback")
                                } else {
                                    VoiceListenTrace.event("utterance.discarded_too_short", "detector=rms_fallback; samples=${utterance.size}; minimum=${SAMPLE_RATE / 5}")
                                    // Preserve the endpoint event even when a very short utterance is discarded.
                                    _speechEnded.tryEmit(Unit)
                                }
                                speechStartPos = null
                            }
                        }
                        for (i in 0 until read) {
                            ringBuffer[writePos] = buffer[i]
                            writePos = (writePos + 1) % ringBuffer.size
                            if (writePos == 0) filled = true
                        }
                    }
                }
            } finally {
                synchronized(this@FridayMic) {
                    // Only the owner of the currently published recorder may
                    // release it. stop() can detach it while read() is blocked.
                    if (audioRecord === record) {
                        VoiceListenTrace.event("capture.audio_record_releasing", "state=${record.state}; recordingState=${record.recordingState}")
                        runCatching { record.stop() }
                        runCatching { record.release() }
                        audioRecord = null
                        job = null
                        _isRecording.value = false
                        synchronized(bufferLock) {
                            speechStartPos = null
                            lastSpeechAtMs = 0L
                        }
                    }
                }
            }
        }
    }

    /** Last ~10 seconds of raw audio, in chronological order (fallback / legacy). */
    fun recentSamples(): ShortArray = synchronized(bufferLock) {
        val size = if (filled) ringBuffer.size else writePos
        val out = ShortArray(size)
        if (!filled) {
            System.arraycopy(ringBuffer, 0, out, 0, writePos)
        } else {
            val tailLen = ringBuffer.size - writePos
            System.arraycopy(ringBuffer, writePos, out, 0, tailLen)
            System.arraycopy(ringBuffer, 0, out, tailLen, writePos)
        }
        out
    }

    /**
     * Audio from where the current/most recent utterance actually started,
     * not a blind trailing window. Falls back to recentSamples() if no
     * speech-start marker is available (e.g. called well after speech ended
     * and the silence-hang already closed it out).
     */
    fun utteranceSamples(): ShortArray = synchronized(bufferLock) {
        val start = speechStartPos ?: return recentSamples()
        val len = if (writePos >= start) writePos - start else ringBuffer.size - start + writePos
        val capped = minOf(len, ringBuffer.size)
        val out = ShortArray(capped)
        for (i in 0 until capped) {
            out[i] = ringBuffer[(start + i) % ringBuffer.size]
        }
        out
    }

    /** Non-blocking lifecycle hook for callers on Android's main thread. */
    fun stopAsync() {
        releaseExecutor.execute { stop() }
    }

    @Synchronized
    fun stop() {
        val activeJob = job
        job = null
        activeJob?.cancel()
        val record = audioRecord
        audioRecord = null
        if (record != null) {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
        _isRecording.value = false
        synchronized(vadLock) { runCatching { vad?.reset() } }
        synchronized(bufferLock) {
            speechStartPos = null
            lastSpeechAtMs = 0L
        }
    }
}
