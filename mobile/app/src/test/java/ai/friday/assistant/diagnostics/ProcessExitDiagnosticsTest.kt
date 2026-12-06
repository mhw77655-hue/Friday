package ai.friday.assistant.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessExitDiagnosticsTest {
    @Test
    fun `only the main package process captures package-wide exit history`() {
        assertTrue(
            shouldCaptureProcessExitHistory(
                currentProcessName = "ai.friday.assistant",
                packageName = "ai.friday.assistant"
            )
        )
        assertFalse(
            shouldCaptureProcessExitHistory(
                currentProcessName = "ai.friday.assistant:inference",
                packageName = "ai.friday.assistant"
            )
        )
        assertFalse(
            shouldCaptureProcessExitHistory(
                currentProcessName = "ai.friday.assistant:voice",
                packageName = "ai.friday.assistant"
            )
        )
        assertFalse(
            shouldCaptureProcessExitHistory(
                currentProcessName = null,
                packageName = "ai.friday.assistant"
            )
        )
    }
}
