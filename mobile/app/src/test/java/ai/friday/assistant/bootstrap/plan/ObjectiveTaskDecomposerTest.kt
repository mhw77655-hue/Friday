package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveTaskDecomposerTest {
    @Test
    fun reversibleBranchWorkDoesNotRequireOwnerApproval() {
        val response = """{
            "work_items": [{
                "id": "inspect-plan",
                "goal": "Inspect the canonical plan and collect exact source evidence.",
                "acceptance_criteria": ["A source-revision-bound evidence note exists."],
                "evidence_needed": ["Repository commit and relevant source paths."],
                "risk": "LOW",
                "reversible": true,
                "operation": "EDIT_BRANCH",
                "resource_origin": "NOT_APPLICABLE",
                "requires_owner_approval": true,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val result = ObjectiveTaskDecomposer.parseModelResponse(response, "local-qwen3")
        assertEquals("local-qwen3", result.modelId)
        assertEquals(1, result.items.length())
        assertEquals(false, result.items.getJSONObject(0).getBoolean("requires_owner_approval"))
    }

    @Test
    fun reversibleHighRiskBranchWorkDoesNotRequireOwnerApproval() {
        val response = """{
            "work_items": [{
                "id": "security-hardening",
                "goal": "Implement a reversible security hardening change on a feature branch.",
                "acceptance_criteria": ["The security change is covered by regression tests."],
                "evidence_needed": ["Focused and broader test results are recorded."],
                "risk": "HIGH",
                "reversible": true,
                "operation": "EDIT_BRANCH",
                "resource_origin": "NOT_APPLICABLE",
                "requires_owner_approval": true,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val result = ObjectiveTaskDecomposer.parseModelResponse(response, "local-qwen3")
        assertEquals(false, result.items.getJSONObject(0).getBoolean("requires_owner_approval"))
    }

    @Test
    fun protectedOperationsRequireApprovalEvenWhenTheModelClaimsTheyDoNot() {
        val response = """{
            "work_items": [{
                "id": "merge-main",
                "goal": "Merge the verified pull request into main.",
                "acceptance_criteria": ["The protected main branch contains the verified change."],
                "evidence_needed": ["All required checks passed and merge commit is recorded."],
                "risk": "LOW",
                "reversible": true,
                "operation": "MERGE_MAIN",
                "resource_origin": "NOT_APPLICABLE",
                "requires_owner_approval": false,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val result = ObjectiveTaskDecomposer.parseModelResponse(response, "local-qwen3")
        assertEquals(true, result.items.getJSONObject(0).getBoolean("requires_owner_approval"))
    }

    @Test
    fun deletingFridayCreatedArtifactsCanProceedButOwnerCreatedResourcesNeedApproval() {
        fun packet(origin: String) = """{
            "work_items": [{
                "id": "delete-artifact",
                "goal": "Delete the verified generated artifact.",
                "acceptance_criteria": ["Only the named generated artifact is deleted."],
                "evidence_needed": ["The artifact provenance and deletion result are recorded."],
                "risk": "LOW",
                "reversible": true,
                "operation": "DELETE_RESOURCE",
                "resource_origin": "$origin",
                "requires_owner_approval": true,
                "dependencies": [],
                "dependency_state": "UNRESOLVED"
            }]
        }"""
        val fridayCreated = ObjectiveTaskDecomposer.parseModelResponse(packet("FRIDAY_CREATED"), "local-qwen3")
        val ownerCreated = ObjectiveTaskDecomposer.parseModelResponse(packet("OWNER_CREATED"), "local-qwen3")
        assertEquals(false, fridayCreated.items.getJSONObject(0).getBoolean("requires_owner_approval"))
        assertEquals(true, ownerCreated.items.getJSONObject(0).getBoolean("requires_owner_approval"))
    }

    @Test
    fun malformedOrMissingLocalModelWorkItemsAreRejected() {
        val malformed = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse("not-json", "local-qwen3")
        }.exceptionOrNull()
        val missingItems = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse("{}", "local-qwen3")
        }.exceptionOrNull()
        val missingOperation = runCatching {
            ObjectiveTaskDecomposer.parseModelResponse("""{"work_items":[{"id":"x"}]}""", "local-qwen3")
        }.exceptionOrNull()
        assertTrue(malformed is IllegalArgumentException)
        assertTrue(missingItems is IllegalArgumentException)
        assertTrue(missingOperation is IllegalArgumentException)
    }
}
