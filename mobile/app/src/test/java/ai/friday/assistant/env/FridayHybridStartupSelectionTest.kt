package ai.friday.assistant.env

import org.junit.Assert.assertEquals
import org.junit.Test

class FridayHybridStartupSelectionTest {

    @Test
    fun `first launch selects Friday Hybrid when authenticated cloud is configured`() {
        assertEquals("friday-hybrid", resolveInitialEnvironmentId(null, cloudProviderConfigured = true))
    }

    @Test
    fun `legacy automatically persisted local default migrates to Friday Hybrid`() {
        assertEquals(
            "friday-hybrid",
            resolveInitialEnvironmentId("local-on-device", cloudProviderConfigured = true)
        )
    }

    @Test
    fun `local default remains when no cloud provider is configured`() {
        assertEquals("local-on-device", resolveInitialEnvironmentId("local-on-device", cloudProviderConfigured = false))
        assertEquals("local-on-device", resolveInitialEnvironmentId(null, cloudProviderConfigured = false))
    }

    @Test
    fun `an explicitly selected non-default environment is preserved`() {
        assertEquals("builder", resolveInitialEnvironmentId("builder", cloudProviderConfigured = true))
        assertEquals("cloud-assisted", resolveInitialEnvironmentId("cloud-assisted", cloudProviderConfigured = true))
    }
}
