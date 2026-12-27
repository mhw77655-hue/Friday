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
    fun mediumRiskBuilderTaskRequiresDigestBoundOwnerApprovalBeforeClaim() {
        val task = org.json.JSONObject()
            .put("task_id", "medium-risk-task")
            .put("objective_id", "F")
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "QUEUED")
            .put("goal", "Change a reversible bounded component")
            .put("risk", "MEDIUM")
            .put("reversible", true)
            .put("requires_owner_approval", true)
            .put("acceptance_criteria", org.json.JSONArray().put("A regression test passes"))
            .put("evidence_needed", org.json.JSONArray().put("Exact test report"))
            .put("dependencies", org.json.JSONArray())

        val digest = builderTaskApprovalDigest(task)
        assertFalse(isEligibleForAutomaticBuilderExecution(task))
        task.put("owner_approval_id", "builder-approval-12345678")
            .put("owner_approval_digest", digest)
            .put("owner_approval_status", "APPROVED")
        assertTrue(isEligibleForAutomaticBuilderExecution(task))

        task.put("goal", "A changed task after approval")
        assertFalse("Approval must not survive a changed task digest.", isEligibleForAutomaticBuilderExecution(task))
    }

    @Test
    fun ownerApprovalIsConsumedAtClaimAndCannotBeReused() {
        val task = org.json.JSONObject()
            .put("task_id", "medium-risk-task")
            .put("objective_id", "F")
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "QUEUED")
            .put("goal", "A reversible task")
            .put("risk", "MEDIUM")
            .put("reversible", true)
            .put("requires_owner_approval", true)
            .put("acceptance_criteria", org.json.JSONArray().put("A test passes"))
            .put("evidence_needed", org.json.JSONArray().put("Test report"))
            .put("dependencies", org.json.JSONArray())
        val digest = builderTaskApprovalDigest(task)
        task.put("owner_approval_id", "builder-approval-12345678")
            .put("owner_approval_digest", digest)
            .put("owner_approval_status", "APPROVED")
        assertTrue(isEligibleForAutomaticBuilderExecution(task))
        task.put("owner_approval_status", "CONSUMED")
        assertFalse(isEligibleForAutomaticBuilderExecution(task))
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
    fun highRiskWorkIsBlockedInsteadOfWaitingForUnsupportedApproval() {
        val tasks = org.json.JSONArray()
            .put(org.json.JSONObject()
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("status", "QUEUED")
                .put("reversible", true)
                .put("risk", "HIGH")
                .put("requires_owner_approval", true))

        assertEquals("BUILDER_CHILD_EXECUTION_BLOCKED", deriveObjectiveExecutionState(tasks))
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

    @Test
    fun blockedParentWithKnownResourceQuotaFailureCanResumeOnceForANewProviderPool() {
        val task = org.json.JSONObject()
            .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
            .put("status", "BLOCKED")
            .put("resume_requires_owner_action", true)
            .put("last_decomposition_error", "Free Builder resources are rate-limited; the durable task will resume after cooldown.")
            .put("resource_resume_fingerprints", org.json.JSONArray().put("old-pool"))

        assertTrue(shouldResumeBlockedParentForResourceChange(task, "new-pool"))
        assertFalse(shouldResumeBlockedParentForResourceChange(task, "old-pool"))
    }

    @Test
    fun arbitraryFailuresAndOwnerGatedChildTasksNeverAutoResumeOnResourceChange() {
        val unrelatedFailure = org.json.JSONObject()
            .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
            .put("status", "BLOCKED")
            .put("resume_requires_owner_action", true)
            .put("last_decomposition_error", "Invalid task schema.")
        val ownerGatedChild = org.json.JSONObject()
            .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
            .put("status", "BLOCKED")
            .put("resume_requires_owner_action", true)
            .put("last_decomposition_error", "Free Builder resources are rate-limited.")
        val exhaustedRecoveryBudget = org.json.JSONObject()
            .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
            .put("status", "BLOCKED")
            .put("resume_requires_owner_action", true)
            .put("last_decomposition_error", "Free Builder resources are rate-limited.")
            .put("resource_resume_fingerprints", org.json.JSONArray()
                .put("pool-1").put("pool-2").put("pool-3").put("pool-4"))

        assertFalse(shouldResumeBlockedParentForResourceChange(unrelatedFailure, "pool-new"))
        assertFalse(shouldResumeBlockedParentForResourceChange(ownerGatedChild, "pool-new"))
        assertFalse(shouldResumeBlockedParentForResourceChange(exhaustedRecoveryBudget, "pool-new"))
    }


}
