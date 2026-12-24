package ai.friday.assistant.cognitive.seed

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID
import ai.friday.assistant.cognitive.capability.CapabilityKnowledge
import ai.friday.assistant.memory.provenance.TombstoneStore

/**
 * The app-local root of Friday's first independent individual.
 *
 * This object owns a persistent identity record, the experience substrate and
 * the limited model-free expression path. It accepts no ModelManager, cloud
 * client, network service, or external identity provider.
 */
class FridayIndividual private constructor(
    private val directory: File,
    private val nowMs: () -> Long,
    adaptiveLearningEnabled: Boolean,
    tombstoneStore: TombstoneStore?
) {
    /** Preserve the original constructor, including trailing-lambda clock injection. */
    constructor(
        directory: File,
        nowMs: () -> Long = { System.currentTimeMillis() }
    ) : this(directory, nowMs, true, null)

    constructor(
        directory: File,
        nowMs: () -> Long,
        tombstoneStore: TombstoneStore?
    ) : this(directory, nowMs, true, tombstoneStore)

    /** Controlled learning ablation used by the production-composition experiment. */
    constructor(
        directory: File,
        adaptiveLearningEnabled: Boolean,
        nowMs: () -> Long = { System.currentTimeMillis() }
    ) : this(directory, nowMs, adaptiveLearningEnabled, null)

    constructor(
        directory: File,
        adaptiveLearningEnabled: Boolean,
        nowMs: () -> Long,
        tombstoneStore: TombstoneStore?
    ) : this(directory, nowMs, adaptiveLearningEnabled, tombstoneStore)

    data class Identity(
        val id: String,
        val name: String,
        val createdAtMs: Long,
        /** Stable per-install morphology seed for Friday's non-human renderer. */
        val morphologySeed: Long
    )

    val identity: Identity = loadOrCreateIdentity(File(directory, "identity.bin"))
    val experience: FridaySeedSubstrate = FridaySeedSubstrate(
        journal = File(directory, "experiences.bin"),
        nowMs = nowMs,
        tombstoneStore = tombstoneStore
    )
    /**
     * Evidence-backed character development. Empty until real, attributable
     * actions, outcomes, commitments or reviewed reflections are recorded.
     */
    val character: IndividualCharacterLedger = IndividualCharacterLedger(
        file = File(directory, "character-evidence.bin"),
        individualId = identity.id,
        nowMs = nowMs
    )
    /** Proposals are source-checked here and remain provisional until explicit review. */
    val reflectionGate: CharacterReflectionGate = CharacterReflectionGate(character, identity.id)
    val expression: FridayModelFreeMind = FridayModelFreeMind(
        substrate = experience,
        identityName = identity.name,
        learningEnabled = adaptiveLearningEnabled
    )

    fun recordExperience(text: String) = expression.observe(text)

    fun recordObservedOutcome(input: String, outcome: String) =
        expression.observeOutcome(input, outcome)

    /**
     * Promote only a capability outcome that passed the independent
     * postcondition verifier into Friday's autobiographical evidence.
     * Invocation success alone, failures, refusals and user preferences do
     * not become claims about Friday's own development.
     */
    fun recordVerifiedCapabilityOutcome(
        evidence: ai.friday.assistant.cognitive.capability.CapabilityEvidence
    ): Boolean {
        if (!evidence.verified ||
            evidence.outcome != ai.friday.assistant.cognitive.capability.EvidenceOutcome.SUCCEEDED ||
            evidence.eventId.isBlank()
        ) return false

        character.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "capability:${evidence.capabilityId}:${evidence.operation}",
            claim = "Friday completed operation '${evidence.operation}' using capability '${evidence.capabilityId}', and an independent postcondition check verified the result.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = evidence.eventId
        )
        return true
    }

    /**
     * Promote only the capability ledger's independently verified repeated
     * successes into durable learning evidence. A single successful action
     * is an experience, not proof of a reusable capability.
     */
    fun recordVerifiedCapabilityLearning(knowledge: CapabilityKnowledge): Boolean {
        if (!knowledge.reusable || knowledge.verifiedSuccesses < 2 ||
            knowledge.capabilityId.isBlank() || knowledge.operation.isBlank() ||
            knowledge.lastObservedAtMs <= 0L
        ) return false

        character.record(
            kind = IndividualCharacterLedger.Kind.LEARNING,
            key = "capability:${knowledge.capabilityId}:${knowledge.operation}",
            claim = "Friday has repeatedly completed '${knowledge.operation}' through capability '${knowledge.capabilityId}' with independent verification; the capability evidence ledger currently marks this operation reusable.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "capability-knowledge:${knowledge.capabilityId}:${knowledge.operation}:recovery-${knowledge.lastFailureAtMs ?: 0L}"
        )
        return true
    }

    fun expressWithoutModel(input: String): String = expression.respond(input)

    private fun loadOrCreateIdentity(file: File): Identity = synchronized(lockFor(file)) {
        directory.mkdirs()
        // JVM monitor prevents OverlappingFileLockException between threads in
        // this process; the OS file lock also serializes first launch across
        // Android processes sharing the same app-private directory.
        RandomAccessFile(File(directory, "identity.lock"), "rw").channel.use { channel ->
            channel.lock().use {
                loadOrCreateIdentityLocked(file)
            }
        }
    }

    private fun loadOrCreateIdentityLocked(file: File): Identity {
        if (file.exists()) {
            try {
                DataInputStream(FileInputStream(file)).use { input ->
                    require(input.readInt() == MAGIC) { "Unknown Friday identity record" }
                    require(input.readInt() == VERSION) { "Unsupported Friday identity version" }
                    val id = input.readUTF()
                    val name = input.readUTF()
                    val createdAt = input.readLong()
                    val morphologySeed = input.readLong()
                    require(id.isNotBlank() && name.isNotBlank() && createdAt > 0L) {
                        "Invalid Friday identity record"
                    }
                    return Identity(id, name, createdAt, morphologySeed)
                }
            } catch (failure: Exception) {
                throw IllegalStateException(
                    "Friday's local identity record is unreadable; refusing to silently create a different identity.",
                    failure
                )
            }
        }

        val created = Identity(
            id = UUID.randomUUID().toString(),
            name = "Friday",
            createdAtMs = nowMs().coerceAtLeast(1L),
            morphologySeed = SecureRandom().nextLong()
        )
        val temporary = File(directory, "identity.bin.${UUID.randomUUID()}.tmp")
        FileOutputStream(temporary, false).use { raw ->
            DataOutputStream(raw).use { output ->
                output.writeInt(MAGIC)
                output.writeInt(VERSION)
                output.writeUTF(created.id)
                output.writeUTF(created.name)
                output.writeLong(created.createdAtMs)
                output.writeLong(created.morphologySeed)
                output.flush()
                raw.fd.sync()
            }
        }
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            temporary.delete()
            if (file.exists()) return loadOrCreateIdentityLocked(file)
            throw IllegalStateException("Could not commit Friday's initial local identity record", failure)
        }
        return created
    }

    companion object {
        private val identityLocks = ConcurrentHashMap<String, Any>()
        private fun lockFor(file: File): Any {
            val key = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
            return identityLocks.computeIfAbsent(key) { Any() }
        }

        private const val MAGIC = 0x46524944 // FRID
        private const val VERSION = 1
    }
}
