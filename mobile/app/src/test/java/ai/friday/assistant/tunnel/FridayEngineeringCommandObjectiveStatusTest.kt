package ai.friday.assistant.tunnel

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandObjectiveStatusTest {
    @Test
    fun reportsBoundedObjectivePhaseAndTaskEvidenceWithoutScopeOrPayloads() {
        val ledger = JSONObject()
            .put("schema_version", 1)
            .put("plan_sha256", "a".repeat(64))
            .put("source_revision", "b".repeat(40))
            .put("execution_state", "PLAN_RECONCILED_TASKS_REQUIRE_REAL_EVIDENCE")
            .put("active_task_id", "phase-a-0")
            .put("objectives", JSONArray().put(JSONObject()
                .put("id", "A").put("title", "First Friday").put("status", "IN_PROGRESS")
                .put("content_sha256", "c".repeat(64)).put("scope_markdown", "private long scope")))
            .put("phases", JSONArray().put(JSONObject()
                .put("id", 0).put("title", "Baseline").put("status", "UNASSESSED")
                .put("content_sha256", "d".repeat(64)).put("scope_markdown", "private phase scope")
                .put("evidence_refs", JSONArray().put("run-1"))))
            .put("tasks", JSONArray().put(JSONObject()
                .put("task_id", "phase-a-0").put("objective_id", "A").put("phase_id", 0)
                .put("task_type", "PHASE_EVIDENCE_ASSESSMENT").put("goal", "Assess evidence")
                .put("status", "QUEUED").put("executor", "NOT_ASSIGNED")
                .put("dependency_state", "NOT_EXTRACTED_FROM_CANONICAL_PLAN")
                .put("checkpoint", JSONObject().put("stage", "NOT_STARTED"))
                .put("scope_markdown", "private task scope").put("raw_log", "must not escape")))
        val summary = FridayEngineeringCommandBridge.summarizeObjectiveLedger(ledger)
        assertTrue(summary.getBoolean("available"))
        assertEquals(1, summary.getInt("objective_count"))
        assertEquals("IN_PROGRESS", summary.getJSONArray("objectives").getJSONObject(0).getString("status"))
        assertEquals(1, summary.getInt("phase_count"))
        assertEquals(1, summary.getJSONArray("phases").getJSONObject(0).getInt("evidence_ref_count"))
        assertEquals("QUEUED", summary.getJSONArray("tasks").getJSONObject(0).getString("status"))
        assertFalse(summary.toString().contains("private long scope"))
        assertFalse(summary.toString().contains("private phase scope"))
        assertFalse(summary.toString().contains("private task scope"))
        assertFalse(summary.toString().contains("must not escape"))
    }

    @Test
    fun missingLedgerIsReportedAsUnavailableRatherThanAnEmptyPlan() {
        val summary = FridayEngineeringCommandBridge.summarizeObjectiveLedger(null)
        assertFalse(summary.getBoolean("available"))
        assertEquals("objective_ledger_not_initialized", summary.getString("reason"))
    }
}
