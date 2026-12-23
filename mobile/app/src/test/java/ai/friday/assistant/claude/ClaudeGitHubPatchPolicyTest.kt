package ai.friday.assistant.claude

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeGitHubPatchPolicyTest {
    @Test
    fun mainAndExistingFeatureBranchesAreValidPatchBases() {
        assertTrue(ClaudeGitHubPatchPolicy.isValidBaseRef("main"))
        assertTrue(ClaudeGitHubPatchPolicy.isValidBaseRef("master"))
        assertTrue(ClaudeGitHubPatchPolicy.isValidBaseRef("feature/work"))
        assertTrue(ClaudeGitHubPatchPolicy.isValidBaseRef("release/2026.12"))
    }

    @Test
    fun traversalAndMalformedBaseRefsAreRejected() {
        listOf("", "../main", "feature/../main", "feature//work", "/main", "main/", "feature\\\\work")
            .forEach { assertFalse("must reject $it", ClaudeGitHubPatchPolicy.isValidBaseRef(it)) }
    }
}
