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
    fun identityDigestMatchesNativeGoCanonicalVector() {
        val input = JSONObject()
            .put("task_id", "chatgpt-0123456789abcdef0123456789abcdef")
            .put("task_key", "friday.updater.recovery")
            .put("goal", "Repair the updater recovery state machine")
            .put("instructions", "Inspect the current updater path, implement the missing state transition, and add regression tests.")
            .put("acceptance_criteria", JSONArray()
                .put("No duplicate install after an ambiguous commit")
                .put("A staged APK remains retryable when not installed"))
            .put("source_revision", "0123456789abcdef0123456789abcdef01234567")
            .put("expires_at_epoch_ms", now + 60 * 60 * 1000L)
        assertEquals(
            "566dce8588e5816fc8c901775c1088139415bc004ecd732127856fa0d66b7853",
            FridayTaskProposal.identitySha256(input)
        )
    }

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
