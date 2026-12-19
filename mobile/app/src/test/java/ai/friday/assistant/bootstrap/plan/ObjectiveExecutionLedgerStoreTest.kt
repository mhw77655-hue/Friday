package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveExecutionLedgerStoreTest {
    @Test
    fun executionStateReflectsQueuedParentTasksInsteadOfClaimingAllAreDecomposed() {
        val queuedParents = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
                .put("status", "QUEUED"))
            .put(org.json.JSONObject()
                .put("task_type", "PHASE_EVIDENCE_ASSESSMENT")
                .put("status", "QUEUED"))
        assertEquals(
            "OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION",
            deriveObjectiveExecutionState(queuedParents)
        )
    }

    @Test
    fun executionStateReportsDecomposedWorkOnlyWhenParentsAreActuallyDecomposed() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
                .put("status", "DECOMPOSED"))
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED"))
        assertEquals("WORK_BREAKDOWN_READY_CLOUD_BUILDER", deriveObjectiveExecutionState(tasks))
        tasks.getJSONObject(1).put("status", "EXECUTING")
        assertEquals("BUILDER_CHILD_EXECUTION_IN_PROGRESS", deriveObjectiveExecutionState(tasks))
    }

    @Test
    fun archivesStalePlanTasksWithoutDroppingCheckpointsOrDuplicatingHistory() {
        val stale = org.json.JSONObject()
            .put("task_id", "stale-phase-1")
            .put("status", "STALE_PLAN_CHANGED")
            .put("checkpoint", org.json.JSONObject().put("stage", "CANDIDATE_CI_FAILED"))
            .put("last_decomposition_error", "preserve this failure evidence")
        val queued = org.json.JSONObject()
            .put("task_id", "current-phase-1")
            .put("status", "QUEUED")
        val first = archiveStalePlanTasks(
            tasks = org.json.JSONArray().put(stale).put(queued),
            existingHistory = org.json.JSONArray(),
            archivedAtEpochMs = 1234L
        )

        assertEquals(1, first.activeTasks.length())
        assertEquals("current-phase-1", first.activeTasks.getJSONObject(0).getString("task_id"))
        assertEquals(1, first.newlyArchivedCount)
        assertEquals(1, first.taskHistory.length())
        val archived = first.taskHistory.getJSONObject(0)
        assertEquals("stale-phase-1", archived.getString("task_id"))
        assertEquals(1234L, archived.getLong("archived_at_epoch_ms"))
        assertEquals("STALE_PLAN_CHANGED", archived.getString("archive_reason"))
        assertEquals("CANDIDATE_CI_FAILED", archived.getJSONObject("checkpoint").getString("stage"))
        assertEquals("preserve this failure evidence", archived.getString("last_decomposition_error"))

        val second = archiveStalePlanTasks(
            tasks = org.json.JSONArray().put(stale),
            existingHistory = first.taskHistory,
            archivedAtEpochMs = 5678L
        )
        assertEquals(0, second.activeTasks.length())
        assertEquals(0, second.newlyArchivedCount)
        assertEquals(1, second.taskHistory.length())
    }

    @Test
    fun publicCloudDecompositionNeverLabelsChildrenAsLocalBuilder() {
        assertEquals("CLOUD_OMNIROUTE", ObjectiveExecutionLedgerStore.PUBLIC_CLOUD_BUILDER_EXECUTOR)
    }

    @Test
    fun objectiveScopeIsRegisteredOnlyOnceAcrossLedgerPasses() {
        val activeHashes = mutableSetOf<String>()

        assertTrue(registerObjectiveAssessmentScope("F", "canonical-hash", activeHashes))
        assertEquals(1, activeHashes.size)

        // A later ensurePhaseAssessmentPackets pass sees the same canonical
        // objective scope and must not append a duplicate parent assessment.
        assertFalse(registerObjectiveAssessmentScope("F", "canonical-hash", activeHashes))
        assertEquals(1, activeHashes.size)
    }
}
