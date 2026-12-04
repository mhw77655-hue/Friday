package ai.friday.assistant.cognitive.seed

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterReflectionGateTest {
    @Test
    fun `validates exact quotes from distinct ledger records but keeps proposal provisional`() {
        val directory = tempDirectory()
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "friday-1") { 10_000L }
        val first = ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "capability:notes:save",
            claim = "Friday completed saving a note and an independent postcondition check verified the result.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:1"
        )
        val second = ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "capability:notes:save",
            claim = "Friday completed saving a second note and an independent postcondition check verified the result.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:2"
        )
        val gate = CharacterReflectionGate(ledger, "friday-1")
        val candidate = CharacterReflectionGate.Candidate(
            candidateId = "reflection-1",
            kind = IndividualCharacterLedger.Kind.DISPOSITION,
            key = "careful-note-taking",
            claim = "Friday has demonstrated care in preserving note-taking outcomes across separate verified tasks.",
            proposedConfidence = 0.91,
            sources = listOf(
                CharacterReflectionGate.SourceQuote("event:1", "independent postcondition check verified the result"),
                CharacterReflectionGate.SourceQuote("event:2", "independent postcondition check verified the result")
            )
        )

        val validation = gate.validate(candidate, nowMs = 20_000L)
        assertTrue(validation is CharacterReflectionGate.Validation.Accepted)
        val accepted = (validation as CharacterReflectionGate.Validation.Accepted).candidate
        assertEquals(listOf(first.id, second.id), accepted.sourceEvidenceIds)
        assertTrue(ledger.snapshot().none { it.origin == IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION })

        val rejectedReview = CharacterReflectionReviewDecision(
            approved = false,
            authority = CharacterReflectionReviewAuthority.OWNER,
            decisionRef = "owner-review-1"
        )
        assertNull(gate.applyReview(accepted, rejectedReview))
        assertTrue(ledger.snapshot().none { it.origin == IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION })

        val approvedReview = rejectedReview.copy(approved = true, decisionRef = "owner-review-2")
        var unauthorizedWriteRejected = false
        try {
            gate.applyReview(accepted, approvedReview)
        } catch (_: IllegalArgumentException) {
            unauthorizedWriteRejected = true
        }
        assertTrue(unauthorizedWriteRejected)
        assertTrue(ledger.snapshot().none { it.origin == IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION })

        val trustedGate = CharacterReflectionGate(ledger, "friday-1") { decision ->
            decision.authority == CharacterReflectionReviewAuthority.OWNER &&
                decision.decisionRef == "owner-review-2"
        }
        val trustedValidation = trustedGate.validate(candidate, nowMs = 20_000L)
        val trustedCandidate = (trustedValidation as CharacterReflectionGate.Validation.Accepted).candidate
        val recorded = trustedGate.applyReview(trustedCandidate, approvedReview)!!
        assertEquals(IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION, recorded.origin)
        assertEquals(0.85, recorded.confidence, 0.0)
        assertTrue(recorded.sourceRef.contains("owner"))
        directory.deleteRecursively()
    }

    @Test
    fun `rejects fabricated quotes and unregistered sources`() {
        val directory = tempDirectory()
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "friday-1") { 10_000L }
        ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "verified-task",
            claim = "Friday completed a verified task.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:1"
        )
        ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "verified-task",
            claim = "Friday completed another verified task.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:2"
        )
        val gate = CharacterReflectionGate(ledger, "friday-1")
        val base = CharacterReflectionGate.Candidate(
            candidateId = "reflection-2",
            kind = IndividualCharacterLedger.Kind.VALUE,
            key = "reliability",
            claim = "Friday appears to value reliable completion.",
            proposedConfidence = 0.7,
            sources = listOf(
                CharacterReflectionGate.SourceQuote("event:1", "completed a verified task"),
                CharacterReflectionGate.SourceQuote("event:2", "completed another verified task")
            )
        )

        val fabricated = base.copy(sources = base.sources.toMutableList().also {
            it[0] = it[0].copy(exactQuote = "Friday is always reliable")
        })
        assertTrue(gate.validate(fabricated, 20_000L) is CharacterReflectionGate.Validation.Rejected)

        val missingSource = base.copy(sources = base.sources.toMutableList().also {
            it[1] = it[1].copy(sourceRef = "event:not-real")
        })
        assertTrue(gate.validate(missingSource, 20_000L) is CharacterReflectionGate.Validation.Rejected)
        assertFalse(gate.validate(base.copy(sources = listOf(base.sources.first(), base.sources.first())), 20_000L)
            is CharacterReflectionGate.Validation.Accepted)
        assertTrue(ledger.snapshot().none { it.origin == IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION })
        directory.deleteRecursively()
    }

    @Test
    fun `rejects circular citations to prior self reflections`() {
        val directory = tempDirectory()
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "friday-1") { 10_000L }
        ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "verified-task",
            claim = "Friday completed a verified task.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:1"
        )
        ledger.record(
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "verified-task",
            claim = "Friday completed another verified task.",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 1.0,
            sourceRef = "event:2"
        )
        ledger.record(
            kind = IndividualCharacterLedger.Kind.DISPOSITION,
            key = "reliability",
            claim = "Friday seems reliable based on prior reflection.",
            origin = IndividualCharacterLedger.Origin.REVIEWED_SELF_REFLECTION,
            confidence = 0.7,
            sourceRef = "reflection:prior"
        )
        val gate = CharacterReflectionGate(ledger, "friday-1")
        val candidate = CharacterReflectionGate.Candidate(
            candidateId = "reflection-circular",
            kind = IndividualCharacterLedger.Kind.VALUE,
            key = "reliability",
            claim = "Friday values reliability.",
            proposedConfidence = 0.7,
            sources = listOf(
                CharacterReflectionGate.SourceQuote("event:1", "completed a verified task"),
                CharacterReflectionGate.SourceQuote("reflection:prior", "seems reliable based on prior reflection")
            )
        )
        assertTrue(gate.validate(candidate, 20_000L) is CharacterReflectionGate.Validation.Rejected)
        directory.deleteRecursively()
    }

    @Test
    fun `rejects reflection proposals that try to author experiences or learning`() {
        val directory = tempDirectory()
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "friday-1") { 10_000L }
        val gate = CharacterReflectionGate(ledger, "friday-1")
        val candidate = CharacterReflectionGate.Candidate(
            candidateId = "reflection-3",
            kind = IndividualCharacterLedger.Kind.EXPERIENCE,
            key = "fabricated-event",
            claim = "Friday did something.",
            proposedConfidence = 1.0,
            sources = listOf(
                CharacterReflectionGate.SourceQuote("event:1", "quote one"),
                CharacterReflectionGate.SourceQuote("event:2", "quote two")
            )
        )
        assertTrue(gate.validate(candidate, 20_000L) is CharacterReflectionGate.Validation.Rejected)
        assertTrue(ledger.snapshot().isEmpty())
        directory.deleteRecursively()
    }

    private fun tempDirectory(): File =
        File.createTempFile("friday-reflection-gate-", ".dir").apply {
            delete()
            mkdirs()
        }
}
