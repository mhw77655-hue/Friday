package ai.friday.assistant.memory

/**
 * Bi-temporal knowledge graph for Galaxy Memory.
 *
 * Each node represents an entity or fact; each edge represents a relationship.
 * Every node and edge carries a real validity window ([validFrom]/[validUntil]):
 * - [validFrom] is set at creation (typically "now")
 * - [validUntil] is null (open-ended) until the fact is superseded
 * - When new information contradicts an existing fact (same subject+predicate),
 *   the old node is marked superseded ([validUntil] set) rather than deleted
 *   or overwritten — matching the project-wide principle that entities are
 *   never hard-deleted, only decayed/superseded.
 *
 * This is the interface. The PRODUCTION implementation is
 * [AndroidMemoryGraphStore] (android.database.sqlite.SQLiteDatabase — Android's
 * native SQLite, no JDBC, no glibc-native binaries); the JVM unit tests exercise
 * the same contract via a pure-Kotlin, zero-JDBC reference store
 * (FakeMemoryGraphStore in src/test).
 */
interface MemoryGraphStore {
    /**
     * Add a fact to the graph. If a currently-valid node with the same
     * [subject] and [predicate] already exists, it is superseded (its
     * validUntil is set to now AND its [MemoryNode.supersededBy] is pointed at
     * the new node) before the new node is inserted.
     *
     * CORRECTION-CHAIN: returns the id of the node that was inserted, so the
     * caller can attribute stored signals ([recordSignals]) and accessibility
     * ([setAccessibility]) to exactly that node. Callers that ignore the result
     * keep the pre-story behavior byte-for-byte.
     */
    fun addFact(subject: String, predicate: String, `object`: String, source: String = ""): String

    /**
     * Query currently-valid facts matching [subject] (if non-null) and/or
     * [predicate] (if non-null). Returns only facts valid at [asOfTime]
     * (default: now).
     */
    fun query(
        subject: String? = null,
        predicate: String? = null,
        asOfTime: Long = System.currentTimeMillis()
    ): List<MemoryNode>

    /**
     * Return the full supersession chain for facts matching [subject] and
     * [predicate], ordered by validFrom ascending (oldest first).
     * Includes both currently-valid and superseded entries.
     */
    fun getHistory(subject: String, predicate: String): List<MemoryNode>

    /** Count all rows in the nodes table (for row-count-never-decreases assertions). */
    fun nodeCount(): Long

    /** Return every row, including superseded history, for privacy audits and tests. */
    fun allNodes(): List<MemoryNode> = query()

    /**
     * FORGET-PROPAGATION: redact every row whose textual fields carry [text]
     * (case-insensitive), including already-superseded history. Matching rows
     * retain IDs and temporal metadata but all free-text fields are replaced
     * with a fixed redaction marker. Current rows are also expired.
     */
    fun removeContaining(text: String): Int = 0

    /**
     * CORRECTION-CHAIN: persist the six SPLIT signals of [profile] as their own
     * fields on the stored node [id] (never as a combined score). The default
     * no-op returns false so stores that do not model signals keep compiling and
     * behave unchanged; stores that DO model them return true once written.
     */
    fun recordSignals(id: String, profile: SignalProfile): Boolean = false

    /**
     * CORRECTION-CHAIN: persist ONLY the accessibility axis of node [id].
     *
     * Deliberately a separate seam from [recordSignals]: consolidation and
     * repeated recall may raise how easily a memory is reached
     * ([MemoryAccessibility]) and must never reach a stored signal — in
     * particular never [MemoryNode.uncertainty]. Default no-op returns false.
     */
    fun setAccessibility(id: String, accessibility: Float): Boolean = false

    /** Persist a model-identified neural vector without changing any memory signal. */
    fun updateEmbedding(id: String, modelId: String, embedding: FloatArray): Boolean = false

    /** Close/release resources. */
    fun close()
}

/**
 * A single node in the memory graph — an entity or fact with a validity window
 * and importance-scorer fields.
 *
 * [salience], [accessCount], and [embedding] are used by
 * [MemoryImportanceScorer] and have sensible defaults so graph-only code
 * doesn't need to set them explicitly.
 *
 * The six *signal* fields ([relevance], [importance], [uncertainty],
 * [novelty], [consent], [cost]) are the SIGNAL-SPLIT record: each is stored as
 * its OWN field and is never pre-collapsed into a single score. They default
 * to null so legacy constructions stay byte-identical; they are filled by
 * [ai.friday.assistant.memory.SignalSplitScorer] via `withSignals` and must not be
 * blended by any consumer (a combined score is a later, baseline-gated story).
 *
 * CORRECTION-CHAIN adds two non-signal fields: [supersededBy] (the forward link
 * from a superseded assertion to the one that replaced it) and [accessibility]
 * (the axis consolidation is allowed to move — see [MemoryAccessibility]).
 */
data class MemoryNode(
    val id: String,
    val subject: String,
    val predicate: String,
    val `object`: String,
    val source: String,
    val validFrom: Long,
    val validUntil: Long? = null,
    /**
     * CORRECTION-CHAIN: id of the node that superseded this one, set in the SAME
     * bi-temporal operation that closes [validUntil]. A correction therefore
     * never overwrites the old assertion: the old node stays in
     * [MemoryGraphStore.getHistory] marked superseded, and this pointer is the
     * forward link a reader follows to reach the assertion that is current.
     * Null on a node nothing has superseded yet.
     */
    val supersededBy: String? = null,
    /** How emotionally/practically significant this memory is [0,1]. */
    val salience: Float = 0.5f,
    /** How many times this memory has been accessed/reinforced. */
    val accessCount: Int = 0,
    /**
     * CORRECTION-CHAIN: the ACCESSIBILITY axis [0,1] — how reachable this
     * memory currently is after consolidation/recall passes
     * ([MemoryAccessibility]). It is NOT one of the six split signals and NOT a
     * combined score: passes may raise it, nothing else may.
     */
    val accessibility: Float? = null,
    /** Pre-computed embedding of the object text for semantic relevance scoring. */
    val embedding: FloatArray? = null,
    /** Exact model identity that produced [embedding]; mismatched vectors are never reused. */
    val embeddingModelId: String? = null,
    /** Signal: semantic match to the current conversation context [0,1]. */
    val relevance: Float? = null,
    /** Signal: inherent worth of this fact to the user, independent of surprise [0,1]. */
    val importance: Float? = null,
    /** Signal: how uncertain/hedged the stated fact is [0,1]. */
    val uncertainty: Float? = null,
    /** Signal: how new/surprising the fact is; decays with repetition [0,1]. */
    val novelty: Float? = null,
    /** Signal: whether the user explicitly stated/directed this vs. it being inferred [0,1]. */
    val consent: Float? = null,
    /** Signal: cost-to-retrieve/execute (no consumer computes it yet; 0 default) [0,1]. */
    val cost: Float? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemoryNode) return false
        return id == other.id
    }
    override fun hashCode(): Int = id.hashCode()
}
