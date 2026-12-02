package ai.friday.assistant.model

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnavailableModelBackendTest {
    @Test
    fun `unavailable backend preserves lifecycle without fabricating inference`() = runBlocking {
        val backend = UnavailableModelBackend()
        val handle = backend.loadModel(ModelBackendConfig("optional-local"))

        assertTrue(backend.isLoaded(handle))
        assertFalse(backend.isAvailable(handle))
        try {
            backend.generate(handle, "hello")
            throw AssertionError("A missing model must never return fabricated text.")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("offline"))
        }
        backend.unloadModel(handle)
        assertFalse(backend.isLoaded(handle))
    }
}
