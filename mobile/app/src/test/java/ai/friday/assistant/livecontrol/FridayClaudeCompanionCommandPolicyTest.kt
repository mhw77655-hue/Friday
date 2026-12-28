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
        assertEquals("99e95374fb50e5721a3a25b1abef0d42ac319bb000720e4abc8f30abcb814d26", hash)
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_LEGACY_HASH,
            "claude.github.inventory",
            JSONObject().put("resource", "branches")
        ))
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
    @Test
    fun providerActorsCannotInvokeEachOthersCompanionOperations() {
        assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed("CLAUDE", "claude.obsidian.read"))
        assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "memory.query"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.obsidian.read"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.business.snapshot"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CLAUDE", "memory.query"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("UNKNOWN", "memory.query"))
    }



    @Test
    fun chatgptSharedVaultOperationsUseTheProviderNeutralLegacyEnvelope() {
        val legacyHash = "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5"
        listOf("vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update")
            .forEach { operation ->
                assertTrue(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", operation))
                assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                    legacyHash, operation, JSONObject()
                ))
            }
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CHATGPT", "claude.obsidian.read"))
        assertFalse(FridayEngineeringCommandBridge.isActorOperationAllowed("CLAUDE", "vault.read"))
        listOf("vault.status", "vault.list", "vault.search", "vault.read")
            .forEach { assertFalse(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(it)) }
        listOf("vault.create", "vault.update")
            .forEach { assertTrue(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(it)) }
    }

    @Test
    fun v6ManifestAddsLocalBusinessDraftWithoutChangingV5Authority() {
        val operation = "claude.business.site.create_draft"
        val v6 = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V6_HASH
        assertEquals("5d24f0097ae34cf8ac68e9d9ae5cf4d6feb55bf0e8694a343accd3235c1abe25", v6)
        assertTrue(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            v6, operation, JSONObject().put("lead_id", 1).put("title", "Draft")
        ))
        assertFalse(FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
            FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V5_HASH,
            operation,
            JSONObject().put("lead_id", 1).put("title", "Draft")
        ))
        assertTrue(FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(operation))
    }

}
