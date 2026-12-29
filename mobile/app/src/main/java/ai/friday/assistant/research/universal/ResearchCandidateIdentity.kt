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
            fun field(value: String) {
                append(value.length).append(':').append(value)
            }
            fun fields(values: List<String>) {
                append(values.size).append(':')
                values.sorted().forEach(::field)
            }
            field(candidate.id)
            field(candidate.name)
            field(candidate.description)
            field(candidate.structure)
            fields(candidate.inputs)
            fields(candidate.outputs)
            fields(candidate.constraints)
            field(candidate.confidence.toString())
            field(candidate.source.name)
            field(candidate.targetDomain.name)
            field(candidate.principle)
            field(candidate.implementationSketch)
            field(evidence.id)
            field(evidence.status.name)
            field(evidence.confidence.toString())
            field(evidence.verifiedBy)
            fields(evidence.caveats)
            val facts = evidence.supportingFacts.sortedWith(
                compareBy<SourceFact> { it.id }
                    .thenBy { it.domain }
                    .thenBy { it.claim }
                    .thenBy { it.reference }
                    .thenBy { it.observed }
            )
            append(facts.size).append(':')
            facts.forEach { fact ->
                field(fact.id)
                field(fact.domain)
                field(fact.claim)
                field(fact.reference)
                field(fact.observed.toString())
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
