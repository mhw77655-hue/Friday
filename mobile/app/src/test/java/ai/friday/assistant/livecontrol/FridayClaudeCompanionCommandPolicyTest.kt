package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayClaudeCompanionCommandPolicyTest {
    @Test
    fun v4ManifestOnlyAuthorizesDeclaredClaudeOperations() {
        val hash = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V4_HASH
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.obsidian.read", JSONObject()
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.skills.import", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "memory.query", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "arbitrary.shell", JSONObject()
        ))
    }

    @Test
    fun mutatingClaudeOperationsRequireEngineeringGrantButReadsDoNot() {
        listOf("claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
            "claude.obsidian.read", "claude.skills.list", "claude.skills.read")
            .forEach { assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(it)) }
        listOf("claude.obsidian.create", "claude.obsidian.update", "claude.skills.import")
            .forEach { assertTrue(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(it)) }
    }

    @Test
    fun oldV3AndLegacyManifestPathsRemainValid() {
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            "391a33664e45e65ba6112412c8df60a2ccd513ce72c51b03ab0d87b2aee9322d",
            "models.load_model", JSONObject().put("provider_type", "LOCAL_GGUF")
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5",
            "memory.query", JSONObject()
        ))
    }
}


    @Test
    fun v5ManifestOnlyAuthorizesClaudeScopedFridayAndGithubOperations() {
        val hash = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_HASH
        assertEquals("8b20ec6e2e82402b7b6d104bef3c0f5e6d44ffde784e63d03ef66c076bbdf59b", hash)
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.github.read_file", JSONObject().put("path", "CLAUDE.md")
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.github.inventory", JSONObject().put("resource", "branches")
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.github.candidate.create", JSONObject()
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.friday.ui.act", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "memory.query", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "shell.exec", JSONObject()
        ))
    }

    @Test
    fun ClaudeActorIsIncludedInCommandIdentityWithoutChangingLegacyIdentity() {
        val arguments = JSONObject().put("path", "CLAUDE.md")
        val legacy = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.github.read_file", arguments, "f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3",
            "166b3ecfb4609005446e7476cee5062d3adf7dac", "claude-github-read-0001"
        )
        val claude = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.github.read_file", arguments,
            FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_HASH,
            "166b3ecfb4609005446e7476cee5062d3adf7dac", "claude-github-read-0001", "CLAUDE"
        )
        assertTrue(legacy.startsWith("{\"operation\":\"claude.github.read_file\",\"arguments\":"))
        assertTrue(claude.startsWith("{\"operation\":\"claude.github.read_file\",\"actor\":\"CLAUDE\",\"arguments\":"))
        assertFalse(legacy == claude)
    }
