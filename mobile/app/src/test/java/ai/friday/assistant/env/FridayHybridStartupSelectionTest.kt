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
        val local = EnvironmentProfile.BUILT_IN_PROFILES.first { it.id == "local-on-device" }
        assertEquals("local-on-device", resolveInitialEnvironmentId("local-on-device", local))
    }

    @Test
    fun `persisted cloud and remote selections migrate to local human runtime`() {
        val profiles = EnvironmentProfile.BUILT_IN_PROFILES.associateBy { it.id }
        assertEquals("local-on-device", resolveInitialEnvironmentId("friday-hybrid", profiles["friday-hybrid"]))
        assertEquals("local-on-device", resolveInitialEnvironmentId("remote-model", profiles["remote-model"]))
        assertEquals("local-on-device", resolveInitialEnvironmentId("cloud-assisted", profiles["cloud-assisted"]))
    }

    @Test
    fun `remote Ollama endpoint also migrates to local human runtime`() {
        val base = EnvironmentProfile.BUILT_IN_PROFILES.first { it.id == "local-on-device" }
        val remoteOllama = base.copy(
            id = "remote-ollama",
            provider = ModelProviderType.OLLAMA,
            modelSource = ModelSource.Remote("gpu-vm.example:11434"),
            isBuiltIn = false
        )
        assertEquals("local-on-device", resolveInitialEnvironmentId("remote-ollama", remoteOllama))
    }

    @Test
    fun `explicit local environments are preserved`() {
        val profiles = EnvironmentProfile.BUILT_IN_PROFILES.associateBy { it.id }
        assertEquals("builder", resolveInitialEnvironmentId("builder", profiles["builder"]))
        assertEquals("offline-persona", resolveInitialEnvironmentId("offline-persona", profiles["offline-persona"]))
    }
}
