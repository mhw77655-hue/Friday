package ai.friday.assistant.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBridgeControlBackendTest {
    @Test
    fun structuralOnlyUserServiceSummaryIsNotVerifiedScreenContent() {
        val evidence = screenCaptureEvidence(
            "parse failed: org.xmlpull.v1.XmlPullParserException"
        )

        assertEquals(VerificationStage.NOT_ATTEMPTED, evidence.stage)
        assertEquals("shizuku", evidence.backendId)
        assertTrue(evidence.detail.contains("structural-only"))
    }

    @Test
    fun emptyAndUnboundCapturesAreNotVerified() {
        assertEquals(
            VerificationStage.NOT_ATTEMPTED,
            screenCaptureEvidence("(no visible text found)").stage
        )
        assertEquals(
            VerificationStage.NOT_ATTEMPTED,
            screenCaptureEvidence("not bound").stage
        )
    }

    @Test
    fun parsedSemanticNodeIsVerified() {
        val evidence = screenCaptureEvidence(
            "node=Settings | com.android.settings:id/title;clickable=true;editable=false;focused=false;scrollable=false"
        )

        assertEquals(VerificationStage.VERIFIED, evidence.stage)
        assertEquals("shizuku", evidence.backendId)
    }
}
