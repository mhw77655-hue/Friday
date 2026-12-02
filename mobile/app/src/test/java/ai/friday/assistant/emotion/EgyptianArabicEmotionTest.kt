package ai.friday.assistant.emotion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EgyptianArabicEmotionTest {
    @Test
    fun `Egyptian Arabic affect cues produce calibrated offline readings`() {
        val reader = FusionLayerTier1()

        val frustrated = reader.estimate("أنا متضايق ومخنوق ومش مبسوط")
        assertEquals("frustrated", frustrated.likelyState)
        assertTrue(frustrated.tension > 0.0)

        val anxious = reader.estimate("أنا قلقانة وخايفة من النتيجة")
        assertEquals("anxious", anxious.likelyState)
        assertTrue(anxious.confidence > 0.0)

        val positive = reader.estimate("أنا مبسوطة وممتنة جداً")
        assertEquals("pleasant", positive.likelyState)
    }
}
