package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure schema parser for on-device model-produced Builder decomposition.
 *
 * The parser validates the bounded work-item envelope and derives authority
 * from deterministic operation/provenance policy. Model-supplied approval
 * flags are ignored: reversible branch work may proceed, while protected
 * operations remain held for owner approval.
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
            val item = items.getJSONObject(index)
            item.put(
                "requires_owner_approval",
                ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval(
                    operation = item.getString("operation"),
                    resourceOrigin = item.getString("resource_origin"),
                    reversible = item.getBoolean("reversible")
                )
            )
        }
        return ResultPacket(modelId = modelId, items = items)
    }
}
