package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectivePlanSyncPolicyTest {

    @Test
    fun appRevisionChangeForcesTheNewBundledCanonicalPlan() {
        assertTrue(
            ObjectivePlanSyncPolicy.shouldSeedBundledPlan(
                existingPlanValid = true,
                metadataMatches = true,
                installedSourceRevision = "old-source-revision",
                currentSourceRevision = "new-source-revision"
            )
        )
    }

    @Test
    fun aValidPlanFromAnOlderAppRevisionIsNotExecutionReady() {
        assertFalse(
            ObjectivePlanSyncPolicy.isCurrentPlan(
                existingPlanValid = true,
                metadataMatches = true,
                installedSourceRevision = "old-source-revision",
                currentSourceRevision = "new-source-revision"
            )
        )
    }

    @Test
    fun aValidPlanFromTheCurrentAppRevisionIsExecutionReady() {
        assertTrue(
            ObjectivePlanSyncPolicy.isCurrentPlan(
                existingPlanValid = true,
                metadataMatches = true,
                installedSourceRevision = "same-source-revision",
                currentSourceRevision = "same-source-revision"
            )
        )
    }

    @Test
    fun sameRevisionAndMatchingMetadataPreservesTheLocalPlan() {
        assertFalse(
            ObjectivePlanSyncPolicy.shouldSeedBundledPlan(
                existingPlanValid = true,
                metadataMatches = true,
                installedSourceRevision = "same-source-revision",
                currentSourceRevision = "same-source-revision"
            )
        )
    }

    @Test
    fun missingOrDamagedPlanMetadataForcesReseeding() {
        assertTrue(
            ObjectivePlanSyncPolicy.shouldSeedBundledPlan(
                existingPlanValid = false,
                metadataMatches = false,
                installedSourceRevision = null,
                currentSourceRevision = "current-revision"
            )
        )
        assertTrue(
            ObjectivePlanSyncPolicy.shouldSeedBundledPlan(
                existingPlanValid = true,
                metadataMatches = false,
                installedSourceRevision = "current-revision",
                currentSourceRevision = "current-revision"
            )
        )
    }

    @Test
    fun remoteRefreshFailureDoesNotBlockAVerifiedBundledPlan() {
        assertFalse(ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(503, true))
        assertFalse(ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(429, true))
        assertTrue(ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(503, false))
        assertTrue(ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(429, false))
        assertFalse(ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(404, false))
    }

    @Test
    fun oneTimeWorkIdentityChangesWithAppSourceRevisionButIsStableWithinRevision() {
        val oldName = ObjectivePlanSyncPolicy.oneTimeWorkName(
            "friday-canonical-objectives-plan-sync",
            "aaaaaaaaaaaa1111"
        )
        val sameRevisionName = ObjectivePlanSyncPolicy.oneTimeWorkName(
            "friday-canonical-objectives-plan-sync",
            "aaaaaaaaaaaa2222"
        )
        val newName = ObjectivePlanSyncPolicy.oneTimeWorkName(
            "friday-canonical-objectives-plan-sync",
            "bbbbbbbbbbbb1111"
        )

        assertEquals(oldName, sameRevisionName)
        assertFalse(oldName == newName)
    }
}
