package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveExecutionLedgerStoreTest {
    @Test
    fun ownerApprovalRequiredBuilderTaskStaysQueuedAndIsNeverAutoEligible() {
        val waitingForOwner = org.json.JSONObject()
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "QUEUED")
            .put("reversible", true)
            .put("risk", "LOW")
            .put("requires_owner_approval", true)

        assertFalse(isEligibleForAutomaticBuilderExecution(waitingForOwner))
        assertEquals("QUEUED", waitingForOwner.getString("status"))
    }

    @Test
    fun onlyLowRiskReversibleTasksWithoutOwnerApprovalAreAutoEligible() {
        val safe = org.json.JSONObject()
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "QUEUED")
            .put("reversible", true)
            .put("risk", "LOW")
            .put("requires_owner_approval", false)
        val missingApprovalFlag = org.json.JSONObject(safe.toString()).apply {
            remove("requires_owner_approval")
        }
        val highRisk = org.json.JSONObject(safe.toString()).put("risk", "HIGH")
        val irreversible = org.json.JSONObject(safe.toString()).put("reversible", false)

        assertTrue(isEligibleForAutomaticBuilderExecution(safe))
        assertFalse(isEligibleForAutomaticBuilderExecution(missingApprovalFlag))
        assertFalse(isEligibleForAutomaticBuilderExecution(highRisk))
        assertFalse(isEligibleForAutomaticBuilderExecution(irreversible))
    }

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
                .put("status", "QUEUED")
                .put("reversible", true)
                .put("risk", "LOW")
                .put("requires_owner_approval", false))
        assertEquals("WORK_BREAKDOWN_READY_CLOUD_BUILDER", deriveObjectiveExecutionState(tasks))
        tasks.getJSONObject(1).put("status", "EXECUTING")
        assertEquals("BUILDER_CHILD_EXECUTION_IN_PROGRESS", deriveObjectiveExecutionState(tasks))
    }

    @Test
    fun executionStateSurfacesOwnerGatedTasksAsWaitingInsteadOfBuilderReady() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("reversible", true)
                .put("risk", "LOW")
                .put("requires_owner_approval", true))

        assertEquals("WAITING_FOR_OWNER_APPROVAL", deriveObjectiveExecutionState(tasks))
    }

    @Test
    fun publicCloudDecompositionUsesProviderNeutralNoAdditionalPaymentExecutor() {
        assertEquals("CLOUD_NO_ADDITIONAL_PAYMENT", ObjectiveExecutionLedgerStore.PUBLIC_CLOUD_BUILDER_EXECUTOR)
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
    @Test
    fun automaticBuilderClaimRechecksSafetyAndAcceptedDependenciesAtomically() {
        val prerequisite = org.json.JSONObject()
            .put("task_id", "prerequisite")
            .put("status", "CANDIDATE_PUBLISHED")
        val child = org.json.JSONObject()
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "QUEUED")
            .put("reversible", true)
            .put("risk", "LOW")
            .put("requires_owner_approval", false)
            .put("dependencies", org.json.JSONArray().put("prerequisite"))
        val tasks = org.json.JSONArray().put(prerequisite).put(child)

        assertFalse(isClaimableAutomaticBuilderTask(child, tasks))

        prerequisite.put("status", "ACCEPTED")
        assertTrue(isClaimableAutomaticBuilderTask(child, tasks))

        child.put("requires_owner_approval", true)
        assertFalse(isClaimableAutomaticBuilderTask(child, tasks))

        child.put("requires_owner_approval", false).put("risk", "MEDIUM")
        assertFalse(isClaimableAutomaticBuilderTask(child, tasks))
    }

    @Test
    fun executionStateWaitsForAcceptedDependenciesBeforeClaimingBuilderReady() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_id", "prerequisite")
                .put("status", "CANDIDATE_PUBLISHED"))
            .put(org.json.JSONObject()
                .put("task_id", "dependent")
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("reversible", true)
                .put("risk", "LOW")
                .put("requires_owner_approval", false)
                .put("dependencies", org.json.JSONArray().put("prerequisite")))

        assertEquals("WAITING_FOR_TASK_DEPENDENCIES", deriveObjectiveExecutionState(tasks))
        tasks.getJSONObject(0).put("status", "ACCEPTED")
        assertEquals("WORK_BREAKDOWN_READY_CLOUD_BUILDER", deriveObjectiveExecutionState(tasks))
    }

    @Test
    fun candidateVerificationRemainsVisibleWhenNoQueuedWorkMasksIt() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "CANDIDATE_PUBLISHED"))

        assertEquals(
            "CANDIDATE_PUBLISHED_AWAITING_INDEPENDENT_VERIFICATION",
            deriveObjectiveExecutionState(tasks)
        )
    }

    @Test
    fun nonLowRiskTaskWithoutExplicitOwnerApprovalIsBlockedNotMislabelledAsWaitingForOwner() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("reversible", true)
                .put("risk", "MEDIUM")
                .put("requires_owner_approval", false))

        assertEquals("BUILDER_CHILD_EXECUTION_BLOCKED", deriveObjectiveExecutionState(tasks))
    }

}
