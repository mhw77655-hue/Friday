package ai.friday.assistant.approval

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskOutcomeAssessorTest {
    @Test
    fun `all requirements need fresh verified evidence from trusted verifier`() {
        val assessment = TaskOutcomeAssessor.assess(
            result(
                requirements = listOf(
                    requirement("screen", "Tablet shows target screen", "screenshot"),
                    requirement("action", "Action is reflected in UI", "ui_hierarchy")
                ),
                evidence = listOf(
                    evidence("screen", "screenshot", "friday.device_observer", "artifact://screen/1", 150L),
                    evidence("action", "ui_hierarchy", "friday.device_observer", "artifact://tree/1", 160L)
                )
            ),
            startedAtEpochMs = 100L,
            completedAtEpochMs = 200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertTrue(assessment!!.complete)
        assertEquals(2, assessment.results.count { it.satisfied })
    }

    @Test
    fun `missing evidence prevents task completion`() {
        val assessment = TaskOutcomeAssessor.assess(
            result(listOf(requirement("r1", "Expected state", "screenshot")), emptyList()),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
        assertEquals("no evidence was supplied for this requirement", assessment.results.single().reason)
    }

    @Test
    fun `stale evidence is rejected`() {
        val assessment = TaskOutcomeAssessor.assess(
            result(
                listOf(requirement("r1", "Expected state", "screenshot")),
                listOf(evidence("r1", "screenshot", "friday.device_observer", "artifact://old", 99L))
            ),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
    }

    @Test
    fun `untrusted verifier and unverified claim are rejected`() {
        val untrusted = evidence("r1", "screenshot", "model.self_report", "artifact://claim", 150L)
        val assessment = TaskOutcomeAssessor.assess(
            result(listOf(requirement("r1", "Expected state", "screenshot")), listOf(untrusted)),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
    }

    @Test
    fun `evidence kind must be explicitly allowed by requirement`() {
        val assessment = TaskOutcomeAssessor.assess(
            result(
                listOf(requirement("r1", "Expected state", "http_response")),
                listOf(evidence("r1", "screenshot", "friday.device_observer", "artifact://screen", 150L))
            ),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
    }

    @Test
    fun `malformed opt in fails closed instead of being treated as legacy success`() {
        val assessment = TaskOutcomeAssessor.assess(
            mapOf("acceptance_requirements" to "not-a-list"),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
    }

    @Test
    fun `legacy capability without requirements remains compatible`() {
        assertNull(TaskOutcomeAssessor.assess(mapOf("message" to "ok"), 100L, 200L) { false })
    }

    @Test
    fun `duplicate requirement identifiers are rejected`() {
        val item = requirement("same", "One", "screenshot")
        val assessment = TaskOutcomeAssessor.assess(
            result(listOf(item, item), emptyList()),
            100L,
            200L,
            verifyEvidence = { it.reference.startsWith("artifact://") }
        )

        assertFalse(assessment!!.complete)
        assertEquals("contract", assessment.results.single().requirementId)
    }

    private fun requirement(id: String, description: String, kind: String) = mapOf(
        "id" to id,
        "description" to description,
        "accepted_evidence_kinds" to listOf(kind)
    )

    private fun evidence(
        id: String,
        kind: String,
        verifier: String,
        reference: String,
        timestamp: Long
    ) = mapOf(
        "requirement_id" to id,
        "kind" to kind,
        "source" to "remote-tablet",
        "verifier" to verifier,
        "reference" to reference,
        "observed_at_epoch_ms" to timestamp,
        "verified" to true
    )

    private fun result(requirements: List<Map<String, Any>>, evidence: List<Map<String, Any>>) =
        mapOf<String, Any>(
            "acceptance_requirements" to requirements,
            "evidence" to evidence
        )
}
