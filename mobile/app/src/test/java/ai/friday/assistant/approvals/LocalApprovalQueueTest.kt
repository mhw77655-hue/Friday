package ai.friday.assistant.approvals

import ai.friday.assistant.humancore.store.FileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Approval queue behavior: requests enter as PENDING, decisions route to
 * APPROVED/DENIED and leave the pending feed, double-decisions are rejected,
 * and history survives a simulated restart.
 */
class LocalApprovalQueueTest {

    private fun tempDir(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "approvals-test-${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }

    private fun queue(dir: File): LocalApprovalQueue = LocalApprovalQueue(
        FileStorage(dir),
        CoroutineScope(Dispatchers.Default)
    )

    /** Stores load their persisted state on an async init coroutine; wait for it. */
    private suspend fun awaitCondition(timeoutMs: Long = 5000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) break
            kotlinx.coroutines.delay(10)
        }
    }

    @Test
    fun `requestApproval creates a pending request with a future expiry`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval(
            taskId = "task-1",
            capability = "SHELL_EXEC",
            riskLevel = RiskLevel.HIGH,
            description = "Delete temp files",
            arguments = mapOf("path" to "/tmp/x"),
            requestedBy = "test",
            expiresInMs = 60_000
        )
        assertEquals(ApprovalStatus.PENDING, req.status)
        assertTrue("expiry must be in the future", req.expiresAt > System.currentTimeMillis())
        assertTrue("request must appear in pending feed", q.pendingApprovals.value.any { it.id == req.id })
    }

    @Test
    fun `approve routes the request to APPROVED and leaves pending`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval("t1", "SHELL_EXEC", RiskLevel.HIGH, "d", emptyMap(), "test")
        assertTrue(q.approve(req.id, "user").isSuccess)
        val updated = q.getApproval(req.id)!!
        assertEquals(ApprovalStatus.APPROVED, updated.status)
        assertEquals("user", updated.decidedBy)
        assertTrue(q.pendingApprovals.value.none { it.id == req.id })
    }

    @Test
    fun `deny routes the request to DENIED with a reason`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval("t1", "SHELL_EXEC", RiskLevel.HIGH, "d", emptyMap(), "test")
        assertTrue(q.deny(req.id, "user", "Nope").isSuccess)
        val updated = q.getApproval(req.id)!!
        assertEquals(ApprovalStatus.DENIED, updated.status)
        assertEquals("user", updated.decidedBy)
        assertEquals(ApprovalDecision.DENY, updated.decision)
        assertEquals("Nope", updated.decisionReason)
    }

    @Test
    fun `a second decision on the same request is rejected`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval("t1", "SHELL_EXEC", RiskLevel.HIGH, "d", emptyMap(), "test")
        assertTrue(q.approve(req.id, "user").isSuccess)
        assertTrue("re-deciding an already-decided request must fail", q.approve(req.id, "user").isFailure)
    }

    @Test
    fun `deciding an unknown request fails cleanly`() = runBlocking {
        val q = queue(tempDir())
        assertTrue(q.approve("approval-does-not-exist", "user").isFailure)
    }


    @Test
    fun `expired approval cannot be approved and is durably expired`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval("t-exp", "PACKAGE_DISABLE", RiskLevel.CRITICAL, "Disable app", emptyMap(), "test", expiresInMs = 1)
        kotlinx.coroutines.delay(5)

        assertTrue("expired request must not be approved", q.approve(req.id, "owner").isFailure)
        val updated = q.getApproval(req.id)!!
        assertEquals(ApprovalStatus.EXPIRED, updated.status)
        assertEquals(ApprovalDecision.EXPIRE, updated.decision)
    }

    @Test
    fun `concurrent approve and deny produce exactly one terminal decision`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval("t-race", "PACKAGE_DISABLE", RiskLevel.CRITICAL, "Disable app", emptyMap(), "test")

        val results = listOf(
            async { q.approve(req.id, "owner") },
            async { q.deny(req.id, "owner", "Not now") }
        ).awaitAll()

        assertEquals("only one decision may win", 1, results.count { it.isSuccess })
        val updated = q.getApproval(req.id)!!
        assertTrue(updated.status == ApprovalStatus.APPROVED || updated.status == ApprovalStatus.DENIED)
        assertNotNull(updated.decidedAt)
    }

    @Test
    fun `approvals survive a simulated restart`() = runBlocking {
        val dir = tempDir()
        val q1 = queue(dir)
        val req = q1.requestApproval("t1", "SHELL_EXEC", RiskLevel.HIGH, "d", emptyMap(), "test")

        val q2 = queue(dir)
        awaitCondition { q2.approvals.value.any { it.id == req.id } }
        val restored = q2.approvals.value.first { it.id == req.id }
        assertEquals("d", restored.description)
        assertEquals(ApprovalStatus.PENDING, restored.status)
    }

    @Test
    fun `exact approved target is consumed once and remains consumed after restart`() = runBlocking {
        val dir = tempDir()
        val q = queue(dir)
        val args = mapOf(
            "operation" to "uninstall_for_user",
            "package_name" to "com.example.app",
            "user_id" to "0",
            "preserve_data" to "true"
        )
        val req = q.requestApproval(
            taskId = "package-action-1",
            capability = "android.package_management",
            riskLevel = RiskLevel.CRITICAL,
            description = "Uninstall com.example.app for Android user 0 while preserving data",
            arguments = args,
            requestedBy = "Friday"
        )
        assertTrue(q.approve(req.id, "owner").isSuccess)

        assertTrue(q.consumeApproved(
            req.id, "package-action-1", "android.package_management", args
        ))
        assertEquals(ApprovalStatus.CONSUMED, q.getApproval(req.id)!!.status)

        val restoredQueue = queue(dir)
        awaitCondition { restoredQueue.approvals.value.any { it.id == req.id } }
        assertEquals(ApprovalStatus.CONSUMED, restoredQueue.getApproval(req.id)!!.status)
        assertTrue("a consumed approval must not be replayable", !restoredQueue.consumeApproved(
            req.id, "package-action-1", "android.package_management", args
        ))
    }

    @Test
    fun `approval binding rejects changed operation package profile task and capability`() = runBlocking {
        val q = queue(tempDir())
        val args = mapOf(
            "operation" to "uninstall_for_user",
            "package_name" to "com.example.app",
            "user_id" to "0",
            "preserve_data" to "true"
        )
        val req = q.requestApproval(
            taskId = "package-action-2",
            capability = "android.package_management",
            riskLevel = RiskLevel.CRITICAL,
            description = "Exact package action",
            arguments = args,
            requestedBy = "Friday"
        )
        assertTrue(q.approve(req.id, "owner").isSuccess)
        assertTrue(!q.consumeApproved(
            req.id, "package-action-2", "android.package_management", args + ("package_name" to "com.other.app")
        ))
        assertTrue(!q.consumeApproved(
            req.id, "package-action-2", "android.package_management", args + ("user_id" to "10")
        ))
        assertTrue(!q.consumeApproved(
            req.id, "package-action-2", "android.package_management", args + ("operation" to "disable_for_user")
        ))
        assertTrue(!q.consumeApproved(
            req.id, "different-task", "android.package_management", args
        ))
        assertTrue(!q.consumeApproved(
            req.id, "package-action-2", "android.other_capability", args
        ))
        assertEquals(ApprovalStatus.APPROVED, q.getApproval(req.id)!!.status)
        assertTrue(q.consumeApproved(
            req.id, "package-action-2", "android.package_management", args
        ))
    }

    @Test
    fun `pending expired and system decisions cannot be consumed`() = runBlocking {
        val q = queue(tempDir())
        val args = mapOf(
            "operation" to "force_stop",
            "package_name" to "com.example.app",
            "user_id" to "0"
        )
        val pending = q.requestApproval(
            "task-pending", "android.package_management", RiskLevel.HIGH, "pending", args, "Friday"
        )
        assertTrue(!q.consumeApproved(pending.id, pending.taskId, pending.capability, args))

        val expired = q.requestApproval(
            "task-expired", "android.package_management", RiskLevel.HIGH, "expired", args, "Friday",
            expiresInMs = 60_000
        )
        assertTrue(q.approve(expired.id, "owner").isSuccess)
        assertTrue(!q.consumeApproved(
            expired.id, expired.taskId, expired.capability, args, nowEpochMs = expired.expiresAt
        ))
        assertEquals(ApprovalStatus.EXPIRED, q.getApproval(expired.id)!!.status)

        val system = q.requestApproval(
            "task-system", "android.package_management", RiskLevel.HIGH, "system", args, "Friday"
        )
        assertTrue(q.approve(system.id, "system").isSuccess)
        assertTrue(!q.consumeApproved(system.id, system.taskId, system.capability, args))
    }



    @Test
    fun `approval target is snapshotted and cannot be changed through caller map aliasing`() = runBlocking {
        val q = queue(tempDir())
        val callerArguments = mutableMapOf<String, Any>(
            "operation" to "uninstall_for_user",
            "package_name" to "com.example.app",
            "user_id" to "0",
            "preserve_data" to "true"
        )
        val approvedTarget = mapOf(
            "operation" to "uninstall_for_user",
            "package_name" to "com.example.app",
            "user_id" to "0",
            "preserve_data" to "true"
        )
        val req = q.requestApproval(
            taskId = "package-action-alias",
            capability = "android.package_management",
            riskLevel = RiskLevel.CRITICAL,
            description = "Immutable target binding",
            arguments = callerArguments,
            requestedBy = "Friday"
        )
        // A caller retaining the original MutableMap must not be able to rewrite
        // what the owner approved after the approval record has been created.
        callerArguments["package_name"] = "com.attacker.replacement"
        assertTrue(q.approve(req.id, "owner").isSuccess)
        assertTrue(q.consumeApproved(
            req.id, "package-action-alias", "android.package_management", approvedTarget
        ))
    }



    @Test
    fun `unknown persisted approval state fails closed instead of becoming pending`() = runBlocking {
        val q = queue(tempDir())
        val req = q.requestApproval(
            "task-unknown", "android.package_management", RiskLevel.CRITICAL,
            "unknown state", mapOf("package_name" to "com.example.app"), "Friday"
        )
        val unknownState = org.json.JSONObject(req.toJson().toString())
            .put("status", "FUTURE_OR_CONSUMED_STATE")
        val restored = ApprovalRequest.fromJson(unknownState)

        assertEquals(ApprovalStatus.EXPIRED, restored.status)
        assertTrue(!q.consumeApproved(
            req.id, req.taskId, req.capability, mapOf("package_name" to "com.example.app")
        ))
    }


}
