package ai.friday.assistant.cognitive.seed

import java.security.MessageDigest

enum class CharacterReflectionReviewAuthority {
    OWNER,
    INDEPENDENT_REVIEWER
}

data class CharacterReflectionReviewDecision(
    val approved: Boolean,
    val authority: CharacterReflectionReviewAuthority,
    /** Stable audit reference for the owner/reviewer decision. */
    val decisionRef: String
)

/**
 * Evidence gate between a model-generated reflection proposal and Friday's
 * durable character ledger.
 *
 * Generation is intentionally outside this class: a model may propose an
 * interpretation, but it cannot certify its own sources or approve its own
 * reflection. Proposals remain provisional until an explicit review call.
 */
class CharacterReflectionGate(
    private val ledger: IndividualCharacterLedger,
    private val individualId: String,
    /** Trusted host callback; the model proposal itself must never authorize a write. */
    private val authorizeReview: (CharacterReflectionReviewDecision) -> Boolean = { false }
) {
    data class SourceQuote(
        val sourceRef: String,
        val exactQuote: String
    )

    data class Candidate(
        val candidateId: String,
        val kind: IndividualCharacterLedger.Kind,
        val key: String,
        val claim: String,
        val proposedConfidence: Double,
        val sources: List<SourceQuote>
    )

    data class ValidatedCandidate internal constructor(
        val candidate: Candidate,
        val sourceEvidenceIds: List<Long>,
        val validatedAtMs: Long
    )

    sealed interface Validation {
        data class Accepted(val candidate: ValidatedCandidate) : Validation
        data class Rejected(val reason: String) : Validation
    }

    /**
     * Validate exact source references and verbatim quotes against Friday's
     * existing evidence. This proves attribution, not that the interpretation
     * is true; that is why the result remains provisional.
     */
    fun validate(candidate: Candidate, nowMs: Long): Validation {
        if (individualId.isBlank()) return Validation.Rejected("Missing individual identity.")
        if (candidate.candidateId.isBlank() || candidate.candidateId.length > MAX_REVIEW_REFERENCE) {
            return Validation.Rejected("Candidate identity is empty or too long.")
        }
        if (candidate.kind !in REFLECTABLE_KINDS) {
            return Validation.Rejected("This evidence kind cannot be created by reflection.")
        }
        if (candidate.key.isBlank() || candidate.key.length > MAX_FIELD) {
            return Validation.Rejected("Reflection key is empty or too long.")
        }
        if (candidate.claim.isBlank() || candidate.claim.length > MAX_FIELD) {
            return Validation.Rejected("Reflection claim is empty or too long.")
        }
        if (!candidate.proposedConfidence.isFinite() ||
            candidate.proposedConfidence !in 0.0..1.0
        ) return Validation.Rejected("Proposed confidence must be finite and within [0, 1].")
        if (candidate.sources.size !in MIN_INDEPENDENT_SOURCES..MAX_SOURCES) {
            return Validation.Rejected("A reflection needs between two and eight source records.")
        }
        if (candidate.sources.any {
            it.sourceRef.isBlank() || it.sourceRef.length > MAX_FIELD ||
                it.exactQuote.isBlank() || it.exactQuote.length > MAX_FIELD
        }) {
            return Validation.Rejected("Every source needs a bounded reference and exact supporting quote.")
        }
        if (candidate.sources.map { it.sourceRef }.distinct().size != candidate.sources.size) {
            return Validation.Rejected("Duplicate source references do not count as distinct evidence.")
        }

        val evidenceBySource = ledger.snapshot(limit = MAX_LEDGER_RECORDS)
            .filter { it.individualId == individualId }
            .associateBy { it.sourceRef }
        val matched = candidate.sources.map { source ->
            val evidence = evidenceBySource[source.sourceRef]
                ?: return Validation.Rejected("A cited source is absent from Friday's character ledger.")
            if (evidence.origin == IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION) {
                return Validation.Rejected("A reflection cannot cite another reflection as independent evidence.")
            }
            if (source.exactQuote.length > MAX_FIELD ||
                !evidence.claim.contains(source.exactQuote, ignoreCase = false)
            ) return Validation.Rejected("A cited quote does not exactly match its source evidence.")
            evidence
        }

        if (matched.map { it.id }.distinct().size < MIN_INDEPENDENT_SOURCES) {
            return Validation.Rejected("The cited records do not provide distinct evidence.")
        }

        return Validation.Accepted(
            ValidatedCandidate(
                candidate = candidate.copy(
                    key = candidate.key.trim(),
                    claim = candidate.claim.trim(),
                    sources = candidate.sources.map { it.copy(
                        sourceRef = it.sourceRef.trim(),
                        exactQuote = it.exactQuote.trim()
                    ) }
                ),
                sourceEvidenceIds = matched.map { it.id },
                validatedAtMs = nowMs.coerceAtLeast(1L)
            )
        )
    }

    /**
     * Persist only after a separate reviewer decision. Rejected or merely
     * validated proposals never alter Friday's durable character state.
     */
    fun applyReview(
        validated: ValidatedCandidate,
        decision: CharacterReflectionReviewDecision
    ): IndividualCharacterLedger.Evidence? {
        if (!decision.approved) return null
        require(authorizeReview(decision)) {
            "The trusted host did not authenticate this reflection review decision."
        }
        require(decision.decisionRef.isNotBlank() && decision.decisionRef.length <= MAX_REVIEW_REFERENCE) {
            "A review decision needs a bounded audit reference."
        }
        val revalidated = validate(validated.candidate, validated.validatedAtMs)
        require(revalidated is Validation.Accepted &&
            revalidated.candidate.sourceEvidenceIds == validated.sourceEvidenceIds
        ) { "Reflection sources changed after validation; review must be repeated." }
        val candidate = validated.candidate
        val sourceDigest = MessageDigest.getInstance("SHA-256")
            .digest(candidate.sources.map { it.sourceRef }.sorted().joinToString("|").toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return ledger.record(
            kind = candidate.kind,
            key = candidate.key,
            claim = candidate.claim,
            origin = IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION,
            // Model confidence is never treated as truth; retain it only as a
            // bounded proposal weight after an explicit separate review.
            confidence = candidate.proposedConfidence.coerceAtMost(MAX_REVIEWED_CONFIDENCE),
            sourceRef = "reviewed-reflection:${candidate.candidateId}:${decision.authority.name.lowercase()}:${decision.decisionRef}:sha256:${sourceDigest}"
        )
    }

    companion object {
        private const val MIN_INDEPENDENT_SOURCES = 2
        private const val MAX_SOURCES = 8
        private const val MAX_FIELD = 512
        private const val MAX_REVIEW_REFERENCE = 128
        private const val MAX_LEDGER_RECORDS = 4096
        private const val MAX_REVIEWED_CONFIDENCE = 0.85
        private val REFLECTABLE_KINDS = setOf(
            IndividualCharacterLedger.Kind.VALUE,
            IndividualCharacterLedger.Kind.INTEREST,
            IndividualCharacterLedger.Kind.DISPOSITION,
            IndividualCharacterLedger.Kind.COMMITMENT,
            IndividualCharacterLedger.Kind.CREATIVE_PREFERENCE
        )
    }
}
