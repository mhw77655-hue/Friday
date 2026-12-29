package ai.friday.assistant.research.universal

import java.security.MessageDigest

/**
 * Produces immutable, content-addressed IDs for research candidates.
 *
 * The upstream mechanism ID remains part of the identity, but a changed
 * implementation/evidence payload becomes a new version instead of silently
 * overwriting the previous learning record. Creation time is deliberately
 * excluded so exact replays remain idempotent.
 */
internal object ResearchCandidateIdentity {

    fun version(candidate: MechanismCandidate): MechanismCandidate {
        val evidence = candidate.evidence
        val material = buildString {
            append(candidate.id).append('\n')
            append(candidate.name).append('\n')
            append(candidate.description).append('\n')
            append(candidate.structure).append('\n')
            append(candidate.inputs.sorted().joinToString("|")).append('\n')
            append(candidate.outputs.sorted().joinToString("|")).append('\n')
            append(candidate.constraints.sorted().joinToString("|")).append('\n')
            append(candidate.confidence).append('\n')
            append(candidate.source.name).append('\n')
            append(candidate.targetDomain.name).append('\n')
            append(candidate.principle).append('\n')
            append(candidate.implementationSketch).append('\n')
            append(evidence.id).append('\n')
            append(evidence.status.name).append('\n')
            append(evidence.confidence).append('\n')
            append(evidence.verifiedBy).append('\n')
            append(evidence.caveats.sorted().joinToString("|")).append('\n')
            evidence.supportingFacts.sortedBy { it.id }.forEach { fact ->
                append(fact.id).append('|')
                append(fact.domain).append('|')
                append(fact.claim).append('|')
                append(fact.reference).append('|')
                append(fact.observed).append('\n')
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        val base = candidate.id
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(96)
            .ifBlank { "candidate" }
        return candidate.copy(id = "${base}_${digest.take(24)}")
    }
}
