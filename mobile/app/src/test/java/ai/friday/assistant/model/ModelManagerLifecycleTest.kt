package ai.friday.assistant.model

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.failure.FailureCause
import ai.friday.assistant.failure.FailureSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.CoroutineContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MODEL-MANAGER-LIFECYCLE acceptance fixtures.
 *
 * ModelManager is exercised with an injected in-memory [FakeModelBackend] and
 * a deterministic fake clock (autoSweep = false, sweeps driven by hand). The
 * production ResourceGovernor is injected unwired (always-healthy snapshot),
 * so the ACCEPT / DENY / DEGRADE_TO matrix is deterministic.
 */
class ModelManagerLifecycleTest {

    private var now = 0L

    private fun manager(
        backend: ModelBackend,
        governor: ResourceGovernor = ResourceGovernor(),
        cooldownMs: Long = 1_000L
    ): ModelManager = ModelManager(
        context = null,
        scope = CoroutineScope(Dispatchers.Default),
        backend = backend,
        resourceGovernor = governor,
        cooldownMs = cooldownMs,
        clock = { now },
        autoSweep = false
    )

    private class FailingRuntimeDiagnosticsBackend :
        ModelBackend by FakeModelBackend(),
        ModelBackendRuntimeDiagnostics {
        override suspend fun runtimeSnapshot(): ModelBackendRuntimeSnapshot {
            throw IllegalStateException("inference service bind failed")
        }
    }

    @Test
    fun `runtime diagnostics preserve failed IPC as explicit unknown evidence`() = runBlocking {
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = FailingRuntimeDiagnosticsBackend(),
            resourceGovernor = ResourceGovernor(),
            autoSweep = false
        )

        val snapshot = manager.runtimeDiagnosticsSnapshot()
            ?: throw AssertionError("a diagnostics-capable backend must return an evidence snapshot")

        assertEquals(ModelBackendRuntimeState.UNKNOWN, snapshot.state)
        assertEquals("unknown", snapshot.processEpoch)
        assertEquals("inference service bind failed", snapshot.unavailableReason)
    }

    /** Always refuses — proves ModelManager degrades instead of throwing/hanging. */
    private class DenyGovernor : ResourceGovernor() {
        override fun admit(request: OrganWakeRequest): AdmissionDecision = AdmissionDecision.DENY
    }

    /** Always degrades one hop down the ladder. */
    private class DegradeGovernor : ResourceGovernor() {
        override fun admit(request: OrganWakeRequest): AdmissionDecision =
            AdmissionDecision.DEGRADE_TO(request.tier.lowerTier ?: request.tier)
    }

    @Test
    fun `cached resident handle is not reported available after isolated backend loss`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend)
        val handle = m.request(OrganRole.RESIDENT, task = "resident-availability", modelId = "resident-model")

        assertTrue(m.isTierLoaded(ModelTier.RESIDENT))
        assertTrue(m.isTierAvailable(ModelTier.RESIDENT))

        // The isolated service can die independently of the manager's cached handle.
        backend.available = false
        assertTrue("the cached lifecycle handle still exists", m.isTierLoaded(ModelTier.RESIDENT))
        assertFalse("a disconnected backend must not be treated as usable", m.isTierAvailable(ModelTier.RESIDENT))

        backend.available = true
        assertTrue("a recovered backend can make the handle usable again", m.isTierAvailable(ModelTier.RESIDENT))
        assertTrue(backend.isLoaded(handle))
    }

    @Test
    fun `loaded model identity follows the live backend handle and clears after unload`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend)
        val handle = m.request(
            OrganRole.REASONING,
            task = "reasoning-identity",
            modelId = "qwen3.5-2b-test"
        )

        assertEquals("qwen3.5-2b-test", m.loadedModelId(ModelTier.ON_DEMAND_REASONING))
        backend.available = false
        assertEquals(null, m.loadedModelId(ModelTier.ON_DEMAND_REASONING))
        backend.available = true
        assertEquals("qwen3.5-2b-test", m.loadedModelId(ModelTier.ON_DEMAND_REASONING))

        now = 1_001L
        m.runCooldownSweep()
        assertFalse(backend.isLoaded(handle))
        assertEquals(null, m.loadedModelId(ModelTier.ON_DEMAND_REASONING))
    }

    @Test
    fun `loaded model identity reports backend resolved model rather than logical alias`() = runBlocking {
        val delegate = FakeModelBackend()
        val backend = object : ModelBackend by delegate {
            override fun resolvedModelId(handle: ModelHandle): String? =
                if (delegate.isLoaded(handle) && delegate.isAvailable(handle)) "qwen3-0.6b" else null
        }
        val m = manager(backend)
        m.request(
            OrganRole.RESIDENT,
            task = "resident-resolved-identity",
            modelId = "friday-resident:latest"
        )

        assertEquals("qwen3-0.6b", m.loadedModelId(ModelTier.RESIDENT))
    }

    @Test
    fun `resident tier stays warm through arbitrary idle time without memory pressure`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend)

        val resident = m.request(OrganRole.RESIDENT, task = "resident-ac1", modelId = "resident-model")
        assertTrue("resident request must come back loaded", backend.isLoaded(resident))

        // Arbitrarily long idle without Android memory pressure keeps the resident tier warm.
        now = 1_000_000L
        m.runCooldownSweep()
        assertTrue("resident must survive arbitrary idle time", backend.isLoaded(resident))
        assertEquals("cooldown must never unload the resident tier", 0, backend.unloadCount)

        // And a later resident request still returns the same loaded handle.
        val again = m.request(OrganRole.RESIDENT, task = "resident-ac1-again", modelId = "resident-model")
        assertEquals("resident requests must reuse the resident handle", resident.id, again.id)
        assertEquals("no second load for the resident tier", 1, backend.loadCount)
    }

    @Test
    fun `next wake evicts a handle independently reclaimed by the backend`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend)
        val first = m.request(OrganRole.RESIDENT, task = "first", modelId = "resident-model")
        backend.unloadModel(first)
        assertFalse(backend.isLoaded(first))

        val second = m.request(OrganRole.RESIDENT, task = "reload-after-nae-reclaim", modelId = "resident-model")
        assertTrue(backend.isLoaded(second))
        assertNotEquals("an independently reclaimed backend handle must be replaced, not reused", first.id, second.id)
        assertEquals(2, backend.loadCount)
    }

    @Test
    fun `resident language model is reclaimed only under Android memory pressure after idle grace`() = runBlocking {
        val backend = FakeModelBackend()
        val pressure = object : ResourceSnapshot by ResourceSnapshot.alwaysHealthy() {
            override val isLowMemory: Boolean = true
        }
        val m = manager(
            backend,
            governor = ResourceGovernor(snapshotProvider = { pressure })
        )
        val resident = m.request(OrganRole.RESIDENT, task = "resident-pressure", modelId = "resident-model")
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS - 1
        m.runCooldownSweep()
        assertTrue("resident model remains during the safety grace", backend.isLoaded(resident))
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS
        m.runCooldownSweep()
        assertFalse("idle resident LLM can be reclaimed to protect Android", backend.isLoaded(resident))
        assertEquals(1, backend.unloadCount)
    }

    @Test
    fun `severe Shizuku PSI reclaims idle resident LLM after the safety grace`() = runBlocking {
        val backend = FakeModelBackend()
        val pressure = object : ResourceSnapshot by ResourceSnapshot.alwaysHealthy() {
            override val shizukuMemoryPressureLevel: Int = 2
        }
        val m = manager(
            backend,
            governor = ResourceGovernor(snapshotProvider = { pressure })
        )
        val resident = m.request(OrganRole.RESIDENT, task = "resident-shizuku-pressure", modelId = "resident-model")
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS - 1
        m.runCooldownSweep()
        assertTrue("resident model remains during the safety grace", backend.isLoaded(resident))
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS
        m.runCooldownSweep()
        assertFalse("severe Shizuku PSI allows idle resident LLM reclamation", backend.isLoaded(resident))
        assertEquals(1, backend.unloadCount)
    }

    @Test
    fun `memory pressure never reclaims a model during active generation`() = runBlocking {
        val backend = FakeModelBackend(generateLatencyMs = 250L)
        val pressure = object : ResourceSnapshot by ResourceSnapshot.alwaysHealthy() {
            override val shizukuMemoryPressureLevel: Int = 2
        }
        val m = manager(
            backend,
            governor = ResourceGovernor(snapshotProvider = { pressure })
        )
        val resident = m.request(OrganRole.RESIDENT, task = "resident-active", modelId = "resident-model")
        val generation = async { m.generateOnTier(ModelTier.RESIDENT, "keep this model pinned") }
        delay(40L)
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS * 2
        m.runCooldownSweep()
        assertTrue("active inference pins the resident model", backend.isLoaded(resident))
        assertTrue(generation.await().content.isNotBlank())
        now += ModelManager.PRESSURE_RECLAIM_GRACE_MS
        m.runCooldownSweep()
        assertFalse("model becomes reclaimable after generation ends and idle grace passes", backend.isLoaded(resident))
    }

    private class PausedDispatcher : CoroutineDispatcher() {
        private val queued = java.util.ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            queued.addLast(block)
        }
        fun runAll() {
            while (queued.isNotEmpty()) queued.removeFirst().run()
        }
    }

    @Test
    fun `turn booked model is pinned before the send coroutine is scheduled`() = runBlocking {
        val backend = FakeModelBackend()
        val dispatcher = PausedDispatcher()
        val pressure = object : ResourceSnapshot by ResourceSnapshot.alwaysHealthy() {
            override val isLowMemory: Boolean = true
        }
        val m = ModelManager(
            context = null,
            scope = CoroutineScope(dispatcher),
            backend = backend,
            resourceGovernor = ResourceGovernor(snapshotProvider = { pressure }),
            clock = { now },
            autoSweep = false
        )
        val handle = m.request(OrganRole.RESIDENT, task = "booked-send", modelId = "resident-model")
        m.noteTurnServe(handle)

        // The coroutine cannot start yet. send() itself must already have pinned it.
        m.send("preserve the booked model")
        now = ModelManager.PRESSURE_RECLAIM_GRACE_MS * 2
        m.runCooldownSweep()
        assertTrue("the booked handle must survive pressure before coroutine dispatch", backend.isLoaded(handle))

        dispatcher.runAll()
        assertEquals("ok (offline)", m.status.value)

        now += ModelManager.PRESSURE_RECLAIM_GRACE_MS
        m.runCooldownSweep()
        assertFalse("the model becomes reclaimable after the send releases its pin", backend.isLoaded(handle))
    }

    @Test
    fun `unavailable reasoning handle falls back to offline human provider`() = runBlocking {
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = UnavailableModelBackend(),
            resourceGovernor = ResourceGovernor(),
            autoSweep = false
        )
        val handle = manager.request(
            OrganRole.REASONING,
            task = "offline-fallback",
            modelId = "unavailable-reasoner"
        )

        assertFalse(manager.isTierAvailable(ModelTier.ON_DEMAND_REASONING))
        manager.noteTurnServe(handle)
        manager.send("hello Friday")

        var waited = 0
        while (manager.lastReply.value.isBlank() && waited < 5_000) {
            delay(10)
            waited += 10
        }
        assertTrue(
            "an unavailable model must not suppress Friday's offline provider",
            manager.lastReply.value.contains("Hey. I'm Friday", ignoreCase = true)
        )
    }

    @Test
    fun `unavailable offline runtime reports a structured dependency failure`() = runBlocking {
        val surface = FailureSurface(nowMs = { now })
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = UnavailableModelBackend(),
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        manager.request(
            OrganRole.REASONING,
            task = "structured-unavailable-runtime",
            modelId = "unavailable-reasoner"
        )

        val failure = surface.recentFailures.value.single()
        assertEquals(FailureCause.DEPENDENCY_FAILURE, failure.failureCause)
        assertEquals(
            "The Friday-owned offline model runtime is not installed or unavailable.",
            failure.cause
        )
        assertEquals("friday-native-offline-inference", failure.dependency)
    }

    @Test
    fun `missing GGUF artifact is not mislabeled as a missing native runtime`() = runBlocking {
        val reason = "No compatible local GGUF model is selected."
        val surface = FailureSurface(nowMs = { now })
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = UnavailableModelBackend(reason),
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        manager.request(
            OrganRole.RESIDENT,
            task = "missing-resident-artifact",
            modelId = "friday-resident:latest"
        )

        val failure = surface.recentFailures.value.first()
        assertEquals(FailureCause.DEPENDENCY_FAILURE, failure.failureCause)
        assertEquals("offline-model-artifact", failure.dependency)
        assertEquals(reason, failure.cause)
    }

    @Test
    fun `memory admission refusal is reported as resource exhaustion with the exact backend reason`() = runBlocking {
        val reason = "The model working set plus Android reserve exceeds available RAM."
        val surface = FailureSurface(nowMs = { now })
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = UnavailableModelBackend(reason),
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        manager.request(
            OrganRole.REASONING,
            task = "memory-blocked-model",
            modelId = "imported:large-model"
        )

        val failure = surface.recentFailures.value.single()
        assertEquals(FailureCause.RESOURCE_EXHAUSTION, failure.failureCause)
        assertEquals(reason, failure.cause)
        assertTrue("the failure surface should preserve the actionable reason", failure.userMessage.orEmpty().contains(reason))
        assertEquals(null, failure.dependency)
    }

    @Test
    fun `unsupported model fingerprint is not reported as a missing dependency`() = runBlocking {
        val reason = "The GGUF chat-template fingerprint is unsupported by this worker."
        val surface = FailureSurface(nowMs = { now })
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = UnavailableModelBackend(reason),
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        manager.request(
            OrganRole.REASONING,
            task = "unsupported-template",
            modelId = "imported:unsupported-model"
        )

        val failure = surface.recentFailures.value.first()
        assertEquals(FailureCause.UNSUPPORTED, failure.failureCause)
        assertEquals(null, failure.dependency)
        assertEquals(reason, failure.cause)
    }

    @Test
    fun `later resource admission reason replaces an earlier generic dependency report`() = runBlocking {
        val backend = UnavailableModelBackend()
        val surface = FailureSurface(nowMs = { now })
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        manager.request(
            OrganRole.RESIDENT,
            task = "first-generic-failure",
            modelId = "friday-resident:latest"
        )
        assertEquals(FailureCause.DEPENDENCY_FAILURE, surface.recentFailures.value.last().failureCause)

        val reason = "The model working set plus Android reserve exceeds available RAM."
        backend.unavailableReasonText = reason
        manager.request(
            OrganRole.RESIDENT,
            task = "later-memory-failure",
            modelId = "friday-resident:latest"
        )

        val latest = surface.recentFailures.value.first()
        assertEquals(FailureCause.RESOURCE_EXHAUSTION, latest.failureCause)
        assertEquals(reason, latest.cause)
        assertTrue("the latest failure must retain its actionable reason", latest.userMessage.orEmpty().contains(reason))
        val aggregate = surface.currentFailures.value.single()
        assertEquals("the aggregate must not retain the obsolete native dependency", null, aggregate.dependency)
        assertTrue("the aggregate must publish the latest actionable reason", aggregate.lastUserMessage.orEmpty().contains(reason))
    }

    @Test
    fun `on-demand tier loads once reuses the same handle and auto-unloads after cooldown`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend)

        val first = m.request(OrganRole.REASONING, task = "reasoning-ac2", modelId = "reasoning-model")
        assertEquals("first use loads exactly once", 1, backend.loadCount)
        assertTrue(backend.isLoaded(first))

        val second = m.request(OrganRole.REASONING, task = "reasoning-ac2-again", modelId = "reasoning-model")
        assertEquals("second use must reuse the handle, not reload", 1, backend.loadCount)
        assertEquals("same logical handle served", first.id, second.id)

        // Cooldown expires with no new request -> automatic unload.
        now = 1_000L
        m.runCooldownSweep()
        assertEquals("expired cooldown must trigger the automatic unload", 1, backend.unloadCount)
        assertFalse("handle must be invalidated by the automatic unload", backend.isLoaded(first))

        // A later request loads a fresh handle again.
        val third = m.request(OrganRole.REASONING, task = "reasoning-ac2-later", modelId = "reasoning-model")
        assertEquals("post-unload request must reload", 2, backend.loadCount)
        assertNotEquals("fresh handle after unload", first.id, third.id)
    }

    @Test
    fun `DENY from the governor serves the request from the next-lower tier`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend, governor = DenyGovernor())

        val handle = m.request(OrganRole.REASONING, task = "reasoning-ac3-deny", modelId = "reasoning-model")
        assertTrue("DENY must degrade to the resident tier instead of throwing or hanging", backend.isLoaded(handle))
        assertEquals("degraded wake must still load through the single backend", 1, backend.loadCount)
    }

    @Test
    fun `DEGRADE_TO from the governor serves the request from the next-lower tier`() = runBlocking {
        val backend = FakeModelBackend()
        val m = manager(backend, governor = DegradeGovernor())

        val handle = m.request(OrganRole.REASONING, task = "reasoning-ac3-degrade", modelId = "reasoning-model")
        assertTrue("DEGRADE_TO must drop to the lower tier instead of throwing or hanging", backend.isLoaded(handle))
        assertEquals(1, backend.loadCount)
    }

    @Test
    fun `concurrent requests for the same on-demand tier share a single in-flight load`() = runBlocking {
        val backend = FakeModelBackend(loadLatencyMs = 150L)
        val m = manager(backend)

        val first = async { m.request(OrganRole.REASONING, task = "reasoning-ac4-a", modelId = "shared-model") }
        val second = async { m.request(OrganRole.REASONING, task = "reasoning-ac4-b", modelId = "shared-model") }

        val a = first.await()
        val b = second.await()
        assertEquals("both callers must receive the same handle", a.id, b.id)
        assertEquals("concurrent requests must share one in-flight load", 1, backend.loadCount)
        assertTrue(backend.isLoaded(a))
    }
    @Test
    fun `generateOnTier uses the process-isolated resident backend rather than the active heuristic adapter`() = runBlocking {
        val backend = FakeModelBackend(cannedResponse = { "local-resident:" + it.take(40) })
        val m = manager(backend)

        val resident = m.request(OrganRole.RESIDENT, task = "offline-planner", modelId = "friday-resident:latest")
        assertTrue(backend.isAvailable(resident))
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)

        val result = m.generateOnTier(ModelTier.RESIDENT, "decompose this local task")
        assertEquals("local-resident:decompose this local task", result.content)
        assertEquals("friday-resident:latest", result.model)
        assertEquals(1, backend.generateCount)
    }

}