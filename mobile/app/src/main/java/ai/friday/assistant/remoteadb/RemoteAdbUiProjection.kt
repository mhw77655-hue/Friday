package ai.friday.assistant.remoteadb

/**
 * Token-conscious projection of a full ADB observation.
 *
 * The transport keeps the full bounded hierarchy locally for policy checks. Remote-control clients receive
 * only actionable/scrollable controls, with compact geometry and one combined safe label.
 */
internal object RemoteAdbUiProjection {
    const val MAX_CONTROLS = 80
    const val MAX_LABEL_CHARS = 96

    data class Control(
        val index: Int,
        val label: String?,
        val resourceId: String?,
        val className: String,
        val bounds: List<Int>,
        val clickable: Boolean,
        val editable: Boolean,
        val scrollable: Boolean,
        val enabled: Boolean,
        val focused: Boolean
    )

    data class Result(
        val controls: List<Control>,
        val sourceNodeCount: Int,
        val omittedControlCount: Int,
        val mode: String = "actionable_compact"
    )

    fun project(snapshot: RemoteAdbUiSnapshot): Result {
        val actionable = snapshot.nodes.asSequence()
            .filter { !it.password && (it.clickable || it.editable || it.scrollable) }
            .map { node ->
                // Accessibility services often serialize an absent contentDescription as
                // an empty string. Skip blank candidates so visible text/resource IDs survive.
                val label = sequenceOf(node.contentDescription, node.text, node.resourceId)
                    .mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
                    .firstOrNull()
                    ?.take(MAX_LABEL_CHARS)
                Control(
                    index = node.index,
                    label = label,
                    resourceId = node.resourceId?.take(128),
                    className = node.className.substringAfterLast('.').take(48),
                    bounds = listOf(node.left, node.top, node.right, node.bottom),
                    clickable = node.clickable,
                    editable = node.editable,
                    scrollable = node.scrollable,
                    enabled = node.enabled,
                    focused = node.focused
                )
            }.toList()
        return Result(
            controls = actionable.take(MAX_CONTROLS),
            sourceNodeCount = snapshot.nodes.size,
            omittedControlCount = (actionable.size - MAX_CONTROLS).coerceAtLeast(0)
        )
    }
}
