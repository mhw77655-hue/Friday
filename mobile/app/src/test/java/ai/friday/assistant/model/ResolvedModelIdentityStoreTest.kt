package ai.friday.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolvedModelIdentityStoreTest {
    @Test
    fun `concrete backend identity is retained separately from logical alias`() {
        val store = ResolvedModelIdentityStore()
        val handle = ModelHandle(id = 1L, modelId = "friday-resident:latest")

        assertTrue(store.record(handle, "qwen3-0.6b"))
        assertEquals("qwen3-0.6b", store.resolve(handle))
        assertEquals("friday-resident:latest", handle.modelId)
    }

    @Test
    fun `blank identity is rejected instead of falling back to logical alias`() {
        val store = ResolvedModelIdentityStore()
        val handle = ModelHandle(id = 2L, modelId = "friday-resident:latest")

        assertFalse(store.record(handle, " "))
        assertNull(store.resolve(handle))
    }

    @Test
    fun `unload and service disconnect clear resolved identity`() {
        val store = ResolvedModelIdentityStore()
        val unloaded = ModelHandle(id = 3L, modelId = "friday-resident:latest")
        val disconnected = ModelHandle(id = 4L, modelId = "friday-resident:latest")
        store.record(unloaded, "qwen3-0.6b")
        store.record(disconnected, "qwen3-0.6b")

        store.remove(unloaded)
        assertNull(store.resolve(unloaded))
        store.clear()
        assertNull(store.resolve(disconnected))
    }
}
