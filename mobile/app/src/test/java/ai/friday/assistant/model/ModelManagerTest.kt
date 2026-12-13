package ai.friday.assistant.model

import ai.friday.assistant.model.asm.NanoAwareAarch64AsmBackend

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.adapters.HeuristicAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The human ModelManager is an offline-only provider boundary. */
class ModelManagerTest {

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
        assertFalse(backend.lastPrompt.orEmpty().contains("${'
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

    private class StreamingTestBackend(
        private val finishReason: String = ModelGenerationFinishReason.EOS
    ) : StreamingModelBackend {
        var streamCalls = 0
        var unaryCalls = 0
        var lastPrompt: String? = null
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
                emit(GenerationEvent.TextDelta(0, "streamed:"))
                emit(GenerationEvent.TextDelta(1, prompt))
                emit(GenerationEvent.Completed(2, finishReason))
            }

        override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
            supported = setOf(ModelBackendCapability.STREAMING)
        )

        override suspend fun unloadModel(handle: ModelHandle) {
            if (this.handle == handle) this.handle = null
        }

        override fun isLoaded(handle: ModelHandle): Boolean = this.handle == handle

        override fun isAvailable(handle: ModelHandle): Boolean = this.handle == handle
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

}
}{it.content}"))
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

    private class StreamingTestBackend(
        private val finishReason: String = ModelGenerationFinishReason.EOS
    ) : StreamingModelBackend {
        var streamCalls = 0
        var unaryCalls = 0
        var lastPrompt: String? = null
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
                emit(GenerationEvent.TextDelta(0, "streamed:"))
                emit(GenerationEvent.TextDelta(1, prompt))
                emit(GenerationEvent.Completed(2, finishReason))
            }

        override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
            supported = setOf(ModelBackendCapability.STREAMING)
        )

        override suspend fun unloadModel(handle: ModelHandle) {
            if (this.handle == handle) this.handle = null
        }

        override fun isLoaded(handle: ModelHandle): Boolean = this.handle == handle

        override fun isAvailable(handle: ModelHandle): Boolean = this.handle == handle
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

}
