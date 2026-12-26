package ai.friday.assistant.remotecontrol

/**
 * Deterministic perception/action-selection rules adapted from mature Android
 * accessibility automation patterns. This is transport-independent and does
 * not claim to read a device until a trusted transport supplies an observation.
 */
internal object RemoteTabletPerceptionPolicy {
    const val MAX_NODES = 4_000
    const val MAX_NODE_TEXT = 2_048
    const val MAX_OBSERVATION_AGE_MS = 5_000L

    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        init {
            require(left >= 0 && top >= 0 && right > left && bottom > top)
        }
        val centerX: Int get() = left + (right - left) / 2
        val centerY: Int get() = top + (bottom - top) / 2
    }

    data class Node(
        val resourceId: String?,
        val text: String?,
        val contentDescription: String?,
        val className: String?,
        val bounds: Bounds,
        val clickable: Boolean,
        val editable: Boolean,
        val password: Boolean,
        val enabled: Boolean
    )

    data class Observation(
        val id: String,
        val capturedAtElapsedMs: Long,
        val displayWidth: Int,
        val displayHeight: Int,
        val nodes: List<Node>
    )

    data class Selector(
        val resourceId: String? = null,
        val exactText: String? = null,
        val exactDescription: String? = null,
        val requiredClassName: String? = null,
        val requireClickable: Boolean = true,
        val requireEditable: Boolean = false
    )

    data class Target(val observationId: String, val x: Int, val y: Int)

    fun validateObservation(observation: Observation, nowElapsedMs: Long) {
        require(observation.id.isNotBlank() && observation.id.length <= 128) { "remote_observation_id_invalid" }
        require(observation.displayWidth in 1..20_000 && observation.displayHeight in 1..20_000) {
            "remote_observation_dimensions_invalid"
        }
        require(observation.nodes.size <= MAX_NODES) { "remote_ui_tree_too_large" }
        require(nowElapsedMs >= observation.capturedAtElapsedMs &&
            nowElapsedMs - observation.capturedAtElapsedMs <= MAX_OBSERVATION_AGE_MS) {
            "remote_observation_stale"
        }
        observation.nodes.forEach {
            require((it.text?.length ?: 0) <= MAX_NODE_TEXT &&
                (it.contentDescription?.length ?: 0) <= MAX_NODE_TEXT &&
                (it.resourceId?.length ?: 0) <= MAX_NODE_TEXT) { "remote_ui_node_field_too_large" }
            require(it.bounds.right <= observation.displayWidth &&
                it.bounds.bottom <= observation.displayHeight) { "remote_ui_node_out_of_bounds" }
        }
    }

    /**
     * Only selects a unique, enabled, non-password node. Ambiguity fails closed;
     * callers must never choose the first fuzzy match or reuse an old coordinate.
     */
    fun resolveUniqueTarget(
        observation: Observation,
        selector: Selector,
        nowElapsedMs: Long
    ): Target {
        validateObservation(observation, nowElapsedMs)
        require(listOf(selector.resourceId, selector.exactText, selector.exactDescription).count { !it.isNullOrBlank() } == 1) {
            "remote_selector_requires_one_exact_identity"
        }
        val matches = observation.nodes.filter { node ->
            node.enabled && !node.password &&
                (selector.resourceId == null || node.resourceId == selector.resourceId) &&
                (selector.exactText == null || node.text == selector.exactText) &&
                (selector.exactDescription == null || node.contentDescription == selector.exactDescription) &&
                (selector.requiredClassName == null || node.className == selector.requiredClassName) &&
                (!selector.requireClickable || node.clickable) &&
                (!selector.requireEditable || node.editable)
        }
        require(matches.size == 1) {
            if (matches.isEmpty()) "remote_target_not_found" else "remote_target_ambiguous"
        }
        val bounds = matches.single().bounds
        return Target(observation.id, bounds.centerX, bounds.centerY)
    }

    /** Coordinates are accepted only when they refer to the same fresh display observation. */
    fun requireFreshCoordinateTarget(
        target: Target,
        current: Observation,
        nowElapsedMs: Long
    ) {
        validateObservation(current, nowElapsedMs)
        require(target.observationId == current.id) { "remote_coordinate_observation_mismatch" }
        require(target.x in 0 until current.displayWidth && target.y in 0 until current.displayHeight) {
            "remote_coordinate_out_of_bounds"
        }
    }

    /** Redact sensitive nodes before any hierarchy leaves Friday's device broker. */
    fun redact(node: Node): Node = if (node.password) node.copy(text = null, contentDescription = null)
        else node
}
