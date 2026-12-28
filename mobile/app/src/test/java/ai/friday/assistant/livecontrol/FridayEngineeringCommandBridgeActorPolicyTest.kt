package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandBridgeActorPolicyTest {
    @Test
    fun geminiIsLimitedToSharedVaultOperations() {
        listOf("vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update")
            .forEach { assertTrue(it, FridayEngineeringCommandBridge.isActorOperationAllowed("GEMINI", it)) }

        listOf(
            "models.load_model", "builder.kick", "ui.act", "tasks.list",
            "claude.github.api", "claude.obsidian.read", "vault.delete", "system.graph"
        ).forEach { assertFalse(it, FridayEngineeringCommandBridge.isActorOperationAllowed("GEMINI", it)) }
    }

    @Test
    fun antigravityIsLimitedToSharedVaultOperations() {
        listOf("vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update")
            .forEach { assertTrue(it, FridayEngineeringCommandBridge.isActorOperationAllowed("ANTIGRAVITY", it)) }

        listOf(
            "models.load_model", "builder.kick", "ui.act", "tasks.list",
            "claude.github.api", "claude.obsidian.read", "vault.delete", "system.graph"
        ).forEach { assertFalse(it, FridayEngineeringCommandBridge.isActorOperationAllowed("ANTIGRAVITY", it)) }
    }

    @Test
    fun nonClaudeProviderActorsAreIncludedInCommandIdentityPayload() {
        listOf("ANTIGRAVITY", "GEMINI").forEach { actor ->
            val payload = FridayEngineeringCommandBridge.commandIdentityPayload(
                operation = "vault.read",
                arguments = org.json.JSONObject(),
                manifestHash = "manifest",
                sourceRevision = "ABCDEF",
                idempotencyKey = "test-key-123",
                actor = actor
            )
            assertTrue("identity digest must bind actor $actor", payload.contains("\"actor\":\"$actor\""))
        }
    }
}
