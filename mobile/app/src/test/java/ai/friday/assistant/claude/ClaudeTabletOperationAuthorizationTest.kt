package ai.friday.assistant.claude

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeTabletOperationAuthorizationTest {
    @Test
    fun directTabletOperationsRequireRemoteTabletGrantNotFridayUiGrant() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.tablet.status"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.tablet.execute"))
        assertFalse(ClaudeCompanionPolicy.allows(master.copy(fridayUi = true), "claude.friday.tablet.execute"))
        assertTrue(ClaudeCompanionPolicy.allows(master.copy(remoteTablet = true), "claude.friday.tablet.status"))
        assertTrue(ClaudeCompanionPolicy.allows(master.copy(remoteTablet = true), "claude.friday.tablet.execute"))
    }
}
