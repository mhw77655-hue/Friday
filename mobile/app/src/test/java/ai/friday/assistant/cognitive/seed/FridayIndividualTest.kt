package ai.friday.assistant.cognitive.seed

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayIndividualTest {

    @Test
    fun `identity and visual morphology survive a new app runtime`() {
        val directory = File.createTempFile("friday-individual-", ".dir").apply {
            delete()
            mkdirs()
        }
        val first = FridayIndividual(directory) { 1234L }
        val firstIdentity = first.identity
        first.recordExperience("a novel local experience")

        val restarted = FridayIndividual(directory) { 9999L }

        assertEquals("Friday", restarted.identity.name)
        assertEquals(firstIdentity.id, restarted.identity.id)
        assertEquals(firstIdentity.createdAtMs, restarted.identity.createdAtMs)
        assertEquals(firstIdentity.morphologySeed, restarted.identity.morphologySeed)
        assertEquals(1, restarted.experience.experienceCount())
        directory.deleteRecursively()
    }

    @Test
    fun `only independently verified capability outcomes enter Friday's own history`() {
        val directory = File.createTempFile("friday-verified-history-", ".dir").apply { delete(); mkdirs() }
        val individual = FridayIndividual(directory) { 500L }

        val unverified = ai.friday.assistant.cognitive.capability.CapabilityEvidence(
            capabilityId = "notes",
            operation = "save",
            outcome = ai.friday.assistant.cognitive.capability.EvidenceOutcome.SUCCEEDED,
            observedAtMs = 500L,
            source = "capability-executor",
            verified = false,
            eventId = "event-unverified"
        )
        val verified = unverified.copy(verified = true, eventId = "event-verified")

        assertFalse(individual.recordVerifiedCapabilityOutcome(unverified))
        assertTrue(individual.character.snapshot().isEmpty())
        assertTrue(individual.recordVerifiedCapabilityOutcome(verified))
        assertEquals("event-verified", individual.character.snapshot().single().sourceRef)
        assertEquals(IndividualCharacterLedger.Kind.EXPERIENCE, individual.character.snapshot().single().kind)
        assertTrue(individual.recordVerifiedCapabilityOutcome(verified))
        assertEquals("one event is recorded once", 1, individual.character.snapshot().size)

        val failed = verified.copy(
            outcome = ai.friday.assistant.cognitive.capability.EvidenceOutcome.FAILED,
            eventId = "event-failed"
        )
        assertFalse(individual.recordVerifiedCapabilityOutcome(failed))
        assertEquals(1, individual.character.snapshot().size)
        directory.deleteRecursively()
    }

    @Test
    fun `only repeated independently verified capability knowledge is promoted to durable learning`() {
        val directory = File.createTempFile("friday-capability-learning-", ".dir").apply { delete(); mkdirs() }
        val individual = FridayIndividual(directory) { 10_000L }
        val ledger = ai.friday.assistant.cognitive.capability.CapabilityEvidenceLedger(directory) { 10_000L }

        val first = ai.friday.assistant.cognitive.capability.CapabilityEvidence(
            capabilityId = "notes", operation = "save", outcome = ai.friday.assistant.cognitive.capability.EvidenceOutcome.SUCCEEDED,
            observedAtMs = 1_000L, source = "capability-executor", verified = true, eventId = "event-1"
        )
        val second = first.copy(observedAtMs = 2_000L, eventId = "event-2")
        ledger.record(first)
        assertFalse(individual.recordVerifiedCapabilityLearning(ledger.knowledge().single()))
        ledger.record(second)
        val reusable = ledger.knowledge().single()
        assertTrue(reusable.reusable)
        assertTrue(individual.recordVerifiedCapabilityLearning(reusable))
        val learning = individual.character.snapshot().single()
        assertEquals(IndividualCharacterLedger.Kind.LEARNING, learning.kind)
        assertTrue(learning.claim.contains("independent verification"))
        assertEquals("capability-knowledge:notes:save:recovery-0", learning.sourceRef)

        ledger.record(second.copy(
            outcome = ai.friday.assistant.cognitive.capability.EvidenceOutcome.FAILED,
            verified = false, observedAtMs = 3_000L, eventId = "event-3"
        ))
        assertFalse(individual.recordVerifiedCapabilityLearning(ledger.knowledge().single()))
        assertEquals("a failure revokes the reusable-learning projection", 1, individual.character.snapshot().size)

        ledger.record(second.copy(observedAtMs = 4_000L, eventId = "event-4"))
        ledger.record(second.copy(observedAtMs = 5_000L, eventId = "event-5"))
        val recovered = ledger.knowledge().single()
        assertTrue(recovered.reusable)
        assertTrue(individual.recordVerifiedCapabilityLearning(recovered))
        assertEquals("recovery creates a new, separately attributable learning epoch", 2, individual.character.snapshot().size)
        assertTrue(individual.character.snapshot().last().sourceRef.endsWith("recovery-3000"))
        directory.deleteRecursively()
    }

    @Test
    fun `each newly created individual receives a distinct persistent identity`() {
        val firstDir = File.createTempFile("friday-one-", ".dir").apply { delete(); mkdirs() }
        val secondDir = File.createTempFile("friday-two-", ".dir").apply { delete(); mkdirs() }
        val first = FridayIndividual(firstDir)
        val second = FridayIndividual(secondDir)

        assertNotEquals(first.identity.id, second.identity.id)
        assertTrue(first.identity.morphologySeed != second.identity.morphologySeed ||
            first.identity.id != second.identity.id)
        firstDir.deleteRecursively()
        secondDir.deleteRecursively()
    }
    @Test
    fun `concurrent first launch creates exactly one durable individual identity`() {
        val directory = File.createTempFile("friday-first-launch-race-", ".dir").apply {
            delete()
            mkdirs()
        }
        val start = java.util.concurrent.CountDownLatch(1)
        val done = java.util.concurrent.CountDownLatch(12)
        val identities = java.util.concurrent.ConcurrentLinkedQueue<String>()
        val failures = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()

        repeat(12) {
            Thread {
                try {
                    start.await()
                    identities.add(FridayIndividual(directory) { 1234L }.identity.id)
                } catch (failure: Throwable) {
                    failures.add(failure)
                } finally {
                    done.countDown()
                }
            }.start()
        }

        start.countDown()
        assertTrue("all initializers should finish", done.await(10, java.util.concurrent.TimeUnit.SECONDS))
        assertTrue("no initializer should fail: $failures", failures.isEmpty())
        assertEquals(1, identities.toSet().size)
        assertEquals(identities.peek(), FridayIndividual(directory) { 9999L }.identity.id)
        directory.deleteRecursively()
    }

}
