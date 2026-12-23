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
                .put("risk", "LOW")
                .put("reversible", true)
                .put("requires_owner_approval", false)
                .put("status", "QUEUED"))
        assertEquals("WORK_BREAKDOWN_READY_LOCAL_BUILDER", deriveObjectiveExecutionState(tasks))
        tasks.getJSONObject(1).put("status", "EXECUTING")
        assertEquals("BUILDER_CHILD_EXECUTION_IN_PROGRESS", deriveObjectiveExecutionState(tasks))
    }

    @Test
    fun safeBranchWorkIsNotStarvedByASeparateOwnerApprovalTask() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("risk", "LOW")
                .put("reversible", true)
                .put("requires_owner_approval", false))
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("risk", "HIGH")
                .put("reversible", true)
                .put("requires_owner_approval", true))
        assertEquals(
            "WORK_BREAKDOWN_READY_LOCAL_BUILDER_AND_OWNER_APPROVAL_PENDING",
            deriveObjectiveExecutionState(tasks)
        )
    }

    @Test
    fun decompositionRequiresLocalModelAndCannotUseCloudExecutor() {
        assertEquals("LOCAL_MODEL_REQUIRED", ObjectiveExecutionLedgerStore.LOCAL_BUILDER_EXECUTOR)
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
