package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandBridgeActorPolicyTest {
    @Test
    fun antigravityIsLimitedToSharedVaultOperations() {
        listOf("vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update")
            .forEach { assertTrue(it, FridayEngineeringCommandBridge.isActorOperationAllowed("ANTIGRAVITY", it)) }

        listOf(
            "models.load_model", "builder.kick", "ui.act", "tasks.list",
            "claude.github.api", "claude.obsidian.read", "vault.delete", "system.graph"
        ).forEach { assertFalse(it, FridayEngineeringCommandBridge.isActorOperationAllowed("ANTIGRAVITY", it)) }
    }
}
