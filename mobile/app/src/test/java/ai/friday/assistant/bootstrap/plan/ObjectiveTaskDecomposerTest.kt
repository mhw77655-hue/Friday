package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveTaskDecomposerTest {
    @Test
    fun cloudResponseUsesTheBoundedDecompositionValidator() {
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
        val result = ObjectiveTaskDecomposer.parseCloudResponse(response, "omniroute:auto/subscription")
        assertEquals("omniroute:auto/subscription", result.modelId)
        assertEquals(1, result.items.length())
    }

    @Test
    fun cloudResponseCannotBypassOwnerApprovalRiskValidation() {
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
            ObjectiveTaskDecomposer.parseCloudResponse(response, "omniroute:auto/subscription")
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun malformedOrMissingWorkItemsAreRejected() {
        val malformed = runCatching {
            ObjectiveTaskDecomposer.parseCloudResponse("not-json", "omniroute:auto/subscription")
        }.exceptionOrNull()
        val missingItems = runCatching {
            ObjectiveTaskDecomposer.parseCloudResponse("{}", "omniroute:auto/subscription")
        }.exceptionOrNull()
        assertTrue(malformed is IllegalArgumentException)
        assertTrue(missingItems is IllegalArgumentException)
    }
}
