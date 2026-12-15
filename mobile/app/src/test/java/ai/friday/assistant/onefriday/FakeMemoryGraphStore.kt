package ai.friday.assistant.onefriday

import ai.friday.assistant.memory.MemoryGraphStore
import ai.friday.assistant.memory.MemoryNode

/**
 * Minimal in-memory graph used only by the JVM composition tests. The phone
 * always uses AndroidMemoryGraphStore; this class is never in app main sources.
 */
internal class FakeMemoryGraphStore(private val nowMs: () -> Long = { System.currentTimeMillis() }) : MemoryGraphStore {
    private val rows = mutableListOf<MemoryNode>()
    private var nextId = 0L

    @Synchronized
    override fun addFact(subject: String, predicate: String, `object`: String, source: String): String {
        val now = nowMs()
        rows.indices.forEach { index ->
            val old = rows[index]
            if (old.subject == subject && old.predicate == predicate && old.validUntil == null) {
                rows[index] = old.copy(validUntil = now)
            }
        }
        val id = "jvm-fake-${++nextId}"
        rows += MemoryNode(
            id = id,
            subject = subject,
            predicate = predicate,
            `object` = `object`,
            source = source,
            validFrom = now
        )
        return id
    }

    @Synchronized
    override fun query(subject: String?, predicate: String?, asOfTime: Long): List<MemoryNode> =
        rows.filter { node ->
            (subject == null || node.subject == subject) &&
                (predicate == null || node.predicate == predicate) &&
                node.validFrom <= asOfTime &&
                (node.validUntil == null || node.validUntil > asOfTime)
        }

    @Synchronized
    override fun getHistory(subject: String, predicate: String): List<MemoryNode> =
        rows.filter { it.subject == subject && it.predicate == predicate }.sortedBy { it.validFrom }

    @Synchronized
    override fun updateEmbedding(id: String, modelId: String, embedding: FloatArray): Boolean {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return false
        rows[index] = rows[index].copy(
            embedding = embedding.copyOf(),
            embeddingModelId = modelId
        )
        return true
    }

    @Synchronized
    override fun nodeCount(): Long = rows.size.toLong()

    @Synchronized
    override fun allNodes(): List<MemoryNode> = rows.toList()

    /** Mirror production full-history redaction, not just live-query expiry. */
    @Synchronized
    override fun removeContaining(text: String): Int {
        val needle = text.trim()
        if (needle.isEmpty()) return 0
        val now = nowMs()
        var redacted = 0
        rows.indices.forEach { index ->
            val node = rows[index]
            val matches = listOf(node.subject, node.predicate, node.`object`, node.source)
                .any { it.contains(needle, ignoreCase = true) }
            if (matches) {
                rows[index] = node.copy(
                    subject = "[redacted]",
                    predicate = "[redacted]",
                    `object` = "[redacted]",
                    source = "[redacted]",
                    embedding = null,
                    embeddingModelId = null,
                    validUntil = node.validUntil ?: now
                )
                redacted++
            }
        }
        return redacted
    }

    @Synchronized
    override fun close() {
        rows.clear()
    }
}
