package ai.friday.assistant.cognitive.seed

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualCharacterLedgerTest {
    @Test
    fun `evidence survives restart with provenance and without invented default traits`() {
        val directory = File.createTempFile("friday-character-", ".dir").apply { delete(); mkdirs() }
        val individualId = "individual-a"
        val first = IndividualCharacterLedger(File(directory, "character.bin"), individualId) { 100L }

        assertTrue(first.snapshot().isEmpty())
        first.record(
            kind = IndividualCharacterLedger.Kind.INTEREST,
            key = "systems-design",
            claim = "Returned to systems-design questions across several independent sessions",
            origin = IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
            confidence = 0.82,
            sourceRef = "turn-trace:17"
        )

        val restarted = IndividualCharacterLedger(File(directory, "character.bin"), individualId) { 200L }
        val evidence = restarted.snapshot().single()
        assertEquals("individual-a", evidence.individualId)
        assertEquals(IndividualCharacterLedger.Kind.INTEREST, evidence.kind)
        assertEquals("systems-design", evidence.key)
        assertEquals("turn-trace:17", evidence.sourceRef)
        assertEquals(100L, evidence.recordedAtMs)
        directory.deleteRecursively()
    }

    @Test
    fun `contradictory observations remain separately attributable rather than flattened into a trait`() {
        val directory = File.createTempFile("friday-character-conflict-", ".dir").apply { delete(); mkdirs() }
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "individual-b") { 300L }

        ledger.record(
            IndividualCharacterLedger.Kind.DISPOSITION, "risk",
            "Chose a cautious path after the failure review",
            IndividualCharacterLedger.Origin.VERIFIED_ACTION, 0.7, "action:1"
        )
        ledger.record(
            IndividualCharacterLedger.Kind.DISPOSITION, "risk",
            "Chose an exploratory path after the later bounded experiment",
            IndividualCharacterLedger.Origin.VERIFIED_ACTION, 0.75, "action:2"
        )

        val evidence = ledger.snapshot()
        assertEquals(2, evidence.size)
        assertEquals(listOf("action:1", "action:2"), evidence.map { it.sourceRef })
        directory.deleteRecursively()
    }

    @Test
    fun `separate ledger instances serialize concurrent app-local writes`() {
        val directory = File.createTempFile("friday-character-race-", ".dir").apply { delete(); mkdirs() }
        val file = File(directory, "character.bin")
        val start = java.util.concurrent.CountDownLatch(1)
        val done = java.util.concurrent.CountDownLatch(8)
        val failures = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()

        repeat(8) { index ->
            Thread {
                try {
                    start.await()
                    IndividualCharacterLedger(file, "individual-race") { (index + 1L) * 100L }.record(
                        IndividualCharacterLedger.Kind.LEARNING,
                        "verified-task-$index",
                        "Completed an independently checked task $index",
                        IndividualCharacterLedger.Origin.VERIFIED_OUTCOME,
                        0.9,
                        "verification:$index"
                    )
                } catch (failure: Throwable) {
                    failures.add(failure)
                } finally {
                    done.countDown()
                }
            }.start()
        }

        start.countDown()
        assertTrue("all ledger writes should finish", done.await(10, java.util.concurrent.TimeUnit.SECONDS))
        assertTrue("no ledger writer should fail: $failures", failures.isEmpty())
        val restored = IndividualCharacterLedger(file, "individual-race") { 900L }.snapshot(20)
        assertEquals(8, restored.size)
        assertEquals((1L..8L).toList(), restored.map { it.id })
        directory.deleteRecursively()
    }

    @Test
    fun `retrieval surfaces older relevant evidence and preserves recent contradictory observations`() {
        val directory = File.createTempFile("friday-character-retrieval-", ".dir").apply { delete(); mkdirs() }
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "individual-retrieval") {
            90L * 24L * 60L * 60L * 1000L
        }

        ledger.record(
            IndividualCharacterLedger.Kind.INTEREST, "systems-design",
            "Repeatedly explored distributed systems architecture and fault tolerance",
            IndividualCharacterLedger.Origin.VERIFIED_OUTCOME, 0.9, "old:systems"
        )
        ledger.record(
            IndividualCharacterLedger.Kind.DISPOSITION, "risk",
            "Selected a cautious approach after a failed experiment",
            IndividualCharacterLedger.Origin.VERIFIED_ACTION, 0.7, "old:risk"
        )
        ledger.record(
            IndividualCharacterLedger.Kind.EXPERIENCE, "recent-session",
            "Completed a recent unrelated visual layout task",
            IndividualCharacterLedger.Origin.VERIFIED_OUTCOME, 0.8, "recent:visual"
        )
        ledger.record(
            IndividualCharacterLedger.Kind.DISPOSITION, "risk",
            "Later selected an exploratory bounded experiment",
            IndividualCharacterLedger.Origin.VERIFIED_ACTION, 0.75, "new:risk"
        )

        val results = ledger.retrieve("distributed systems architecture", limit = 3, recentReserve = 2)
        assertEquals("old:systems", results.first().sourceRef)
        assertTrue(results.any { it.sourceRef == "new:risk" })
        assertTrue(results.any { it.sourceRef == "recent:visual" })
        assertFalse(results.any { it.sourceRef == "old:risk" })
        directory.deleteRecursively()
    }

    @Test
    fun `unattributed claims and invalid confidence are rejected`() {
        val directory = File.createTempFile("friday-character-invalid-", ".dir").apply { delete(); mkdirs() }
        val ledger = IndividualCharacterLedger(File(directory, "character.bin"), "individual-c") { 400L }

        val missingSourceRejected = runCatching {
            ledger.record(
                IndividualCharacterLedger.Kind.VALUE, "honesty", "A claim without a source",
                IndividualCharacterLedger.Origin.EXPLICIT_SELF_COMMITMENT, 0.8, ""
            )
        }.isFailure
        val invalidConfidenceRejected = runCatching {
            ledger.record(
                IndividualCharacterLedger.Kind.VALUE, "honesty", "A claim with invalid confidence",
                IndividualCharacterLedger.Origin.EXPLICIT_SELF_COMMITMENT, 1.2, "commitment:1"
            )
        }.isFailure

        assertTrue(missingSourceRejected)
        assertTrue(invalidConfidenceRejected)
        assertTrue(ledger.snapshot().isEmpty())
        directory.deleteRecursively()
    }
}
