package ai.friday.assistant.voice

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Process
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import ai.friday.assistant.voice.provider.SherpaTtsVoiceProvider
import ai.friday.assistant.voice.provider.SystemTtsVoiceProvider
import ai.friday.assistant.voice.provider.VoiceProvider
import ai.friday.assistant.voice.provider.VoiceProviderRegistry
import ai.friday.assistant.voice.provider.VoiceProviderSelector
import ai.friday.assistant.voice.provider.VoiceSynthesisParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import ai.friday.assistant.symbiosis.NanoSymbioticController
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "VoiceService"

/**
 * The `:voice` process — the mutated environment that owns voice inference.
 *
 * R1 was a supervised placeholder (tone bytes proving the boundary). R2 hosts
 * the real providers:
 *
 *   - [VoiceProviderRegistry] (optional provisioned Sherpa packs + Android system TTS),
 *   - [VoiceProviderSelector] (profile → provider, deterministic),
 *   - [VoiceModelManager] (lazy download / admission / lifecycle),
 *   - [VoiceFailureController] (classified failures cross IPC to the host).
 *
 * Every native inference call is routed through [VoiceScheduler] so at most one
 * runs at a time (the same serialization discipline that prevented the old
 * in-process native engines from starving each other). A crash inside a
 * provider kills ONLY this process; the host detects Binder death and rebuilds.
 */
class VoiceService : Service() {

    private val scheduler = VoiceScheduler("voice-inference")
    private val startRealtime = SystemClock.elapsedRealtime()
    private val voicePid = Process.myPid()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeRecognitionTrace = AtomicReference<JSONArray?>(null)

    private fun recordRecognitionTrace(stage: String, detail: JSONObject) {
        val trace = activeRecognitionTrace.get() ?: return
        synchronized(trace) {
            trace.put(JSONObject()
                .put("atEpochMs", System.currentTimeMillis())
                .put("stage", stage)
                .put("detail", detail))
        }
    }

    private fun copyRecognitionTrace(trace: JSONArray): JSONArray = synchronized(trace) {
        JSONArray().also { copy -> for (index in 0 until trace.length()) copy.put(trace.getJSONObject(index)) }
    }

    private lateinit var registry: VoiceProviderRegistry
    private lateinit var selector: VoiceProviderSelector
    private lateinit var modelManager: VoiceModelManager
    private lateinit var moonshineSpeechInput: MoonshineSpeechInput
    private lateinit var symbiosis: NanoSymbioticController
    private lateinit var failureController: VoiceFailureController
    private lateinit var providers: List<VoiceProvider>

    override fun onCreate() {
        super.onCreate()
        failureController = VoiceFailureController { report -> Log.w(TAG, report.message) }
        // Voice is its own resource habitat. It measures the physical phone,
        // learns from synthesis outcomes, and gates expensive voice-model loads.
        val voiceStorage = File(filesDir, "voice").apply { mkdirs() }
        symbiosis = NanoSymbioticController(this, voiceStorage)
        symbiosis.start(scope)
        modelManager = VoiceModelManager(
            context = this,
            governor = null,
            scope = scope,
            admissionGate = { entry ->
                val admission = symbiosis.admitVoiceModel(
                    modelBytes = entry.expectedRamMb * 1024L * 1024L,
                    requestedContextTokens = 512
                )
                val resources = runCatching { symbiosis.resourceSnapshot() }.getOrNull()
                // Mirror the existing policy's 1.08 model-byte working-set estimate
                // and ceil(contextTokens * 0.06) scratch charge for reporting only.
                val residentWeightMb = (entry.expectedRamMb.toLong() * 108L + 99L) / 100L
                val reportedContextTokens = admission.contextTokens.takeIf { it > 0 } ?: 512
                val contextScratchMb = (reportedContextTokens.toLong() * 6L + 99L) / 100L
                recordRecognitionTrace("moonshine.admission", JSONObject()
                    .put("modelId", entry.id)
                    .put("modelSizeMb", entry.sizeMb)
                    .put("expectedRamMb", entry.expectedRamMb)
                    .put("residentWeightMb", residentWeightMb)
                    .put("allowed", admission.allowed)
                    .put("requiredMemoryMb", admission.requiredMemoryMb)
                    .put("requestedContextTokens", 512)
                    .put("admittedContextTokens", admission.contextTokens)
                    .put("planAdaptiveReserveMb", admission.plan.memoryReserveMb)
                    .put("runtimeOverheadMb", 192)
                    .put("contextScratchMb", contextScratchMb)
                    .put("effectiveAdmissionReserveMb", (admission.requiredMemoryMb - residentWeightMb - contextScratchMb - 192L).coerceAtLeast(0L))
                    .put("rawHostAvailableMemoryMb", resources?.rawAvailableMemoryMb ?: -1L)
                    .put("resourceSnapshotHeadroomMb", resources?.availableMemoryMb ?: -1L)
                    .put("reason", admission.reason)
                )
                if (admission.allowed) null else admission.reason
            },
            onFailure = { report -> Log.w(TAG, report.message) }
        )
        moonshineSpeechInput = MoonshineSpeechInput(modelManager)
        registry = VoiceProviderRegistry().apply {
            // Keep Kokoro available as the higher-quality optional voice.
            register(
                SherpaTtsVoiceProvider(modelManager, VoiceModelManifest.kokoroEnInt8, id = "sherpa"),
                priority = VoiceProviderRegistry.HIGH_PRIORITY + 10
            )
            register(
                SherpaTtsVoiceProvider(modelManager, VoiceModelManifest.nabraArabicInt8, id = "sherpa-arabic"),
                priority = VoiceProviderRegistry.HIGH_PRIORITY
            )
            // Optional zero-shot English voice cloning; model weights are fetched
            // on first use and remain isolated in the :voice process.
            register(
                SherpaTtsVoiceProvider(modelManager, VoiceModelManifest.pocketTtsEnInt8, id = "pocket"),
                priority = VoiceProviderRegistry.HIGH_PRIORITY + 20
            )
            register(SystemTtsVoiceProvider(this@VoiceService), priority = VoiceProviderRegistry.DEFAULT_PRIORITY)
        }
        selector = VoiceProviderSelector(registry)
        providers = registry.all()
        providers.forEach { p ->
            scope.launch {
                try {
                    p.initialize(this@VoiceService)
                } catch (e: Throwable) {
                    Log.w(TAG, "provider ${p.id} init failed: ${e.message}")
                }
            }
        }
        Log.i(TAG, ":voice habitat ready (pid=$voicePid), providers=${providers.map { it.id }}")
    }

    override fun onBind(intent: Intent): IBinder = VoiceStub(scheduler, startRealtime, voicePid, this)

    override fun onDestroy() {
        providers.forEach { runCatching { it.release() } }
        scheduler.close()
        scope.cancel()
        super.onDestroy()
    }

    private class VoiceStub(
        private val scheduler: VoiceScheduler,
        private val startRealtime: Long,
        private val voicePid: Int,
        private val service: VoiceService
    ) : IVoiceService.Stub() {

        private val synthesisGeneration = AtomicLong(0)
        private val recognitionGeneration = AtomicLong(0)

        override fun ping(): Long = SystemClock.elapsedRealtime()

        override fun synthesize(text: String, language: String, voiceId: String, optionsJson: String, outPath: String): String {
            if (text.isBlank()) {
                return json(false, error = "empty text")
            }
            val generation = synthesisGeneration.incrementAndGet()
            val params = parseOptions(optionsJson)
            val profile = ai.friday.assistant.voice.DefaultFridayVoiceProfile.copy(
                language = language.ifBlank { "en" },
                preferredProvider = if (!params.referenceAudioPath.isNullOrBlank()) "pocket" else defaultVoiceProviderForLanguage(language, params.preferredProvider),
                preferredVoice = if (!params.referenceAudioPath.isNullOrBlank()) "reference" else voiceId.ifBlank { null },
                fallbackProviders = if (params.referenceAudioPath.isNullOrBlank()) listOf("system") else emptyList(),
                speechRate = params.speechRate,
                pitch = params.pitch,
                pronunciation = params.pronunciationHints
            )
            val selection = service.selector.select(profile)
            val result = CompletableDeferred<String>()
            // Serialized inference: one synthesis at a time in the habitat.
            // If a downloadable neural model is absent/unavailable, make one
            // bounded attempt with Android's already-installed system TTS.
            // Reference-conditioned voice requests never silently change identity.
            val accepted = scheduler.submit {
                if (synthesisGeneration.get() != generation) {
                    result.complete(json(false, error = "synthesis cancelled"))
                    return@submit
                }
                val primary = when (selection) {
                    is VoiceProviderSelector.Selection.Selected ->
                        runSynthesis(selection.provider, selection.voice?.id, text, language, params, outFile(outPath))
                    is VoiceProviderSelector.Selection.Fallback ->
                        runSynthesis(selection.provider, selection.voice?.id, text, language, params, outFile(outPath))
                    is VoiceProviderSelector.Selection.Failure ->
                        json(false, error = selection.reason)
                }
                val primaryProviderId = when (selection) {
                    is VoiceProviderSelector.Selection.Selected -> selection.provider.id
                    is VoiceProviderSelector.Selection.Fallback -> selection.provider.id
                    is VoiceProviderSelector.Selection.Failure -> ""
                }
                val primarySucceeded = runCatching { JSONObject(primary).optBoolean("success", false) }.getOrDefault(false)
                if (synthesisGeneration.get() != generation) {
                    result.complete(json(false, error = "synthesis cancelled"))
                } else if (!shouldAttemptSystemTtsFallback(primaryProviderId, primarySucceeded, params.referenceAudioPath)) {
                    result.complete(primary)
                } else {
                    val systemProvider = service.registry.get("system")
                    if (systemProvider == null) {
                        result.complete(primary)
                    } else if (synthesisGeneration.get() != generation) {
                        result.complete(json(false, error = "synthesis cancelled"))
                    } else {
                        val outputFile = outFile(outPath)
                        outputFile.delete()
                        Log.w(TAG, "Primary voice provider $primaryProviderId failed; trying offline system TTS")
                        val fallback = runSynthesis(systemProvider, null, text, language, params, outputFile)
                        if (runCatching { JSONObject(fallback).optBoolean("success", false) }.getOrDefault(false)) {
                            // Preserve the recovery event across Binder so the app-process
                            // supervisor can publish it to Friday's canonical failure surface.
                            val recovered = runCatching {
                                JSONObject(fallback)
                                    .put("fallbackUsed", true)
                                    .put("primaryProvider", primaryProviderId)
                                    .toString()
                            }.getOrDefault(fallback)
                            result.complete(recovered)
                        } else {
                            val combined = runCatching {
                                JSONObject(fallback)
                                    .put("primaryProvider", primaryProviderId)
                                    .put("primaryError", JSONObject(primary).optString("error", "primary synthesis failed"))
                                    .toString()
                            }.getOrDefault(fallback)
                            result.complete(combined)
                        }
                    }
                }
            }
            if (!accepted) return json(false, error = "voice scheduler closed")
            // First synthesis may download the model; allow generous time, but
            // cancel() will abort the wait (the provider flags cancellation).
            val jsonResult = kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(TimeUnit.MINUTES.toMillis(6)) {
                    result.await()
                }
            }
            return jsonResult ?: json(false, error = "synthesis timeout")
        }

        override fun cancel(): Boolean {
            recognitionGeneration.incrementAndGet()
            // Invalidate the current request before stopping providers. A failed
            // in-flight model must never start a fallback after the owner cancels.
            synthesisGeneration.incrementAndGet()
            var any = false
            service.providers.forEach { runCatching { it.cancel(); any = true } }
            return any
        }

        override fun recognizeWav(localeTag: String, wavPath: String): String {
            val trace = JSONArray()
            service.activeRecognitionTrace.set(trace)
            fun response(success: Boolean, error: String? = null, text: String? = null): String {
                val payload = JSONObject()
                    .put("success", success)
                    .put("provider", "sherpa-onnx-moonshine-v2")
                    .put("offline", true)
                    .put("language", localeTag)
                    .put("trace", service.copyRecognitionTrace(trace))
                if (text != null) payload.put("text", text)
                if (error != null) payload.put("error", error)
                service.activeRecognitionTrace.compareAndSet(trace, null)
                return payload.toString()
            }

            service.recordRecognitionTrace("moonshine.request_received", JSONObject()
                .put("locale", localeTag)
                .put("wavPathProvided", wavPath.isNotBlank())
                .put("voiceProcessPid", service.voicePid)
            )
            val selected = MoonshineModelSelection.forLocale(localeTag)
                ?: return response(false, "No local speech model is configured for $localeTag")
            val wav = runCatching { File(wavPath).canonicalFile }.getOrNull()
                ?: return response(false, "Invalid audio path")
            val cacheRoot = runCatching { service.cacheDir.canonicalFile }.getOrNull()
                ?: return response(false, "Audio cache unavailable")
            if (!wav.path.startsWith(cacheRoot.path + File.separator) || !wav.isFile || wav.length() !in 44..1_000_000) {
                return response(false, "Audio file is outside the allowed cache or exceeds the size limit")
            }
            service.recordRecognitionTrace("moonshine.wav_validated", JSONObject()
                .put("bytes", wav.length())
                .put("modifiedAt", wav.lastModified())
                .put("modelId", selected.id)
                .put("expectedRamMb", selected.expectedRamMb)
            )
            val generation = recognitionGeneration.incrementAndGet()
            val result = CompletableDeferred<String>()
            val accepted = scheduler.submit {
                if (recognitionGeneration.get() != generation) {
                    result.complete(response(false, "recognition cancelled"))
                    return@submit
                }
                service.recordRecognitionTrace("moonshine.scheduler_started", JSONObject()
                    .put("schedulerCompleted", service.scheduler.completed)
                    .put("maxConcurrent", service.scheduler.maxConcurrencyObserved)
                )
                val recognition = runCatching {
                    kotlinx.coroutines.runBlocking {
                        service.moonshineSpeechInput.transcribeWav(wav, selected) { stage, detail ->
                            service.recordRecognitionTrace(stage, detail)
                        }.getOrThrow()
                    }
                }
                val payload = recognition.fold(
                    onSuccess = { text ->
                        service.recordRecognitionTrace("moonshine.service_result", JSONObject()
                            .put("success", true)
                            .put("transcriptPresent", text.isNotBlank())
                            .put("transcriptCharacters", text.length)
                        )
                        response(true, text = text)
                    },
                    onFailure = { failure ->
                        service.recordRecognitionTrace("moonshine.service_result", JSONObject()
                            .put("success", false)
                            .put("errorType", failure.javaClass.name)
                            .put("error", failure.message ?: "Local speech recognition failed")
                        )
                        response(false, failure.message ?: "Local speech recognition failed")
                    }
                )
                result.complete(
                    if (recognitionGeneration.get() == generation) payload
                    else response(false, "recognition cancelled")
                )
            }
            if (!accepted) return response(false, "voice scheduler closed")
            return kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(TimeUnit.MINUTES.toMillis(6)) { result.await() }
                    ?: response(false, "local recognition timed out after 6 minutes")
            }
        }

        override fun ensureVadModel(): String {
            val entry = VoiceModelManifest.sileroVadInt8
            val acquired = kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(TimeUnit.SECONDS.toMillis(45)) {
                    service.modelManager.acquire(entry)
                }
            } ?: return ""
            val directory = acquired.getOrNull() ?: return ""
            val modelFile = File(directory, entry.modelFile)
            runCatching {
                service.modelManager.release(entry)
                service.modelManager.unload(entry)
            }
            return modelFile.takeIf { it.isFile }?.absolutePath ?: ""
        }

        override fun getCapabilities(): String {
            val providersArr = JSONArray()
            service.registry.all().forEach { p ->
                val cap = p.capabilities()
                providersArr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("languages", JSONArray(cap.languages))
                        .put("voices", JSONArray(cap.voices.map { it.id }))
                        .put("quality", cap.quality.name)
                        .put("streaming", cap.streaming)
                        .put("cloning", cap.cloning)
                        .put("offline", cap.offline)
                        .put("memoryMb", cap.estimatedMemoryMb)
                        .put("modelSizeMb", cap.modelSizeMb)
                        .put("latencyMs", cap.estimatedLatencyMs)
                )
            }
            val modelsArr = JSONArray()
            VoiceModelManifest.ALL.forEach { entry ->
                val st = service.modelManager.statusFlow(entry.id).value
                modelsArr.put(
                    JSONObject()
                        .put("id", entry.id)
                        .put("state", st.state.name)
                        .put("present", st.present)
                        .put("memoryMb", st.memoryMb)
                )
            }
            return JSONObject()
                .put("providers", providersArr)
                .put("speechRecognition", JSONObject().put("provider", "sherpa-onnx-moonshine-v2").put("offline", true).put("languages", JSONArray(listOf("ar", "en"))))
                .put("models", modelsArr)
                .put("schedulerCompleted", service.scheduler.completed)
                .toString()
        }

        override fun getStatus(): String = buildString {
            append("pid=").append(voicePid)
            append(" uptimeMs=").append(SystemClock.elapsedRealtime() - startRealtime)
            append(" schedulerCompleted=").append(service.scheduler.completed)
            append(" schedulerMaxConcurrent=").append(service.scheduler.maxConcurrencyObserved)
            append(" providers=").append(service.registry.all().joinToString(",") { it.id })
            append(" models=").append(
                VoiceModelManifest.ALL.joinToString(",") { e ->
                    "${e.id}:${service.modelManager.statusFlow(e.id).value.state}"
                }
            )
        }

        override fun crashNow() {
            // The isolation proof. An uncaught exception on a thread kills ONLY
            // this process; the app process is untouched. Binder death detection
            // is cause-agnostic — a native SIGSEGV walks the same death path.
            Thread {
                Thread.currentThread().name = "voice-crash"
                throw RuntimeException("VOICE_SUBSTRATE_DEMO_CRASH pid=$voicePid")
            }.start()
        }

        // ─────────────────────────────────────────── helpers

        private fun runSynthesis(
            provider: VoiceProvider,
            voiceId: String?,
            text: String,
            language: String,
            params: VoiceSynthesisParams,
            outFile: File
        ): String {
            val t0 = SystemClock.elapsedRealtime()
            return try {
                // Initialize is idempotent and cheap when already done. Both the
                // init and the synthesis run under the scheduler thread.
                val result = kotlinx.coroutines.runBlocking {
                    runCatching { provider.initialize(service) }
                        .getOrElse { throw it }
                    provider.synthesize(text, language, voiceId, params, outFile)
                }
                val wallMs = SystemClock.elapsedRealtime() - t0
                service.symbiosis.recordOutcome(
                    organ = "voice_synthesis:${provider.id}",
                    succeeded = result.success,
                    latencyMs = wallMs,
                    peakMemoryMb = Debug.getPss().toLong().coerceAtLeast(0L) / 1024L
                )
                if (result.success) {
                    VoiceMetrics.recordSynthesis(provider.id, language, wallMs, result.durationMs, result.sampleRate)
                    json(true, sampleRate = result.sampleRate, channels = result.channels, durationMs = result.durationMs, providerId = provider.id)
                } else {
                    service.failureController.onSynthesisFailure(provider.id, result.error)
                    json(false, error = result.error ?: "synthesis failed")
                }
            } catch (e: Throwable) {
                service.symbiosis.recordOutcome(
                    organ = "voice_synthesis:${provider.id}",
                    succeeded = false,
                    latencyMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(0L),
                    peakMemoryMb = Debug.getPss().toLong().coerceAtLeast(0L) / 1024L
                )
                service.failureController.onSynthesisFailure(provider.id, e.message)
                json(false, error = e.message ?: "synthesis threw")
            }
        }

        private fun parseOptions(optionsJson: String): VoiceSynthesisParams {
            if (optionsJson.isBlank()) return VoiceSynthesisParams()
            return runCatching {
                val o = JSONObject(optionsJson)
                VoiceSynthesisParams(
                    speechRate = o.optDouble("speechRate", 1.0).toFloat().takeIf { it > 0 } ?: 1.0f,
                    pitch = o.optDouble("pitch", 1.0).toFloat().takeIf { it > 0 } ?: 1.0f,
                    pronunciationHints = emptyMap(),
                    utteranceId = o.optString("utteranceId", "voice_${System.currentTimeMillis()}"),
                    referenceAudioPath = o.optString("referenceAudioPath").takeIf { it.isNotBlank() && it != "null" },
                    preferredProvider = o.optString("preferredProvider").takeIf { it.isNotBlank() && it != "null" }
                )
            }.getOrDefault(VoiceSynthesisParams())
        }

        private fun outFile(outPath: String): File {
            if (outPath.isNotBlank()) {
                val f = File(outPath)
                f.parentFile?.mkdirs()
                return f
            }
            val f = File(service.cacheDir, "voice_synth_${System.currentTimeMillis()}.wav")
            f.parentFile?.mkdirs()
            return f
        }

        private fun json(
            success: Boolean,
            sampleRate: Int = 0,
            channels: Int = 1,
            durationMs: Long = 0,
            error: String? = null,
            providerId: String = "unknown"
        ): String = JSONObject()
            .put("success", success)
            .put("providerId", providerId)
            .put("sampleRate", sampleRate)
            .put("channels", channels)
            .put("durationMs", durationMs)
            .put("error", error ?: JSONObject.NULL)
            .toString()
    }
}
