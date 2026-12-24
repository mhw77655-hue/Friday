package ai.friday.assistant.symbiosis

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.net.ConnectivityManager
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.model.AndroidResourceSnapshot
import ai.friday.assistant.model.ResourceSnapshot
import ai.friday.assistant.model.ShizukuMemoryTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Properties
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Truthful state of the host-adaptation observer. A running coroutine is not
 * considered healthy unless it has completed a real host refresh successfully.
 */
data class NanoObservationStatus(
    val running: Boolean,
    val lastSuccessfulObservationAtMs: Long?,
    val consecutiveFailures: Int,
    val lastFailure: String?
)

/**
 * Android host adapter for NAE. It observes the host and learns bounded
 * workload statistics plus a content-free, persistent profile of this device.
 * It never requests root or changes other applications.
 */
class NanoSymbioticController(
    context: Context,
    private val storageDir: File
) {
    private val appContext = context.applicationContext
    private val device = AndroidResourceSnapshot(appContext)
    private val policy = NanoSymbioticPolicy()
    private val workloadPlanner = NanoWorkloadPlanner()
    private val memoryPlanner = AdaptiveMemoryPlanner()
    private val universalAdaptiveFabric = UniversalAdaptiveFabric()
    private val evidenceFile = File(storageDir, "symbiosis/workload-evidence.properties")
    private val hostStudyFile = File(storageDir, "symbiosis/host-study.properties")
    private val hostSessionIdFile = File(storageDir, "symbiosis/host-session-id")
    // These flags must be initialized before loadHostStudy() runs below.
    @Volatile private var evidencePersistenceFailure: String? = null
    @Volatile private var hostStudyPersistenceFailure: String? = null
    @Volatile private var evidenceLoadHealthy: Boolean = true
    @Volatile private var hostStudyLoadHealthy: Boolean = true
    private val fingerprint = readHostFingerprint()
    private val hostStudy = HostStudy(fingerprint, loadHostStudy())
    private val liquidSymbiosis = LiquidSymbiosisEngine(
        File(storageDir, "symbiosis/liquid-organ-strategies.properties")
    )
    private var monitor: Job? = null
    @Volatile private var workerScope: CoroutineScope? = null
    @Volatile private var lastHostStudyPersistAtMs: Long = 0L
    @Volatile private var lastSuccessfulObservationAtMs: Long? = null
    @Volatile private var consecutiveObservationFailures: Int = 0
    @Volatile private var lastObservationFailure: String? = null

    /** Last durable-write failures, keyed by evidence domain; empty means no known failure. */
    fun persistenceFailures(): Map<String, String> = buildMap {
        evidencePersistenceFailure?.let { put("adaptive-evidence", it) }
        hostStudyPersistenceFailure?.let { put("host-study", it) }
    }

    private val mutablePlan = MutableStateFlow(
        SymbioticPlan(
            mode = SymbioticMode.BALANCED,
            contextTokenBudget = 2048,
            maxConcurrentExpensiveTasks = 1,
            allowBackgroundConsolidation = false,
            memoryReserveMb = 256,
            reason = "Waiting for the first host measurement."
        )
    )
    val plan: StateFlow<SymbioticPlan> = mutablePlan.asStateFlow()

    /**
     * Produces the exact privacy-bounded host report for Friday's future cloud
     * adaptation handshake. This is an exportable payload, not an upload:
     * no cloud endpoint is configured or contacted by this method.
     */
    fun hostAdaptationEnvelope(): HostAdaptationEnvelope {
        val raw = readHost()
        val currentPlan = policy.plan(applyLearnedHostReserve(raw))
        return HostAdaptationEnvelope(
            schemaVersion = HostAdaptationEnvelope.CURRENT_SCHEMA_VERSION,
            host = fingerprint,
            resources = raw,
            plan = currentPlan,
            hostStudySamples = hostStudy.snapshot().sampleCount,
            processPssMb = android.os.Debug.getPss().toLong().coerceAtLeast(0L) / 1024L,
            generatedAtEpochMs = System.currentTimeMillis(),
            sourceRevision = BuildConfig.SOURCE_REVISION,
            network = readNetwork()
        )
    }

    /**
     * Host capability profile for the Venom bond. This is deliberately a
     * conservative Android report: no GPU/NPU is claimed until a real backend
     * capability probe proves it can execute Friday workloads.
     */
    fun venomHostProfile(): VenomHostProfile {
        val raw = readHost()
        val network = readNetwork()
        return VenomHostProfile(
            hostSessionId = hostSessionId(),
            platform = VenomHostPlatform.ANDROID,
            architecture = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            logicalCpuCores = fingerprint.cpuCoreCount.coerceAtLeast(1),
            availableRamMb = raw.availableMemoryMb.coerceAtLeast(0L),
            availableStorageMb = raw.availableStorageMb.coerceAtLeast(0L),
            accelerators = setOf(VenomAccelerator.CPU),
            executionTargets = setOf("android"),
            capabilities = setOf("android-platform", "app-private-storage"),
            networkAvailable = network.internetCapability && network.validated,
            observedAtEpochMs = System.currentTimeMillis()
        )
    }

    /** Stable for this app installation, unrelated to hardware serials or user identity. */
    @Synchronized
    private fun hostSessionId(): String {
        if (hostSessionIdFile.isFile) {
            hostSessionIdFile.readText().trim().takeIf {
                it.length in 16..64 && it.all { ch -> ch.isLetterOrDigit() || ch == '-' }
            }?.let { return it }
        }
        val created = UUID.randomUUID().toString()
        val temporary = File(hostSessionIdFile.parentFile, "${hostSessionIdFile.name}.tmp")
        temporary.writeText(created)
        if (!temporary.renameTo(hostSessionIdFile)) {
            temporary.delete()
            if (hostSessionIdFile.isFile) return hostSessionIdFile.readText().trim()
            throw IllegalStateException("Could not persist Venom host session identity")
        }
        return created
    }

    /** Read-only view of what NAE has learned about this exact host profile. */
    fun hostStudySnapshot(): HostStudyRecord = hostStudy.snapshot()

    /** Persistent adaptive strategy shared with the cognitive/voice runtime. */
    fun liquidSnapshot(): LiquidSymbiosisSnapshot = liquidSymbiosis.snapshot()

    init {
        // The inference process may be started before its private model directory
        // has ever been created. Create it before any StatFs inspection; never let
        // an absent optional model directory crash the isolated inference service.
        ensureStorageDirectory(storageDir, appContext.filesDir)
        ShizukuMemoryTelemetry.initialize(appContext.filesDir)
        loadEvidence()
        refreshWithEvidence()
    }

    /**
     * Start host adaptation observation. Sampling cadence follows the measured
     * operating envelope; a failed observation is recorded and retried with
     * bounded backoff instead of silently killing the observer coroutine.
     */
    @Synchronized
    fun start(scope: CoroutineScope) {
        if (monitor?.isActive == true) return
        workerScope = scope
        // The main process owns the Shizuku monitor and publishes a fresh
        // private snapshot. This isolated process only reads that snapshot.
        monitor = scope.launch(Dispatchers.IO) {
            var retryDelayMs = 2_000L
            while (isActive) {
                val observed = refreshWithEvidence()
                if (observed) {
                    retryDelayMs = 2_000L
                    delay(nanoObservationIntervalMs(mutablePlan.value.mode))
                } else {
                    delay(retryDelayMs)
                    retryDelayMs = nextNanoObservationRetryDelayMs(retryDelayMs)
                }
            }
        }
    }

    /** Stop observation without discarding learned host or workload continuity. */
    @Synchronized
    fun stop() {
        monitor?.cancel()
        monitor = null
        workerScope = null
    }

    /** Request an immediate observation after a real event or workload outcome. */
    fun requestRefresh(): Boolean {
        val scope = workerScope?.takeIf { it.isActive } ?: return false
        scope.launch(Dispatchers.IO) { refreshWithEvidence() }
        return true
    }

    fun observationStatus(): NanoObservationStatus = NanoObservationStatus(
        running = monitor?.isActive == true,
        lastSuccessfulObservationAtMs = lastSuccessfulObservationAtMs,
        consecutiveFailures = consecutiveObservationFailures,
        lastFailure = lastObservationFailure
    )

    /** Exact live measurements used by NAE, with Android/kernel RAM provenance. */
    fun resourceDiagnostics(): HostResourceState = readHost()

    private fun refreshWithEvidence(): Boolean = try {
        refresh()
        lastSuccessfulObservationAtMs = System.currentTimeMillis()
        consecutiveObservationFailures = 0
        lastObservationFailure = null
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        consecutiveObservationFailures = (consecutiveObservationFailures + 1).coerceAtMost(1_000)
        lastObservationFailure = failure.message?.take(240)
            ?: failure::class.simpleName?.take(120)
            ?: "Host observation failed."
        false
    }


    /** One reserve envelope for model loads and inference turns. */
    private fun modelAdmissionReserveMb(): Long = maxOf(
        hostStudy.snapshot().additionalMemoryReserveMb,
        liquidSymbiosis.additionalAdmissionReserveMb(SymbioticOrgan.REASONING)
    )

    /** Live admission gate for large model loads and subsequent inference turns. */
    fun admitModel(modelBytes: Long, requestedContextTokens: Int): ModelAdmission {
        val admission = policy.admitModel(
            host = readHost(),
            modelBytes = modelBytes,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = modelAdmissionReserveMb()
        )
        mutablePlan.value = admission.plan
        return admission
    }

    /** Admission contract for the mmap-backed llama.cpp runtime. */
    fun admitMmapModel(
        workingSet: ModelWorkingSetEstimate,
        requestedContextTokens: Int
    ): ModelAdmission {
        val admission = policy.admitMmapModel(
            host = readHost(),
            workingSet = workingSet,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = modelAdmissionReserveMb()
        )
        mutablePlan.value = admission.plan
        return admission
    }

    /**
     * Admit a Sherpa/ONNX voice model in the isolated :voice process.
     * Its model-specific expected RAM already includes the ASR/TTS working set;
     * it must not be charged the separate 512 MiB llm.asm worker allowance.
     * Keep the full Android reserve and a bounded 192 MiB voice-runtime allowance.
     */
    fun admitVoiceModel(modelBytes: Long, requestedContextTokens: Int): ModelAdmission {
        val admission = policy.admitModel(
            host = readHost(),
            modelBytes = modelBytes,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = modelAdmissionReserveMb(),
            runtimeOverheadMb = VOICE_MODEL_RUNTIME_OVERHEAD_MB
        )
        mutablePlan.value = admission.plan
        return admission
    }

    /** Admit a GGUF using its parsed direct/converted resident tensor profile. */
    fun admitModel(
        workingSet: ModelWorkingSetEstimate,
        requestedContextTokens: Int
    ): ModelAdmission {
        val admission = policy.admitModel(
            host = readHost(),
            workingSet = workingSet,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = modelAdmissionReserveMb()
        )
        mutablePlan.value = admission.plan
        return admission
    }

    /** Admit incremental inference work for a model that is already resident. */
    fun admitLoadedModelTurn(
        workingSet: ModelWorkingSetEstimate,
        requestedContextTokens: Int
    ): ModelAdmission {
        val admission = policy.admitLoadedModelTurn(
            host = readHost(),
            workingSet = workingSet,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = modelAdmissionReserveMb()
        )
        mutablePlan.value = admission.plan
        return admission
    }

    /** Exposes the same reserve envelope used by model admission, plus raw host RAM. */
    fun resourceSnapshot(): ResourceSnapshot {
        val raw = readHost()
        val currentPlan = policy.plan(raw)
        mutablePlan.value = currentPlan
        val hostStudyReserve = hostStudy.snapshot().additionalMemoryReserveMb
        val learnedReasoningReserve =
            liquidSymbiosis.additionalAdmissionReserveMb(SymbioticOrgan.REASONING)
        return object : ResourceSnapshot {
            override val availableMemoryMb: Long = effectiveModelAdmissionHeadroomMb(
                raw.availableMemoryMb,
                currentPlan.memoryReserveMb,
                hostStudyReserve,
                learnedReasoningReserve,
                totalMemoryMb = raw.totalMemoryMb,
                memoryThresholdMb = raw.memoryThresholdMb
            )
            override val rawAvailableMemoryMb: Long = raw.availableMemoryMb
            override val cpuLoadPercent: Double = raw.cpuLoadPercent
            override val thermalLevel: Int = raw.thermalLevel
            override val batteryPercent: Int = raw.batteryPercent
            override val isCharging: Boolean = raw.isCharging
            override val isLowMemory: Boolean = raw.lowMemory
            override val totalMemoryMb: Long = device.totalMemoryMb
            override val memoryThresholdMb: Long = device.memoryThresholdMb
            override val shizukuMemoryPressureLevel: Int? = raw.systemMemoryPressureLevel
            override val recentOomKills: Long = raw.recentOomKills
            override val recentResourceExitCount: Long = raw.recentResourceExitCount
            override val shizukuMemoryTelemetryAgeMs: Long =
                ShizukuMemoryTelemetry.current()?.ageMs ?: Long.MAX_VALUE
            override val psiSomeAvg10: Double? = ShizukuMemoryTelemetry.current()?.psiSomeAvg10
            override val psiFullAvg10: Double? = ShizukuMemoryTelemetry.current()?.psiFullAvg10
            override val swapTotalMb: Long? = ShizukuMemoryTelemetry.current()?.swapTotalMb
            override val swapFreeMb: Long? = ShizukuMemoryTelemetry.current()?.swapFreeMb
            override val oomKillCount: Long? = ShizukuMemoryTelemetry.current()?.oomKills
        }.withMeasurementProvenanceFrom(device)
    }

    /** Select an execution host for arbitrary work using current resources and learned evidence. */
    fun planWorkload(
        demand: WorkloadDemand,
        candidates: List<ExecutionResource>
    ): WorkloadPlacement = workloadPlanner.plan(demand, candidates)

    /**
     * Place model weights, experts, KV segments or data assets in the best
     * measured storage tier. This is a planning decision only; callers perform
     * the actual transfer and report its measured outcome.
     */
    fun planMemoryResidency(
        profile: MemoryObjectProfile,
        tiers: List<StorageTierResource>
    ): MemoryPlacementDecision = memoryPlanner.plan(profile, tiers)

    /** Universal GTA-style working-set selection for model, memory, tools and sensory assets. */
    fun planUniversalWorkingSet(
        request: AdaptiveWorkingSetRequest,
        assets: List<AdaptiveAsset>
    ): AdaptiveWorkingSetPlan = universalAdaptiveFabric.planWorkingSet(request, assets)

    /** Select a compatible implementation without binding Friday to one model or host architecture. */
    fun chooseAdaptiveMechanism(
        request: MechanismRequest,
        candidates: List<AdaptiveMechanism>
    ): MechanismChoice = universalAdaptiveFabric.chooseMechanism(request, candidates)

    /** Select page/object/stream I/O from observed locality rather than a fixed transfer rule. */
    fun chooseTransferGranularity(locality: AccessLocality): TransferGranularity =
        universalAdaptiveFabric.chooseTransferGranularity(locality)

    /** Select a model-provided precision option only when its measured quality floor is preserved. */
    fun chooseAdaptivePrecision(
        options: List<PrecisionOption>,
        memoryBudgetBytes: Long,
        minimumQualityRetention: Double
    ): PrecisionOption? = universalAdaptiveFabric.choosePrecision(
        options, memoryBudgetBytes, minimumQualityRetention
    )

    /** Persist measured strategy outcomes so adaptation survives process restarts. */
    fun recordAdaptiveMechanismOutcome(mechanismId: String, succeeded: Boolean, latencyMs: Long) {
        universalAdaptiveFabric.recordMechanismOutcome(mechanismId, succeeded, latencyMs)
        workerScope?.launch(Dispatchers.IO) { persistEvidence() }
    }

    /** Record aggregate workload outcome and persist it with the rest of NAE evidence. */
    fun recordWorkloadOutcome(
        workloadId: String,
        resourceId: String,
        succeeded: Boolean,
        latencyMs: Long
    ) {
        workloadPlanner.recordOutcome(workloadId, resourceId, succeeded, latencyMs)
        workerScope?.launch(Dispatchers.IO) { persistEvidence() }
    }

    /**
     * Feedback from a real organ load. Only aggregate timing/success/memory
     * figures are persisted; no prompts, transcripts, app contents or files.
     */
    fun recordOutcome(
        organ: String,
        succeeded: Boolean,
        latencyMs: Long,
        peakMemoryMb: Long = 0L
    ) {
        // PSS is a process-wide estimate, not a per-model allocation. Use it
        // only as a coarse upper bound when the caller has no native peak metric.
        val observedMemory = if (peakMemoryMb > 0L) peakMemoryMb
            else android.os.Debug.getPss().toLong().coerceAtLeast(0L) / 1024L
        policy.recordOutcome(organ, succeeded, latencyMs, observedMemory)
        val normalizedOrgan = organ.trim().lowercase()
        val liquidOrgan = when {
            normalizedOrgan.contains("reason") || normalizedOrgan.contains("model") ||
                normalizedOrgan.contains("infer") || normalizedOrgan == "llm" -> SymbioticOrgan.REASONING
            normalizedOrgan.contains("speech_input") || normalizedOrgan == "stt" ||
                normalizedOrgan.contains("recognition") || normalizedOrgan == "voice_input" -> SymbioticOrgan.SPEECH_INPUT
            normalizedOrgan.contains("speech_output") || normalizedOrgan == "tts" ||
                normalizedOrgan == "voice" || normalizedOrgan == "voice_output" -> SymbioticOrgan.SPEECH_OUTPUT
            normalizedOrgan.contains("memory") || normalizedOrgan.contains("retrieval") ||
                normalizedOrgan.contains("consolidation") -> SymbioticOrgan.MEMORY
            normalizedOrgan.contains("vision") || normalizedOrgan.contains("camera") -> SymbioticOrgan.VISION
            else -> SymbioticOrgan.BACKGROUND
        }
        liquidSymbiosis.recordOutcome(
            organ = liquidOrgan,
            succeeded = succeeded,
            latencyMs = latencyMs,
            peakMemoryMb = observedMemory
        )
        workerScope?.launch(Dispatchers.IO) {
            persistEvidence()
            refreshWithEvidence()
        }
    }

    private fun refresh() {
        val host = readHost()
        val now = System.currentTimeMillis()
        val processPssMb = android.os.Debug.getPss().toLong().coerceAtLeast(0L) / 1024L
        hostStudy.observe(host, processPssMb, now)
        liquidSymbiosis.observeHost(
            LiquidHostState(
                availableMemoryMb = host.availableMemoryMb,
                cpuLoad = host.cpuLoadPercent,
                thermalPressure = (host.thermalLevel / 2.0).coerceIn(0.0, 1.0),
                batteryPercent = host.batteryPercent,
                charging = host.isCharging,
                cpuLoadMeasured = host.cpuLoadStatus == "available",
                memoryPressureObserved = host.lowMemory ||
                    host.systemMemoryPressureLevel?.let { it in 1..2 } == true ||
                    host.recentOomKills > 0L
            )
        )
        mutablePlan.value = policy.plan(applyLearnedHostReserve(host))
        // Avoid turning a 15-second observer into a continuous flash-write loop.
        // Persist immediately on first sample, then at most once per minute.
        if (lastHostStudyPersistAtMs == 0L || now - lastHostStudyPersistAtMs >= 60_000L) {
            persistHostStudy()
            lastHostStudyPersistAtMs = now
        }
    }

    private fun applyLearnedHostReserve(host: HostResourceState): HostResourceState =
        host.copy(
            availableMemoryMb = (host.availableMemoryMb -
                hostStudy.snapshot().additionalMemoryReserveMb).coerceAtLeast(0L)
        )

    private fun readNetwork(): HostNetworkState {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = manager.activeNetwork
        val capabilities = active?.let(manager::getNetworkCapabilities)
        val transport = when {
            capabilities == null -> "none"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "bluetooth"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            else -> "other"
        }
        return HostNetworkState(
            activeTransport = transport,
            internetCapability = capabilities?.hasCapability(
                android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
            ) == true,
            validated = capabilities?.hasCapability(
                android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED
            ) == true,
            metered = if (active == null) null else manager.isActiveNetworkMetered
        )
    }

    private fun readHost(): HostResourceState {
        val storageLocation = if (storageDir.isDirectory) storageDir else appContext.filesDir
        val storage = runCatching {
            android.os.StatFs(storageLocation.absolutePath).availableBytes / (1024L * 1024L)
        }.getOrDefault(0L)
        val kernelMemory = ShizukuMemoryTelemetry.current()
        val kernelAvailableMb = kernelMemory?.availableMemoryMb
        // Android's own LOW_MEMORY exit history covers Friday's recent process
        // deaths even when Shizuku is unavailable or its kernel counter is stale.
        // The kernel counter is whole-device evidence; max avoids double-counting
        // the same event when both sources observe it.
        val recentOomKills = maxOf(
            device.recentOomKills,
            kernelMemory?.recentOomKills ?: 0L
        )
        return HostResourceState(
            // Use the more conservative fresh reading; Shizuku's /proc view
            // covers whole-device pressure rather than Friday's own process.
            availableMemoryMb = if (kernelAvailableMb != null) {
                minOf(device.availableMemoryMb, kernelAvailableMb)
            } else device.availableMemoryMb,
            cpuLoadPercent = device.cpuLoadPercent,
            cpuLoadStatus = device.cpuLoadStatus,
            androidAvailableMemoryMb = device.availableMemoryMb,
            kernelAvailableMemoryMb = kernelAvailableMb,
            memoryReadingStatus = if (kernelAvailableMb != null) {
                "android_activity_manager_and_kernel_memavailable"
            } else {
                "android_activity_manager_only"
            },
            thermalLevel = device.thermalLevel,
            batteryPercent = device.batteryPercent,
            isCharging = device.isCharging,
            availableStorageMb = storage,
            lowMemory = device.isLowMemory || kernelMemory?.pressureLevel == 2 ||
                recentOomKills > 0L,
            systemMemoryPressureLevel = kernelMemory?.pressureLevel,
            recentOomKills = recentOomKills,
            recentResourceExitCount = device.recentResourceExitCount,
            totalMemoryMb = device.totalMemoryMb,
            memoryThresholdMb = device.memoryThresholdMb
        )
    }

    private fun readHostFingerprint(): HostFingerprint {
        val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else ""
        return HostFingerprint(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            socModel = soc,
            board = Build.BOARD.orEmpty(),
            androidApi = Build.VERSION.SDK_INT,
            totalMemoryMb = memory.totalMem / (1024L * 1024L),
            appMemoryClassMb = manager.memoryClass,
            cpuCoreCount = Runtime.getRuntime().availableProcessors(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        )
    }

    private fun loadEvidence() {
        if (!evidenceFile.isFile) return
        runCatching {
            val properties = Properties()
            evidenceFile.inputStream().use { properties.load(it) }
            val records = mutableMapOf<String, WorkloadEvidence>()
            properties.stringPropertyNames().mapNotNull { key ->
                val parts = properties.getProperty(key).split(',')
                if (parts.size != 5) return@mapNotNull null
                val value = WorkloadEvidence(
                    samples = parts[0].toIntOrNull() ?: 0,
                    successes = parts[1].toIntOrNull() ?: 0,
                    failureStreak = parts[2].toIntOrNull() ?: 0,
                    latencyEmaMs = parts[3].toDoubleOrNull() ?: 0.0,
                    peakMemoryMb = parts[4].toLongOrNull() ?: 0L
                )
                key to value
            }.forEach { (key, value) -> records[key] = value }
            policy.restore(records)

            val placementCount = (properties.getProperty("placement.count")?.toIntOrNull() ?: 0)
                .coerceIn(0, 10_000)
            val placementRecords = buildMap {
                repeat(placementCount) { index ->
                    val prefix = "placement.$index."
                    val workloadId = properties.getProperty(prefix + "workload") ?: return@repeat
                    val resourceId = properties.getProperty(prefix + "resource") ?: return@repeat
                    val samples = properties.getProperty(prefix + "samples")?.toLongOrNull() ?: return@repeat
                    val successes = properties.getProperty(prefix + "successes")?.toLongOrNull() ?: return@repeat
                    val failureStreak = properties.getProperty(prefix + "failureStreak")?.toIntOrNull() ?: return@repeat
                    val latency = properties.getProperty(prefix + "latencyEmaMs")?.toDoubleOrNull() ?: return@repeat
                    put(
                        WorkloadEvidenceKey(workloadId, resourceId),
                        WorkloadPlacementEvidence(samples, successes, failureStreak, latency)
                    )
                }
            }
            workloadPlanner.restoreEvidence(placementRecords)

            val mechanismCount = (properties.getProperty("mechanism.count")?.toIntOrNull() ?: 0)
                .coerceIn(0, 10_000)
            val mechanismRecords = buildMap {
                repeat(mechanismCount) { index ->
                    val prefix = "mechanism.$index."
                    val id = properties.getProperty(prefix + "id") ?: return@repeat
                    val samples = properties.getProperty(prefix + "samples")?.toLongOrNull() ?: return@repeat
                    val successes = properties.getProperty(prefix + "successes")?.toLongOrNull() ?: return@repeat
                    val latency = properties.getProperty(prefix + "latencyEmaMs")?.toDoubleOrNull() ?: return@repeat
                    put(id, MechanismEvidence(samples, successes, latency))
                }
            }
            universalAdaptiveFabric.restoreEvidence(mechanismRecords)
        }.onFailure { failure ->
            // Never replace an unreadable evidence snapshot with empty state.
            evidenceLoadHealthy = false
            evidencePersistenceFailure = failure.message?.take(240)
                ?: "Adaptive evidence could not be loaded."
        }
    }

    private fun loadHostStudy(): HostStudyRecord? {
        if (!hostStudyFile.isFile) return null
        return runCatching {
            val p = Properties()
            hostStudyFile.inputStream().use { p.load(it) }
            val savedFingerprint = HostFingerprint(
                manufacturer = p.getProperty("manufacturer", ""),
                model = p.getProperty("model", ""),
                device = p.getProperty("device", ""),
                socModel = p.getProperty("socModel", ""),
                board = p.getProperty("board", ""),
                androidApi = p.getProperty("androidApi")?.toIntOrNull() ?: -1,
                totalMemoryMb = p.getProperty("totalMemoryMb")?.toLongOrNull() ?: -1L,
                appMemoryClassMb = p.getProperty("appMemoryClassMb")?.toIntOrNull() ?: -1,
                cpuCoreCount = p.getProperty("cpuCoreCount")?.toIntOrNull() ?: -1,
                primaryAbi = p.getProperty("primaryAbi", "")
            )
            if (savedFingerprint != fingerprint) return@runCatching null
            // Older host-study files did not track CPU sample provenance and
            // may contain the former fabricated 100% fallback. Discard those
            // CPU aggregates rather than carrying a false maximum forward.
            val hasProvenancedCpuHistory = p.getProperty("cpuSampleCount") != null
            val hasPressureEvidenceV2 = p.getProperty("memoryPressureEvidenceVersion") == "2"
            HostStudyRecord(
                fingerprint = savedFingerprint,
                sampleCount = p.getProperty("sampleCount")?.toLongOrNull() ?: 0L,
                cpuSampleCount = p.getProperty("cpuSampleCount")?.toLongOrNull() ?: 0L,
                minimumAvailableMemoryMb = p.getProperty("minimumAvailableMemoryMb")?.toLongOrNull() ?: Long.MAX_VALUE,
                maximumCpuLoadPercent = if (hasProvenancedCpuHistory)
                    p.getProperty("maximumCpuLoadPercent")?.toDoubleOrNull() ?: 0.0 else 0.0,
                averageCpuLoadEmaPercent = if (hasProvenancedCpuHistory)
                    p.getProperty("averageCpuLoadEmaPercent")?.toDoubleOrNull() ?: 0.0 else 0.0,
                thermalPressureSamples = p.getProperty("thermalPressureSamples")?.toLongOrNull() ?: 0L,
                lowMemorySamples = if (hasPressureEvidenceV2)
                    p.getProperty("lowMemorySamples")?.toLongOrNull() ?: 0L else 0L,
                memoryPressureEma = if (hasPressureEvidenceV2)
                    p.getProperty("memoryPressureEma")?.toDoubleOrNull() ?: 0.0 else 0.0,
                thermalPressureEma = p.getProperty("thermalPressureEma")?.toDoubleOrNull() ?: 0.0,
                minimumBatteryPercent = p.getProperty("minimumBatteryPercent")?.toIntOrNull() ?: 100,
                maximumObservedProcessPssMb = p.getProperty("maximumObservedProcessPssMb")?.toLongOrNull() ?: 0L,
                lastObservedAtMs = p.getProperty("lastObservedAtMs")?.toLongOrNull() ?: 0L
            )
        }.onFailure { failure ->
            hostStudyLoadHealthy = false
            hostStudyPersistenceFailure = failure.message?.take(240)
                ?: "Host study could not be loaded."
        }.getOrNull()
    }

    @Synchronized
    private fun persistHostStudy() {
        if (!hostStudyLoadHealthy) {
            hostStudyPersistenceFailure = hostStudyPersistenceFailure
                ?: "Refusing to overwrite an unreadable host-study snapshot."
            return
        }
        runCatching {
            val r = hostStudy.snapshot()
            hostStudyFile.parentFile?.mkdirs()
            val p = Properties().apply {
                setProperty("manufacturer", r.fingerprint.manufacturer)
                setProperty("model", r.fingerprint.model)
                setProperty("device", r.fingerprint.device)
                setProperty("socModel", r.fingerprint.socModel)
                setProperty("board", r.fingerprint.board)
                setProperty("androidApi", r.fingerprint.androidApi.toString())
                setProperty("totalMemoryMb", r.fingerprint.totalMemoryMb.toString())
                setProperty("appMemoryClassMb", r.fingerprint.appMemoryClassMb.toString())
                setProperty("cpuCoreCount", r.fingerprint.cpuCoreCount.toString())
                setProperty("primaryAbi", r.fingerprint.primaryAbi)
                setProperty("sampleCount", r.sampleCount.toString())
                setProperty("cpuSampleCount", r.cpuSampleCount.toString())
                setProperty("memoryPressureEvidenceVersion", "2")
                setProperty("minimumAvailableMemoryMb", r.minimumAvailableMemoryMb.toString())
                setProperty("maximumCpuLoadPercent", r.maximumCpuLoadPercent.toString())
                setProperty("averageCpuLoadEmaPercent", r.averageCpuLoadEmaPercent.toString())
                setProperty("thermalPressureSamples", r.thermalPressureSamples.toString())
                setProperty("lowMemorySamples", r.lowMemorySamples.toString())
                setProperty("memoryPressureEma", r.memoryPressureEma.toString())
                setProperty("thermalPressureEma", r.thermalPressureEma.toString())
                setProperty("minimumBatteryPercent", r.minimumBatteryPercent.toString())
                setProperty("maximumObservedProcessPssMb", r.maximumObservedProcessPssMb.toString())
                setProperty("lastObservedAtMs", r.lastObservedAtMs.toString())
            }
            AtomicPropertiesFile.write(hostStudyFile, p, "NAE host study; technical aggregates only")
            hostStudyPersistenceFailure = null
        }.onFailure { failure ->
            hostStudyPersistenceFailure = failure.message?.take(240) ?: "Host study could not be persisted."
        }
    }

    @Synchronized
    private fun persistEvidence() {
        if (!evidenceLoadHealthy) {
            evidencePersistenceFailure = evidencePersistenceFailure
                ?: "Refusing to overwrite an unreadable adaptive-evidence snapshot."
            return
        }
        runCatching {
            evidenceFile.parentFile?.mkdirs()
            val properties = Properties()
            policy.allEvidence().forEach { (key, value) ->
                properties.setProperty(
                    key,
                    listOf(
                        value.samples,
                        value.successes,
                        value.failureStreak,
                        value.latencyEmaMs,
                        value.peakMemoryMb
                    ).joinToString(",")
                )
            }
            val placementEvidence = workloadPlanner.allEvidence().entries.toList()
            properties.setProperty("placement.count", placementEvidence.size.toString())
            placementEvidence.forEachIndexed { index, (key, value) ->
                val prefix = "placement.$index."
                properties.setProperty(prefix + "workload", key.workloadId)
                properties.setProperty(prefix + "resource", key.resourceId)
                properties.setProperty(prefix + "samples", value.samples.toString())
                properties.setProperty(prefix + "successes", value.successes.toString())
                properties.setProperty(prefix + "failureStreak", value.failureStreak.toString())
                properties.setProperty(prefix + "latencyEmaMs", value.latencyEmaMs.toString())
            }
            val mechanismEvidence = universalAdaptiveFabric.evidenceSnapshot().entries.toList()
            properties.setProperty("mechanism.count", mechanismEvidence.size.toString())
            mechanismEvidence.forEachIndexed { index, (id, value) ->
                val prefix = "mechanism.$index."
                properties.setProperty(prefix + "id", id)
                properties.setProperty(prefix + "samples", value.samples.toString())
                properties.setProperty(prefix + "successes", value.successes.toString())
                properties.setProperty(prefix + "latencyEmaMs", value.latencyEmaMs.toString())
            }
            AtomicPropertiesFile.write(
                evidenceFile,
                properties,
                "NAE aggregate workload and adaptive mechanism evidence; no user content"
            )
            evidencePersistenceFailure = null
        }.onFailure { failure ->
            evidencePersistenceFailure = failure.message?.take(240) ?: "Adaptive evidence could not be persisted."
        }
    }
}

/**
 * Makes an optional runtime directory safe to inspect. Falls back to the
 * already-created app-private files directory if the preferred path cannot
 * be created, so a storage probe can never take down inference startup.
 */
internal fun ensureStorageDirectory(preferred: File, fallback: File): File {
    if (preferred.isDirectory || (preferred.mkdirs() && preferred.isDirectory)) return preferred
    if (fallback.isDirectory || (fallback.mkdirs() && fallback.isDirectory)) return fallback
    throw IllegalStateException("No usable app-private storage directory is available.")
}

/**
 * Host observation adapts to the current resource envelope rather than waking
 * at one fixed cadence. These functions are pure so the policy is testable.
 */
internal fun nanoObservationIntervalMs(mode: SymbioticMode): Long = when (mode) {
    SymbioticMode.CRITICAL -> 30_000L
    SymbioticMode.PERFORMANCE -> 10_000L
    SymbioticMode.BALANCED -> 20_000L
    SymbioticMode.ECO -> 60_000L
}

internal fun nextNanoObservationRetryDelayMs(currentDelayMs: Long): Long =
    currentDelayMs.coerceIn(2_000L, 60_000L) * 2L

