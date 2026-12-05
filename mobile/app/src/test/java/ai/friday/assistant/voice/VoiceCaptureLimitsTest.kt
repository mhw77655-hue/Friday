package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureLimitsTest {
    @Test
    fun `capture and WAV admission share the same thirty second bound`() {
        assertEquals(30, VoiceCaptureLimits.MAX_UTTERANCE_SECONDS)
        assertEquals(16_000, VoiceCaptureLimits.SAMPLE_RATE)
        assertEquals(960_000, VoiceCaptureLimits.MAX_PCM_BYTES)
        assertEquals(960_044, VoiceCaptureLimits.MAX_WAV_BYTES)
        assertTrue(VoiceCaptureLimits.MAX_WAV_BYTES <= 1_000_000)
    }
}
