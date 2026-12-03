package ai.friday.assistant.diagnostics

import android.os.Trace
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.EngineReadinessState
import ai.friday.assistant.cognitive.capability.CapabilityDescriptor
import ai.friday.assistant.cognitive.capability.CapabilityLifecycle
import org.json.JSONArray
import org.json.JSONObject

enum class TruthImplementation { PRESENT, ABSENT, UNKNOWN }
enum class TruthWiring { CONNECTED, PARTIAL, DISCONNECTED, UNKNOWN }
enum class TruthRuntime { ACTIVE, IDLE, DEGRADED, FAILED, NOT_OBSERVED }
enum class TruthProvenance { PRODUCTION, FALLBACK, MOCK, FAKE, DEMO, TEST_ONLY, UNKNOWN }
enum class TruthVerification { VERIFIED, PARTIALLY_VERIFIED, FAILED, NOT_TESTED, STALE }
enum class TruthOffline { OFFLINE_VERIFIED, NETWORK_REQUIRED, OFFLINE_UNTESTED, UNKNOWN }

/**
 * Evidence about a concrete runtime object or registered capability.
 *
 * Presence and registry lifecycle are observations, not proof that a user
 * workflow succeeds. Provenance and verification deliberately default to
 * UNKNOWN/NOT_TESTED until a build/DI attestation or independent probe exists.
 */
data class LiveCapabilityRecord(
    val id: String,
    val implementation: TruthImplementation,
    val wiring: TruthWiring,
    val runtime: TruthRuntime,
    val provenance: TruthProvenance = TruthProvenance.UNKNOWN,
    val verification: TruthVerification = TruthVerification.NOT_TESTED,
    val offline: TruthOffline = TruthOffline.OFFLINE_UNTESTED,
    val lifecycle: String = "UNKNOWN",
    val dependencyCount: Int = 0,
    val missingDependencyCount: Int = 0,
    val operationCount: Int = 0
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", safeId(id))
        .put("implementation", implementation.name)
        .put("wiring", wiring.name)
        .put("runtime", runtime.name)
        .put("provenance", provenance.name)
        .put("verification", verification.name)
        .put("offline", offline.name)
        .put("lifecycle", lifecycle.takeIf { it in LIFECYCLES } ?: "UNKNOWN")
        .put("dependency_count", dependencyCount.coerceAtLeast(0))
        .put("missing_dependency_count", missingDependencyCount.coerceAtLeast(0))
        .put("operation_count", operationCount.coerceAtLeast(0))

    companion object {
        private val LIFECYCLES = CapabilityLifecycle.values().map { it.name }.toSet() + "UNKNOWN"

        internal fun safeId(value: String): String =
            value.takeIf { it.matches(Regex("[A-Za-z0-9._:-]{1,96}")) } ?: "invalid-id"
    }
}

data class LiveBuildAttestation(
    val buildVariant: String,
    val debuggable: Boolean,
    val applicationId: String,
    val sourceRevision: String,
    val evidenceSource: String = "ANDROID_GRADLE_BUILD_CONFIG",
    val componentProvenanceAttested: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject()
        .put("build_variant", buildVariant)
        .put("debuggable", debuggable)
        .put("application_id", applicationId.take(128))
        .put("source_revision", sourceRevision.takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) }?.lowercase() ?: "unknown")
        .put("evidence_source", evidenceSource)
        .put("component_provenance_attested", componentProvenanceAttested)
        .put("interpretation", "Build identity only; does not prove individual component provenance or workflow correctness")

    companion object {
        internal fun fromBuildEvidence(
            debuggable: Boolean,
            applicationId: String,
            sourceRevision: String
        ) = LiveBuildAttestation(
            buildVariant = if (debuggable) "DEBUG" else "RELEASE",
            debuggable = debuggable,
            applicationId = applicationId,
            sourceRevision = sourceRevision
        )

        fun capture(): LiveBuildAttestation = fromBuildEvidence(
            debuggable = BuildConfig.DEBUG,
            applicationId = BuildConfig.APPLICATION_ID,
            sourceRevision = BuildConfig.SOURCE_REVISION
        )
    }
}

data class LiveCapabilityInventory(
    val capturedAtEpochMs: Long,
    val sourceRevision: String,
    val engineState: String,
    val registryPresent: Boolean,
    val records: List<LiveCapabilityRecord>,
    val buildAttestation: LiveBuildAttestation = LiveBuildAttestation.fromBuildEvidence(false, "unknown", "unknown")
) {
    fun toJson(): JSONObject = JSONObject()
        .put("schema", SCHEMA)
        .put("captured_at_epoch_ms", capturedAtEpochMs.coerceAtLeast(0L))
        .put("source_revision", sourceRevision.takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) }?.lowercase() ?: "unknown")
        .put("engine_state", engineState.takeIf { it in ENGINE_STATES } ?: "UNKNOWN")
        .put("registry_present", registryPresent)
        .put("build_attestation", buildAttestation.toJson())
        .put("record_count", records.size)
        .put("records", JSONArray().apply {
            records.take(MAX_RECORDS).forEach { put(it.toJson()) }
        })
        .put("truth_policy", JSONObject()
            .put("missing_telemetry_means_failure", false)
            .put("presence_means_workflow_verified", false)
            .put("unknown_provenance_means_fake", false))

    companion object {
        const val SCHEMA = "friday-live-capability-inventory-v1"
        const val MAX_RECORDS = 200
        private val ENGINE_STATES = setOf("NOT_STARTED", "WAKING", "READY", "FAILED_TO_WAKE", "UNKNOWN")

        /**
         * Build a registry record from the actual registered object and its
         * current lifecycle. Missing dependencies are detected against the
         * same live registry, not inferred from names or documentation.
         */
        internal fun fromRegistryEntry(
            descriptor: CapabilityDescriptor,
            lifecycle: CapabilityLifecycle?,
            registeredIds: Set<String>
        ): LiveCapabilityRecord {
            val missing = descriptor.dependencies.count { it !in registeredIds }
            val runtime = when (lifecycle) {
                CapabilityLifecycle.RUNNING -> TruthRuntime.ACTIVE
                CapabilityLifecycle.DEGRADED, CapabilityLifecycle.ISOLATED,
                CapabilityLifecycle.UNAVAILABLE -> TruthRuntime.DEGRADED
                CapabilityLifecycle.FAILED -> TruthRuntime.FAILED
                CapabilityLifecycle.AVAILABLE, CapabilityLifecycle.PAUSED,
                CapabilityLifecycle.DISABLED -> TruthRuntime.IDLE
                CapabilityLifecycle.REGISTERED, null -> TruthRuntime.NOT_OBSERVED
            }
            return LiveCapabilityRecord(
                id = "capability:${descriptor.id}",
                implementation = TruthImplementation.PRESENT,
                wiring = if (missing > 0) TruthWiring.PARTIAL else TruthWiring.CONNECTED,
                runtime = runtime,
                provenance = TruthProvenance.UNKNOWN,
                verification = TruthVerification.NOT_TESTED,
                offline = TruthOffline.OFFLINE_UNTESTED,
                lifecycle = lifecycle?.name ?: "UNKNOWN",
                dependencyCount = descriptor.dependencies.size,
                missingDependencyCount = missing,
                operationCount = descriptor.supportedOperations.size
            )
        }

        private fun engineState(): String = when (FridayEngine.currentReadiness) {
            EngineReadinessState.NotStarted -> "NOT_STARTED"
            EngineReadinessState.Waking -> "WAKING"
            is EngineReadinessState.Ready -> "READY"
            is EngineReadinessState.FailedToWake -> "FAILED_TO_WAKE"
        }

        private fun organ(
            id: String,
            present: Boolean,
            ready: Boolean,
            runtime: TruthRuntime = TruthRuntime.NOT_OBSERVED,
            provenance: TruthProvenance = TruthProvenance.UNKNOWN
        ) = LiveCapabilityRecord(
            id = id,
            implementation = when {
                present -> TruthImplementation.PRESENT
                ready -> TruthImplementation.ABSENT
                else -> TruthImplementation.UNKNOWN
            },
            wiring = when {
                present && ready -> TruthWiring.CONNECTED
                present -> TruthWiring.PARTIAL
                ready -> TruthWiring.DISCONNECTED
                else -> TruthWiring.UNKNOWN
            },
            runtime = runtime,
            provenance = provenance
        )

        /** Captures real FridayEngine references and the live CapabilityRegistry. */
        fun capture(
            capturedAtEpochMs: Long = System.currentTimeMillis(),
            sourceRevision: String = "unknown"
        ): LiveCapabilityInventory {
            val ready = FridayEngine.currentReadiness is EngineReadinessState.Ready
            val engine = engineState()
            val manager = FridayEngine.modelManager
            val providerType = runCatching { manager?.activeProvider?.value?.providerType?.name }.getOrNull()
            val modelHealth = runCatching { manager?.providerHealth?.value }.getOrNull()
            val modelRuntime = when {
                modelHealth?.let { it.modelLoaded && it.isHealthy } == true -> TruthRuntime.IDLE
                manager == null && ready -> TruthRuntime.FAILED
                manager != null -> TruthRuntime.DEGRADED
                else -> TruthRuntime.NOT_OBSERVED
            }
            val modelProvenance = if (providerType == "HEURISTIC") TruthProvenance.FALLBACK else TruthProvenance.UNKNOWN
            val voiceHost = runCatching { FridayEngine.getVoiceOrganismHost() }.getOrNull()
            val voiceSubstrate = runCatching { voiceHost?.state?.value?.state?.name }.getOrNull()
            val voiceState = runCatching { voiceHost?.voiceState?.value?.name }.getOrNull()
            val voiceRuntime = when {
                voiceState == "BUSY" -> TruthRuntime.ACTIVE
                voiceState == "READY" -> TruthRuntime.IDLE
                voiceState == "DEGRADED" || voiceSubstrate == "REBINDING" -> TruthRuntime.DEGRADED
                voiceState == "FAILED" -> TruthRuntime.FAILED
                else -> TruthRuntime.NOT_OBSERVED
            }

            val records = mutableListOf(
                organ("engine", true, ready, if (engine == "READY") TruthRuntime.IDLE else if (engine == "FAILED_TO_WAKE") TruthRuntime.FAILED else TruthRuntime.NOT_OBSERVED),
                organ("cognitive-engine", FridayEngine.cognitiveEngine != null, ready),
                organ("individual", FridayEngine.fridayIndividual != null, ready),
                organ("identity-context", FridayEngine.identityContext != null, ready),
                organ("memory-graph", FridayEngine.graphStore != null, ready),
                organ("memory-consolidation", FridayEngine.memoryConsolidationLoop != null, ready),
                organ("model-manager", manager != null, ready, modelRuntime, modelProvenance),
                organ("offline-model-backend", FridayEngine.offlineModelBackend != null, ready),
                organ("nano-resource-adaptation", FridayEngine.nanoSymbiosis != null, ready),
                organ("venom-identity-bond", FridayEngine.venomBond != null, ready),
                organ("fabricator-artifact-store", FridayEngine.fabricatorArtifactStore != null, ready),
                organ("capability-fabric", FridayEngine.capabilityFabric != null, ready),
                organ("system-graph", FridayEngine.systemGraph != null, ready),
                organ("device-control-router", FridayEngine.androidDeviceControlRouter != null, ready),
                organ("voice-runtime", voiceHost != null, ready, voiceRuntime)
            )

            val registry = FridayEngine.capabilityFabric?.registry
            Trace.beginSection("Friday.LiveTruth.RegistrySnapshot")
            try {
                if (registry != null) {
                    val entries = registry.list()
                    val ids = entries.map { it.descriptor.id }.toSet()
                    entries.forEach { capability ->
                        records += fromRegistryEntry(
                            descriptor = capability.descriptor,
                            lifecycle = registry.stateOf(capability.descriptor.id),
                            registeredIds = ids
                        )
                    }
                }
            } finally {
                Trace.endSection()
            }

            return LiveCapabilityInventory(
                capturedAtEpochMs = capturedAtEpochMs,
                sourceRevision = sourceRevision,
                engineState = engine,
                registryPresent = registry != null,
                records = records.distinctBy { it.id }.sortedBy { it.id }.take(MAX_RECORDS),
                buildAttestation = LiveBuildAttestation.capture()
            )
        }
    }
}
