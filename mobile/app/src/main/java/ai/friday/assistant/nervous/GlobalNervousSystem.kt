package ai.friday.assistant.nervous

import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.microsystem.MicroSystemContract
import ai.friday.assistant.microsystem.MicroSystemRegistry
import ai.friday.assistant.microsystem.SyncMessage
import ai.friday.assistant.model.ModelTier
import ai.friday.assistant.model.OrganWakeRequest
import ai.friday.assistant.model.ResourceGovernor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global Nervous System (§8) — the federation facade that coordinates multiple
 * intelligent organisms without performing their work.
 *
 *   GlobalNervousSystem
 *     ├─ CapabilityRouter     (who handles an event — cheapest valid)
 *     ├─ OrganismCoordinator  (multi-organism pipelines / fan-out)
 *     ├─ PredictiveRouter     (prepare the likely next step — no execution)
 *     ├─ ArbitrationEngine    (resolve conflicting organism decisions)
 *     ├─ MicroSystemRegistry  (discovery: «What are you? What can you do?»)
 *     └─ ResourceGovernor     (admission control, RAM/CPU/thermal)
 *
 * This is a *higher* coordination layer above the communication-body
 * [ai.friday.assistant.body.BodyCoordinator] — it extends, never replaces it. The
 * federation's SyncFabric stays the transport; this class is the stable entry
 * point organisms and future layers query. Dormant when unused (§18).
 */
class GlobalNervousSystem(
    val router: CapabilityRouter,
    val coordinator: OrganismCoordinator,
    val predictive: PredictiveRouter,
    val arbitration: ArbitrationEngine,
    val registry: MicroSystemRegistry,
    val governor: ResourceGovernor,
    val failureSurface: FailureSurface
) {

    private val _state = MutableStateFlow(NervousState.DORMANT)
    val state: StateFlow<NervousState> = _state.asStateFlow()
    @Volatile private var lastRoutedCapability: String? = null

    /** Activate only when at least one callable organism is ready. */
    fun activate() {
        _state.value = if (capabilities.isEmpty()) NervousState.DEGRADED else NervousState.ACTIVE
    }

    fun refreshHealthState() {
        if (_state.value == NervousState.DORMANT) return
        _state.value = if (capabilities.isEmpty()) NervousState.DEGRADED else NervousState.ACTIVE
    }

    fun suspendSystem() {
        _state.value = NervousState.DORMANT
        lastRoutedCapability = null
    }

    /** «What can you do?» — every capability the federation can route to. */
    val capabilities: Set<String> get() = coordinator.readyCapabilities

    /** «What are you?» — manifest of every registered organism. */
    fun manifests(): List<ai.friday.assistant.organism.OrganismManifests> = coordinator.allManifests()

    /** «Are you healthy?» — health snapshot of every registered organism. */
    fun health(): List<ai.friday.assistant.organism.HealthManifest> =
        coordinator.allManifests().map { it.health }

    /** «What resources do you need?» — admission snapshot of every organism. */
    fun resources(): List<ai.friday.assistant.organism.ResourceManifest> =
        coordinator.allManifests().map { it.resource }

    /** Register a newly-promoted organism (§22 "nervous system discovers it"). */
    fun register(system: MicroSystemContract) {
        registry.register(system)
    }

    /** Route one capability request through the cheapest valid provider. */
    suspend fun route(capability: String, inputs: Map<String, Any>): RouteResult {
        if (_state.value == NervousState.DORMANT || capabilities.isEmpty()) {
            return RouteResult(
                success = false,
                capability = capability,
                gapDetected = true,
                lastError = "Nervous system is " + _state.value.name.lowercase()
            )
        }
        predictive.prepare(capability)
        val result = router.route(capability, inputs)
        if (result.success) {
            lastRoutedCapability?.takeIf { it != capability }?.let { previous ->
                predictive.observe(previous, capability)
            }
            lastRoutedCapability = capability
        } else if (result.gapDetected) {
            _state.value = NervousState.DEGRADED
        }
        return result
    }

    /** Ask the federation: «does any organism provide X?» */
    fun hasCapability(capability: String): Boolean = router.hasProvider(capability)

    /** Broadcast a synchronous message across the federation. */
    suspend fun publish(message: SyncMessage): Int = coordinator.broadcast(message)

    /**
     * Ask the same ResourceGovernor used by ModelManager whether an organ wake
     * is safe. This avoids a second, stale admission authority in the nervous
     * system; callers supply the real organ tier and essentiality.
     */
    fun admissionView(
        organRole: String,
        tier: ModelTier,
        essential: Boolean = false
    ) = governor.admit(OrganWakeRequest(organRole = organRole, tier = tier, essential = essential))
}

/** Federation-level nervous state (§18 dormancy). */
enum class NervousState { DORMANT, ACTIVE, DEGRADED }
