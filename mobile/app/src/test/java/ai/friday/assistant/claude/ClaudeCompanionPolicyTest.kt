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
