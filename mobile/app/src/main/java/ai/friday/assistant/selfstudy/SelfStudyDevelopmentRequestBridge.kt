package ai.friday.assistant.selfstudy

import ai.friday.assistant.github.outbox.DevelopmentRequestDraft
import ai.friday.assistant.github.outbox.DevelopmentRequestOutbox
import ai.friday.assistant.github.outbox.EnqueueOutcome
import java.security.MessageDigest

/**
 * Converts only Friday's deterministic, model-free structural reflection into
 * a bounded local repository-development request. It never delivers anything
 * to the cloud; remote delivery requires a separate owner-authorized path.
 */
class SelfStudyDevelopmentRequestBridge(
    private val outbox: DevelopmentRequestOutbox
) {
    fun enqueue(reflection: ApplicationSelfStudy.Reflection): EnqueueOutcome? {
        val intendedOutcome = reflection.developmentRequest
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        val sourceRevision = reflection.sourceRevision
            .trim()
            .ifBlank { "unknown" }
            .take(128)

        val evidence = buildList {
            add("source_revision=$sourceRevision")
            reflection.summary.takeIf { it.isNotBlank() }?.let { add(it.take(800)) }
            reflection.findings.forEach { add(it.take(800)) }
        }.distinct().take(12).ifEmpty {
            listOf("A structural development request was generated; repository source inspection is required.")
        }

        val acceptanceCriteria = buildList {
            add("Inspect the actual repository source, production wiring and tests before changing code.")
            add("Verify the reported limitation against the owner's canonical vision and current delivery plan.")
            add("Make only the smallest coherent, reversible change and add regression coverage.")
            add("Run required repository validation; preserve all failing evidence and do not weaken tests.")
            reflection.nextActions.forEach { add(it.take(600)) }
        }.distinct().take(12)

        val risks = reflection.constraints.map { it.take(500) }.distinct().take(8)
        val unresolved = reflection.evidenceGaps.map { it.take(500) }.distinct().take(8)
        val logicalKey = "self-study:" + sourceRevision + ":" + sha256(intendedOutcome)

        return outbox.enqueue(
            DevelopmentRequestDraft(
                intendedOutcome = intendedOutcome.take(4_000),
                evidence = evidence,
                acceptanceCriteria = acceptanceCriteria,
                risks = risks,
                rollbackExpectation = "Keep the current production implementation unchanged until an isolated candidate passes independent CI and target-device verification; retain a rollback path.",
                unresolvedQuestions = unresolved,
                sourceRevision = sourceRevision,
                logicalKey = logicalKey,
                privacyStatus = "approved",
                privacyReviewedBy = "friday-model-free-structural-filter-v1",
                aggregateRuntimeEvidenceEnabled = false,
                aggregateRuntimeEvidenceScope = "none"
            )
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
