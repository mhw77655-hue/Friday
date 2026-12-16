package ai.friday.assistant.body

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemTtsTestEvidenceTest {
    @Test
    fun unavailableSystemTtsTestIsPersistedWithClearDependency() {
        val report = createSystemTtsTestFailureReport("FridayTts is not initialized.")

        assertEquals("TTS", report.subsystem)
        assertEquals("speak_test", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureSeverity.ERROR, report.severity)
        assertEquals("android-system-tts", report.dependency)
        assertEquals("FridayTts is not initialized.", report.cause)
    }

    @Test
    fun systemTtsTestFailureCauseIsBoundedAndSanitized() {
        val report = createSystemTtsTestFailureReport("TTS unavailable\n" + "x".repeat(400))

        assertTrue(report.cause.orEmpty().length <= 240)
        assertEquals(-1, report.cause.orEmpty().indexOf('\n'))
    }
}
