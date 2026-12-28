package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandBridgeAgentActorTest {
    @Test
    fun everyAuthenticatedAgentCanReachTheSharedObsidianOperations() {
        val sharedObsidian = listOf(
            "claude.obsidian.status",
            "claude.obsidian.list",
            "claude.obsidian.search",
            "claude.obsidian.read",
            "claude.obsidian.create",
            "claude.obsidian.update"
        )
        val actors = listOf("CHATGPT", "CLAUDE", "GEMINI", "ANTIGRAVITY")

        for (actor in actors) {
            for (operation in sharedObsidian) {
                assertTrue("$actor should reach shared Obsidian operation $operation",
                    FridayEngineeringCommandBridge.isActorOperationAllowed(actor, operation))
            }
        }
    }

    @Test
    fun onlyExternalAgentsCanUseTheFullCompanionSurface() {
        for (actor in listOf("CLAUDE", "GEMINI", "ANTIGRAVITY")) {
            assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed(actor, "claude.github.api"))
            assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed(actor, "claude.business.snapshot"))
            assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed(actor, "claude.friday.memory.query"))
        }
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.github.api"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.business.snapshot"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.friday.memory.query"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("UNKNOWN", "claude.obsidian.read"))
    }

    @Test
    fun commandIdentityIncludesTheExactNonChatGptAgentActor() {
        val args = JSONObject().put("path", "Friday Council/README.md")
        val hash = "a".repeat(64)
        val revision = "b".repeat(40)
        val gemini = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.obsidian.read", args, hash, revision, "gemini-task-0001", "GEMINI"
        )
        val antigravity = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.obsidian.read", args, hash, revision, "antigravity-task-001", "ANTIGRAVITY"
        )
        val claude = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.obsidian.read", args, hash, revision, "claude-task-00001", "CLAUDE"
        )
        val chatgpt = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.obsidian.read", args, hash, revision, "chatgpt-task-0001", null
        )

        assertTrue(gemini.contains("\"actor\":\"GEMINI\""))
        assertTrue(antigravity.contains("\"actor\":\"ANTIGRAVITY\""))
        assertTrue(claude.contains("\"actor\":\"CLAUDE\""))
        assertFalse(chatgpt.contains("\"actor\""))
    }
}
