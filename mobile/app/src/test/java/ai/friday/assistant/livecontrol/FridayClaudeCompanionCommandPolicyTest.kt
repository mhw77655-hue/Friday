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
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.skills.bundle.import", JSONObject()
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.skills.bundle.read_file", JSONObject()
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
            "claude.obsidian.read", "claude.skills.list", "claude.skills.read",
            "claude.skills.bundle.list_files", "claude.skills.bundle.read_file", "claude.skills.bundle.export")
            .forEach { assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(it)) }
        listOf("claude.obsidian.create", "claude.obsidian.update", "claude.skills.import", "claude.skills.bundle.import")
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

    @Test
    fun v5ManifestOnlyAuthorizesClaudeScopedFridayAndGithubOperations() {
        val hash = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_HASH
        assertEquals("96de78213a1a9e2c108a617973010917f85aa5c56ea80c199dec9cdadf8da88f", hash)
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
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.skills.bundle.export", JSONObject().put("bundle_id", "0123456789abcdef01234567")
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "memory.query", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "shell.exec", JSONObject()
        ))
    }

    @Test
    fun v6ManifestAddsOnlyTheDeclaredBusinessWorkspaceOperations() {
        val hash = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V6_HASH
        assertEquals("4cb026e06abff8907a8518feea0a25bb6d94a16437cc2b0f8fc22b17b1a5340d", hash)
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.business.dashboard", JSONObject().put("limit", 20)
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.business.leads.create", JSONObject().put("name", "Customer")
        ))
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "claude.business.messages.draft", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            hash, "arbitrary.shell", JSONObject()
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_HASH,
            "claude.business.dashboard", JSONObject()
        ))
    }

    @Test
    fun ClaudeActorIsIncludedInCommandIdentityWithoutChangingLegacyIdentity() {
        val arguments = JSONObject().put("path", "CLAUDE.md")
        val legacy = FridayEngineeringCommandBridge.commandIdentityPayload(
            "claude.github.read_file", arguments, "663441ad0c7635523dadcc41ec64404e8ee0c9fc3e73c3ea21f19e5c3ecef1c0",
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
}
