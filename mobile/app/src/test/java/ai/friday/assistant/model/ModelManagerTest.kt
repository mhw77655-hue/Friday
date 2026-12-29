package ai.friday.assistant.model

import ai.friday.assistant.model.asm.NanoAwareAarch64AsmBackend

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.adapters.HeuristicAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The human ModelManager is an offline-only provider boundary. */
class ModelManagerTest {

    @Test
    fun `admission rejection keeps its actionable resource reason in the exception message`() {
        val reason = "Required free memory: 1,400 MB; available: 880 MB."
        val failure = ModelAdmissionRejectedException(reason)

        assertEquals(reason, failure.reason)
        assertTrue(failure.message.orEmpty().contains(reason))
        assertTrue(failure.message.orEmpty().startsWith("model_admission_rejected: "))
    }


    private fun manager(backend: ModelBackend? = null): ModelManager =
        ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend
        )

    @Test
    fun `runtime diagnostics are queried from the backend capability and missing capability stays unknown`() = runBlocking {
        val snapshot = ModelBackendRuntimeSnapshot(
            backendId = "aarch64.asm.nano",
            processEpoch = "12345678-1234-1234-1234-123456789abc",
            activeModelCount = 1,
            activeGenerationCount = 2,
            capabilities = ModelBackendCapabilities(
                supported = setOf(
                    ModelBackendCapability.STREAMING,
                    ModelBackendCapability.RUNTIME_DIAGNOSTICS
                )
            ),
            state = ModelBackendRuntimeState.SERVICE_READY,
            capturedAtEpochMs = 1L
        )
        val backend = object : ModelBackend by FakeModelBackend(), ModelBackendRuntimeDiagnostics {
            override suspend fun runtimeSnapshot(): ModelBackendRuntimeSnapshot = snapshot
        }
        val diagnosticsManager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        assertEquals(snapshot, diagnosticsManager.runtimeDiagnosticsSnapshot())

        val ordinaryManager = manager()
        assertEquals(null, ordinaryManager.runtimeDiagnosticsSnapshot())
    }

    @Test
    fun `point embeddings reuse a pinned warm resident model without loading another model`() = runBlocking {
        val backend = PointEmbeddingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        manager.request(OrganRole.RESIDENT, task = "point-embedding-resident")
        val loadCountBeforeEmbedding = backend.loadCount
        val provider = ai.friday.assistant.memory.ActiveModelPointEmbeddingProvider { manager }

        val vectors = provider.embedBatchAsync(listOf("query", "memory one", "memory two"))

        assertEquals(loadCountBeforeEmbedding, backend.loadCount)
        assertEquals(1, backend.embedCalls)
        assertEquals(3, vectors.size)
        assertTrue(vectors.all { it.size == 8 })
        assertEquals(8, provider.dimension)
        assertEquals(
            "friday.point.v1:${ModelManager.TIER_MODEL_ID_RESIDENT}:d=8",
            provider.modelId
        )
        assertTrue(manager.isTierLoaded(ModelTier.RESIDENT))
    }

    @Test
    fun `point embeddings fail closed when no model is warm and never load one`() = runBlocking {
        val backend = PointEmbeddingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )

        val provider = ai.friday.assistant.memory.ActiveModelPointEmbeddingProvider { manager }
        val failure = runCatching {
            provider.embedBatchAsync(listOf("query"))
        }.exceptionOrNull()

        assertTrue(failure is ai.friday.assistant.memory.EmbeddingUnavailableException)
        assertEquals(0, backend.loadCount)
        assertEquals(0, backend.embedCalls)
    }

    @Test
    fun `only the local heuristic is exposed to the human runtime`() {
        val m = manager()
        assertEquals(
            listOf(ModelProviderType.HEURISTIC),
            m.availableProviders.value.map { it.providerType }
        )
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)
        assertTrue(m.activeProvider.value is HeuristicAdapter)
    }

    @Test
    fun `heuristic activation succeeds without network access`() = runBlocking {
        val m = manager()
        val result = m.setActiveProvider(ModelProviderType.HEURISTIC)
        assertTrue(result.isSuccess)
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)
        assertTrue(m.providerHealth.value.isHealthy)
    }

    @Test
    fun `NONE maps to the local heuristic fallback`() = runBlocking {
        val m = manager()
        assertTrue(m.setActiveProvider(ModelProviderType.NONE).isSuccess)
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)
    }

    @Test
    fun `cloud and remote Friday cannot enter the human conversation provider catalogue`() = runBlocking {
        val m = manager()
        for (type in listOf(ModelProviderType.CLOUD, ModelProviderType.REMOTE_FRIDAY)) {
            assertTrue("switching $type must fail", m.setActiveProvider(type).isFailure)
            assertTrue("loading $type must fail", m.loadModel(type, "network-model").isFailure)
            assertTrue("unloading $type must fail", m.unloadModel(type).isFailure)
            assertTrue(
                "configuring $type must fail",
                m.configureProvider(type, ProviderConfig.Default).isFailure
            )
        }
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)
    }

    @Test
    fun `retired provider identifiers remain unavailable`() = runBlocking {
        val m = manager()
        val cfg = ProviderConfig(modelId = "unsupported", authToken = "unused")
        for (type in listOf(ModelProviderType.LLAMA_CPP, ModelProviderType.OLLAMA)) {
            assertTrue(m.configureProvider(type, cfg).isFailure)
            assertTrue(m.setActiveProvider(type).isFailure)
            assertTrue(m.availableProviders.value.none { it.providerType == type })
        }
        assertEquals(ModelProviderType.HEURISTIC, m.activeProvider.value.providerType)
    }

    @Test
    fun `retired provider identifiers direct users to the native offline model library`() = runBlocking {
        val m = manager()
        val configure = m.configureProvider(ModelProviderType.LLAMA_CPP, ProviderConfig.Default)
        val load = m.loadModel(ModelProviderType.OLLAMA, "local-model")
        val unload = m.unloadModel(ModelProviderType.LLAMA_CPP)

        listOf(configure, load, unload).forEach { result ->
            assertTrue(result.isFailure)
            assertTrue(
                "legacy provider APIs must explain the supported GGUF activation path",
                result.exceptionOrNull()?.message?.contains("offline model") == true
            )
        }
    }

    @Test
    fun `cloud and remote providers are absent from health checks`() = runBlocking {
        val m = manager()
        m.refreshHealth()
        val deadline = System.currentTimeMillis() + 5_000L
        while (m.providerHealths.value.size < 2 && System.currentTimeMillis() < deadline) {
            kotlinx.coroutines.delay(20)
        }
        assertEquals(setOf(ModelProviderType.HEURISTIC, ModelProviderType.NONE), m.providerHealths.value.keys)
        assertFalse(m.providerHealths.value.containsKey(ModelProviderType.CLOUD))
        assertFalse(m.providerHealths.value.containsKey(ModelProviderType.REMOTE_FRIDAY))
        assertTrue(m.providerHealths.value.getValue(ModelProviderType.HEURISTIC).isHealthy)
    }

    @Test
    fun `periodic health checks are idempotent and can be cancelled by their owner`() {
        val scope = CoroutineScope(Dispatchers.Default)
        val m = ModelManager(
            context = null,
            scope = scope,
            autoSweep = false
        )
        val jobField = ModelManager::class.java.getDeclaredField("healthCheckJob").apply {
            isAccessible = true
        }

        m.startHealthChecks(intervalMs = 60_000L)
        val firstJob = jobField.get(m) as Job
        assertTrue("health loop should be active after start", firstJob.isActive)

        m.startHealthChecks(intervalMs = 60_000L)
        assertSame("repeated starts must not create another health loop", firstJob, jobField.get(m))

        m.stopHealthChecks()
        assertTrue("owner stop must cancel the periodic health loop", firstJob.isCancelled)
        scope.cancel()
    }

    @Test
    fun `model manager carries the requested lifecycle tier into backend load config`() = runBlocking {
        val backend = FakeModelBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )

        manager.request(OrganRole.RESIDENT, task = "resident-tier-contract")
        assertEquals(ModelTier.RESIDENT, backend.lastLoadConfig?.tier)

        manager.request(OrganRole.REASONING, task = "reasoning-tier-contract")
        assertEquals(ModelTier.ON_DEMAND_REASONING, backend.lastLoadConfig?.tier)
    }

    @Test
    fun `imported resident model receives resident context budget not reasoning budget`() {
        val resident = NanoAwareAarch64AsmBackend.requestedContextTokens(
            ModelBackendConfig(
                modelId = "imported:owner-qwen-06b",
                modelPath = "/private/models/imported/qwen.gguf",
                tier = ModelTier.RESIDENT
            )
        )
        val reasoning = NanoAwareAarch64AsmBackend.requestedContextTokens(
            ModelBackendConfig(
                modelId = "imported:owner-qwen-06b",
                modelPath = "/private/models/imported/qwen.gguf",
                tier = ModelTier.ON_DEMAND_REASONING
            )
        )

        assertEquals(2048, resident)
        assertEquals(4096, reasoning)
    }

    @Test
    fun `native point embeddings wait for planner generation on the shared worker slot`() = runBlocking {
        val backend = SerialPointStreamingBackend()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        manager.request(OrganRole.RESIDENT, task = "serialize-point-with-planner")
        val generation = async {
            manager.generateOnTier(ModelTier.RESIDENT, "planner task")
        }
        backend.generationStarted.await()

        val embedding = async {
            manager.embedWithActiveModel(listOf("memory candidate"))
        }
        val startedBeforeRelease = withTimeoutOrNull(100L) {
            backend.pointStarted.await()
            true
        } ?: false
        assertFalse("POINT must wait while planner generation owns the single worker slot", startedBeforeRelease)

        backend.releaseGeneration.complete(Unit)
        assertEquals("neural", generation.await().content)
        assertEquals(1, embedding.await().vectors.size)
        assertTrue(backend.pointStarted.isCompleted)
        assertFalse("Planner generation and POINT must never overlap", backend.overlapped)
        scope.cancel()
    }

    @Test
    fun `native point embeddings wait for the production contextual generation slot`() = runBlocking {
        val backend = SerialPointStreamingBackend()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        val handle = manager.request(OrganRole.RESIDENT, task = "serialize-point-with-conversation")
        val generation = async {
            manager.sendWithContextAsync("hold the worker slot", emptyList(), handle)
        }
        backend.generationStarted.await()

        val embedding = async {
            manager.embedWithActiveModel(listOf("memory candidate"))
        }
        val startedBeforeRelease = withTimeoutOrNull(100L) {
            backend.pointStarted.await()
            true
        } ?: false
        assertFalse("POINT must wait while contextual generation owns the single worker slot", startedBeforeRelease)

        backend.releaseGeneration.complete(Unit)
        assertEquals("neural", generation.await())
        assertEquals(1, embedding.await().vectors.size)
        assertTrue(backend.pointStarted.isCompleted)
        assertFalse("Generation and POINT must never overlap", backend.overlapped)
        scope.cancel()
    }

    @Test
    fun `production conversation consumes the selected model through its real stream`() = runBlocking {
        val backend = StreamingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        val handle = manager.request(OrganRole.RESIDENT, task = "conversation-stream")
        val reply = manager.sendWithContextAsync("Hello Friday", emptyList(), handle)

        assertEquals("streamed:Hello Friday", reply)
        assertEquals(handle.modelId, manager.lastNeuralModelId.value)
        assertEquals(1, backend.streamCalls)
        assertEquals(0, backend.unaryCalls)
    }

    @Test
    fun `streaming conversation injects actual retrieved memory content`() = runBlocking {
        val backend = StreamingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        val handle = manager.request(OrganRole.RESIDENT, task = "conversation-memory")
        val memory = ai.friday.assistant.body.MemoryItem(
            id = "memory-1",
            type = ai.friday.assistant.body.MemoryType.FACT,
            content = "Owner prefers concise engineering reports.",
            timestamp = 1L,
            tags = emptyList(),
            relevance = 1.0f
        )

        manager.sendWithContextAsync("Prepare a report", listOf(memory), handle)

        assertTrue(backend.lastPrompt.orEmpty().contains("Owner prefers concise engineering reports."))
        assertFalse(backend.lastPrompt.orEmpty().contains("$" + "{it.content}"))
    }

    @Test
    fun `unknown worker stop reason never counts as successful neural generation`() = runBlocking {
        val backend = StreamingTestBackend(finishReason = "unknown_worker_stop")
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        val handle = manager.request(OrganRole.RESIDENT, task = "unknown-finish-reason")
        manager.noteTurnServe(handle)
        manager.send("This must not be marked as a successful neural response.")

        withTimeout(5_000L) {
            manager.status.first { it.contains("UNSUCCESSFUL_FINISH_REASON") }
        }

        assertTrue("Unknown finish reasons must not record a successful neural model.",
            manager.lastNeuralModelId.value == null)
        assertEquals("Failed inference must publish only the bounded failure response.",
            MODEL_SERVER_UNREACHABLE_REPLY, manager.lastReply.value)
        assertTrue("The test must exercise the real streaming backend.",
            backend.streamCalls > 0)
        scope.cancel()
    }

    @Test
    fun `fire and forget failure publishes fallback before failure status`() = runBlocking {
        val backend = StreamingTestBackend(streamFailure = IllegalStateException("private backend detail"))
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val failureSurface = ai.friday.assistant.failure.FailureSurface()
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            failureSurface = failureSurface,
            autoSweep = false
        )
        val observedReplyAtFailureStatus = CompletableDeferred<String>()
        val observer = CoroutineScope(Dispatchers.Unconfined).launch(start = CoroutineStart.UNDISPATCHED) {
            manager.status.collect { status ->
                if (status.contains("brain unreachable")) {
                    observedReplyAtFailureStatus.complete(manager.lastReply.value)
                }
            }
        }
        val admitted = manager.request(OrganRole.RESIDENT, task = "failure-publication-order")
        manager.noteTurnServe(admitted)
        manager.send("force a streaming failure")

        assertEquals(
            "The bounded fallback must be visible before the failure status is published.",
            MODEL_SERVER_UNREACHABLE_REPLY,
            withTimeout(5_000L) { observedReplyAtFailureStatus.await() }
        )
        val report = failureSurface.recentFailures.value.first()
        assertEquals("attempt_send", report.operation)
        assertEquals(IllegalStateException::class.java.name, report.cause)
        assertFalse(report.metadata["stack"].isNullOrBlank())
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `empty generation publishes fallback before failure status`() = runBlocking {
        val backend = StreamingTestBackend(emitText = false)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        val observedReplyAtFailureStatus = CompletableDeferred<String>()
        val observer = CoroutineScope(Dispatchers.Unconfined).launch(start = CoroutineStart.UNDISPATCHED) {
            manager.status.collect { status ->
                if (status.contains("brain unreachable")) {
                    observedReplyAtFailureStatus.complete(manager.lastReply.value)
                }
            }
        }
        val admitted = manager.request(OrganRole.RESIDENT, task = "empty-generation-publication-order")
        manager.noteTurnServe(admitted)
        manager.send("produce an empty response")

        assertEquals(
            "The bounded fallback must be visible before the failure status is published.",
            MODEL_SERVER_UNREACHABLE_REPLY,
            withTimeout(5_000L) { observedReplyAtFailureStatus.await() }
        )
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `async empty generation publishes fallback before failure status`() = runBlocking {
        val backend = StreamingTestBackend(emitText = false)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val manager = ModelManager(context = null, scope = scope, backend = backend, autoSweep = false)
        val handle = manager.request(OrganRole.RESIDENT, task = "async-empty-generation")
        val observedReplyAtFailureStatus = CompletableDeferred<String>()
        val observer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            manager.status.collect { status ->
                if (status.contains("EMPTY_GENERATION")) {
                    observedReplyAtFailureStatus.complete(manager.lastReply.value)
                }
            }
        }

        val reply = manager.sendWithContextAsync("empty output", emptyList(), handle)

        assertEquals(MODEL_SERVER_UNREACHABLE_REPLY, reply)
        assertEquals(
            MODEL_SERVER_UNREACHABLE_REPLY,
            withTimeout(5_000L) { observedReplyAtFailureStatus.await() }
        )
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `async unavailable model publishes fallback before failure status`() = runBlocking {
        val backend = StreamingTestBackend()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val manager = ModelManager(context = null, scope = scope, backend = backend, autoSweep = false)
        val handle = manager.request(OrganRole.RESIDENT, task = "async-unavailable-model")
        backend.available = false
        val observedReplyAtFailureStatus = CompletableDeferred<String>()
        val observer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            manager.status.collect { status ->
                if (status.contains("MODEL_UNAVAILABLE")) {
                    observedReplyAtFailureStatus.complete(manager.lastReply.value)
                }
            }
        }

        val reply = manager.sendWithContextAsync("unavailable output", emptyList(), handle)

        assertEquals(MODEL_SERVER_UNREACHABLE_REPLY, reply)
        assertEquals(
            MODEL_SERVER_UNREACHABLE_REPLY,
            withTimeout(5_000L) { observedReplyAtFailureStatus.await() }
        )
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `context failure publishes fallback before failure status`() = runBlocking {
        val backend = StreamingTestBackend(streamFailure = IllegalStateException("private backend detail"))
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val failureSurface = ai.friday.assistant.failure.FailureSurface()
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            failureSurface = failureSurface,
            autoSweep = false
        )
        val observedReplyAtFailureStatus = CompletableDeferred<String>()
        val observer = CoroutineScope(Dispatchers.Unconfined).launch(start = CoroutineStart.UNDISPATCHED) {
            manager.status.collect { status ->
                if (status.contains("generation failed")) {
                    observedReplyAtFailureStatus.complete(manager.lastReply.value)
                }
            }
        }
        val handle = manager.request(OrganRole.RESIDENT, task = "context-failure-publication-order")
        val response = manager.sendWithContextAsync("force a contextual streaming failure", emptyList(), handle)

        assertEquals(MODEL_SERVER_UNREACHABLE_REPLY, response)
        assertEquals(
            "The bounded fallback must be visible before the failure status is published.",
            MODEL_SERVER_UNREACHABLE_REPLY,
            withTimeout(5_000L) { observedReplyAtFailureStatus.await() }
        )
        val report = failureSurface.recentFailures.value.first()
        assertEquals("send_with_context_async", report.operation)
        assertEquals(IllegalStateException::class.java.name, report.cause)
        assertFalse(report.metadata["stack"].isNullOrBlank())
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `successful fire and forget reply is observed only after success status`() = runBlocking {
        val backend = StreamingTestBackend()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val manager = ModelManager(context = null, scope = scope, backend = backend, autoSweep = false)
        val observedStatusAtReply = CompletableDeferred<String>()
        val observer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            manager.lastReply.collect { reply ->
                if (reply.isNotBlank()) observedStatusAtReply.complete(manager.status.value)
            }
        }
        val handle = manager.request(OrganRole.RESIDENT, task = "success-publication-order")
        manager.noteTurnServe(handle)
        manager.send("successful reply")

        assertEquals("ok (offline)", withTimeout(5_000L) { observedStatusAtReply.await() })
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `successful async contextual reply is observed only after success status`() = runBlocking {
        val backend = StreamingTestBackend()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val manager = ModelManager(context = null, scope = scope, backend = backend, autoSweep = false)
        val handle = manager.request(OrganRole.RESIDENT, task = "async-success-publication-order")
        manager.noteTurnServe(handle)
        val observedStatusAtReply = CompletableDeferred<String>()
        val observer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            manager.lastReply.collect { reply ->
                if (reply.isNotBlank()) observedStatusAtReply.complete(manager.status.value)
            }
        }

        val reply = manager.sendWithContextAsync("successful contextual reply", emptyList(), handle)

        assertTrue(reply.isNotBlank())
        assertEquals("ok (offline)", withTimeout(5_000L) { observedStatusAtReply.await() })
        observer.cancel()
        scope.cancel()
    }

    @Test
    fun `owner interruption cancels the production contextual streaming generation`() = runBlocking {
        val backend = CancellableStreamingBackend()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        val handle = manager.request(OrganRole.RESIDENT, task = "interrupt-contextual-test")
        val generation = async {
            manager.sendWithContextAsync("long contextual request", emptyList(), handle)
        }

        withTimeout(3_000) { backend.started.await() }
        manager.cancelCurrentGeneration()
        withTimeout(3_000) { backend.cancelled.await() }
        val outcome = runCatching { generation.await() }

        assertTrue(outcome.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals("", manager.lastReply.value)
        assertEquals("cancelled", manager.status.value)
        scope.cancel()
    }

    @Test
    fun `heuristic reply is explicitly labelled and never claims a neural model identity`() = runBlocking {
        val m = manager()
        m.send("hello Friday")
        withTimeout(3_000) {
            while (m.lastReply.value.isBlank()) kotlinx.coroutines.delay(10)
        }
        assertTrue(m.status.value.contains("heuristic fallback"))
        assertEquals(null, m.lastNeuralModelId.value)
    }

    private class SerialPointStreamingBackend :
        StreamingModelBackend,
        PointEmbeddingModelBackend,
        ModelBackendCapabilityProvider,
        ModelBackend by FakeModelBackend() {
        val generationStarted = CompletableDeferred<Unit>()
        val releaseGeneration = CompletableDeferred<Unit>()
        val pointStarted = CompletableDeferred<Unit>()
        private val activeOperations = java.util.concurrent.atomic.AtomicInteger(0)
        @Volatile var overlapped: Boolean = false
            private set

        override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
            supported = setOf(
                ModelBackendCapability.STREAMING,
                ModelBackendCapability.POINT_EMBEDDINGS
            )
        )

        override fun generateStream(
            handle: ModelHandle,
            prompt: String
        ): Flow<GenerationEvent> = flow {
            if (activeOperations.incrementAndGet() > 1) overlapped = true
            generationStarted.complete(Unit)
            try {
                releaseGeneration.await()
                emit(GenerationEvent.TextDelta(0, "neural"))
                emit(GenerationEvent.Completed(1, ModelGenerationFinishReason.EOS))
            } finally {
                activeOperations.decrementAndGet()
            }
        }

        override suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray> {
            if (activeOperations.incrementAndGet() > 1) overlapped = true
            pointStarted.complete(Unit)
            return try {
                texts.map { FloatArray(8) { 1f } }
            } finally {
                activeOperations.decrementAndGet()
            }
        }
    }

    private class PointEmbeddingTestBackend : ModelBackend, PointEmbeddingModelBackend, ModelBackendCapabilityProvider {
        private val delegate = FakeModelBackend()
        var embedCalls: Int = 0
            private set
        val loadCount: Int get() = delegate.loadCount

        override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
            delegate.loadModel(config)

        override suspend fun generate(handle: ModelHandle, prompt: String): String =
            delegate.generate(handle, prompt)

        override suspend fun unloadModel(handle: ModelHandle) = delegate.unloadModel(handle)

        override fun isLoaded(handle: ModelHandle): Boolean = delegate.isLoaded(handle)
        override fun isAvailable(handle: ModelHandle): Boolean = delegate.isAvailable(handle)

        override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
            supported = setOf(ModelBackendCapability.POINT_EMBEDDINGS)
        )

        override suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray> {
            check(isAvailable(handle))
            embedCalls++
            return texts.mapIndexed { index, _ ->
                FloatArray(8) { dimension -> if ((index + dimension) % 2 == 0) 1f else -1f }
            }
        }
    }

    private class StreamingTestBackend(
        private val finishReason: String = ModelGenerationFinishReason.EOS,
        private val streamFailure: Exception? = null,
        private val emitText: Boolean = true
    ) : StreamingModelBackend {
        var streamCalls = 0
        var unaryCalls = 0
        var lastPrompt: String? = null
        var available = true
        private var handle: ModelHandle? = null

        override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
            ModelHandle(1L, config.modelId).also { handle = it }

        override suspend fun generate(handle: ModelHandle, prompt: String): String {
            unaryCalls++
            error("The production conversation should use the native stream.")
        }

        override fun generateStream(handle: ModelHandle, prompt: String): kotlinx.coroutines.flow.Flow<GenerationEvent> =
            kotlinx.coroutines.flow.flow {
                streamCalls++
                lastPrompt = prompt
                streamFailure?.let { throw it }
                if (emitText) {
                    emit(GenerationEvent.TextDelta(0, "streamed:"))
                    emit(GenerationEvent.TextDelta(1, prompt))
                    emit(GenerationEvent.Completed(2, finishReason))
                } else {
                    emit(GenerationEvent.Completed(0, finishReason))
                }
            }

        override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
            supported = setOf(ModelBackendCapability.STREAMING)
        )

        override suspend fun unloadModel(handle: ModelHandle) {
            if (this.handle == handle) this.handle = null
        }

        override fun isLoaded(handle: ModelHandle): Boolean = this.handle == handle

        override fun isAvailable(handle: ModelHandle): Boolean = available && this.handle == handle
    }

    @Test
    fun `fire and forget production send uses the pinned native stream not unary generation`() = runBlocking {
        val backend = StreamingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        val admitted = manager.request(OrganRole.RESIDENT, task = "bridge-send-stream")
        manager.noteTurnServe(admitted)
        manager.send("from production bridge")

        val deadline = System.currentTimeMillis() + 5_000L
        while (manager.lastReply.value != "streamed:from production bridge" &&
            System.currentTimeMillis() < deadline
        ) {
            kotlinx.coroutines.delay(10)
        }
        assertEquals("streamed:from production bridge", manager.lastReply.value)
        assertEquals(admitted.modelId, manager.lastNeuralModelId.value)
        assertEquals(1, backend.streamCalls)
        assertEquals(0, backend.unaryCalls)
    }

    @Test
    fun `actual bridge send consumes the admitted model through the streaming backend`() = runBlocking {
        val backend = StreamingTestBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            autoSweep = false
        )
        val admitted = manager.request(OrganRole.RESIDENT, task = "real-bridge-send")
        manager.noteTurnServe(admitted)
        manager.send("actual production bridge")

        val deadline = System.currentTimeMillis() + 5_000L
        while (manager.lastReply.value != "streamed:actual production bridge" &&
            System.currentTimeMillis() < deadline
        ) {
            kotlinx.coroutines.delay(10)
        }
        assertEquals("streamed:actual production bridge", manager.lastReply.value)
        assertEquals(admitted.modelId, manager.lastNeuralModelId.value)
        assertEquals(1, backend.streamCalls)
        assertEquals(0, backend.unaryCalls)
    }

    @Test
    fun `owner interruption cancels the active streaming generation instead of merely stopping speech`() = runBlocking {
        val backend = CancellableStreamingBackend()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        val admitted = manager.request(OrganRole.RESIDENT, task = "interrupt-test")
        manager.noteTurnServe(admitted)
        manager.send("long request")

        withTimeout(3_000) { backend.started.await() }
        manager.cancelCurrentGeneration()
        withTimeout(3_000) { backend.cancelled.await() }
        // The backend's finally block completes before the cancellation
        // exception reaches ModelManager.attemptSend and updates the status.
        withTimeout(3_000) { manager.status.first { it == "cancelled" } }

        assertEquals(1, backend.streamCalls)
        assertEquals("", manager.lastReply.value)
        assertEquals("cancelled", manager.status.value)
        scope.cancel()
    }

    private class CancellableStreamingBackend : StreamingModelBackend {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        var streamCalls = 0
        private var loaded: ModelHandle? = null

        override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
            ModelHandle(71L, config.modelId).also { loaded = it }

        override suspend fun generate(handle: ModelHandle, prompt: String): String =
            error("Cancelled streaming generation must not fall back to unary generation.")

        override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> = flow {
            streamCalls++
            emit(GenerationEvent.TextDelta(0, "partial"))
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        }

        override fun capabilities(): ModelBackendCapabilities =
            ModelBackendCapabilities(supported = setOf(ModelBackendCapability.STREAMING))

        override suspend fun unloadModel(handle: ModelHandle) {
            if (loaded == handle) loaded = null
        }

        override fun isLoaded(handle: ModelHandle): Boolean = loaded == handle
        override fun isAvailable(handle: ModelHandle): Boolean = loaded == handle
    }

    @Test
    fun `imported compact model can be selected as resident and persists the resident tier`() = runBlocking {
        val root = Files.createTempDirectory("friday-imported-resident").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "qwen-06b.gguf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val store = TestModelSelectionStore(vault)
        val backend = FakeModelBackend()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            modelSelectionStore = store,
            autoSweep = false
        )

        val handle = manager.loadImportedModel(
            importedId = "qwen-06b",
            privateModelPath = model.absolutePath,
            role = OrganRole.RESIDENT
        )

        assertTrue(manager.isHandleAvailable(handle))
        assertEquals(ModelTier.RESIDENT, backend.lastLoadConfig?.tier)
        assertEquals(
            "imported:qwen-06b",
            store.readSelection(ModelTier.RESIDENT)?.modelId
        )
        assertEquals(null, store.readSelection(ModelTier.ON_DEMAND_REASONING))
    }

    @Test
    fun `offline unavailable backend preserves typed gap instead of claiming model availability`() = runBlocking {
        val backend = UnavailableModelBackend()
        val m = manager(backend)
        val handle = backend.loadModel(ModelBackendConfig("friday-native-offline"))
        assertTrue(backend.isLoaded(handle))
        assertFalse(backend.isAvailable(handle))
        assertTrue(m.unloadModel(ModelProviderType.HEURISTIC).isSuccess)
    }
    @Test
    fun `imported local model selection works without an Android Context and survives manager recreation`() = runBlocking {
        val root = Files.createTempDirectory("friday-imported-models").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "owner-selected.gguf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val store = TestModelSelectionStore(vault)
        val backend = FakeModelBackend()
        val first = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            modelSelectionStore = store,
            autoSweep = false
        )

        val loaded = first.loadImportedModel("user-choice-1", model.absolutePath)
        assertEquals("imported:user-choice-1", loaded.modelId)
        assertEquals("imported:user-choice-1", backend.lastLoadConfig?.modelId)
        assertEquals(model.canonicalPath, backend.lastLoadConfig?.modelPath)
        assertTrue(first.isTierAvailable(ModelTier.ON_DEMAND_REASONING))
        assertTrue(first.hasSelectedLocalModel())
        assertEquals("imported:user-choice-1", store.readSelection(ModelTier.ON_DEMAND_REASONING)?.modelId)

        // A new process-scoped manager sees the durable selection and routes its
        // next reasoning wake through that exact user-selected file.
        val restarted = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            modelSelectionStore = store,
            autoSweep = false
        )
        assertTrue(restarted.hasSelectedLocalModel())
        val restored = restarted.request(OrganRole.REASONING, task = "restore-user-selected-model")
        assertEquals("imported:user-choice-1", restored.modelId)
        assertTrue(restarted.isTierAvailable(ModelTier.ON_DEMAND_REASONING))
        root.deleteRecursively()
        Unit
    }

    @Test
    fun `unavailable imported model is not persisted as the selected conversation model`() = runBlocking {
        val root = Files.createTempDirectory("friday-unavailable-import").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "unavailable.gguf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val store = TestModelSelectionStore(vault)
        val backend = FakeModelBackend().apply { available = false }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            modelSelectionStore = store,
            autoSweep = false
        )

        manager.loadImportedModel("unavailable-choice", model.absolutePath)

        assertEquals("imported:unavailable-choice", backend.lastLoadConfig?.modelId)
        assertEquals(model.canonicalPath, backend.lastLoadConfig?.modelPath)
        assertEquals(null, store.readSelection(ModelTier.ON_DEMAND_REASONING))
        assertFalse(manager.hasSelectedLocalModel())
        root.deleteRecursively()
        Unit
    }

    @Test
    fun `imported model selection rejects files outside the injected private vault`() = runBlocking {
        val root = Files.createTempDirectory("friday-model-vault").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val outside = File(root, "outside.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = FakeModelBackend(),
            modelSelectionStore = TestModelSelectionStore(vault),
            autoSweep = false
        )
        val failure = runCatching { manager.loadImportedModel("outside", outside.absolutePath) }.exceptionOrNull()
        assertTrue("private-vault path must be enforced", failure is IllegalArgumentException)
        assertFalse(manager.hasSelectedLocalModel())
        root.deleteRecursively()
        Unit
    }

    @Test
    fun `stale non-imported selection cannot activate the neural conversation route`() = runBlocking {
        val root = Files.createTempDirectory("friday-stale-model-selection").toFile()
        val vault = File(root, "models/imported").apply { mkdirs() }
        val model = File(vault, "stale.gguf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val store = TestModelSelectionStore(vault).apply {
            writeSelection(
                ModelTier.ON_DEMAND_REASONING,
                ModelSelectionStore.Selection("legacy-provider-profile", model.absolutePath)
            )
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = FakeModelBackend(),
            modelSelectionStore = store,
            autoSweep = false
        )
        assertFalse(manager.hasSelectedLocalModel())
        root.deleteRecursively()
        Unit
    }

    @Test
    fun `explicit local model load fails closed instead of degrading the selected model into resident tier`() = runBlocking {
        val governor = object : ResourceGovernor() {
            override fun admit(request: OrganWakeRequest): AdmissionDecision =
                AdmissionDecision.DEGRADE_TO(ModelTier.RESIDENT)
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = FakeModelBackend(),
            resourceGovernor = governor,
            autoSweep = false
        )
        val failure = runCatching {
            manager.wake(
                role = OrganRole.REASONING,
                task = "strict-local-model-load-test",
                modelId = "qwen3.5-2b-uncensored",
                allowTierFallback = false
            )
        }.exceptionOrNull()
        assertTrue(failure is ModelAdmissionRejectedException)
        assertFalse(manager.isTierLoaded(ModelTier.ON_DEMAND_REASONING))
        assertFalse(manager.isTierLoaded(ModelTier.RESIDENT))
    }

    private class TestModelSelectionStore(
        private val vault: File
    ) : ModelSelectionStore {
        private val selections = mutableMapOf<ModelTier, ModelSelectionStore.Selection>()

        override fun importedModelVaultRoot(): File = vault

        override fun readSelection(tier: ModelTier): ModelSelectionStore.Selection? = selections[tier]

        override fun writeSelection(tier: ModelTier, selection: ModelSelectionStore.Selection) {
            selections[tier] = selection
        }
    }


    @Test
    fun builderCanRequestABoundedLargerLocalOutputThroughStreamingBackend() = runBlocking {
        val backend = RecordingStreamingBackend()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            autoSweep = false
        )
        manager.request(
            OrganRole.REASONING,
            task = "builder-local-synthesis",
            modelId = "selected-local-model"
        )

        val result = manager.generateOnTier(
            ModelTier.ON_DEMAND_REASONING,
            "Return a small JSON source proposal.",
            ModelGenerationOptions(maxTokens = 1024)
        )

        assertEquals("local candidate", result.content)
        assertEquals(1024, backend.receivedOptions?.maxTokens)
        assertTrue(manager.supportsPerRequestGenerationOptions())
        scope.cancel()
    }

    private class RecordingStreamingBackend(
        private val delegate: FakeModelBackend = FakeModelBackend()
    ) : StreamingModelBackend, ModelBackend by delegate {
        var receivedOptions: ModelGenerationOptions? = null

        override fun capabilities(): ModelBackendCapabilities =
            ModelBackendCapabilities(
                supported = setOf(
                    ModelBackendCapability.STREAMING,
                    ModelBackendCapability.PER_REQUEST_GENERATION_OPTIONS
                )
            )

        override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> =
            generateStream(handle, prompt, ModelGenerationOptions.DEFAULT)

        override fun generateStream(
            handle: ModelHandle,
            prompt: String,
            options: ModelGenerationOptions
        ): Flow<GenerationEvent> = flow {
            receivedOptions = options
            emit(GenerationEvent.TextDelta(0, "local candidate"))
            emit(GenerationEvent.Completed(1, "eos"))
        }
    }

    @Test
    fun legacyBackendDoesNotAdvertisePerRequestGenerationOptions() {
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = FakeModelBackend(),
            autoSweep = false
        )
        assertFalse(manager.supportsPerRequestGenerationOptions())
        scope.cancel()
    }


    @Test
    fun `unsupported reasoning artifact falls back to the compatible resident model`() = runBlocking {
        val backend = ReasoningRejectedBackend()
        val governor = object : ResourceGovernor() {
            override fun admit(request: OrganWakeRequest): AdmissionDecision = AdmissionDecision.ALLOW
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            resourceGovernor = governor,
            autoSweep = false
        )

        val wake = manager.wake(OrganRole.REASONING, task = "unsupported-reasoning-fallback")

        assertEquals(ModelTier.ON_DEMAND_REASONING, wake.requestedTier)
        assertEquals(ModelTier.RESIDENT, wake.servedTier)
        assertEquals(ModelManager.TIER_MODEL_ID_RESIDENT, wake.handle.modelId)
        assertTrue(manager.isTierAvailable(ModelTier.RESIDENT))
        assertFalse(manager.isTierLoaded(ModelTier.ON_DEMAND_REASONING))
        assertEquals(
            listOf(ModelManager.TIER_MODEL_ID_REASONING, ModelManager.TIER_MODEL_ID_RESIDENT),
            backend.loadedModelIds
        )
        assertEquals(1, backend.loaded.size)
        assertEquals(ModelManager.TIER_MODEL_ID_RESIDENT, manager.loadedModelId(ModelTier.RESIDENT))
    }

    @Test
    fun `unsupported reasoning artifact reuses an already loaded resident handle`() = runBlocking {
        val backend = ReasoningRejectedBackend()
        val governor = object : ResourceGovernor() {
            override fun admit(request: OrganWakeRequest): AdmissionDecision = AdmissionDecision.ALLOW
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            resourceGovernor = governor,
            autoSweep = false
        )
        val resident = manager.request(
            role = OrganRole.RESIDENT,
            task = "preload-resident",
            modelId = ModelManager.TIER_MODEL_ID_RESIDENT
        )

        val wake = manager.wake(OrganRole.REASONING, task = "reuse-resident-after-rejection")

        assertEquals(ModelTier.RESIDENT, wake.servedTier)
        assertEquals(resident.id, wake.handle.id)
        assertEquals(
            listOf(ModelManager.TIER_MODEL_ID_RESIDENT, ModelManager.TIER_MODEL_ID_REASONING),
            backend.loadedModelIds
        )
        assertEquals(1, backend.loaded.size)
    }

    @Test
    fun `only explicit worker success reasons count as neural output`() {
        assertTrue(ModelGenerationFinishReason.isSuccessful(ModelGenerationFinishReason.EOS))
        assertTrue(ModelGenerationFinishReason.isSuccessful(ModelGenerationFinishReason.MAX_TOKENS))
        assertTrue(ModelGenerationFinishReason.isSuccessful(ModelGenerationFinishReason.CONTEXT_FULL))
        assertFalse(ModelGenerationFinishReason.isSuccessful(ModelGenerationFinishReason.CANCELLED))
        assertFalse(ModelGenerationFinishReason.isSuccessful("resource_admission_denied"))
        assertFalse(ModelGenerationFinishReason.isSuccessful("model_unavailable"))
        assertFalse(ModelGenerationFinishReason.isSuccessful("worker_stop_6"))
    }

    @Test
    fun `unsuccessful worker completion never records a neural model identity`() = runBlocking {
        val backend = NonSuccessfulFinishBackend("resource_admission_denied")
        val governor = object : ResourceGovernor() {
            override fun admit(request: OrganWakeRequest): AdmissionDecision = AdmissionDecision.ALLOW
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            resourceGovernor = governor,
            autoSweep = false
        )
        val wake = manager.wake(OrganRole.RESIDENT, task = "non-success-finish-reason")

        val response = manager.sendWithContextAsync("produce a local response", emptyList(), wake.handle)

        assertEquals(MODEL_SERVER_UNREACHABLE_REPLY, response)
        assertEquals(null, manager.lastNeuralModelId.value)
    }

    @Test
    fun `typed resource admission failure never records a neural model identity`() = runBlocking {
        val backend = TypedFailureBackend()
        val governor = object : ResourceGovernor() {
            override fun admit(request: OrganWakeRequest): AdmissionDecision = AdmissionDecision.ALLOW
        }
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend,
            resourceGovernor = governor,
            autoSweep = false
        )
        val wake = manager.wake(OrganRole.RESIDENT, task = "typed-admission-failure")

        val response = manager.sendWithContextAsync("produce a local response", emptyList(), wake.handle)

        assertEquals(MODEL_SERVER_UNREACHABLE_REPLY, response)
        assertEquals(null, manager.lastNeuralModelId.value)
    }

    private class TypedFailureBackend(
        private val delegate: FakeModelBackend = FakeModelBackend()
    ) : StreamingModelBackend, ModelBackend by delegate {
        override fun capabilities(): ModelBackendCapabilities =
            ModelBackendCapabilities(supported = setOf(ModelBackendCapability.STREAMING))

        override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> = flow {
            emit(
                GenerationEvent.Failed(
                    sequence = 0,
                    code = "RESOURCE_ADMISSION_DENIED",
                    message = "Nano denied the current working set.",
                    retryable = false
                )
            )
        }
    }

    private class NonSuccessfulFinishBackend(
        private val finishReason: String,
        private val delegate: FakeModelBackend = FakeModelBackend()
    ) : StreamingModelBackend, ModelBackend by delegate {
        override fun capabilities(): ModelBackendCapabilities =
            ModelBackendCapabilities(supported = setOf(ModelBackendCapability.STREAMING))

        override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> = flow {
            emit(GenerationEvent.TextDelta(0, "partial text that must not be accepted"))
            emit(GenerationEvent.Completed(1, finishReason))
        }
    }

    private class ReasoningRejectedBackend(
        private val delegate: FakeModelBackend = FakeModelBackend()
    ) : ModelBackend by delegate {
        val loadedModelIds = mutableListOf<String>()
        val loaded: Set<ModelHandle> get() = delegate.loaded

        override suspend fun loadModel(config: ModelBackendConfig): ModelHandle {
            loadedModelIds += config.modelId
            return delegate.loadModel(config)
        }

        override fun isAvailable(handle: ModelHandle): Boolean =
            handle.modelId != ModelManager.TIER_MODEL_ID_REASONING && delegate.isAvailable(handle)

        override fun unavailableReason(handle: ModelHandle): String? =
            if (handle.modelId == ModelManager.TIER_MODEL_ID_REASONING) {
                "Unsupported GGUF chat-template fingerprint."
            } else {
                delegate.unavailableReason(handle)
            }
    }

    @Test
    fun `on tier generation failure publishes backend process and resource evidence without prompt text`() = runBlocking {
        val backend = object : ModelBackend, ModelBackendRuntimeDiagnostics {
            private val delegate = FakeModelBackend()
            override suspend fun loadModel(config: ModelBackendConfig): ModelHandle = delegate.loadModel(config)
            override suspend fun generate(handle: ModelHandle, prompt: String): String =
                throw IllegalStateException("private prompt text must not enter failure evidence")
            override suspend fun unloadModel(handle: ModelHandle) = delegate.unloadModel(handle)
            override fun isLoaded(handle: ModelHandle): Boolean = delegate.isLoaded(handle)
            override fun isAvailable(handle: ModelHandle): Boolean = delegate.isAvailable(handle)
            override suspend fun runtimeSnapshot() = ModelBackendRuntimeSnapshot(
                backendId = "test.local",
                processEpoch = "0123456789abcdef",
                activeModelCount = 1,
                activeGenerationCount = 1,
                capabilities = ModelBackendCapabilities.LEGACY,
                state = ModelBackendRuntimeState.SERVICE_READY,
                capturedAtEpochMs = 1_000L
            )
        }
        val surface = ai.friday.assistant.failure.FailureSurface()
        val scope = CoroutineScope(Dispatchers.Default)
        val manager = ModelManager(
            context = null,
            scope = scope,
            backend = backend,
            failureSurface = surface,
            autoSweep = false
        )
        manager.request(OrganRole.REASONING, task = "generation-failure-evidence", modelId = "local-model")
        val result = manager.generateOnTier(
            ModelTier.ON_DEMAND_REASONING,
            "private prompt text must not be stored"
        )

        assertEquals(FinishReason.ERROR, result.finishReason)
        val report = surface.recentFailures.value.first()
        assertEquals("MODEL", report.subsystem)
        assertEquals("generate_on_tier", report.operation)
        assertEquals("test.local", report.dependency)
        assertEquals("local-model", report.metadata["model_id"])
        assertEquals("0123456789abcdef", report.metadata["process_epoch"])
        assertTrue(report.resourceState.orEmpty().contains("availableMemoryMb="))
        assertFalse(report.message.contains("private prompt text"))
        assertFalse(report.metadata.values.any { it.contains("private prompt text") })
        assertFalse(report.cause.orEmpty().contains("private prompt text"))
        scope.cancel()
    }


}
