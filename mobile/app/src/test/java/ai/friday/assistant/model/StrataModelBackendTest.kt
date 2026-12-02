package ai.friday.assistant.model

import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrataModelBackendTest {
    @Test
    fun `unconfigured Strata backend reports a typed unavailable handle and unloads cleanly`() = runBlocking {
        val backend = StrataModelBackend(StrataCloudProvider(StrataConnectionSource { null }))
        val handle = backend.loadModel(ModelBackendConfig("friday-reasoning"))

        assertTrue(backend.isLoaded(handle))
        assertFalse(backend.isAvailable(handle))
        try {
            backend.generate(handle, "hello")
            throw AssertionError("Unavailable Strata handle must not fabricate a response.")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("not configured"))
        }

        backend.unloadModel(handle)
        assertFalse(backend.isLoaded(handle))
    }
}
