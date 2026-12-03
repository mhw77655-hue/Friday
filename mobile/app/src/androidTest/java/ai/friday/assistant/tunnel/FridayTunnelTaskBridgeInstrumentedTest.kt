package ai.friday.assistant.tunnel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class FridayTunnelTaskBridgeInstrumentedTest {
    @Test
    fun directProposalIsImportedOnceIntoCanonicalInboxAndOnlyStatusLeavesTheApp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val taskId = "chatgpt-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        val now = System.currentTimeMillis()
        val expiresAt = now + 60L * 60L * 1000L
        val root = File(context.filesDir.canonicalFile, "friday-tunnel/task-inbox")
        val pending = File(root, "pending").apply { mkdirs() }
        val statusDirectory = File(root, "status").apply { mkdirs() }
        val proposalFile = File(pending, "$taskId.json")
        val proposal = JSONObject()
            .put("task_id", taskId)
            .put("task_key", "friday.direct-tunnel.instrumentation")
            .put("goal", "Verify direct task intake")
            .put("instructions", "Import this bounded proposal and wait for owner approval.")
            .put("acceptance_criteria", JSONArray()
                .put("The proposal is in the canonical local inbox")
                .put("No action executes before owner approval"))
            .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
            .put("created_at_epoch_ms", now)
            .put("expires_at_epoch_ms", expiresAt)
        proposalFile.writeText(proposal.toString(), Charsets.UTF_8)

        val inbox = LocalTaskInbox.create(context)
        inbox.awaitReady()
        try {
            FridayTunnelTaskBridge.importPendingOnce(context, inbox)
            val imported = inbox.getTask(taskId)
            assertTrue("the direct proposal must be durably imported", imported != null)
            assertEquals(InboxTaskStatus.WAITING_APPROVAL, imported!!.status)
            assertTrue(imported.requiresApproval)
            assertEquals("chatgpt-cloud", imported.source)
            assertEquals("review_external_agent_proposal", imported.capability)
            assertEquals(expiresAt, (imported.arguments["expires_at_epoch_ms"] as Number).toLong())
            assertFalse("the transport receipt is removed only after inbox persistence", proposalFile.exists())

            val statusFile = File(statusDirectory, "$taskId.json")
            assertTrue("a bounded status projection must be written", statusFile.isFile)
            val status = JSONObject(statusFile.readText())
            assertEquals(taskId, status.getString("task_id"))
            assertEquals("WAITING_APPROVAL", status.getString("status"))
            assertEquals(64, status.getString("proposal_sha256").length)
            assertFalse(status.has("goal"))
            assertFalse(status.has("instructions"))
            assertFalse(status.has("api_key"))

            // Simulate a duplicate transport delivery after the first receipt
            // has been removed. submitOnce must return the same canonical task.
            proposalFile.writeText(proposal.toString(), Charsets.UTF_8)
            FridayTunnelTaskBridge.importPendingOnce(context, inbox)
            assertEquals(1, inbox.listTasks().count { it.id == taskId })
            assertEquals(InboxTaskStatus.WAITING_APPROVAL, inbox.getTask(taskId)?.status)
            assertFalse(proposalFile.exists())
        } finally {
            proposalFile.delete()
            File(statusDirectory, "$taskId.json").delete()
        }
    }

    @Test
    fun expiredDirectProposalIsRecordedAsExpiredAndNeverEntersInbox() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val taskId = "chatgpt-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        val now = System.currentTimeMillis()
        val root = File(context.filesDir.canonicalFile, "friday-tunnel/task-inbox")
        val pending = File(root, "pending").apply { mkdirs() }
        val statusDirectory = File(root, "status").apply { mkdirs() }
        val proposalFile = File(pending, "$taskId.json")
        val proposal = JSONObject()
            .put("task_id", taskId)
            .put("task_key", "friday.direct-tunnel.expired")
            .put("goal", "This proposal has expired")
            .put("instructions", "Do not import or execute this proposal.")
            .put("acceptance_criteria", JSONArray().put("Expired proposals are rejected"))
            .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
            .put("created_at_epoch_ms", now - 5_000L)
            .put("expires_at_epoch_ms", now - 1L)
        proposalFile.writeText(proposal.toString(), Charsets.UTF_8)

        val inbox = LocalTaskInbox.create(context)
        inbox.awaitReady()
        try {
            FridayTunnelTaskBridge.importPendingOnce(context, inbox)
            assertEquals(null, inbox.getTask(taskId))
            assertFalse(proposalFile.exists())
            val status = JSONObject(File(statusDirectory, "$taskId.json").readText())
            assertEquals("EXPIRED", status.getString("status"))
            assertEquals("proposal_expired", status.getString("failure_code"))
        } finally {
            proposalFile.delete()
            File(statusDirectory, "$taskId.json").delete()
        }
    }

    @Test
    fun expiredApprovalProposalsAreReclaimedBeforeInboxCapacityRejectsNewDiagnostics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inbox = LocalTaskInbox.create(context)
        inbox.awaitReady()
        val now = System.currentTimeMillis()
        val expiredIds = (0 until 128).map {
            "chatgpt-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        }
        val taskId = "chatgpt-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        val root = File(context.filesDir.canonicalFile, "friday-tunnel/task-inbox")
        val pending = File(root, "pending").apply { mkdirs() }
        val statuses = File(root, "status").apply { mkdirs() }
        val proposalFile = File(pending, "$taskId.json")

        expiredIds.forEach { expiredId ->
            inbox.submitOnce(
                id = expiredId,
                source = "chatgpt-cloud",
                description = "Expired diagnostic proposal",
                capability = "review_external_agent_proposal",
                arguments = mapOf(
                    "expires_at_epoch_ms" to now - 1L,
                    "proposal_sha256" to "a".repeat(64)
                ),
                requiresApproval = true,
                createdAtEpochMs = now - 3_600_000L
            )
        }
        val proposal = JSONObject()
            .put("task_id", taskId)
            .put("task_key", "friday.direct-tunnel.capacity-recovery")
            .put("goal", "Verify task inbox capacity recovery")
            .put("instructions", "Import after expired approval proposals are reclaimed.")
            .put("acceptance_criteria", JSONArray().put("New proposal enters the canonical inbox"))
            .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
            .put("created_at_epoch_ms", now)
            .put("expires_at_epoch_ms", now + 60L * 60L * 1000L)
        proposalFile.writeText(proposal.toString(), Charsets.UTF_8)

        try {
            FridayTunnelTaskBridge.importPendingOnce(context, inbox)
            assertEquals(InboxTaskStatus.WAITING_APPROVAL, inbox.getTask(taskId)?.status)
            expiredIds.forEach { expiredId ->
                val expired = inbox.getTask(expiredId)
                assertEquals(InboxTaskStatus.FAILED, expired?.status)
                assertEquals("expired", expired?.result?.get("decision"))
            }
            assertFalse(proposalFile.exists())
            assertTrue(File(statuses, "$taskId.json").isFile)
        } finally {
            proposalFile.delete()
            File(statuses, "$taskId.json").delete()
        }
    }
}
