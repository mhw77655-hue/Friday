package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ObjectiveTaskDecompositionValidatorTest {
    private fun item(
        id: String,
        risk: String = "LOW",
        reversible: Boolean = true,
        approval: Boolean = false,
        dependencies: List<String> = emptyList(),
        dependencyState: String = "UNRESOLVED",
        operation: String = "EDIT_BRANCH",
        resourceOrigin: String = "NOT_APPLICABLE"
    ) = JSONObject()
        .put("id", id)
        .put("goal", "Collect and verify bounded evidence for $id.")
        .put("acceptance_criteria", JSONArray().put("A verifiable evidence record exists."))
        .put("evidence_needed", JSONArray().put("Source and timestamp are recorded."))
        .put("risk", risk)
        .put("reversible", reversible)
        .put("operation", operation)
        .put("resource_origin", resourceOrigin)
        .put("requires_owner_approval", approval)
        .put("dependencies", JSONArray(dependencies))
        .put("dependency_state", dependencyState)

    @Test fun `accepts bounded low-risk tasks with unresolved dependencies`() {
        ObjectiveTaskDecompositionValidator.validate(
            JSONArray().put(item("phase-zero-audit"))
        )
    }

    @Test fun `accepts reversible high-risk branch work independent of risk label`() {
        ObjectiveTaskDecompositionValidator.validate(
            JSONArray().put(item("security-hardening", risk = "HIGH", reversible = true, approval = false))
        )
        assertEquals(
            false,
            ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("EDIT_BRANCH", "NOT_APPLICABLE", true)
        )
    }

    @Test fun `irreversible branch work requires owner approval`() {
        assertEquals(
            true,
            ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval("EDIT_BRANCH", "NOT_APPLICABLE", false)
        )
    }

    @Test fun `rejects deletion without resource provenance`() {
        assertThrows(IllegalArgumentException::class.java) {
            ObjectiveTaskDecompositionValidator.validate(
                JSONArray().put(item("delete-resource", operation = "DELETE_RESOURCE"))
            )
        }
    }

    @Test fun `rejects dependencies that point outside the generated batch`() {
        assertThrows(IllegalArgumentException::class.java) {
            ObjectiveTaskDecompositionValidator.validate(
                JSONArray().put(item("task-alpha", dependencies = listOf("missing-task"), dependencyState = "EXPLICIT"))
            )
        }
    }

    @Test fun `rejects cyclic dependencies`() {
        val a = item("task-alpha", dependencies = listOf("task-bravo"), dependencyState = "EXPLICIT")
        val b = item("task-bravo", dependencies = listOf("task-alpha"), dependencyState = "EXPLICIT")
        assertThrows(IllegalArgumentException::class.java) {
            ObjectiveTaskDecompositionValidator.validate(JSONArray().put(a).put(b))
        }
    }

    @Test fun `does not allow the model to claim no dependencies without explicit evidence`() {
        assertThrows(IllegalArgumentException::class.java) {
            ObjectiveTaskDecompositionValidator.validate(
                JSONArray().put(item("task-alpha", dependencyState = "EXPLICIT"))
            )
        }
    }
}
