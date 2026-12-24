package ai.friday.assistant.approval

/**
 * Deterministic, model-independent verification of capability results.
 *
 * A capability may opt into this contract by returning:
 * - acceptance_requirements: List<Map<String, Any>>
 * - evidence: List<Map<String, Any>>
 *
 * Legacy capabilities that return neither remain compatible. Once requirements
 * are present, malformed or missing evidence fails closed.
 */
object TaskOutcomeAssessor {
    private val trustedVerifiers = setOf(
        "friday.device_observer",
        "friday.http_checker",
        "friday.file_digest",
        "friday.test_runner",
        "friday.user_confirmation"
    )

    data class Requirement(
        val id: String,
        val description: String,
        val acceptedEvidenceKinds: Set<String>
    )

    data class Evidence(
        val requirementId: String,
        val kind: String,
        val source: String,
        val verifier: String,
        val reference: String,
        val observedAtEpochMs: Long,
        val verified: Boolean
    )

    data class RequirementResult(
        val requirementId: String,
        val satisfied: Boolean,
        val evidenceReference: String? = null,
        val reason: String? = null
    )

    data class Assessment(
        val complete: Boolean,
        val results: List<RequirementResult>
    ) {
        fun toMap(): Map<String, Any> = mapOf(
            "complete" to complete,
            "requirements" to results.map { item ->
                buildMap<String, Any> {
                    put("requirement_id", item.requirementId)
                    put("satisfied", item.satisfied)
                    item.evidenceReference?.let { put("evidence_reference", it) }
                    item.reason?.let { put("reason", it) }
                }
            }
        )
    }

    /**
     * Returns null only when the capability has not opted into evidence
     * assessment. If it has opted in, malformed data is an explicit failure.
     */
    fun assess(
        result: Map<String, Any>,
        startedAtEpochMs: Long,
        completedAtEpochMs: Long,
        verifyEvidence: (Evidence) -> Boolean
    ): Assessment? {
        if (!result.containsKey("acceptance_requirements")) return null
        val rawRequirements = result["acceptance_requirements"] as? List<*>
            ?: return Assessment(false, listOf(
                RequirementResult("contract", false, reason = "acceptance_requirements must be a list")
            ))
        if (rawRequirements.isEmpty()) return Assessment(false, listOf(
            RequirementResult("contract", false, reason = "at least one acceptance requirement is required")
        ))

        val requirements = rawRequirements.mapNotNull(::parseRequirement)
        if (requirements.size != rawRequirements.size ||
            requirements.map { it.id }.distinct().size != requirements.size
        ) return Assessment(false, listOf(
            RequirementResult("contract", false, reason = "requirements are malformed or contain duplicate IDs")
        ))

        val rawEvidence = result["evidence"] as? List<*> ?: emptyList<Any>()
        val evidence = rawEvidence.mapNotNull(::parseEvidence)
        val results = requirements.map { requirement ->
            val matching = evidence.firstOrNull { item ->
                item.requirementId == requirement.id &&
                    item.kind in requirement.acceptedEvidenceKinds &&
                    item.verified &&
                    item.verifier in trustedVerifiers &&
                    item.source.isNotBlank() &&
                    item.reference.isNotBlank() &&
                    item.observedAtEpochMs in startedAtEpochMs..completedAtEpochMs &&
                    runCatching { verifyEvidence(item) }.getOrDefault(false)
            }
            if (matching != null) {
                RequirementResult(requirement.id, true, evidenceReference = matching.reference)
            } else {
                val hasClaim = evidence.any { it.requirementId == requirement.id }
                RequirementResult(
                    requirement.id,
                    false,
                    reason = if (hasClaim) {
                        "evidence was untrusted, stale, incomplete or of an unacceptable kind"
                    } else {
                        "no evidence was supplied for this requirement"
                    }
                )
            }
        }
        return Assessment(results.all { it.satisfied }, results)
    }

    private fun parseRequirement(value: Any?): Requirement? {
        val map = value as? Map<*, *> ?: return null
        val id = map["id"] as? String ?: return null
        val description = map["description"] as? String ?: return null
        val kinds = (map["accepted_evidence_kinds"] as? List<*>)?.mapNotNull { it as? String }?.toSet()
            ?: return null
        if (!id.matches(Regex("[A-Za-z0-9._:-]{1,96}")) ||
            description.isBlank() || description.length > 512 ||
            kinds.isEmpty() || kinds.any { !it.matches(Regex("[a-z][a-z0-9_]{1,63}")) }
        ) return null
        return Requirement(id, description, kinds)
    }

    private fun parseEvidence(value: Any?): Evidence? {
        val map = value as? Map<*, *> ?: return null
        val requirementId = map["requirement_id"] as? String ?: return null
        val kind = map["kind"] as? String ?: return null
        val source = map["source"] as? String ?: return null
        val verifier = map["verifier"] as? String ?: return null
        val reference = map["reference"] as? String ?: return null
        val observedAt = (map["observed_at_epoch_ms"] as? Number)?.toLong() ?: return null
        val verified = map["verified"] as? Boolean ?: return null
        if (requirementId.isBlank() || kind.isBlank() || source.length > 128 ||
            verifier.length > 128 || reference.isBlank() || reference.length > 1024
        ) return null
        return Evidence(requirementId, kind, source, verifier, reference, observedAt, verified)
    }
}


/**
 * Safe retry decision for actions whose delivery result may be ambiguous.
 * Mutating, non-idempotent actions are never replayed when their outcome is unknown.
 */
object TaskRetryPolicy {
    enum class Effect { OBSERVATION, IDEMPOTENT, NON_IDEMPOTENT }
    enum class OutcomeKnowledge { DEFINITELY_NOT_APPLIED, DEFINITELY_APPLIED, UNKNOWN }
    enum class FailureClass { TRANSIENT, PERMANENT }
    enum class Decision { RETRY, RECONCILE, VERIFY_POSTCONDITION, STOP }

    fun decide(
        effect: Effect,
        outcome: OutcomeKnowledge,
        failure: FailureClass,
        attemptsAlreadyMade: Int,
        maxAttempts: Int
    ): Decision {
        require(attemptsAlreadyMade >= 1) { "attemptsAlreadyMade must include the failed attempt" }
        require(maxAttempts >= 1) { "maxAttempts must be positive" }

        if (outcome == OutcomeKnowledge.DEFINITELY_APPLIED) {
            return Decision.VERIFY_POSTCONDITION
        }
        if (outcome == OutcomeKnowledge.UNKNOWN && effect == Effect.NON_IDEMPOTENT) {
            return Decision.RECONCILE
        }
        if (failure == FailureClass.PERMANENT || attemptsAlreadyMade >= maxAttempts) {
            return Decision.STOP
        }
        return Decision.RETRY
    }
}
