package ai.friday.assistant.cognition.workspace

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Durable adapter for the evidence that justifies SLOW identity-adjacent
 * changes. Ordinary per-turn claims remain ephemeral in [delegate]; only
 * PERSONA_TRAIT and TRUST_TIER claims are appended and restored across restart.
 *
 * Each append is synced before the delegate is mutated. A process death cannot
 * leave a claim visible to the live continuity law but absent from its journal.
 * Re-publishing the same claim id is allowed only for the normal confidence
 * promotion performed when ContinuityLaw accepts that exact evidence claim.
 */
class FileIdentityEvidenceWorkspace(
    private val delegate: Workspace,
    private val file: File
) : Workspace {

    init {
        restore()
    }

    @Synchronized
    override fun publish(claim: Claim) {
        claim.validateSchema()
        if (claim.kind in DURABLE_KINDS) {
            val existing = delegate.claims(claim.kind).firstOrNull { it.id == claim.id }
            if (existing != null) {
                require(claim.hasSameIdentity(existing)) {
                    "claim '${claim.id}' is already persisted with different identity"
                }
                require(existing.wasCorrect == null || existing.wasCorrect == claim.wasCorrect) {
                    "claim '${claim.id}' already settled its outcome"
                }
            }
            append(claim)
        }
        delegate.publish(claim)
    }

    override fun claims(kind: ClaimKind, personId: String?): List<Claim> =
        delegate.claims(kind, personId)

    override fun current(kind: ClaimKind, personId: String?): Claim? =
        delegate.current(kind, personId)

    override fun tick(nowMillis: Long) = delegate.tick(nowMillis)

    private fun restore() {
        if (!file.isFile) return
        synchronized(this) {
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    if (line.isBlank()) return@forEachIndexed
                    runCatching { decode(JSONObject(line)) }
                        .onSuccess { claim ->
                            if (claim.kind in DURABLE_KINDS) delegate.publish(claim)
                        }
                        .onFailure {
                            // Preserve malformed evidence for forensic inspection;
                            // never silently rewrite or truncate the owner's history.
                            throw IllegalStateException(
                                "Identity evidence journal is corrupt at line ${index + 1}; refusing to discard it.",
                                it
                            )
                        }
                }
            }
        }
    }

    private fun append(claim: Claim) {
        file.parentFile?.mkdirs()
        val line = encode(claim).toString() + "\n"
        FileOutputStream(file, true).use { output ->
            output.write(line.toByteArray(Charsets.UTF_8))
            output.flush()
            output.fd.sync()
        }
    }

    private fun encode(claim: Claim): JSONObject = JSONObject()
        .put("id", claim.id)
        .put("kind", claim.kind.name)
        .put("payload", claim.payload)
        .put("confidence", claim.confidence)
        .put("sourceOrgan", claim.sourceOrgan)
        .put("personId", claim.personId ?: JSONObject.NULL)
        .put("decayRate", claim.decayRate)
        .put("createdAt", claim.createdAt)
        .put("supersedes", claim.supersedes ?: JSONObject.NULL)
        .put("baseline", claim.baseline ?: JSONObject.NULL)
        .put("wasCorrect", claim.wasCorrect ?: JSONObject.NULL)
        .put("target", claim.target ?: JSONObject.NULL)

    private fun decode(json: JSONObject): Claim = Claim(
        id = json.getString("id"),
        kind = ClaimKind.valueOf(json.getString("kind")),
        payload = json.getString("payload"),
        confidence = json.getDouble("confidence"),
        sourceOrgan = json.getString("sourceOrgan"),
        personId = json.optString("personId").takeIf { it.isNotBlank() && it != "null" },
        decayRate = json.optDouble("decayRate", 0.0),
        createdAt = json.getLong("createdAt"),
        supersedes = json.optString("supersedes").takeIf { it.isNotBlank() && it != "null" },
        baseline = json.optString("baseline").takeIf { it.isNotBlank() && it != "null" },
        wasCorrect = if (json.isNull("wasCorrect")) null else json.getBoolean("wasCorrect"),
        target = json.optString("target").takeIf { it.isNotBlank() && it != "null" }
    )

    companion object {
        private val DURABLE_KINDS = setOf(ClaimKind.PERSONA_TRAIT, ClaimKind.TRUST_TIER)
    }
}
