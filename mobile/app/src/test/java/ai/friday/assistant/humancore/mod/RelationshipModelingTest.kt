package ai.friday.assistant.humancore.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationshipModelingTest {
    @Test
    fun `curated preference summary preserves the actual preference`() {
        assertEquals(
            "verbosity: prefers concise direct answers",
            formatCommunicationPreferenceSummary(
                "verbosity",
                "  prefers   concise direct answers  "
            )
        )
    }

    @Test
    fun `preference summary is bounded and strips control characters`() {
        val result = formatCommunicationPreferenceSummary(
            "tone\u0000\n",
            "direct\u0007\n".repeat(100)
        )

        assertEquals(160, result.length)
        assertTrue(result.none(Char::isISOControl))
    }

    @Test
    fun `empty preference summary still records its category`() {
        assertEquals(
            "user explicitly stated a preference on verbosity",
            formatCommunicationPreferenceSummary("verbosity", " \n ")
        )
    }
}
