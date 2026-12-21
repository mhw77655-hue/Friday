package ai.friday.assistant.claude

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
}
