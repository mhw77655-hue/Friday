package ai.friday.assistant.selfstudy

import ai.friday.assistant.github.outbox.DevelopmentRequestOutbox
import ai.friday.assistant.github.outbox.EnqueueOutcome
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SelfStudyDevelopmentRequestBridgeTest {
    private fun reflection(
        request: String? = "Repair a verified missing production wiring edge.",
        revision: String = "abc123"
    ) = ApplicationSelfStudy.Reflection(
        createdAtMs = 1L,
        sourceRevision = revision,
        summary = "Model-free structural study found one missing invariant.",
        findings = listOf("Observed missing runtime invariant: identity.root"),
        nextActions = listOf("Inspect production composition and add a regression test."),
        developmentRequest = request,
        constraints = listOf("Do not weaken identity or authorization."),
        evidenceGaps = listOf("Physical-device behavior has not been verified.")
    )

    @Test
    fun `model-free reflection becomes a durable local request without personal runtime data`() {
        val directory = Files.createTempDirectory("friday-self-study-outbox").toFile()
        try {
            val outbox = DevelopmentRequestOutbox(directory)
            val outcome = SelfStudyDevelopmentRequestBridge(outbox).enqueue(reflection())

            assertTrue(outcome is EnqueueOutcome.Enqueued)
            val stored = outbox.pendingRequests().single()
            val payload = JSONObject(stored.requestJson)
            assertEquals("abc123", payload.getString("source_revision"))
            assertEquals(
                "Repair a verified missing production wiring edge.",
                payload.getString("intended_outcome")
            )
            val privacy = payload.getJSONObject("privacy_review")
            assertEquals("approved", privacy.getString("status"))
            assertEquals("friday-model-free-structural-filter-v1", privacy.getString("reviewed_by"))
            assertFalse(privacy.optBoolean("aggregate_runtime_evidence_enabled", true))
            assertEquals("none", privacy.getString("aggregate_runtime_evidence_scope"))
            assertFalse(stored.requestJson.contains("transcript"))
            assertFalse(stored.requestJson.contains("conversation"))
            assertFalse(stored.requestJson.contains("screen_contents"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `repeated reflection for the same source revision is deduplicated`() {
        val directory = Files.createTempDirectory("friday-self-study-dedup").toFile()
        try {
            val outbox = DevelopmentRequestOutbox(directory)
            val bridge = SelfStudyDevelopmentRequestBridge(outbox)
            assertTrue(bridge.enqueue(reflection()) is EnqueueOutcome.Enqueued)
            assertTrue(bridge.enqueue(reflection()) is EnqueueOutcome.Duplicate)
            assertEquals(1, outbox.allRequests().size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `reflection without a justified development request creates no queue entry`() {
        val directory = Files.createTempDirectory("friday-self-study-empty").toFile()
        try {
            val outbox = DevelopmentRequestOutbox(directory)
            assertNull(SelfStudyDevelopmentRequestBridge(outbox).enqueue(reflection(request = null)))
            assertTrue(outbox.allRequests().isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }
}
