package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveTaskAuthorizationPolicyTest {
    @Test
    fun reversibleBranchWorkDoesNotRequireOwnerApprovalRegardlessOfRiskLabel() {
        assertEquals(false, ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("EDIT_BRANCH", "NOT_APPLICABLE", true))
    }

    @Test
    fun protectedOperationsAlwaysRequireOwnerApproval() {
        for (operation in listOf("MERGE_MAIN", "INSTALL_BUILD", "SPEND_MONEY", "CHANGE_SECRETS", "UNKNOWN")) {
            assertTrue(
                operation,
                ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval(operation, "NOT_APPLICABLE", true)
            )
        }
    }

    @Test
    fun onlyFridayCreatedResourcesMayBeDeletedWithoutOwnerApproval() {
        assertEquals(
            false,
            ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("DELETE_RESOURCE", "FRIDAY_CREATED", false)
        )
        for (origin in listOf("OWNER_CREATED", "EXTERNAL", "UNKNOWN")) {
            assertTrue(
                origin,
                ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("DELETE_RESOURCE", origin, true)
            )
        }
    }

    @Test
    fun irreversibleNonDeletionActionsRequireOwnerApproval() {
        assertTrue(
            ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("EDIT_BRANCH", "NOT_APPLICABLE", false)
        )
    }
}
