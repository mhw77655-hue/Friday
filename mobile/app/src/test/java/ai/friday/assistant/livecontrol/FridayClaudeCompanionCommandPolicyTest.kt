package ai.friday.assistant.livecontrol

import org.json.JSONObject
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
