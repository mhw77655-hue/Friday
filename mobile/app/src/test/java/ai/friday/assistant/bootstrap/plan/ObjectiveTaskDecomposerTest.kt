package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveTaskDecomposerTest {
    @Test
    fun localModelResponseUsesTheBoundedDecompositionValidatorAndCannotSelfApprove() {
        val response = """{
            "work_items": [{
                "id": "inspect-plan",
                "goal": "Inspect the canonical plan and collect exact source evidence.",
                "acceptance_criteria": ["A source-revision-bound evidence note exists."],
                "evidence_needed": ["Repository commit and relevant source paths."],
                "risk": "LOW",
                "reversible": true,
                "requires_owner_approval": false,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val result = ObjectiveTaskDecomposer.parseModelResponse(response, "local-qwen3")
        assertEquals("local-qwen3", result.modelId)
        assertEquals(1, result.items.length())
        assertTrue(result.items.getJSONObject(0).getBoolean("requires_owner_approval"))
    }

    @Test
    fun localModelResponseCannotBypassOwnerApprovalRiskValidation() {
        val response = """{
            "work_items": [{
                "id": "privileged-action",
                "goal": "Perform a privileged action.",
                "acceptance_criteria": ["The action completed."],
                "evidence_needed": ["A verified postcondition."],
                "risk": "HIGH",
                "reversible": true,
                "requires_owner_approval": false,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val failure = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse(response, "local-qwen3")
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun malformedOrMissingLocalModelWorkItemsAreRejected() {
        val malformed = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse("not-json", "local-qwen3")
        }.exceptionOrNull()
        val missingItems = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse("{}", "local-qwen3")
        }.exceptionOrNull()
        assertTrue(malformed is IllegalArgumentException)
        assertTrue(missingItems is IllegalArgumentException)
    }
}
