package ai.friday.assistant.remotecontrol

import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * Converts Android uiautomator hierarchy XML into bounded, redacted policy observations.
 * This parser performs no device I/O; a pinned transport adapter must supply the XML.
 */
internal object RemoteUiHierarchyParser {
    const val MAX_XML_CHARS = 1_000_000
    private const val MAX_ATTRIBUTE_CHARS = 2_048
    private val boundsPattern = Regex("""\[(\d+),(\d+)\]\[(\d+),(\d+)\]""")

    fun parse(
        xml: String,
        observationId: String,
        capturedAtElapsedMs: Long,
        displayWidth: Int,
        displayHeight: Int
    ): RemoteTabletPerceptionPolicy.Observation {
        require(xml.isNotBlank() && xml.length <= MAX_XML_CHARS) { "remote_ui_xml_size_invalid" }
        require(observationId.isNotBlank() && observationId.length <= 128) { "remote_observation_id_invalid" }
        require(displayWidth in 1..20_000 && displayHeight in 1..20_000) {
            "remote_observation_dimensions_invalid"
        }

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setXIncludeAware(false)
            isExpandEntityReferences = false
        }
        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val rawNodes = document.getElementsByTagName("node")
        require(rawNodes.length <= RemoteTabletPerceptionPolicy.MAX_NODES) { "remote_ui_tree_too_large" }

        val nodes = buildList {
            for (index in 0 until rawNodes.length) {
                val element = rawNodes.item(index) as? org.w3c.dom.Element ?: continue
                val boundsText = element.getAttribute("bounds").take(MAX_ATTRIBUTE_CHARS)
                val match = boundsPattern.matchEntire(boundsText) ?: continue
                val left = match.groupValues[1].toIntOrNull() ?: continue
                val top = match.groupValues[2].toIntOrNull() ?: continue
                val right = match.groupValues[3].toIntOrNull() ?: continue
                val bottom = match.groupValues[4].toIntOrNull() ?: continue
                if (left < 0 || top < 0 || right <= left || bottom <= top ||
                    right > displayWidth || bottom > displayHeight
                ) continue

                val password = element.getAttribute("password").equals("true", ignoreCase = true)
                val node = RemoteTabletPerceptionPolicy.Node(
                    resourceId = element.getAttribute("resource-id").take(MAX_ATTRIBUTE_CHARS).ifBlank { null },
                    text = element.getAttribute("text").take(MAX_ATTRIBUTE_CHARS).ifBlank { null },
                    contentDescription = element.getAttribute("content-desc")
                        .take(MAX_ATTRIBUTE_CHARS).ifBlank { null },
                    className = element.getAttribute("class").take(MAX_ATTRIBUTE_CHARS).ifBlank { null },
                    bounds = RemoteTabletPerceptionPolicy.Bounds(left, top, right, bottom),
                    clickable = element.getAttribute("clickable").equals("true", ignoreCase = true),
                    editable = element.getAttribute("focusable").equals("true", ignoreCase = true) &&
                        element.getAttribute("class").contains("EditText", ignoreCase = true),
                    password = password,
                    enabled = element.getAttribute("enabled").equals("true", ignoreCase = true)
                )
                add(RemoteTabletPerceptionPolicy.redact(node))
            }
        }
        require(nodes.size <= RemoteTabletPerceptionPolicy.MAX_NODES) { "remote_ui_tree_too_large" }
        return RemoteTabletPerceptionPolicy.Observation(
            id = observationId,
            capturedAtElapsedMs = capturedAtElapsedMs,
            displayWidth = displayWidth,
            displayHeight = displayHeight,
            nodes = nodes
        ).also { RemoteTabletPerceptionPolicy.validateObservation(it, capturedAtElapsedMs) }
    }

}

/**
 * Produces a compact, deterministic, token-conscious view of actionable controls.
 * Static prose is omitted unless it labels an actionable node through its own text/description.
 */
internal object RemoteUiCompactView {
    data class Row(
        val index: Int,
        val label: String,
        val className: String,
        val resourceId: String?,
        val bounds: String,
        val clickable: Boolean,
        val editable: Boolean
    )

    fun actionableRows(observation: RemoteTabletPerceptionPolicy.Observation): List<Row> =
        observation.nodes.mapIndexedNotNull { index, node ->
            if (!node.enabled || node.password || (!node.clickable && !node.editable)) return@mapIndexedNotNull null
            val label = (node.contentDescription ?: node.text ?: node.resourceId ?: "").trim()
            if (label.isBlank()) return@mapIndexedNotNull null
            Row(
                index = index + 1,
                label = label.take(120),
                className = node.className?.substringAfterLast('.')?.take(48) ?: "View",
                resourceId = node.resourceId?.take(120),
                bounds = "${node.bounds.left},${node.bounds.top},${node.bounds.right},${node.bounds.bottom}",
                clickable = node.clickable,
                editable = node.editable
            )
        }

    fun render(observation: RemoteTabletPerceptionPolicy.Observation, maxChars: Int = 8_000): String {
        require(maxChars in 128..32_000)
        val rows = actionableRows(observation)
        val header = "OBS ${observation.id.take(64)} ${observation.displayWidth}x${observation.displayHeight} ACTIONABLE ${rows.size}\n"
        if (header.length >= maxChars) return header.take(maxChars)
        return buildString {
            append(header)
            rows.forEach { row ->
                val line = buildString {
                    append(row.index).append('|').append(row.className).append('|')
                        .append(row.label.replace('|', '/').replace('\n', ' ')).append('|')
                        .append(row.resourceId ?: "-").append('|').append(row.bounds).append('|')
                        .append(if (row.clickable) 'C' else '-')
                        .append(if (row.editable) 'E' else '-')
                }.plus('\n')
                if (this.length + line.length > maxChars) {
                    val remaining = (maxChars - this.length).coerceAtLeast(0)
                    append("TRUNCATED\\n".take(remaining))
                    return@buildString
                }
                append(line)
            }
        }
    }
}

/** Returns only changed semantic rows; callers must still refresh after every mutation. */
internal class RemoteUiDeltaCache {
    private var previous: Map<String, String> = emptyMap()
    private var previousDisplaySize: Pair<Int, Int>? = null

    data class Delta(val observationId: String, val changed: List<String>, val removed: List<String>, val unchanged: Boolean)

    @Synchronized
    fun update(observation: RemoteTabletPerceptionPolicy.Observation): Delta {
        val displaySize = observation.displayWidth to observation.displayHeight
        val dimensionsChanged = previousDisplaySize != displaySize
        if (dimensionsChanged) previous = emptyMap()
        val occurrences = mutableMapOf<String, Int>()
        val current = buildMap {
            RemoteUiCompactView.actionableRows(observation).forEach { row ->
                val baseIdentity = row.resourceId?.takeIf { it.isNotBlank() }
                    ?: "${row.className}:${row.label}:${row.bounds}"
                val occurrence = occurrences.getOrDefault(baseIdentity, 0)
                occurrences[baseIdentity] = occurrence + 1
                val identity = "$baseIdentity#$occurrence"
                put(identity, "${row.className}|${row.label}|${row.bounds}|${row.clickable}|${row.editable}")
            }
        }
        val changed = current.filter { (key, value) -> previous[key] != value }
            .map { (key, value) -> "$key=$value" }
        val removed = previous.keys - current.keys
        val delta = Delta(
            observation.id,
            changed,
            removed.toList(),
            unchanged = !dimensionsChanged && changed.isEmpty() && removed.isEmpty()
        )
        previous = current
        previousDisplaySize = displaySize
        return delta
    }

    @Synchronized
    fun invalidate() {
        previous = emptyMap()
        previousDisplaySize = null
    }
}
