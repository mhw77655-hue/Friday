package ai.friday.assistant.onefriday

import android.content.Context
import android.util.Log
import ai.friday.assistant.LocalTurnJournal
import ai.friday.assistant.cloud.CloudProvider
import ai.friday.assistant.companioncore.presence.CompanionCoreHolder
import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.cognitive.capability.CapabilityFabric
import ai.friday.assistant.turn.TurnContext
import ai.friday.assistant.latency.AckSpeech
import ai.friday.assistant.latency.LatencyLayer
import ai.friday.assistant.latency.WarmupEngine
import ai.friday.assistant.model.AndroidResourceSnapshot
import ai.friday.assistant.model.ResourceSnapshot
import ai.friday.assistant.symbiosis.NanoSymbioticController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong

/**
 * ONE-2-COMPOSITION: the phone's adapter.
 *
 * Everything android-bound lives on this side of the seam: the process Context,
 * the sqlite graph store, the neural embedder, the real battery/CPU reading, the
 * Companion Core's turn signals, the app-private turn journal, and the platform
 * speech engines.
 *
 * Note what is NOT here: any decision about what a turn means. This class is the
 * order of *supply*, and the phone supplies exactly what it supplies.
 */
class AndroidPlatformPorts(
    private val context: Context,
    override val storageDir: java.io.File,
    private val scope: CoroutineScope,
    private val memoryStore: ai.friday.assistant.body.MemoryStorePort,
    private val failureSurface: FailureSurface,
    private val modelBackend: ai.friday.assistant.model.ModelBackend,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val turnTraceStore: ai.friday.assistant.trace.TurnTraceStore? = null,
    private val threadTracker: ai.friday.assistant.threads.ThreadTracker? = null,
    private val provenanceLedger: ai.friday.assistant.memory.provenance.ProvenanceLedger? = null,
    private val adapterManifest: ai.friday.assistant.memory.provenance.AdapterManifest? = null,
    private val nanoSymbiosis: NanoSymbioticController? = null,
    private val deviceControlRouterProvider: () -> ai.friday.assistant.android.DeviceControlRouter? = { null },
    private val riskGateProvider: () -> ai.friday.assistant.android.RiskGate? = { null }
) : PlatformPorts {

    // Model loading, IPC, and generation streaming must never inherit the
    // Android UI dispatcher. Reuse the engine Job/exception handler while
    // moving the model manager's work to the IO pool.
    private val backgroundModelScope = CoroutineScope(scope.coroutineContext + Dispatchers.IO)

    // Numeric IDs are deliberately opaque and unique across process restarts.
    // They correlate privacy-bounded lifecycle records without storing message content.
    private val diagnosticExchangeIds = AtomicLong(java.util.concurrent.ThreadLocalRandom.current().nextLong(1L, Long.MAX_VALUE / 2))

    private val modelOperationalStore by lazy {
        ai.friday.assistant.cloud.JsonModelOperationalMemoryStore(
            java.io.File(storageDir, "memory/model-operational-memory.json"),
            nowMs = clock
        )
    }
    private val modelOperationalPersistenceLock = Any()
    private val durableModelOperationalMemory by lazy {
        ai.friday.assistant.cloud.ModelOperationalMemory().also { memory ->
            modelOperationalStore.load()?.let { snapshot ->
                runCatching { memory.restore(snapshot) }
            }
        }
    }

    override fun modelOperationalMemory(): ai.friday.assistant.cloud.ModelOperationalMemory =
        durableModelOperationalMemory

    @Synchronized
    override fun recordModelOperation(observation: ai.friday.assistant.cloud.ModelOperationObservation) {
        durableModelOperationalMemory.observe(observation)
        persistModelOperationalSnapshot()
    }

    @Synchronized
    override fun registerModelOperationalProfile(profile: ai.friday.assistant.cloud.ModelProfile) {
        durableModelOperationalMemory.register(profile)
        persistModelOperationalSnapshot()
    }

    private fun persistModelOperationalSnapshot() {
        // Do disk I/O off the request thread. Each queued write snapshots the
        // latest state when it executes, so older queued work cannot overwrite
        // a newer observation with a stale snapshot.
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            synchronized(modelOperationalPersistenceLock) {
                modelOperationalStore.save(durableModelOperationalMemory.snapshot())
            }
        }
    }

    override fun registerCapabilities(fabric: CapabilityFabric) {
        val deviceHealthResult = fabric.register(
            ai.friday.assistant.android.AndroidDeviceHealthSnapshotCapability {
                ai.friday.assistant.ScreenBridge.diagnosticsSnapshot()
            }
        )
        check(deviceHealthResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android device-health capability registration failed: $deviceHealthResult"
        }

        val systemProbeResult = fabric.register(
            ai.friday.assistant.android.AndroidSystemServiceProbeCapability {
                ai.friday.assistant.ScreenBridge.probeSystemServices()
            }
        )
        check(systemProbeResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android system-service probe registration failed: $systemProbeResult"
        }

        val result = fabric.register(
            ai.friday.assistant.android.AndroidMediaControlCapability(
                routerProvider = deviceControlRouterProvider,
                riskGateProvider = riskGateProvider
            )
        )
        check(result is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android media capability registration failed: $result"
        }

        val appLaunchResult = fabric.register(
            ai.friday.assistant.android.AndroidAppLaunchCapability(
                packageIsLaunchable = { packageName ->
                    runCatching {
                        ai.friday.assistant.reverseengineering.InstalledApplicationCatalog
                            .list(context).any { it.packageName == packageName }
                    }.getOrDefault(false)
                },
                foregroundVerifier = { packageName ->
                    ai.friday.assistant.ScreenBridge.isPackageForeground(packageName)
                },
                routerProvider = deviceControlRouterProvider,
                riskGateProvider = riskGateProvider
            )
        )
        check(appLaunchResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android app-launch capability registration failed: $appLaunchResult"
        }

        val packageInventoryResult = fabric.register(
            ai.friday.assistant.android.AndroidInstalledPackageInventoryCapability()
        )
        check(packageInventoryResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android package-inventory capability registration failed: $packageInventoryResult"
        }

        val appOpsResult = fabric.register(
            ai.friday.assistant.android.AndroidAppOpsAuditCapability()
        )
        check(appOpsResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android AppOps audit capability registration failed: $appOpsResult"
        }

        val remoteTabletResult = fabric.register(
            ai.friday.assistant.remoteadb.RemoteTabletCapability {
                ai.friday.assistant.remoteadb.RemoteAdbRuntime.get(context)
            }
        )
        check(remoteTabletResult is ai.friday.assistant.cognitive.capability.CapabilityRegistry.RegisterResult.Ok) {
            "Android remote-tablet capability registration failed: $remoteTabletResult"
        }
    }

    override fun modelScope(): CoroutineScope = backgroundModelScope

    override fun modelSelectionStore(): ai.friday.assistant.model.ModelSelectionStore =
        object : ai.friday.assistant.model.ModelSelectionStore {
            private val preferences by lazy {
                context.getSharedPreferences("friday_model_selection", Context.MODE_PRIVATE)
            }

            override fun importedModelVaultRoot(): java.io.File =
                java.io.File(context.filesDir, "models/imported")

            override fun readSelection(
                tier: ai.friday.assistant.model.ModelTier
            ): ai.friday.assistant.model.ModelSelectionStore.Selection? {
                val id = preferences.getString("model_id_${tier.name}", null) ?: return null
                val path = preferences.getString("model_path_${tier.name}", null) ?: return null
                return ai.friday.assistant.model.ModelSelectionStore.Selection(id, path)
            }

            override fun writeSelection(
                tier: ai.friday.assistant.model.ModelTier,
                selection: ai.friday.assistant.model.ModelSelectionStore.Selection
            ) {
                check(
                    preferences.edit()
                        .putString("model_id_${tier.name}", selection.modelId)
                        .putString("model_path_${tier.name}", selection.absolutePath)
                        .commit()
                ) { "Friday could not persist the selected local model." }
            }
        }

    /**
     * The phone's real reading of its own resources, taken live at admission
     * time. The old app wiring built exactly this governor; nothing about it
     * changed — it just moved behind the port.
     */
    override fun resourceSnapshot(): ResourceSnapshot {
        val base = nanoSymbiosis?.resourceSnapshot() ?: AndroidResourceSnapshot(context)
        val shizuku = ai.friday.assistant.model.ShizukuMemoryTelemetry.current() ?: return base
        return ai.friday.assistant.model.ShizukuAugmentedResourceSnapshot(base, shizuku)
    }

    override fun recordWorkloadOutcome(
        organ: String,
        succeeded: Boolean,
        latencyMs: Long,
        peakMemoryMb: Long
    ) {
        nanoSymbiosis?.recordOutcome(organ, succeeded, latencyMs, peakMemoryMb)
    }

    override fun nowMs(): Long = clock()

    override fun voiceProsodyEvidence(): ai.friday.assistant.voice.VoiceProsodyEvidence? =
        ai.friday.assistant.FridayMic.consumeLatestProsodyEvidence()

    override fun runTurnWork(block: () -> Unit) = LatencyLayer.dispatchTurnWork(block)

    override fun runLater(ms: Long, block: () -> Unit) = LatencyLayer.scheduleTurnWork(ms, block)

    override fun speakFastAck(text: String) = AckSpeech.fastSpeak(text)

    /** The same sink the app wired: sentence-streaming TTS when the body has
     *  attached, platform TTS otherwise. */
    override fun speakFullReply(text: String) = LatencyLayer.speakReplyText(text)

    override fun logTurn(fromFriday: Boolean, text: String) {
        val exchangeId = diagnosticExchangeIds.incrementAndGet()
        val startedAt = System.nanoTime()
        try {
            // Turn work is dispatched to LatencyLayer's background executor.
            // Do not let the turn advance as if persistence succeeded until the
            // private journal has acknowledged its fsynced append.
            LocalTurnJournal.logTurnDurably(fromFriday, text).get(2, TimeUnit.SECONDS)
            ai.friday.assistant.diagnostics.FridayTurnDiagnostics.record(
                exchangeId = exchangeId,
                stage = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Stage.DURABLE_RECORD_ACKNOWLEDGED,
                route = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Route.UNKNOWN,
                outcome = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.SUCCEEDED,
                elapsedMs = (System.nanoTime() - startedAt).coerceAtLeast(0L) / 1_000_000L,
                componentId = "local-turn-journal"
            )
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            ai.friday.assistant.diagnostics.FridayTurnDiagnostics.record(
                exchangeId = exchangeId,
                stage = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Stage.DURABLE_RECORD_FAILED,
                outcome = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.FAILED,
                elapsedMs = (System.nanoTime() - startedAt).coerceAtLeast(0L) / 1_000_000L,
                componentId = "local-turn-journal"
            )
            Log.e("FridayTurnJournal", "Interrupted while awaiting durable turn record", interrupted)
        } catch (error: Exception) {
            val timedOut = error is TimeoutException
            ai.friday.assistant.diagnostics.FridayTurnDiagnostics.record(
                exchangeId = exchangeId,
                stage = if (timedOut) ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Stage.DURABLE_RECORD_TIMED_OUT
                    else ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Stage.DURABLE_RECORD_FAILED,
                outcome = if (timedOut) ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.TIMED_OUT
                    else ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.FAILED,
                elapsedMs = (System.nanoTime() - startedAt).coerceAtLeast(0L) / 1_000_000L,
                componentId = "local-turn-journal"
            )
            Log.e("FridayTurnJournal", "Turn record was not durably acknowledged", error)
        }
    }

    override fun warmModel() {
        WarmupEngine.start()
        WarmupEngine.prime()
    }

    override fun cloudProviders(): List<CloudProvider> {
        // Every external reasoning request uses Friday's own OmniRoute runtime.
        // Direct provider API keys and independent cloud gateways are not part
        // of this route; OmniRoute enforces provider subscription/quota policy.
        return listOf(ai.friday.assistant.cloud.OmniRouteCloudProvider(
            ai.friday.assistant.cloud.OmniRouteCredentialStore(context),
            // Start on first authorized machine-side request; Settings is not
            // a prerequisite for using Friday's own embedded inference resource.
            runtimeReady = {
                ai.friday.assistant.runtime.OmniRouteRuntimeService.ensureStarted(context)
            }
        ))
    }

    /** Friday's machine-side Builder uses the same embedded, subscription-only OmniRoute runtime. */
    override fun builderCloudProviders(): List<ai.friday.assistant.cloud.NoAdditionalPaymentCloudProvider> =
        ai.friday.assistant.cloud.BuilderCloudProviderPolicy.configuredProviders(context)

    override fun hasLanguageModel(modelManager: ai.friday.assistant.model.ModelManager): Boolean =
        // Human-Friday conversation uses the isolated local inference backend.
        // The legacy activeProvider is intentionally HEURISTIC/NONE and is not
        // an authority for whether a user-selected offline GGUF exists.
        modelManager.hasSelectedLocalModel()

    /**
     * Read and update only the local last-interaction timestamp. Unknown
     * presence/away state remains null; it is never inferred from missing
     * sensor/runtime evidence or fabricated as an all-clear observation.
     */
    override fun sessionContext(): TurnContext {
        val now = clock()
        val preferences = context.getSharedPreferences("friday_turn_session", Context.MODE_PRIVATE)
        val lastInteraction = preferences.getLong("last_interaction_at_ms", 0L)
        val secondsSinceLastContact = lastInteraction.takeIf { it > 0L && now >= it }
            ?.let { (now - it) / 1_000L }
        preferences.edit().putLong("last_interaction_at_ms", now).apply()

        val calendar = Calendar.getInstance()
        calendar.timeInMillis = now
        return TurnContext(
            channel = TurnContext.Channel.ANDROID_APP,
            localHour = calendar.get(Calendar.HOUR_OF_DAY),
            secondsSinceLastContact = secondsSinceLastContact,
            wasAway = null,
            prosody = null
        )
    }

    override fun onUserSubmitted() {
        CompanionCoreHolder.instance()?.integration?.onUserSubmitted()
    }

    override fun onFastPathAck() {
        CompanionCoreHolder.instance()?.integration?.onFastPathAck()
    }

    override fun onFirstSegmentReady() {
        CompanionCoreHolder.instance()?.integration?.onFirstSegmentReady()
    }

    override fun onUtteranceCompleted() {
        CompanionCoreHolder.instance()?.integration?.onUtteranceCompleted()
    }

    /**
     * Reporting only: the port is where a host's failure channel is plugged in,
     * not where an event is handed back. The real [FailureSurface] aggregates and
     * deduplicates, so the `FailureEvent` it returns is deliberately dropped
     * here — a turn's outcome must not depend on what the reporter does with it.
     */
    override fun reportFailure(report: ai.friday.assistant.failure.FailureReport) {
        failureSurface.report(report)
    }

    override fun stores(): PlatformStores = AndroidPlatformStores(
        context = context,
        memoryStore = memoryStore,
        backend = modelBackend,
        traceStore = turnTraceStore,
        threads = threadTracker,
        provenance = provenanceLedger,
        adapters = adapterManifest,
        failureSurface = failureSurface,
        clock = clock
    )

    override fun failureSurface(): FailureSurface = failureSurface
}

/**
 * ONE-2-COMPOSITION: the store half of the phone's adapter.
 *
 * The android-bound stores in one readable place: sqlite fact graph, neural
 * embedder, keyword memory port, the process-wide capability registry, the real
 * local-model backend, the real speech synthesizer, and the local-only durable
 * stores (traces, threads, provenance, adapters). Every one of them is the
 * production class — this is a list of what the phone can offer, not a second
 * implementation of any of it.
 */
class AndroidPlatformStores(
    private val context: Context,
    private val memoryStore: ai.friday.assistant.body.MemoryStorePort,
    private val backend: ai.friday.assistant.model.ModelBackend,
    private val traceStore: ai.friday.assistant.trace.TurnTraceStore? = null,
    private val threads: ai.friday.assistant.threads.ThreadTracker? = null,
    private val provenance: ai.friday.assistant.memory.provenance.ProvenanceLedger? = null,
    private val adapters: ai.friday.assistant.memory.provenance.AdapterManifest? = null,
    private val failureSurface: FailureSurface? = null,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : PlatformStores {

    override fun graphStore(): ai.friday.assistant.memory.MemoryGraphStore =
        ai.friday.assistant.memory.AndroidMemoryGraphStore(context, clock = clock)

    override fun embeddingProvider(): ai.friday.assistant.memory.EmbeddingProvider =
        ai.friday.assistant.memory.UnavailableEmbeddingProvider(onUnavailable = { failure ->
            failureSurface?.report(
                ai.friday.assistant.failure.FailureReport(
                    subsystem = "MEMORY_EMBEDDING",
                    operation = "semantic_retrieval",
                    severity = ai.friday.assistant.failure.FailureSeverity.WARNING,
                    category = ai.friday.assistant.failure.FailureCategory.MODEL,
                    message = "On-device semantic embeddings are unavailable; lexical memory retrieval is active.",
                    source = "AndroidPlatformStores.embeddingProvider",
                    cause = failure.javaClass.name,
                    dependency = "Friday-owned on-device embedding model",
                    recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                )
            )
        })

    override fun memoryStore(): ai.friday.assistant.body.MemoryStorePort = memoryStore

    override fun capabilityRegistry(): ai.friday.assistant.capability.CapabilityRegistry =
        ai.friday.assistant.capability.CapabilityRegistryHolder.get()

    override fun modelBackend(): ai.friday.assistant.model.ModelBackend = backend

    override fun turnTraceStore(): ai.friday.assistant.trace.TurnTraceStore? = traceStore

    override fun threadTracker(): ai.friday.assistant.threads.ThreadTracker? = threads

    override fun provenanceLedger(): ai.friday.assistant.memory.provenance.ProvenanceLedger? = provenance

    override fun adapterManifest(): ai.friday.assistant.memory.provenance.AdapterManifest? = adapters
}
