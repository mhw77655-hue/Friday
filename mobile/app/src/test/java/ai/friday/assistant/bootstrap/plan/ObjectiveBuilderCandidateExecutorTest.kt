package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveBuilderCandidateExecutorTest {
    private fun task() = JSONObject()
        .put("task_id", "objective-a-phase-0-assess-12345678-inspect-source")
        .put("goal", "Inspect the current implementation and add a bounded regression test.")
        .put("acceptance_criteria", JSONArray().put("The regression test fails before the fix and passes after it."))
        .put("evidence_needed", JSONArray().put("Android unit test output tied to the candidate commit."))
        .put("risk", "LOW")
        .put("reversible", true)
        .put("requires_owner_approval", false)

    @Test
    fun builderNoLongerRequiresTheChatGPTBackgroundConsentSeat() {
        assertEquals(
            BuilderSourceSynthesisRoute.CLOUD,
            chooseBuilderSourceSynthesisRoute(
                cloudResourceAvailable = true,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun candidateAcceptanceCriteriaIncludesExplicitAcceptanceAndEvidence() {
        val criteria = ObjectiveBuilderCandidateExecutor.candidateAcceptanceCriteria(task())
        assertEquals(
            listOf(
                "The regression test fails before the fix and passes after it.",
                "Evidence: Android unit test output tied to the candidate commit."
            ),
            criteria
        )
    }

    @Test
    fun candidateAcceptanceCriteriaRejectsAnEmptyEnvelopeAndCapsItsSize() {
        val empty = task().put("acceptance_criteria", JSONArray()).put("evidence_needed", JSONArray())
        val failure = runCatching {
            ObjectiveBuilderCandidateExecutor.candidateAcceptanceCriteria(empty)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)

        val oversized = task()
            .put("acceptance_criteria", JSONArray().apply { repeat(10) { put("criterion-$it") } })
            .put("evidence_needed", JSONArray().apply { repeat(10) { put("evidence-$it") } })
        assertEquals(12, ObjectiveBuilderCandidateExecutor.candidateAcceptanceCriteria(oversized).size)
    }

    @Test
    fun cloudTaskEnvelopeRejectsCredentialLikeMaterial() {
        val failure = runCatching {
            ObjectiveBuilderCandidateExecutor.validateCloudTaskEnvelope(
                goal = "Implement the bounded task.",
                instructions = "Authorization: Bearer abcdefghijklmnopqrstuvwxyz123456",
                criteria = "The focused test passes."
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun verifiedPublicRepositoryUsesOmniRouteWhenSubscriptionResourceIsAvailable() {
        assertEquals(
            BuilderSourceSynthesisRoute.CLOUD,
            chooseBuilderSourceSynthesisRoute(
                cloudResourceAvailable = true,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun missingOmniRouteResourceBlocksPublicBuilderWithoutLocalModelFallback() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                cloudResourceAvailable = false,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun privateRepositoryNeverFallsBackToLocalModelsOrSharesSourceWithoutAuthorization() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                cloudResourceAvailable = true,
                repositoryPublic = false
            )
        )
    }

    @Test
    fun unverifiedRepositoryVisibilityBlocksCloudSynthesis() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                cloudResourceAvailable = true,
                repositoryPublic = false,
                repositoryVisibilityVerified = false
            )
        )
    }

    @Test
    fun cloudPromptIncludesAcceptanceCriteriaAndRejectsCredentialLikeSource() {
        val prompt = ObjectiveBuilderCandidateExecutor.buildCloudCandidatePrompt(
            task = task(),
            repositoryContext = "class FridayFeature",
            repairContextText = "Prior failing assertion",
            sourceRevision = "0123456789abcdef",
            maxContextChars = 4_500
        )
        assertTrue(prompt.contains("PUBLIC REPOSITORY SOURCE"))
        assertTrue(prompt.contains("regression test"))
        assertTrue(prompt.contains("class FridayFeature"))

        val rejected = runCatching {
            ObjectiveBuilderCandidateExecutor.buildCloudCandidatePrompt(
                task = task(),
                repositoryContext = "Authorization: Bearer abcdefghijklmnopqrstuvwxyz123456",
                repairContextText = "",
                sourceRevision = "0123456789abcdef",
                maxContextChars = 4_500
            )
        }.exceptionOrNull()
        assertTrue(rejected is IllegalArgumentException)
    }
}
