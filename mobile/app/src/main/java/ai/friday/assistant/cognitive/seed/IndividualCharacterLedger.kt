package ai.friday.assistant.cognitive.seed

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32

/**
 * Append-only, app-local evidence about Friday's own development.
 *
 * This is deliberately an evidence ledger, not a persona definition: it has no
 * default traits, adjectives, values, feelings, or biography. Producers must
 * identify the real event that supports each claim. User preferences and
 * inferred user emotions are not valid evidence about Friday.
 */
class IndividualCharacterLedger(
    private val file: File,
    private val individualId: String,
    private val nowMs: () -> Long
) {
    enum class Kind { VALUE, INTEREST, DISPOSITION, COMMITMENT, LEARNING, CREATIVE_PREFERENCE, EXPERIENCE }
    enum class Origin { VERIFIED_ACTION, VERIFIED_OUTCOME, EXPLICIT_SELF_COMMITMENT, REVIEWED_SELF_REFLECTION }

    data class Evidence(
        val id: Long,
        val individualId: String,
        val kind: Kind,
        val key: String,
        val claim: String,
        val origin: Origin,
        val confidence: Double,
        val recordedAtMs: Long,
        val sourceRef: String
    )

    private val lockFile = File(file.parentFile ?: File("."), file.name + ".lock")
    private val processLock = lockFor(file)
    private var cachedLength: Long = -1L
    private var cachedEvidence: List<Evidence> = emptyList()

    init {
        require(individualId.isNotBlank()) { "A character ledger must belong to a stable individual" }
        file.parentFile?.mkdirs()
    }

    /** Record one evidence-backed developmental observation; never infer from user text here. */
    @Synchronized
    fun record(
        kind: Kind,
        key: String,
        claim: String,
        origin: Origin,
        confidence: Double,
        sourceRef: String
    ): Evidence {
        val safeKey = key.trim().replace(Regex("\\s+"), " ").take(MAX_FIELD)
        val safeClaim = claim.trim().replace(Regex("\\s+"), " ").take(MAX_FIELD)
        val safeSource = sourceRef.trim().replace(Regex("\\s+"), " ").take(MAX_FIELD)
        require(safeKey.isNotBlank()) { "Character evidence needs a stable key" }
        require(safeClaim.isNotBlank()) { "Character evidence needs a grounded claim" }
        require(safeSource.isNotBlank()) { "Character evidence needs a traceable source reference" }
        require(confidence.isFinite() && confidence in 0.0..1.0) { "Confidence must be finite and within [0, 1]" }

        return withFileLock {
            refreshCacheIfChanged()
            val existing = cachedEvidence
            existing.firstOrNull { it.sourceRef == safeSource }?.let { prior ->
                require(
                    prior.kind == kind && prior.key == safeKey && prior.claim == safeClaim &&
                        prior.origin == origin && prior.confidence == confidence
                ) { "A character evidence source reference cannot be reused for a different claim" }
                return@withFileLock prior
            }
            require(existing.size < MAX_RECORDS) { "Character evidence ledger reached its bounded capacity" }
            val evidence = Evidence(
                id = (existing.lastOrNull()?.id ?: 0L) + 1L,
                individualId = individualId,
                kind = kind,
                key = safeKey,
                claim = safeClaim,
                origin = origin,
                confidence = confidence,
                recordedAtMs = nowMs().coerceAtLeast(1L),
                sourceRef = safeSource
            )
            append(evidence)
            cachedEvidence = existing + evidence
            cachedLength = file.length()
            evidence
        }
    }

    /** Current evidence, preserving contradictions and provenance instead of flattening them into traits. */
    @Synchronized
    fun snapshot(limit: Int = 64): List<Evidence> = withFileLock {
        refreshCacheIfChanged()
        cachedEvidence.takeLast(limit.coerceIn(0, MAX_RECORDS))
    }

    /**
     * Rank evidence by lexical overlap with the current turn while reserving
     * recent observations. This is a retrieval heuristic, not semantic
     * understanding; it never merges or discards contradictory evidence.
     */
    @Synchronized
    fun retrieve(query: String, limit: Int = 64, recentReserve: Int = 8): List<Evidence> = withFileLock {
        refreshCacheIfChanged()
        val boundedLimit = limit.coerceIn(0, MAX_RECORDS)
        if (boundedLimit == 0 || cachedEvidence.isEmpty()) return@withFileLock emptyList()
        val reserve = recentReserve.coerceIn(0, boundedLimit).coerceAtMost(cachedEvidence.size)
        val recent = cachedEvidence.takeLast(reserve)
        val queryTerms = terms(query)
        if (queryTerms.isEmpty()) return@withFileLock cachedEvidence.takeLast(boundedLimit)

        val recentIds = recent.mapTo(HashSet()) { it.id }
        val ranked = cachedEvidence.asSequence()
            .filterNot { it.id in recentIds }
            .map { evidence ->
                val evidenceTerms = terms(evidence.key + " " + evidence.claim)
                val overlap = queryTerms.count { it in evidenceTerms }.toDouble()
                val coverage = overlap / queryTerms.size.coerceAtLeast(1)
                val confidence = evidence.confidence * 0.2
                val ageMs = (nowMs() - evidence.recordedAtMs).coerceAtLeast(0L)
                val recency = 0.15 / (1.0 + ageMs / RECENCY_HALF_LIFE_MS.toDouble())
                Triple(evidence, coverage + confidence + recency, overlap)
            }
            .filter { it.third > 0.0 }
            .sortedWith(compareByDescending<Triple<Evidence, Double, Double>> { it.second }.thenByDescending { it.first.id })
            .take((boundedLimit - recent.size).coerceAtLeast(0))
            .map { it.first }
            .toList()
        (ranked + recent).distinctBy { it.id }.take(boundedLimit)
    }

    private fun terms(value: String): Set<String> =
        Regex("[\\p{L}\\p{N}]{2,}")
            .findAll(value.lowercase(java.util.Locale.ROOT))
            .map { it.value }
            .filterNot { it in STOP_WORDS }
            .toSet()

    private fun refreshCacheIfChanged() {
        val length = if (file.exists()) file.length() else 0L
        if (length != cachedLength) {
            cachedEvidence = readAll()
            cachedLength = length
        }
    }

    private fun <T> withFileLock(block: () -> T): T = synchronized(processLock) {
        lockFile.parentFile?.mkdirs()
        RandomAccessFile(lockFile, "rw").channel.use { channel ->
            channel.lock().use { block() }
        }
    }

    private fun readAll(): List<Evidence> {
        if (!file.exists() || file.length() == 0L) return emptyList()
        val result = ArrayList<Evidence>()
        RandomAccessFile(file, "r").use { input ->
            require(input.readInt() == MAGIC) { "Unknown Friday character-ledger format" }
            require(input.readInt() == VERSION) { "Unsupported Friday character-ledger version" }
            while (input.filePointer < input.length()) {
                val size = input.readInt()
                require(size in 1..MAX_RECORD_BYTES) { "Invalid Friday character-ledger record length" }
                val payload = ByteArray(size)
                input.readFully(payload)
                val expectedCrc = input.readLong()
                val crc = CRC32().apply { update(payload) }.value
                require(crc == expectedCrc) { "Friday character-ledger record integrity check failed" }
                val evidence = decode(payload)
                require(evidence.individualId == individualId) {
                    "Character evidence belongs to a different Friday identity"
                }
                result += evidence
                require(result.size <= MAX_RECORDS) { "Friday character ledger exceeds its record bound" }
            }
        }
        return result
    }

    private fun append(evidence: Evidence) {
        if (!file.exists() || file.length() == 0L) {
            RandomAccessFile(file, "rw").use { output ->
                output.setLength(0L)
                output.writeInt(MAGIC)
                output.writeInt(VERSION)
                output.fd.sync()
            }
        }
        val payload = encode(evidence)
        val crc = CRC32().apply { update(payload) }.value
        RandomAccessFile(file, "rw").use { output ->
            output.seek(output.length())
            output.writeInt(payload.size)
            output.write(payload)
            output.writeLong(crc)
            output.fd.sync()
        }
    }

    private fun encode(evidence: Evidence): ByteArray =
        ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeLong(evidence.id)
                output.writeUTF(evidence.individualId)
                output.writeByte(evidence.kind.ordinal)
                output.writeUTF(evidence.key)
                output.writeUTF(evidence.claim)
                output.writeByte(evidence.origin.ordinal)
                output.writeDouble(evidence.confidence)
                output.writeLong(evidence.recordedAtMs)
                output.writeUTF(evidence.sourceRef)
            }
            bytes.toByteArray()
        }

    private fun decode(payload: ByteArray): Evidence =
        DataInputStream(ByteArrayInputStream(payload)).use { input ->
            val id = input.readLong()
            val owner = input.readUTF()
            val kind = Kind.values().getOrNull(input.readUnsignedByte())
                ?: throw IllegalStateException("Unknown Friday character evidence kind")
            val key = input.readUTF()
            val claim = input.readUTF()
            val origin = Origin.values().getOrNull(input.readUnsignedByte())
                ?: throw IllegalStateException("Unknown Friday character evidence origin")
            val confidence = input.readDouble()
            val timestamp = input.readLong()
            val source = input.readUTF()
            require(input.available() == 0) { "Unexpected trailing bytes in character evidence" }
            require(id > 0L && owner.isNotBlank() && key.isNotBlank() && claim.isNotBlank() &&
                source.isNotBlank() && confidence.isFinite() && confidence in 0.0..1.0 && timestamp > 0L) {
                "Invalid Friday character evidence"
            }
            Evidence(id, owner, kind, key, claim, origin, confidence, timestamp, source)
        }

    companion object {
        private val processLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()
        private fun lockFor(file: File): Any {
            val key = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
            return processLocks.computeIfAbsent(key) { Any() }
        }

        private const val MAGIC = 0x46524348 // FRCH
        private const val VERSION = 1
        private const val MAX_FIELD = 512
        private const val MAX_RECORD_BYTES = 8 * 1024
        private const val MAX_RECORDS = 4096
        private const val RECENCY_HALF_LIFE_MS = 30L * 24L * 60L * 60L * 1000L
        private val STOP_WORDS = setOf("the", "and", "for", "with", "that", "this", "from", "what", "who", "how", "are", "you", "your", "about", "have", "does", "did", "was", "were", "into", "after", "before")
    }
}
