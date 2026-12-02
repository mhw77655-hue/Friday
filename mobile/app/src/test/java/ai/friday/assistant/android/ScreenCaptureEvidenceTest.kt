package ai.friday.assistant.android

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenCaptureEvidenceTest {
    @Test
    fun parsedSemanticNodesAreVerified() {
        val evidence = screenCaptureEvidence("window=Settings\nnode=TextView|label=Network & internet")
        assertEquals(VerificationStage.VERIFIED, evidence.stage)
    }

    @Test
    fun structuralOnlyOrEmptyCaptureIsNotVerified() {
        listOf("", "window=Settings\n(no visible text found)", "window=Settings").forEach { capture ->
            assertEquals(
                "structural-only capture must not count as seeing the screen: $capture",
                VerificationStage.NOT_ATTEMPTED,
                screenCaptureEvidence(capture).stage
            )
        }
    }

    @Test
    fun parserReadTimeoutAndBindingErrorsAreNotVerified() {
        listOf(
            "parse failed: malformed hierarchy",
            "read failed: binder died",
            "not bound",
            "timeout",
            "unavailable: SecurityException",
            "error: uiautomator failed"
        ).forEach { failure ->
            assertEquals(
                "failure must not become VERIFIED: $failure",
                VerificationStage.NOT_ATTEMPTED,
                screenCaptureEvidence(failure).stage
            )
        }
    }
}
