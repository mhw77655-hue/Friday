package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTabletOperationAuthorizationTest {
    @Test
    fun tabletStatusIsReadOnlyButExecutionUsesItsDedicatedOwnerGrant() {
        assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization("tablet.status"))
        assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization("tablet.execute"))
        assertFalse(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("tablet.status"))
        assertTrue(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("tablet.execute"))
    }
}
