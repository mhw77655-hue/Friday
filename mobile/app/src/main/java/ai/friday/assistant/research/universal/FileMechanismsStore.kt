package ai.friday.assistant.research.universal

import ai.friday.assistant.research.ResearchDomain
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * App-private durable store for REA/research mechanism candidates.
 *
 * Writes a versioned JSON snapshot through a synced temporary file and atomic
 * rename. A corrupt or unsupported existing file fails closed: it is never
 * silently replaced with an empty store, because that could erase learning.
 *
 * This store is single-process by design; FridayEngine owns one instance in
 * the Android application process. Readers in other processes must use an
 * explicit IPC boundary rather than opening this file concurrently.
 */
class FileMechanismsStore(private val file: File) : MechanismsStore {

    @Synchronized
    override fun write(candidate: MechanismCandidate): Boolean = writeAll(listOf(candidate)) == 1

    @Synchronized
    override fun writeAll(candidates: List<MechanismCandidate>): Int {
        val batch = linkedMapOf<String, MechanismCandidate>()
        candidates.forEach { candidate ->
            validate(candidate)
            val duplicate = batch.put(candidate.id, candidate)
            if (duplicate != null && !sameCandidateContent(duplicate, candidate)) {
                throw java.io.IOException("Batch contains conflicting research candidates with id ${candidate.id}.")
            }
        }

        val entries = readEntries()
        var changed = false
        batch.forEach { (id, candidate) ->
            val existing = entries[id]
            if (existing != null && !sameCandidateContent(existing, candidate)) {
                throw java.io.IOException("Research candidate ids are immutable; refusing to overwrite evidence for $id.")
            }
            if (existing == null) {
                entries[id] = candidate
                changed = true
            }
        }
        if (entries.size > MAX_CANDIDATES) {
            throw java.io.IOException("Research mechanism store candidate limit exceeded; no data was written.")
        }
        if (changed) persist(entries.values.toList())
        return batch.size
    }

    private fun sameCandidateContent(
        first: MechanismCandidate,
        second: MechanismCandidate
    ): Boolean = first.copy(createdMs = 0L) == second.copy(createdMs = 0L)

    private fun validate(candidate: MechanismCandidate) {
        require(candidate.id.isNotBlank()) { "Mechanism candidate id must not be blank." }
        require(candidate.confidence.isFinite() && candidate.confidence in 0.0..1.0) {
            "Mechanism candidate confidence must be finite and within 0..1."
        }
        require(candidate.evidence.confidence.isFinite() && candidate.evidence.confidence in 0.0..1.0) {
            "Mechanism evidence confidence must be finite and within 0..1."
        }
    }

    @Synchronized
    override fun readAll(): List<MechanismCandidate> = readEntries().values.toList()

    @Synchronized
    override fun readById(id: String): MechanismCandidate? = readEntries()[id]

    @Synchronized
    override fun readWhere(predicate: (MechanismCandidate) -> Boolean): List<MechanismCandidate> =
        readEntries().values.filter(predicate)

    @Synchronized
    override fun count(): Int = readEntries().size

    private fun readEntries(): LinkedHashMap<String, MechanismCandidate> {
        if (!file.exists()) return linkedMapOf()
        if (file.length() > MAX_STORE_BYTES) {
            throw java.io.IOException("Research mechanism store exceeds its size limit; preserving the original file.")
        }
        val root = try {
            JSONObject(file.readText(Charsets.UTF_8))
        } catch (failure: Exception) {
            throw java.io.IOException("Research mechanism store is unreadable; preserving the original file.", failure)
        }
        if (root.optInt("schema_version", -1) != SCHEMA_VERSION) {
            throw java.io.IOException("Unsupported research mechanism store schema; preserving the original file.")
        }
        val array = root.optJSONArray("candidates")
            ?: throw java.io.IOException("Research mechanism store has no candidates array; preserving the original file.")
        if (array.length() > MAX_CANDIDATES) {
            throw java.io.IOException("Research mechanism store exceeds its candidate limit; preserving the original file.")
        }
        val entries = linkedMapOf<String, MechanismCandidate>()
        try {
            for (index in 0 until array.length()) {
                val candidate = decode(array.getJSONObject(index))
                validate(candidate)
                if (entries.put(candidate.id, candidate) != null) {
                    throw java.io.IOException("Duplicate research mechanism id in durable store: ${candidate.id}")
                }
            }
        } catch (failure: Exception) {
            if (failure is java.io.IOException) throw failure
            throw java.io.IOException("Research mechanism store contains an invalid candidate; preserving the original file.", failure)
        }
        return entries
    }

    private fun persist(candidates: List<MechanismCandidate>) {
        val parent = file.absoluteFile.parentFile
            ?: throw java.io.IOException("Research mechanism store has no parent directory.")
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw java.io.IOException("Could not create research mechanism store directory.")
        }
        val temporary = File(parent, file.name + ".tmp")
        val bytes = encode(candidates).toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_STORE_BYTES) {
            throw java.io.IOException("Research mechanism store size limit exceeded; no data was written.")
        }
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (failure: Exception) {
            temporary.delete()
            throw java.io.IOException("Could not commit durable research mechanism store.", failure)
        }
    }

    private fun encode(candidates: List<MechanismCandidate>): JSONObject =
        JSONObject()
            .put("schema_version", SCHEMA_VERSION)
            .put("candidates", JSONArray().apply {
                candidates.forEach { candidate ->
                    put(JSONObject()
                        .put("id", candidate.id)
                        .put("name", candidate.name)
                        .put("description", candidate.description)
                        .put("structure", candidate.structure)
                        .put("inputs", strings(candidate.inputs))
                        .put("outputs", strings(candidate.outputs))
                        .put("constraints", strings(candidate.constraints))
                        .put("confidence", candidate.confidence)
                        .put("source", candidate.source.name)
                        .put("target_domain", candidate.targetDomain.name)
                        .put("principle", candidate.principle)
                        .put("implementation_sketch", candidate.implementationSketch)
                        .put("created_ms", candidate.createdMs)
                        .put("evidence", JSONObject()
                            .put("id", candidate.evidence.id)
                            .put("status", candidate.evidence.status.name)
                            .put("confidence", candidate.evidence.confidence)
                            .put("verified_by", candidate.evidence.verifiedBy)
                            .put("caveats", strings(candidate.evidence.caveats))
                            .put("supporting_facts", JSONArray().apply {
                                candidate.evidence.supportingFacts.forEach { fact ->
                                    put(JSONObject()
                                        .put("id", fact.id)
                                        .put("domain", fact.domain)
                                        .put("claim", fact.claim)
                                        .put("reference", fact.reference)
                                        .put("observed", fact.observed))
                                }
                            }))
                    )
                }
            })

    private fun decode(json: JSONObject): MechanismCandidate {
        val evidence = json.getJSONObject("evidence")
        val facts = evidence.getJSONArray("supporting_facts")
        val supportingFacts = (0 until facts.length()).map { index ->
            val fact = facts.getJSONObject(index)
            SourceFact(
                id = fact.getString("id"),
                domain = fact.getString("domain"),
                claim = fact.getString("claim"),
                reference = fact.getString("reference"),
                observed = fact.getBoolean("observed")
            )
        }
        return MechanismCandidate(
            id = json.getString("id"),
            name = json.getString("name"),
            description = json.getString("description"),
            structure = json.getString("structure"),
            inputs = readStrings(json.getJSONArray("inputs")),
            outputs = readStrings(json.getJSONArray("outputs")),
            constraints = readStrings(json.getJSONArray("constraints")),
            confidence = json.getDouble("confidence"),
            source = CandidateSource.valueOf(json.getString("source")),
            targetDomain = ResearchDomain.valueOf(json.getString("target_domain")),
            principle = json.getString("principle"),
            implementationSketch = json.getString("implementation_sketch"),
            evidence = ResearchEvidence(
                id = evidence.getString("id"),
                status = EvidenceStatus.valueOf(evidence.getString("status")),
                supportingFacts = supportingFacts,
                confidence = evidence.getDouble("confidence"),
                verifiedBy = evidence.optString("verified_by", ""),
                caveats = readStrings(evidence.getJSONArray("caveats"))
            ),
            createdMs = json.getLong("created_ms")
        )
    }

    private fun strings(values: List<String>): JSONArray = JSONArray().apply {
        values.forEach { put(it) }
    }

    private fun readStrings(values: JSONArray): List<String> =
        (0 until values.length()).map(values::getString)

    private companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_CANDIDATES = 10_000
        const val MAX_STORE_BYTES = 32L * 1024L * 1024L
    }
}
