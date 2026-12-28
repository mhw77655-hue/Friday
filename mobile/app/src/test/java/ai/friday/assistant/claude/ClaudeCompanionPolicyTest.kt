package ai.friday.assistant.claude

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ClaudeCompanionPolicyTest {
    @Test
    fun acceptsVaultRelativeMarkdownPathsIncludingUnicode() {
        assertEquals(listOf("Projects", "AI Notes", "بحث.md"), ClaudeVaultPathPolicy.markdownPath("Projects/AI Notes/بحث.md"))
        assertEquals(emptyList<String>(), ClaudeVaultPathPolicy.segments("", allowRoot = true))
    }

    @Test
    fun rejectsTraversalHiddenPathsAbsolutePathsAndNonMarkdownFiles() {
        listOf("../outside.md", "Projects/../../outside.md", ".obsidian/workspace.json",
            "Notes/.hidden.md", "/absolute.md", "folder\\note.md", "folder/note.pdf")
            .forEach { value ->
                assertThrows(IllegalArgumentException::class.java) {
                    if (value.endsWith(".pdf")) ClaudeVaultPathPolicy.markdownPath(value)
                    else ClaudeVaultPathPolicy.segments(value)
                }
            }
    }

    @Test
    fun acceptsOnlyCanonicalPublicGithubRepositoryUrls() {
        assertEquals(
            ClaudeGitHubRepository("anthropics", "skills"),
            ClaudeSkillImportPolicy.parseRepositoryUrl("https://github.com/anthropics/skills")
        )
        listOf("http://github.com/owner/repo", "https://github.com.evil.test/owner/repo",
            "https://github.com/owner/repo/tree/main", "https://github.com/owner/repo?token=secret")
            .forEach { value ->
                assertThrows(IllegalArgumentException::class.java) {
                    ClaudeSkillImportPolicy.parseRepositoryUrl(value)
                }
            }
    }

    @Test
    fun parsesRepositoryFolderAndSingleFileSkillUrls() {
        val repo = ClaudeGitHubRepository("anthropics", "skills")
        val base = "https://github.com/anthropics/skills"
        assertEquals(ClaudeGitHubSkillSource(repo, null, null, false),
            ClaudeSkillImportPolicy.parseSource(base))
        assertEquals(ClaudeGitHubSkillSource(repo, null, null, false),
            ClaudeSkillImportPolicy.parseSource("$base.git"))
        assertEquals(ClaudeGitHubSkillSource(repo, "main", null, false),
            ClaudeSkillImportPolicy.parseSource("$base/tree/main"))
        assertEquals(ClaudeGitHubSkillSource(repo, "main", "skills/pdf", false),
            ClaudeSkillImportPolicy.parseSource("$base/tree/main/skills/pdf/"))
        assertEquals(ClaudeGitHubSkillSource(repo, "main", "skills/pdf/SKILL.md", true),
            ClaudeSkillImportPolicy.parseSource("$base/blob/main/skills/pdf/SKILL.md"))
        assertEquals(ClaudeGitHubSkillSource(repo, "v1.2", "SKILL.md", true),
            ClaudeSkillImportPolicy.parseSource("$base/blob/v1.2/SKILL.md"))
    }

    @Test
    fun rejectsUnsupportedOrUnsafeSkillSourceUrls() {
        listOf("http://github.com/owner/repo",
            "https://raw.githubusercontent.com/owner/repo/main/SKILL.md",
            "https://github.com:8443/owner/repo", "https://user@github.com/owner/repo",
            "https://github.com/owner/repo?token=secret", "https://github.com/owner/repo#readme",
            "https://github.com/owner/repo/tree", "https://github.com/owner/repo/issues/1",
            "https://github.com/owner/repo/pull/2", "https://github.com/owner/repo/blob/main",
            "https://github.com/owner/repo/blob/main/README.md",
            "https://github.com/owner/repo/tree/main/../x",
            "https://github.com/owner/repo/tree/main/%2e%2e/x",
            "https://github.com/owner/repo/tree/main/.github/skills",
            "https://github.com/owner/repo/tree/main//x")
            .forEach { value ->
                assertThrows(IllegalArgumentException::class.java) {
                    ClaudeSkillImportPolicy.parseSource(value)
                }
            }
    }

    @Test
    fun namesSkillsFromTheirFolderOrFromTheRepositoryForRootSkills() {
        assertEquals("pdf", ClaudeSkillImportPolicy.skillName("skills/pdf/SKILL.md", "skills"))
        assertEquals("my-skill", ClaudeSkillImportPolicy.skillName("SKILL.md", "my-skill"))
        assertTrue(ClaudeSkillImportPolicy.safeSkillPath("SKILL.md"))
    }

    @Test
    fun acceptsOnlyBoundedSkillMarkdownPathsAndStableIds() {
        assertTrue(ClaudeSkillImportPolicy.safeSkillPath("skills/obsidian/SKILL.md"))
        assertFalse(ClaudeSkillImportPolicy.safeSkillPath("../SKILL.md"))
        assertFalse(ClaudeSkillImportPolicy.safeSkillPath(".github/workflows/SKILL.md"))
        val first = ClaudeSkillImportPolicy.stableId("owner", "repo", "skills/a/SKILL.md", "main")
        val second = ClaudeSkillImportPolicy.stableId("owner", "repo", "skills/a/SKILL.md", "main")
        assertEquals(first, second)
        assertTrue(first.matches(Regex("^[a-f0-9]{24}$")))
    }

    @Test
    fun ClaudeOperationsRequireMasterAndIndependentCapabilityGrants() {
        val off = ClaudeCompanionGrantSnapshot()
        assertFalse(ClaudeCompanionPolicy.allows(off, "claude.friday.objectives.status"))
        assertFalse(ClaudeCompanionPolicy.allows(off, "claude.github.read_file", JSONObject().put("path", "CLAUDE.md")))

        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertTrue(ClaudeCompanionPolicy.allows(master, "claude.friday.objectives.status"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.github.read_file", JSONObject().put("path", "CLAUDE.md")))
        assertFalse(ClaudeCompanionPolicy.allows(
            master, "claude.github.inventory", JSONObject().put("resource", "branches")
        ))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.memory.query"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.ui.act"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.builder.kick"))

        val granted = master.copy(
            githubRead = true,
            memoryRead = true,
            memoryWrite = true,
            fridayUi = true,
            deviceInspection = true,
            modelControl = true,
            builder = true
        )
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.github.read_file", JSONObject().put("path", "CLAUDE.md")))
        assertTrue(ClaudeCompanionPolicy.allows(
            granted, "claude.github.inventory", JSONObject().put("resource", "branches")
        ))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.memory.query"))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.memory.add_fact"))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.ui.snapshot"))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.device.packages.scan"))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.models.load_model"))
        assertTrue(ClaudeCompanionPolicy.allows(granted, "claude.friday.builder.kick"))
    }

    @Test
    fun ClaudeSkillBundleImportAndReadOperationsUseIndependentConsent() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        val bundleId = "0123456789abcdef01234567"
        assertFalse(ClaudeCompanionPolicy.allows(
            master, "claude.skills.bundle.import",
            JSONObject().put("repository_url", "https://github.com/owner/repo/tree/main/skill")
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            master.copy(skillImport = true), "claude.skills.bundle.import",
            JSONObject().put("repository_url", "https://github.com/owner/repo/tree/main/skill")
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            master, "claude.skills.bundle.list_files", JSONObject().put("bundle_id", bundleId)
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            master, "claude.skills.bundle.read_file",
            JSONObject().put("bundle_id", bundleId).put("path", "references/guide.md")
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            master, "claude.skills.bundle.export", JSONObject().put("bundle_id", bundleId)
        ))
    }

    @Test
    fun ClaudeSharedInboxRequiresBusinessReadAndGitHubWriteForCommit() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.github.share.list"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.github.share.commit"))
        val businessAndGithubRead = master.copy(businessRead = true, githubRead = true)
        assertTrue(ClaudeCompanionPolicy.allows(businessAndGithubRead, "claude.github.share.list"))
        assertFalse(ClaudeCompanionPolicy.allows(businessAndGithubRead, "claude.github.share.commit"))
        assertTrue(ClaudeCompanionPolicy.allows(
            businessAndGithubRead.copy(githubWrite = true),
            "claude.github.share.commit",
            JSONObject().put("inbox_id", 1).put("path", "sites/example/logo.png")
        ))
    }

    @Test
    fun ClaudeWorkflowEditsRequireBothRepositoryWriteAndWorkflowSpecificConsent() {
        val candidateArgs = JSONObject()
            .put("allow_workflow_changes", true)
        val githubWriteOnly = ClaudeCompanionGrantSnapshot(enabled = true, githubWrite = true)
        assertFalse(ClaudeCompanionPolicy.allows(
            githubWriteOnly, "claude.github.candidate.create", candidateArgs
        ))
        val githubReadAndWrite = githubWriteOnly.copy(githubRead = true)
        assertFalse(ClaudeCompanionPolicy.allows(
            githubReadAndWrite, "claude.github.candidate.create", candidateArgs
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            githubReadAndWrite.copy(githubWorkflowWrite = true),
            "claude.github.candidate.create", candidateArgs
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            githubReadAndWrite, "claude.github.candidate.create", JSONObject()
        ))
    }


    @Test
    fun ClaudePatchDispatchRequiresDistinctWorkflowWriteConsent() {
        val args = JSONObject()
            .put("task_id", "patch-task-01")
            .put("base_ref", "feature/work")
            .put("target_branch", "claude-patch/test-patch")
            .put("patch_base64", "ZGlmZg==")
        val base = ClaudeCompanionGrantSnapshot(enabled = true, githubRead = true, githubWrite = true)
        assertFalse(ClaudeCompanionPolicy.allows(base, "claude.github.candidate.create", args))
        assertTrue(ClaudeCompanionPolicy.allows(
            base.copy(githubWorkflowWrite = true), "claude.github.candidate.create", args
        ))
    }

    @Test
    fun ObsidianAndSkillPermissionsStayIndependentFromClaudeMasterGrant() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertTrue(ClaudeCompanionPolicy.allows(master, "claude.obsidian.status"))
        assertTrue(ClaudeCompanionPolicy.allows(master, "claude.skills.list"))
        assertTrue(ClaudeCompanionPolicy.allows(master, "claude.skills.read", JSONObject().put("skill_id", "example")))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.obsidian.list"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.obsidian.read", JSONObject().put("path", "note.md")))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.obsidian.create", JSONObject().put("path", "note.md").put("content", "x")))
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.skills.import", JSONObject().put("repository_url", "https://github.com/example/repo")))

        val read = master.copy(obsidianRead = true)
        assertTrue(ClaudeCompanionPolicy.allows(read, "claude.obsidian.list"))
        assertTrue(ClaudeCompanionPolicy.allows(read, "claude.obsidian.read", JSONObject().put("path", "note.md")))
        assertFalse(ClaudeCompanionPolicy.allows(read, "claude.obsidian.create", JSONObject().put("path", "note.md").put("content", "x")))

        val write = read.copy(obsidianWrite = true, skillImport = true)
        assertTrue(ClaudeCompanionPolicy.allows(write, "claude.obsidian.create", JSONObject().put("path", "note.md").put("content", "x")))
        assertTrue(ClaudeCompanionPolicy.allows(write, "claude.obsidian.update", JSONObject().put("path", "note.md").put("content", "x")))
        assertTrue(ClaudeCompanionPolicy.allows(write, "claude.skills.import", JSONObject().put("repository_url", "https://github.com/example/repo")))
    }

    @Test
    fun providerNeutralVaultToolsStillUseClaudeSpecificReadAndWriteGrants() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertTrue(ClaudeCompanionPolicy.allows(master, "vault.status"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "vault.list"))
        assertFalse(ClaudeCompanionPolicy.allows(master, "vault.read", JSONObject().put("path", "note.md")))
        assertFalse(ClaudeCompanionPolicy.allows(master, "vault.create",
            JSONObject().put("path", "note.md").put("content", "x")))

        val read = master.copy(obsidianRead = true)
        assertTrue(ClaudeCompanionPolicy.allows(read, "vault.list"))
        assertTrue(ClaudeCompanionPolicy.allows(read, "vault.search", JSONObject().put("query", "Friday")))
        assertTrue(ClaudeCompanionPolicy.allows(read, "vault.read", JSONObject().put("path", "note.md")))
        assertFalse(ClaudeCompanionPolicy.allows(read, "vault.update",
            JSONObject().put("path", "note.md").put("content", "x")))

        val write = read.copy(obsidianWrite = true)
        assertTrue(ClaudeCompanionPolicy.allows(write, "vault.create",
            JSONObject().put("path", "Handoffs/Claude.md").put("content", "handoff")))
        assertTrue(ClaudeCompanionPolicy.allows(write, "vault.update",
            JSONObject().put("path", "Handoffs/Claude.md").put("content", "updated")))
    }

    @Test
    fun businessWorkspaceReadAndWriteRequireSeparateOwnerGrants() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.business.snapshot"))
        assertTrue(ClaudeCompanionPolicy.allows(
            master.copy(businessRead = true), "claude.business.snapshot"
        ))
        assertFalse(ClaudeCompanionPolicy.allows(
            master.copy(businessRead = true), "claude.business.lead.create",
            JSONObject().put("name", "Example")
        ))
        val write = master.copy(businessWrite = true)
        assertTrue(ClaudeCompanionPolicy.allows(
            write, "claude.business.lead.create", JSONObject().put("name", "Example")
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            write, "claude.business.message.create_draft",
            JSONObject().put("channel", "WHATSAPP").put("recipient", "+201001234567").put("body", "Draft")
        ))
        assertFalse(ClaudeCompanionPolicy.allows(
            write, "claude.business.snapshot"
        ))
        assertFalse(ClaudeCompanionPolicy.allows(
            write, "claude.business.payment.confirm", JSONObject().put("payment_id", 1)
        ))
    }

    @Test
    fun remoteTabletControlRequiresItsOwnGrantAndDoesNotInheritFridayUiGrant() {
        val master = ClaudeCompanionGrantSnapshot(enabled = true)
        val remoteStatus = JSONObject().put("action", "remote_tablet_status")
        val remoteBatch = JSONObject().put("action", "remote_tablet_batch")
        val fridayUiAction = JSONObject().put("action", "second_screen_status")

        assertFalse(ClaudeCompanionPolicy.allows(master, "claude.friday.ui.act", remoteStatus))
        assertFalse(ClaudeCompanionPolicy.allows(master.copy(fridayUi = true), "claude.friday.ui.act", remoteBatch))
        assertFalse(ClaudeCompanionPolicy.allows(master.copy(remoteTablet = true), "claude.friday.ui.act", fridayUiAction))
        assertTrue(ClaudeCompanionPolicy.allows(master.copy(remoteTablet = true), "claude.friday.ui.act", remoteStatus))
        assertTrue(ClaudeCompanionPolicy.allows(master.copy(remoteTablet = true), "claude.friday.ui.act", remoteBatch))
        assertTrue(ClaudeCompanionPolicy.allows(master.copy(fridayUi = true), "claude.friday.ui.act", fridayUiAction))
    }

    @Test
    fun genericGithubRestGatewayRequiresSeparateReadWriteAndWorkflowGrants() {
        val enabled = ClaudeCompanionGrantSnapshot(enabled = true)
        val read = JSONObject().put("method", "GET").put("endpoint", "contents/README.md")
        val write = JSONObject().put("method", "POST").put("endpoint", "issues")
        val workflow = JSONObject().put("method", "POST")
            .put("endpoint", "actions/workflows/build.yml/dispatches")

        assertFalse(ClaudeCompanionPolicy.allows(enabled, "claude.github.api", read))
        assertTrue(ClaudeCompanionPolicy.allows(enabled.copy(githubRead = true), "claude.github.api", read))
        assertFalse(ClaudeCompanionPolicy.allows(enabled.copy(githubRead = true), "claude.github.api", write))
        assertTrue(ClaudeCompanionPolicy.allows(
            enabled.copy(githubRead = true, githubWrite = true), "claude.github.api", write
        ))
        assertFalse(ClaudeCompanionPolicy.allows(
            enabled.copy(githubRead = true, githubWrite = true), "claude.github.api", workflow
        ))
        assertTrue(ClaudeCompanionPolicy.allows(
            enabled.copy(githubRead = true, githubWrite = true, githubWorkflowWrite = true),
            "claude.github.api", workflow
        ))
        assertFalse(ClaudeCompanionPolicy.allows(
            enabled.copy(githubRead = true, githubWrite = true),
            "claude.github.api", JSONObject().put("method", "PUT").put("endpoint", "contents/README.md")
        ))
    }

    @Test
    fun genericGithubRestGatewayAllowsOnlyExplicitSafeMutationRoutes() {
        fun validate(method: String, endpoint: String, workflow: Boolean = false) =
            ClaudeGitHubApiPolicy.validate(method, endpoint, JSONObject(), workflow)

        validate("GET", "contents/README.md")
        validate("GET", "actions/runs")
        validate("POST", "issues")
        validate("POST", "issues/42/comments")
        validate("POST", "pulls/42/comments")
        validate("POST", "actions/workflows/build.yml/dispatches", workflow = true)
        validate("POST", "actions/runs/42/rerun", workflow = true)
        validate("POST", "actions/runs/42/cancel", workflow = true)

        listOf(
            "dispatches",
            "issues/42/labels",
            "pulls",
            "pulls/42/merge",
            "pulls/42/reviews",
            "git/refs",
            "releases",
            "actions/runs/42/rerun"
        ).forEach { endpoint ->
            assertThrows(IllegalArgumentException::class.java) {
                validate("POST", endpoint, workflow = false)
            }
        }
        assertThrows(IllegalArgumentException::class.java) { validate("PUT", "contents/README.md") }
        assertThrows(IllegalArgumentException::class.java) { validate("PATCH", "issues/42") }
        assertThrows(IllegalArgumentException::class.java) { validate("DELETE", "issues/42") }
        assertThrows(IllegalArgumentException::class.java) { validate("POST", "actions/workflows/build.yml/dispatches") }
        assertThrows(IllegalArgumentException::class.java) { validate("POST", "contents/../README.md") }
        assertThrows(IllegalArgumentException::class.java) { validate("POST", "issues/%2e%2e/comments") }
    }


}
