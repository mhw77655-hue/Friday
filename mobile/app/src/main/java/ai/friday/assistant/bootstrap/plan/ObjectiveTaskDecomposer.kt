package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure schema parser for on-device model-produced Builder decomposition.
 *
 * The parser validates the bounded work-item envelope and forcibly requires
 * owner approval for every source-changing task. A model may suggest risk and
 * reversibility, but it cannot grant itself permission to edit or publish code.
 */
internal object ObjectiveTaskDecomposer {
    data class ResultPacket(
        val modelId: String,
        val items: JSONArray
    )

    fun parseModelResponse(content: String, modelId: String): ResultPacket {
        require(modelId.isNotBlank()) { "The local model identity is required." }
        val trimmed = content.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        require(start >= 0 && end > start) { "The local planner did not return JSON." }
        val root = JSONObject(trimmed.substring(start, end + 1))
        val items = root.optJSONArray("work_items")
            ?: throw IllegalArgumentException("The local planner omitted work_items.")
        ObjectiveTaskDecompositionValidator.validate(items)
        for (index in 0 until items.length()) {
            items.getJSONObject(index).put("requires_owner_approval", ai.friday.assistant.policy.FridayLocalOnlyPolicy.builderRequiresOwnerApproval)
        }
        return ResultPacket(modelId = modelId, items = items)
    }
}
