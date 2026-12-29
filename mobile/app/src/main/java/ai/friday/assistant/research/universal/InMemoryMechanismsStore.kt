package ai.friday.assistant.research.universal

/**
 * In-memory implementation of [MechanismsStore] for JVM unit tests.
 * Thread-safe via synchronized methods; no network, no Android runtime required.
 */
class InMemoryMechanismsStore : MechanismsStore {

    private val entries = mutableMapOf<String, MechanismCandidate>()

    @Synchronized
    override fun write(candidate: MechanismCandidate): Boolean = writeAll(listOf(candidate)) == 1

    @Synchronized
    override fun writeAll(candidates: List<MechanismCandidate>): Int {
        val batch = linkedMapOf<String, MechanismCandidate>()
        candidates.forEach { candidate ->
            val previous = batch.put(candidate.id, candidate)
            require(previous == null || sameCandidateContent(previous, candidate)) {
                "A batch cannot contain conflicting candidates with the same id."
            }
            val existing = entries[candidate.id]
            require(existing == null || sameCandidateContent(existing, candidate)) {
                "Research candidate IDs are immutable; conflicting content cannot overwrite existing evidence."
            }
        }
        entries.putAll(batch)
        return batch.size
    }

    private fun sameCandidateContent(
        first: MechanismCandidate,
        second: MechanismCandidate
    ): Boolean = first.copy(createdMs = 0L) == second.copy(createdMs = 0L)

    @Synchronized
    override fun readAll(): List<MechanismCandidate> = entries.values.toList()

    @Synchronized
    override fun readById(id: String): MechanismCandidate? = entries[id]

    @Synchronized
    override fun readWhere(predicate: (MechanismCandidate) -> Boolean): List<MechanismCandidate> =
        entries.values.filter(predicate)

    @Synchronized
    override fun count(): Int = entries.size
}
