package ai.friday.assistant.diagnostics

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FridayTaskProposalTest {
    private val now = 1_800_000_000_000L
    private val revision = "a".repeat(40)

    private fun valid(): JSONObject = JSONObject()
        .put("task_id", "chatgpt-" + "b".repeat(32))
        .put("task_key", "objective-186-phase-1")
        .put("goal", "  Build a bounded proposal path  ")
        .put("instructions", "Persist the task and wait for owner review.")
        .put("acceptance_criteria", JSONArray()
            .put("The proposal is persisted")
            .put("The proposal requires owner approval"))
        .put("source_revision", revision)
        .put("created_at_epoch_ms", now)
        .put("expires_at_epoch_ms", now + 60 * 60 * 1000L)

    @Test
    fun acceptsExactBoundedProposalAndBuildRevision() {
        val parsed = FridayTaskProposal.parse(valid(), revision, now)
        assertEquals("Build a bounded proposal path", parsed.goal)
        assertEquals("chatgpt-" + "b".repeat(32), parsed.taskId)
        assertEquals(revision, parsed.inboxArguments()["source_revision"])
    }

    @Test
    fun inboxIdentityIsStableAcrossDeliveryRetryTimestamps() {
        val first = FridayTaskProposal.parse(valid(), revision, now)
        // Delivery creation time may differ slightly on retry; the expiry
        // boundary is part of the proposal's stable content and must not change.
        val retryJson = valid().put("created_at_epoch_ms", now + 5_000L)
        val retry = FridayTaskProposal.parse(retryJson, revision, now + 5_000L)
        assertEquals(first.taskId, retry.taskId)
        assertEquals(first.inboxArguments(), retry.inboxArguments())
        assertEquals("Delivery creation time is not part of proposal identity.", first.identitySha256(), retry.identitySha256())
        assertEquals(first.identitySha256(), FridayTaskProposal.identitySha256(valid()))
        val changedExpiry = FridayTaskProposal.parse(
            valid().put("expires_at_epoch_ms", now + 2 * 60 * 60 * 1000L),
            revision,
            now
        )
        assertNotEquals(first.identitySha256(), changedExpiry.identitySha256())
    }

    @Test
    fun acceptsQueuedProposalUntilItsBoundExpiryEvenAfterThirtySeconds() {
        val delayedNow = now + 10 * 60 * 1000L
        val parsed = FridayTaskProposal.parse(valid(), revision, delayedNow)
        assertEquals(now, parsed.createdAtEpochMs)
        assertEquals(now + 60 * 60 * 1000L, parsed.expiresAtEpochMs)
    }

    @Test
    fun rejectsUnknownFieldsAndMismatchedBuildRevision() {
        assertThrows(IllegalArgumentException::class.java) {
            FridayTaskProposal.parse(valid().put("shell", "unsafe"), revision, now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FridayTaskProposal.parse(valid(), "c".repeat(40), now)
        }
    }

    @Test
    fun rejectsExpiredAndMalformedProposals() {
        assertThrows(IllegalArgumentException::class.java) {
            FridayTaskProposal.parse(
                valid().put("expires_at_epoch_ms", now),
                revision,
                now
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            FridayTaskProposal.parse(
                valid().put("acceptance_criteria", JSONArray()),
                revision,
                now
            )
        }
    }
}
