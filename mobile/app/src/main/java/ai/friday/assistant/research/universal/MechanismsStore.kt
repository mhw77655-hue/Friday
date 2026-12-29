package ai.friday.assistant.research.universal

/**
 * Persistence interface for mechanism candidates — the research mechanism ledger.
 * Production uses an app-private durable store; the in-memory implementation is
 * reserved for tests. Candidate IDs are immutable identities, not mutable row keys.
 */
interface MechanismsStore {
    /** Write one candidate. Replaying the same ID/content is idempotent. */
    fun write(candidate: MechanismCandidate): Boolean

    /**
     * Persist a batch. Implementations should make this one transaction/snapshot
     * where possible; the default preserves compatibility for simple stores.
     */
    fun writeAll(candidates: List<MechanismCandidate>): Int =
        candidates.count { write(it) }

    /** Read all candidates currently in the store. */
    fun readAll(): List<MechanismCandidate>

    /** Read a single candidate by id, or null if not found. */
    fun readById(id: String): MechanismCandidate?

    /** Read candidates matching a predicate. */
    fun readWhere(predicate: (MechanismCandidate) -> Boolean): List<MechanismCandidate>

    /** Number of candidates in the store. */
    fun count(): Int
}
