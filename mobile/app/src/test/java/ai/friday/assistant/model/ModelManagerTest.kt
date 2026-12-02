package ai.friday.assistant.model

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.adapters.HeuristicAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The human ModelManager is an offline-only provider boundary. */
class ModelManagerTest {

    private fun manager(backend: ModelBackend? = null): ModelManager =
        ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.Default),
            backend = backend
        )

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
    fun `legacy llama and ollama providers remain prohibited`() = runBlocking {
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
    fun `offline unavailable backend preserves typed gap instead of claiming model availability`() = runBlocking {
        val backend = UnavailableModelBackend()
        val m = manager(backend)
        val handle = backend.loadModel(ModelBackendConfig("friday-native-offline"))
        assertTrue(backend.isLoaded(handle))
        assertFalse(backend.isAvailable(handle))
        assertTrue(m.unloadModel(ModelProviderType.HEURISTIC).isSuccess)
    }
}
