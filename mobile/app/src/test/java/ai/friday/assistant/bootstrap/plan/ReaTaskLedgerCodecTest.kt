package ai.friday.assistant.bootstrap.plan

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaTaskLedgerCodecTest {

    @Test
    fun `creates owner-approved REA child objective in Objective F`() {
        val task = ReaTaskLedgerCodec.create(
            taskId = "rea-task-0001",
            targetKind = "android-apk",
            targetLocator = "package:com.example.app",
            targetSha256 = "a".repeat(64),
            workflowKind = "android",
            workflowFile = ".github/workflows/rea-investigation.yml",
            planSha256 = "b".repeat(64),
            objectiveScopeSha256 = "c".repeat(64),
            ownerApproved = true,
            nowEpochMs = 100L
        )

        assertEquals("REA_INVESTIGATION", task.getString("task_type"))
        assertEquals("F", task.getString("objective_id"))
        assertEquals("DISPATCH_PENDING", task.getString("status"))
        assertEquals("APPROVED", task.getJSONObject("owner_approval").getString("status"))
        assertEquals("android-apk", task.getJSONObject("target").getString("kind"))
        assertEquals("package:com.example.app", task.getJSONObject("target").getString("locator"))
        assertEquals(100L, task.getLong("created_at_epoch_ms"))
    }

    @Test
    fun `unapproved target is blocked before dispatch`() {
        val task = task(ownerApproved = false)

        assertEquals("BLOCKED", task.getString("status"))
        assertEquals("PENDING", task.getJSONObject("owner_approval").getString("status"))
        assertEquals("OWNER_APPROVAL_REQUIRED", task.getJSONObject("checkpoint").getString("stage"))
    }

    @Test
    fun `workflow may first be observed after it has already completed`() {
        val task = task()
        ReaTaskLedgerCodec.update(
            task = task,
            nowEpochMs = 200L,
            status = "COMPLETED",
            runId = 42L,
            headSha = "d".repeat(40),
            conclusion = "success",
            checkpoint = "VERIFIED"
        )

        assertEquals("COMPLETED", task.getString("status"))
        assertEquals(42L, task.getJSONObject("workflow").getLong("run_id"))
        assertEquals("d".repeat(40), task.getJSONObject("workflow").getString("head_sha"))
        assertEquals("VERIFIED", task.getJSONObject("checkpoint").getString("stage"))
    }

    @Test
    fun `invalid workflow head SHA is rejected`() {
        val task = task()
        val error = runCatching {
            ReaTaskLedgerCodec.update(task, nowEpochMs = 200L, headSha = "not-a-commit")
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `terminal REA task cannot be silently restarted`() {
        val task = task()
        ReaTaskLedgerCodec.update(task, nowEpochMs = 200L, status = "FAILED")

        val error = runCatching {
            ReaTaskLedgerCodec.update(task, nowEpochMs = 300L, status = "IN_PROGRESS")
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `blocked dispatch can reconcile to a terminal workflow result`() {
        val task = task()
        ReaTaskLedgerCodec.update(task, nowEpochMs = 200L, status = "BLOCKED")
        ReaTaskLedgerCodec.update(
            task,
            nowEpochMs = 300L,
            status = "COMPLETED",
            conclusion = "success"
        )

        assertEquals("COMPLETED", task.getString("status"))
        assertEquals("success", task.getJSONObject("workflow").getString("conclusion"))
    }

    @Test
    fun `multiple active investigations coexist and current selection does not discard older tasks`() {
        val first = task().put("task_id", "rea-task-0001").put("updated_at_epoch_ms", 100L)
        val second = task().put("task_id", "rea-task-0002").put("updated_at_epoch_ms", 200L)

        val current = ReaTaskLedgerCodec.current(listOf(first, second))

        assertEquals("rea-task-0002", current?.getString("task_id"))
        assertEquals("rea-task-0001", first.getString("task_id"))
        assertEquals("rea-task-0002", second.getString("task_id"))
        assertEquals("DISPATCH_PENDING", first.getString("status"))
    }

    @Test
    fun `REA child task is not a plan assessment or Builder owner kick task`() {
        assertFalse(ReaTaskLedgerCodec.isPlanAssessmentTask("REA_INVESTIGATION"))
        assertFalse(ReaTaskLedgerCodec.isBuilderOwnerKickTask("REA_INVESTIGATION"))
        assertTrue(ReaTaskLedgerCodec.isPlanAssessmentTask("OBJECTIVE_SCOPE_ASSESSMENT"))
        assertTrue(ReaTaskLedgerCodec.isBuilderOwnerKickTask("BOUNDED_DEVELOPMENT_STEP"))
    }

    @Test
    fun `REA investigations do not alter Builder objective summary state`() {
        val withoutRea = deriveObjectiveExecutionState(org.json.JSONArray())
        val withRea = org.json.JSONArray().put(task())

        assertEquals(withoutRea, deriveObjectiveExecutionState(withRea))
    }

    @Test
    fun `codec rejects non REA task updates`() {
        val task = JSONObject().put("task_type", "BOUNDED_DEVELOPMENT_STEP")
        val error = runCatching {
            ReaTaskLedgerCodec.update(task, nowEpochMs = 200L, status = "FAILED")
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    private fun task(ownerApproved: Boolean = true) = ReaTaskLedgerCodec.create(
        taskId = "rea-task-0001",
        targetKind = "website",
        targetLocator = "https://example.com",
        targetSha256 = null,
        workflowKind = "neomas",
        workflowFile = ".github/workflows/rea-neomas-investigation.yml",
        planSha256 = "b".repeat(64),
        objectiveScopeSha256 = "c".repeat(64),
        ownerApproved = ownerApproved,
        nowEpochMs = 100L
    )
}
