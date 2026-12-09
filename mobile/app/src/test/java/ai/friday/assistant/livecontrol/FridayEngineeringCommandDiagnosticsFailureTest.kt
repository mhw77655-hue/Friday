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
        message: String = "owner prompt: keep this private",
        cause: String? = "provider payload: private model output",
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
        failureCause = failureCause,
        state = "private state string",
        rootCauseHypothesis = "private hypothesis",
        resourceState = "private resource detail"
    )

    @Test
    fun `remote diagnostics expose closed failure classification without free-form details`() {
        val result = FridayEngineeringCommandBridge.diagnosticFailureEventJson(event())
        assertEquals("DEPENDENCY_FAILURE", result.getString("failure_cause"))
        assertTrue(result.getBoolean("failure_cause_classified"))
        assertEquals("friday-native-offline-inference", result.getString("dependency"))
        assertEquals("ModelManager", result.getString("source"))
        assertFalse(result.has("message"))
        assertFalse(result.has("cause"))
        assertFalse(result.has("state"))
        assertFalse(result.has("root_cause_hypothesis"))
        assertFalse(result.has("resource_state"))
        val serialized = result.toString()
        assertFalse(serialized.contains("owner prompt"))
        assertFalse(serialized.contains("provider payload"))
        assertFalse(serialized.contains("private hypothesis"))
    }

    @Test
    fun `unclassified failures remain explicitly unclassified`() {
        val result = FridayEngineeringCommandBridge.diagnosticFailureEventJson(
            event(failureCause = null)
        )
        assertTrue(result.isNull("failure_cause"))
        assertFalse(result.getBoolean("failure_cause_classified"))
    }

    @Test
    fun `remote dependency identifier rejects path and arbitrary text`() {
        val result = FridayEngineeringCommandBridge.diagnosticFailureEventJson(
            event().copy(dependency = "/data/user/0/ai.friday.assistant/private.gguf")
        )
        assertTrue(result.isNull("dependency"))
        assertFalse(result.toString().contains("/data/user/0"))
    }
}
