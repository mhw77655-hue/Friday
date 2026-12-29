package ai.friday.assistant.voice

import ai.friday.assistant.microsystem.MicroSystemStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceOrganismMicroSystemHealthTest {

    @Test
    fun `busy voice habitat remains routable while synthesis is in progress`() {
        assertEquals(
            MicroSystemStatus.HEALTHY,
            classifyVoiceMicroSystemStatus(
                VoiceOrganismHost.State.BOUND,
                VoiceOrganismHost.VoiceState.BUSY
            )
        )
    }

    @Test
    fun `failed voice habitat is not advertised as healthy`() {
        assertEquals(
            MicroSystemStatus.FAILING,
            classifyVoiceMicroSystemStatus(
                VoiceOrganismHost.State.BOUND,
                VoiceOrganismHost.VoiceState.FAILED
            )
        )
    }

    @Test
    fun `rebinding habitat is degraded but recoverable`() {
        assertEquals(
            MicroSystemStatus.DEGRADED,
            classifyVoiceMicroSystemStatus(
                VoiceOrganismHost.State.REBINDING,
                VoiceOrganismHost.VoiceState.RESTARTING
            )
        )
    }

    @Test
    fun `disabled habitat is not routable`() {
        assertEquals(
            MicroSystemStatus.DISABLED,
            classifyVoiceMicroSystemStatus(
                VoiceOrganismHost.State.DISABLED,
                VoiceOrganismHost.VoiceState.STOPPED
            )
        )
    }
}
