package ai.friday.assistant.voice

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceProsodyExtractorTest {
    @Test
    fun `extracts pitch and timing features from a synthetic voiced signal`() {
        val sampleRate = 16_000
        val samples = ShortArray(sampleRate * 2) { index ->
            (sin(2.0 * PI * 180.0 * index / sampleRate) * 6_000.0).toInt().toShort()
        }
        val evidence = VoiceProsodyExtractor.extract(samples, sampleRate, 12_000L)
        assertNotNull(evidence)
        requireNotNull(evidence)
        assertEquals(2_000L, evidence.durationMs)
        assertEquals(12_000L, evidence.capturedAtMs)
        assertTrue(evidence.rms > 0.05)
        assertTrue(evidence.voicedFraction > 0.70)
        assertTrue(
            "expected an approximately 180 Hz fundamental, got ${evidence.medianPitchHz}",
            evidence.medianPitchHz != null && evidence.medianPitchHz in 160.0..200.0
        )
        assertEquals(0.0, evidence.pauseFraction, 0.01)
    }

    @Test
    fun `silence does not become an acoustic personality or affect signal`() {
        assertNull(VoiceProsodyExtractor.extract(ShortArray(16_000), 16_000, 12_000L))
    }

    @Test
    fun `amplitude changes do not materially change estimated pitch`() {
        val sampleRate = 16_000
        fun tone(amplitude: Double) = ShortArray(sampleRate) { index ->
            (sin(2.0 * PI * 220.0 * index / sampleRate) * amplitude).toInt().toShort()
        }
        val quiet = requireNotNull(VoiceProsodyExtractor.extract(tone(2_500.0), sampleRate, 12_000L))
        val loud = requireNotNull(VoiceProsodyExtractor.extract(tone(10_000.0), sampleRate, 12_000L))
        assertTrue(quiet.medianPitchHz != null && loud.medianPitchHz != null)
        assertEquals(quiet.medianPitchHz!!, loud.medianPitchHz!!, 8.0)
        assertTrue(loud.rms > quiet.rms)
    }
}
