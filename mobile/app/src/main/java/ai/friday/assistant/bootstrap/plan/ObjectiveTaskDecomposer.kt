package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure schema parser for cloud-produced Builder decomposition.
 *
 * This class does not load, select or invoke any on-device model. Production
 * decomposition is supplied by the Builder's configured OmniRoute route;
 * this parser only validates the returned work-item envelope.
 */
internal object ObjectiveTaskDecomposer {
    data class ResultPacket(
        val modelId: String,
        val items: JSONArray
    )

    fun parseCloudResponse(content: String, modelId: String): ResultPacket {
        val trimmed = content.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        require(start >= 0 && end > start) { "The planner did not return JSON." }
        val root = JSONObject(trimmed.substring(start, end + 1))
        val items = root.optJSONArray("work_items")
            ?: throw IllegalArgumentException("The planner omitted work_items.")
        ObjectiveTaskDecompositionValidator.validate(items)
        return ResultPacket(modelId = modelId, items = items)
    }
}
