package ai.friday.assistant.livecontrol

import ai.friday.assistant.failure.FailureCause
import ai.friday.assistant.failure.FailureCategory
import ai.friday.assistant.failure.FailureEvent
import ai.friday.assistant.failure.FailureSeverity
import ai.friday.assistant.failure.Recoverability
import ai.friday.assistant.failure.RecoveryAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandDiagnosticsFailureTest {
    private fun event(
        message: String = "Model load failed",
        cause: String? = "The native model backend rejected the imported artifact.",
        failureCause: FailureCause? = FailureCause.DEPENDENCY_FAILURE
    ) = FailureEvent(
        id = "fail-1",
        timestamp = 123L,
        source = "ModelManager",
        subsystem = "MODEL",
        operation = "load",
        severity = FailureSeverity.ERROR,
        category = FailureCategory.MODEL,
        message = message,
        cause = cause,
        dependency = "friday-native-offline-inference",
        recoverability = Recoverability.RETRYABLE,
        attempt = 1,
        recoveryAction = RecoveryAction.RETRY,
        failureCause = failureCause
    )

    @Test
    fun `diagnostics expose the actual cause and classification`() {
        val result = FridayEngineeringCommandBridge.diagnosticFailureEventJson(event())
        assertEquals("Model load failed", result.getString("message"))
        assertEquals(
            "The native model backend rejected the imported artifact.",
            result.getString("cause")
        )
        assertEquals("DEPENDENCY_FAILURE", result.getString("failure_cause"))
        assertTrue(result.getBoolean("failure_cause_classified"))
        assertEquals("friday-native-offline-inference", result.getString("dependency"))
    }

    @Test
    fun `unclassified failures remain explicitly unclassified but retain textual cause`() {
        val result = FridayEngineeringCommandBridge.diagnosticFailureEventJson(
            event(failureCause = null)
        )
        assertTrue(result.isNull("failure_cause"))
        assertFalse(result.getBoolean("failure_cause_classified"))
        assertEquals(
            "The native model backend rejected the imported artifact.",
            result.getString("cause")
        )
    }

    @Test
    fun `diagnostic text redacts credentials and private paths`() {
        val raw = "token=ghp_123456789012345678901234567890123456 /data/user/0/ai.friday.assistant/files/models/private.gguf"
        val safe = FridayEngineeringCommandBridge.safeDiagnosticText(raw) as String
        assertFalse(safe.contains("ghp_"))
        assertFalse(safe.contains("/data/user/0"))
        assertTrue(safe.contains("[REDACTED]"))
        assertTrue(safe.contains("[PRIVATE_PATH]"))
    }
}
