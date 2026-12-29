package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTabletOperationAuthorizationTest {
    @Test
    fun tabletActionsUseTheirOwnGrantInsteadOfTheBroadFridayUiGrant() {
        val status = JSONObject().put("action", "remote_tablet_status")
        val packages = JSONObject().put("action", "remote_tablet_packages")
        val batch = JSONObject().put("action", "remote_tablet_batch")
        val phoneUi = JSONObject().put("action", "second_screen_status")

        assertTrue(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("ui.act", status))
        assertTrue(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("ui.act", packages))
        assertTrue(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("ui.act", batch))
        assertFalse(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("ui.act", phoneUi))
        assertFalse(FridayEngineeringCommandBridge.requiresRemoteTabletAuthorization("ui.snapshot", status))
    }
}
