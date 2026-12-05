package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceMetricsTest {
    @Test
    fun `metrics retain only the newest bounded window`() {
        VoiceMetrics.clear()
        repeat(VoiceMetrics.RETENTION_CAPACITY_FOR_TESTS + 88) { index ->
            VoiceMetrics.recordError("test", "error-$index")
        }

        val snapshot = VoiceMetrics.snapshot()
        assertEquals(VoiceMetrics.RETENTION_CAPACITY_FOR_TESTS, snapshot.size)
        assertEquals("error-88", snapshot.first().note)
        assertEquals("error-599", snapshot.last().note)
        VoiceMetrics.clear()
    }

    @Test
    fun `rolling RTF uses only valid recent synthesis samples`() {
        VoiceMetrics.clear()
        VoiceMetrics.recordSynthesis("local", "en", wallClockMs = 100, audioMs = 200)
        VoiceMetrics.recordSynthesis("local", "en", wallClockMs = 300, audioMs = 200)
        assertEquals(1.0, VoiceMetrics.rollingRtf(2)!!, 0.000001)
        assertNull(VoiceMetrics.rollingRtf(0))
        VoiceMetrics.clear()
    }
}
