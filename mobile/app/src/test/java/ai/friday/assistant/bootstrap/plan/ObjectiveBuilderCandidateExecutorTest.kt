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
    fun independentReviewDoesNotFallBackToUnverifiedCostAnonymousProviderWithoutChatGptConsent() {
        val request = ai.friday.assistant.aiworkforce.table.SeatRequest(
            turnId = "builder-review-test",
            digest = "public candidate diff",
            delta = "Review this exact candidate.",
            roleCard = ai.friday.assistant.aiworkforce.table.SeatRoleCard(
                role = "independent reviewer",
                instruction = "Identify concrete defects."
            ),
            dataClass = ai.friday.assistant.aiworkforce.table.SeatDataClass.PUBLIC,
            externallyShareable = true
        )
        val result = kotlinx.coroutines.runBlocking {
            consultOpenAiOnlyReview(request, chatGptSeat = null)
        }
        assertEquals("not-sent-no-consent", result.transport)
        assertEquals(ai.friday.assistant.aiworkforce.table.SeatPresence.DISABLED, result.presence)
        assertTrue(result.error.orEmpty().contains("explicitly consented"))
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
    fun openCodeTaskEnvelopeRejectsCredentialLikeMaterial() {
        val failure = runCatching {
            ObjectiveBuilderCandidateExecutor.validateOpenCodeTaskEnvelope(
                goal = "Implement the bounded task.",
                instructions = "Authorization: Bearer abcdefghijklmnopqrstuvwxyz123456",
                criteria = "The focused test passes."
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun loadedLocalModelCanSynthesizeForPrivateRepositoryWithoutCloud() {
        assertEquals(
            BuilderSourceSynthesisRoute.LOCAL,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = true,
                cloudResourceAvailable = false,
                repositoryPublic = false
            )
        )
    }

    @Test
    fun privateRepositoryRemainsLocalEvenWhenCloudResourcesExist() {
        assertEquals(
            BuilderSourceSynthesisRoute.LOCAL,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = true,
                cloudResourceAvailable = true,
                repositoryPublic = false
            )
        )
    }

    @Test
    fun verifiedPublicRepositoryAlwaysUsesCloudRegardlessOfLocalModelAvailability() {
        assertEquals(
            BuilderSourceSynthesisRoute.CLOUD,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = true,
                cloudResourceAvailable = true,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun publicRepositoryNeverFallsBackToTheLocalModelWhenCloudIsUnavailable() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = true,
                cloudResourceAvailable = false,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun cloudSynthesisRequiresBothAnEligibleResourceAndPublicRepository() {
        assertEquals(
            BuilderSourceSynthesisRoute.CLOUD,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = false,
                cloudResourceAvailable = true,
                repositoryPublic = true
            )
        )
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = false,
                cloudResourceAvailable = true,
                repositoryPublic = false
            )
        )
    }

    @Test
    fun unverifiedRepositoryVisibilityNeverFallsBackToLocalSourceSynthesis() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = true,
                cloudResourceAvailable = true,
                repositoryPublic = false,
                repositoryVisibilityVerified = false
            )
        )
    }

    @Test
    fun noLocalModelOrVerifiedPublicCloudRouteStaysBlocked() {
        assertEquals(
            BuilderSourceSynthesisRoute.BLOCKED,
            chooseBuilderSourceSynthesisRoute(
                localModelAvailable = false,
                cloudResourceAvailable = false,
                repositoryPublic = true
            )
        )
    }

    @Test
    fun localPromptIncludesAcceptanceCriteriaAndRejectsCredentialLikeSource() {
        val prompt = ObjectiveBuilderCandidateExecutor.buildLocalCandidatePrompt(
            task = task(),
            repositoryContext = "class FridayFeature",
            repairContextText = "Prior failing assertion",
            sourceRevision = "0123456789abcdef",
            maxContextChars = 4_500
        )
        assertTrue(prompt.contains("KEEP ON DEVICE"))
        assertTrue(prompt.contains("regression test"))
        assertTrue(prompt.contains("class FridayFeature"))

        val rejected = runCatching {
            ObjectiveBuilderCandidateExecutor.buildLocalCandidatePrompt(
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
