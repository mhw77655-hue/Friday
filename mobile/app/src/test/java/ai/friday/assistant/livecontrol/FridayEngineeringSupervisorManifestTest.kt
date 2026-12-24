package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringSupervisorManifestTest {
    private val manifestHash = "bafa836095ee680e718521fef3341f42a58824e3e079ab45bc456035aa96814a"

    @Test
    fun isolatedManifestAuthorizesOnlyTheTwoSupervisorOperations() {
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            manifestHash, "objectives.supervisor.next", JSONObject()
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            manifestHash, "objectives.supervisor.respond", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            manifestHash, "builder.kick", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            manifestHash, "claude.github.actions.rerun", JSONObject()
        ))
    }

    @Test
    fun onlySupervisorResponseRequiresStandingEngineeringAuthorization() {
        assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
            "objectives.supervisor.next"
        ))
        assertTrue(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
            "objectives.supervisor.respond"
        ))
    }
}
