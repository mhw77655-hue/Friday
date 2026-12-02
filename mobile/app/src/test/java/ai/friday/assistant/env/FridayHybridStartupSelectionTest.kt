package ai.friday.assistant.env

import org.junit.Assert.assertEquals
import org.junit.Test

class FridayHybridStartupSelectionTest {

    @Test
    fun `first launch selects the local human runtime`() {
        assertEquals("local-on-device", resolveInitialEnvironmentId(null, null))
    }

    @Test
    fun `legacy local default remains local`() {
        assertEquals(
            "local-on-device",
            resolveInitialEnvironmentId("local-on-device", ModelProviderType.LLAMA_CPP)
        )
    }

    @Test
    fun `persisted cloud and remote selections migrate to local human runtime`() {
        assertEquals(
            "local-on-device",
            resolveInitialEnvironmentId("friday-hybrid", ModelProviderType.CLOUD)
        )
        assertEquals(
            "local-on-device",
            resolveInitialEnvironmentId("remote-model", ModelProviderType.REMOTE_FRIDAY)
        )
        assertEquals(
            "local-on-device",
            resolveInitialEnvironmentId("cloud-assisted", ModelProviderType.CLOUD)
        )
    }

    @Test
    fun `explicit local environments are preserved`() {
        assertEquals(
            "builder",
            resolveInitialEnvironmentId("builder", ModelProviderType.LLAMA_CPP)
        )
        assertEquals(
            "offline-persona",
            resolveInitialEnvironmentId("offline-persona", ModelProviderType.HEURISTIC)
        )
    }
}
