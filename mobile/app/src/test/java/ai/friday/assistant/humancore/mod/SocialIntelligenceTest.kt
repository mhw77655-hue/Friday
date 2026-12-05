package ai.friday.assistant.humancore.mod

import ai.friday.assistant.humancore.protocol.AffectRead
import ai.friday.assistant.humancore.store.CommBaseline
import org.junit.Assert.assertEquals
import org.junit.Test

class SocialIntelligenceTest {
    @Test
    fun `negative deviation z scores are clamped symmetrically`() {
        val baseline = CommBaseline(
            valenceMean = 0.0,
            valenceM2 = 0.07,
            arousalMean = 0.0,
            arousalM2 = 0.07,
            sampleCount = 8
        )
        val affect = AffectRead(
            valence = -1.0,
            arousal = -1.0,
            confidence = 1.0,
            signals = emptyMap(),
            trend = null,
            prosodyUsed = false,
            ts = 1L
        )

        val result = SocialIntelligence().detect(affect, baseline)

        assertEquals(-6.0, result.valenceZ, 0.000001)
        assertEquals(-6.0, result.arousalZ, 0.000001)
        assertEquals(6.0, result.magnitude, 0.000001)
    }

    @Test
    fun `positive deviation z scores remain capped`() {
        val baseline = CommBaseline(
            valenceMean = 0.0,
            valenceM2 = 0.07,
            arousalMean = 0.0,
            arousalM2 = 0.07,
            sampleCount = 8
        )
        val affect = AffectRead(
            valence = 1.0,
            arousal = 1.0,
            confidence = 1.0,
            signals = emptyMap(),
            trend = null,
            prosodyUsed = false,
            ts = 1L
        )

        val result = SocialIntelligence().detect(affect, baseline)

        assertEquals(6.0, result.valenceZ, 0.000001)
        assertEquals(6.0, result.arousalZ, 0.000001)
        assertEquals(6.0, result.magnitude, 0.000001)
    }
}
