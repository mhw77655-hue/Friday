package ai.friday.assistant.inbox

import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.diagnostics.FridayTaskProposal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Task inbox lifecycle: submit → claim → complete, plus the approval gate and
 * durability across a simulated restart.
 */
class LocalTaskInboxTest {

    private fun tempDir(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "inbox-test-${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }

    private fun inbox(dir: File): LocalTaskInbox = LocalTaskInbox(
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
    fun `submit creates a pending task visible to the flow`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "Do the thing", "SHELL_EXEC", mapOf("cmd" to "ls"))
        assertEquals(InboxTaskStatus.PENDING, task.status)
        assertTrue("task must appear in the state flow", i.tasks.value.any { it.id == task.id })
    }

    @Test
    fun `approval-gated tasks start as WAITING_APPROVAL`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "High-risk op", "SHELL_EXEC", mapOf("cmd" to "rm -rf /tmp/x"), requiresApproval = true)
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, task.status)
        assertTrue(task.requiresApproval)
    }

    @Test
    fun `approving a gated task queues it as pending`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "High-risk op", "SHELL_EXEC", emptyMap(), requiresApproval = true)
        val result = i.approve(task.id)
        assertTrue("approve must succeed", result.isSuccess)
        val updated = i.getTask(task.id)!!
        assertEquals(InboxTaskStatus.PENDING, updated.status)
        assertTrue(!updated.requiresApproval)
    }

    @Test
    fun `denying a gated task fails it with a reason`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "High-risk op", "SHELL_EXEC", emptyMap(), requiresApproval = true)
        val result = i.deny(task.id, "Not authorized")
        assertTrue(result.isSuccess)
        val updated = i.getTask(task.id)!!
        assertEquals(InboxTaskStatus.FAILED, updated.status)
        assertTrue("error must carry the denial reason", updated.error?.contains("Not authorized") == true)
    }

    @Test
    fun `Builder approval review is durable and never becomes executable work`() = runBlocking {
        val dir = tempDir()
        val taskInbox = inbox(dir)
        val request = taskInbox.submitOnce(
            id = "builder-approval-1234567890abcdef",
            source = "friday-builder",
            description = "Review bounded Builder task",
            capability = "review_builder_task",
            arguments = mapOf(
                "builder_task_id" to "objective-f-phase-a",
                "approval_digest" to "a".repeat(64),
                "risk" to "MEDIUM"
            ),
            requiresApproval = true
        )

        assertEquals(InboxTaskStatus.WAITING_APPROVAL, request.status)
        assertTrue(taskInbox.approve(request.id).isFailure)
        assertTrue(taskInbox.reviewBuilderTask(request.id, accepted = true).isSuccess)

        val reviewed = taskInbox.getTask(request.id)!!
        assertEquals(InboxTaskStatus.COMPLETED, reviewed.status)
        assertEquals("owner_approved_bounded_builder_task", reviewed.result?.get("decision"))
        assertEquals(false, reviewed.result?.get("executed"))
        assertEquals(null, taskInbox.claimNext())
        assertTrue(taskInbox.retry(request.id).isFailure)

        val reopened = inbox(dir)
        awaitCondition { reopened.tasks.value.any { it.id == request.id } }
        assertEquals(
            InboxTaskStatus.COMPLETED,
            reopened.getTask(request.id)!!.status
        )
        assertTrue(reopened.reviewBuilderTask(request.id, accepted = true).isSuccess)
        assertTrue(reopened.reviewBuilderTask(request.id, accepted = false).isFailure)
    }

    @Test
    fun `concurrent Builder approval decisions allow exactly one winner`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val request = taskInbox.submitOnce(
            id = "builder-approval-race-123456",
            source = "friday-builder",
            description = "Review a bounded task",
            capability = "review_builder_task",
            arguments = mapOf("builder_task_id" to "objective-f-race"),
            requiresApproval = true
        )
        val results = listOf(
            kotlinx.coroutines.async(kotlinx.coroutines.Dispatchers.Default) {
                taskInbox.reviewBuilderTask(request.id, accepted = true)
            },
            kotlinx.coroutines.async(kotlinx.coroutines.Dispatchers.Default) {
                taskInbox.reviewBuilderTask(request.id, accepted = false)
            }
        ).let { it.awaitAll() }

        assertEquals("only one conflicting decision may win", 1, results.count { it.isSuccess })
        val final = taskInbox.getTask(request.id)!!
        assertTrue(final.status == InboxTaskStatus.COMPLETED || final.status == InboxTaskStatus.FAILED)
        assertEquals(
            if (final.status == InboxTaskStatus.COMPLETED) {
                "owner_approved_bounded_builder_task"
            } else {
                "owner_declined_bounded_builder_task"
            },
            final.result?.get("decision")
        )
    }

    @Test
    fun `legacy pending Builder approval is quarantined before task execution`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val request = taskInbox.submitOnce(
            id = "builder-approval-legacy-1234",
            source = "friday-builder",
            description = "Legacy Builder approval",
            capability = "review_builder_task",
            arguments = mapOf("builder_task_id" to "objective-f-task"),
            requiresApproval = false
        )
        assertEquals(InboxTaskStatus.PENDING, request.status)
        assertEquals(null, taskInbox.claimNext())
        val quarantined = taskInbox.getTask(request.id)!!
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, quarantined.status)
        assertTrue(quarantined.requiresApproval)
        assertEquals("BUILDER_APPROVAL_REVIEW_QUARANTINED", quarantined.history.last().action)
    }

    @Test
    fun `declined Builder approval remains a non-retryable blocked review record`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val request = taskInbox.submitOnce(
            id = "builder-approval-fedcba9876543210",
            source = "friday-builder",
            description = "Review bounded Builder task",
            capability = "review_builder_task",
            arguments = mapOf(
                "builder_task_id" to "objective-f-phase-b",
                "approval_digest" to "b".repeat(64)
            ),
            requiresApproval = true
        )

        assertTrue(taskInbox.reviewBuilderTask(request.id, accepted = false).isSuccess)
        val declined = taskInbox.getTask(request.id)!!
        assertEquals(InboxTaskStatus.FAILED, declined.status)
        assertEquals("owner_declined_bounded_builder_task", declined.result?.get("decision"))
        assertTrue(taskInbox.retry(request.id).isFailure)
        assertEquals(null, taskInbox.claimNext())
    }

    @Test
    fun `claimNext moves a pending task to RUNNING`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "Work", "TASK_SUBMIT", emptyMap())
        val claimed = i.claimNext()
        assertNotNull(claimed)
        assertEquals(task.id, claimed!!.id)
        assertEquals(InboxTaskStatus.RUNNING, claimed.status)
        // Only one task claimed at a time.
        assertTrue(i.claimNext() == null)
    }

    @Test
    fun `completing a task records the result and COMPLETED status`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "Work", "TASK_SUBMIT", emptyMap())
        i.claimNext()
        val result = i.complete(task.id, mapOf("ok" to true))
        assertTrue(result.isSuccess)
        val updated = i.getTask(task.id)!!
        assertEquals(InboxTaskStatus.COMPLETED, updated.status)
        assertTrue(updated.result?.get("ok") == true)
        assertNotNull(updated.completedAt)
    }

    @Test
    fun `cancelling a running task sets CANCELLED`() = runBlocking {
        val i = inbox(tempDir())
        val task = i.submit("test", "Work", "TASK_SUBMIT", emptyMap())
        i.claimNext()
        assertTrue(i.cancel(task.id).isSuccess)
        assertEquals(InboxTaskStatus.CANCELLED, i.getTask(task.id)!!.status)
    }

    @Test
    fun `submitOnce deduplicates external proposals and preserves approval gate`() = runBlocking {
        val dir = tempDir()
        val firstInbox = inbox(dir)
        val first = firstInbox.submitOnce(
            id = "agent-reply:stable-message-id",
            source = "chatgpt-cloud",
            description = "Review external proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("message_id" to "stable-message-id"),
            requiresApproval = true
        )
        val duplicate = firstInbox.submitOnce(
            id = "agent-reply:stable-message-id",
            source = "chatgpt-cloud",
            description = "Review external proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("message_id" to "stable-message-id"),
            requiresApproval = true
        )

        assertEquals(first.id, duplicate.id)
        val changedContent = runCatching {
            firstInbox.submitOnce(
                id = "agent-reply:stable-message-id",
                source = "chatgpt-cloud",
                description = "Review external proposal",
                capability = "review_external_agent_proposal",
                arguments = mapOf("message_id" to "different-message-id"),
                requiresApproval = true
            )
        }
        assertTrue("stable IDs must not be rebound to changed content", changedContent.isFailure)
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, first.status)
        assertEquals(1, firstInbox.tasks.value.count { it.id == first.id })

        val reopened = inbox(dir)
        awaitCondition { reopened.tasks.value.any { it.id == first.id } }
        val restored = reopened.getTask(first.id)!!
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, restored.status)
        assertEquals("stable-message-id", restored.arguments["message_id"])
        val conflictingReplay = runCatching {
            reopened.submitOnce(
                id = first.id,
                source = "chatgpt-cloud",
                description = "Changed proposal",
                capability = "review_external_agent_proposal",
                arguments = mapOf("message_id" to "changed-after-restart"),
                requiresApproval = true
            )
        }
        assertTrue("recovered task identity must remain bound to its original content", conflictingReplay.isFailure)
    }

    @Test
    fun `chatgpt proposal retry with new delivery timestamps is idempotent`() = runBlocking {
        val revision = "a".repeat(40)
        val now = 1_800_000_000_000L
        fun envelope(createdAt: Long, expiresAt: Long, goal: String = "Review the public Friday build") =
            JSONObject()
                .put("task_id", "chatgpt-" + "c".repeat(32))
                .put("task_key", "objective-186-idempotency")
                .put("goal", goal)
                .put("instructions", "Review source and report bounded evidence.")
                .put("acceptance_criteria", JSONArray().put("Record a source revision"))
                .put("source_revision", revision)
                .put("created_at_epoch_ms", createdAt)
                .put("expires_at_epoch_ms", expiresAt)

        val firstProposal = FridayTaskProposal.parse(
            envelope(now, now + 60 * 60 * 1000L),
            revision,
            now
        )
        val retryProposal = FridayTaskProposal.parse(
            envelope(now + 5_000L, now + 2 * 60 * 60 * 1000L),
            revision,
            now + 5_000L
        )

        val taskInbox = inbox(tempDir())
        val first = taskInbox.submitOnce(
            id = firstProposal.taskId,
            source = "chatgpt-cloud",
            description = firstProposal.goal,
            capability = "review_external_agent_proposal",
            arguments = firstProposal.inboxArguments(),
            requiresApproval = true
        )
        val retry = taskInbox.submitOnce(
            id = retryProposal.taskId,
            source = "chatgpt-cloud",
            description = retryProposal.goal,
            capability = "review_external_agent_proposal",
            arguments = retryProposal.inboxArguments(),
            requiresApproval = true
        )
        assertEquals(first.id, retry.id)
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, retry.status)
        assertEquals(
            now + 60 * 60 * 1000L,
            (taskInbox.getTask(first.id)!!.arguments["expires_at_epoch_ms"] as Number).toLong()
        )

        val changedProposal = FridayTaskProposal.parse(
            envelope(now + 6_000L, now + 60 * 60 * 1000L, goal = "Different goal"),
            revision,
            now + 6_000L
        )
        val conflictingReplay = runCatching {
            taskInbox.submitOnce(
                id = changedProposal.taskId,
                source = "chatgpt-cloud",
                description = changedProposal.goal,
                capability = "review_external_agent_proposal",
                arguments = changedProposal.inboxArguments(),
                requiresApproval = true
            )
        }
        assertTrue("the stable ID must remain bound to its original content", conflictingReplay.isFailure)
    }

    @Test
    fun `accepting external proposal records review without making it executable`() = runBlocking {
        val dir = tempDir()
        val taskInbox = inbox(dir)
        val proposal = taskInbox.submitOnce(
            id = "agent-reply:review-only-test",
            source = "chatgpt-cloud",
            description = "Consider the external engineering proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("message_id" to "review-only-test"),
            requiresApproval = true
        )

        assertEquals(InboxTaskStatus.WAITING_APPROVAL, proposal.status)
        assertTrue(taskInbox.reviewExternalProposal(proposal.id, accepted = true).isSuccess)

        val reviewed = taskInbox.getTask(proposal.id)!!
        assertEquals(InboxTaskStatus.COMPLETED, reviewed.status)
        assertEquals("accepted_for_consideration", reviewed.result?.get("decision"))
        assertEquals(false, reviewed.result?.get("executed"))
        assertEquals(null, taskInbox.claimNext())
        assertTrue("review records must never be retried into the executable queue", taskInbox.retry(proposal.id).isFailure)
        assertEquals(InboxTaskStatus.COMPLETED, taskInbox.getTask(proposal.id)?.status)
        val replay = taskInbox.submitOnce(
            id = proposal.id,
            source = "chatgpt-cloud",
            description = "Consider the external engineering proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("message_id" to "review-only-test"),
            requiresApproval = true
        )
        assertEquals("A repeated delivery must return the reviewed canonical record.", InboxTaskStatus.COMPLETED, replay.status)
    }

    @Test
    fun `legacy pending external proposal is durably quarantined before execution`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val task = taskInbox.submitOnce(
            id = "chatgpt-" + "d".repeat(32),
            source = "chatgpt-cloud",
            description = "Legacy external proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("proposal_sha256" to "a".repeat(64)),
            requiresApproval = false
        )
        assertEquals(InboxTaskStatus.PENDING, task.status)
        assertEquals(1, taskInbox.quarantineExternalProposals())
        val quarantined = taskInbox.getTask(task.id)!!
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, quarantined.status)
        assertTrue(quarantined.requiresApproval)
        assertEquals(null, taskInbox.claimNext())
        assertEquals(0, taskInbox.quarantineExternalProposals())
    }

    @Test
    fun `generic approval cannot place an external proposal in the executable queue`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val now = System.currentTimeMillis()
        val proposal = taskInbox.submitOnce(
            id = "chatgpt-" + "f".repeat(32),
            source = "chatgpt-cloud",
            description = "External proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("expires_at_epoch_ms" to (now + 60L * 60L * 1000L)),
            requiresApproval = true
        )
        assertTrue(taskInbox.approve(proposal.id).isFailure)
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, taskInbox.getTask(proposal.id)?.status)
        assertEquals(null, taskInbox.claimNext())
    }

    @Test
    fun `legacy pending external proposals are quarantined before worker claim`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val legacy = taskInbox.submit(
            source = "chatgpt-cloud",
            description = "Legacy external proposal",
            capability = "review_external_agent_proposal",
            arguments = emptyMap(),
            requiresApproval = false
        )
        assertEquals(InboxTaskStatus.PENDING, legacy.status)
        assertEquals(null, taskInbox.claimNext())
        val quarantined = taskInbox.getTask(legacy.id)!!
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, quarantined.status)
        assertTrue(quarantined.requiresApproval)
        assertEquals("EXTERNAL_PROPOSAL_QUARANTINED", quarantined.history.last().action)
    }

    @Test
    fun `expired external proposals become terminal and cannot be approved`() = runBlocking {
        val taskInbox = inbox(tempDir())
        val now = System.currentTimeMillis()
        val proposal = taskInbox.submitOnce(
            id = "chatgpt-" + "d".repeat(32),
            source = "chatgpt-cloud",
            description = "Expired direct proposal",
            capability = "review_external_agent_proposal",
            arguments = mapOf("expires_at_epoch_ms" to (now - 1L)),
            requiresApproval = true,
            createdAtEpochMs = now - 60_000L
        )
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, proposal.status)
        assertTrue(taskInbox.expireExternalProposal(proposal.id, now).isSuccess)
        val expired = taskInbox.getTask(proposal.id)!!
        assertEquals(InboxTaskStatus.FAILED, expired.status)
        assertEquals("expired", expired.result?.get("decision"))
        assertTrue(taskInbox.reviewExternalProposal(proposal.id, accepted = true).isFailure)
        assertEquals(null, taskInbox.claimNext())
    }

    @Test
    fun `same external proposal replay is idempotent after process restart`() = runBlocking {
        val dir = tempDir()
        val arguments = mapOf(
            "task_key" to "friday.restart.idempotency",
            "goal" to "Keep the same proposal after restart",
            "instructions" to "Import once and preserve the canonical task.",
            "acceptance_criteria" to listOf("One journal entry", "Same status after replay"),
            "source_revision" to "a".repeat(40),
            "expires_at_epoch_ms" to (System.currentTimeMillis() + 60L * 60L * 1000L),
            "proposal_sha256" to "b".repeat(64)
        )
        val firstInbox = inbox(dir)
        val first = firstInbox.submitOnce(
            id = "chatgpt-" + "e".repeat(32),
            source = "chatgpt-cloud",
            description = "Keep the same proposal after restart",
            capability = "review_external_agent_proposal",
            arguments = arguments,
            requiresApproval = true
        )

        val reopenedInbox = inbox(dir)
        reopenedInbox.awaitReady()
        val replay = reopenedInbox.submitOnce(
            id = first.id,
            source = "chatgpt-cloud",
            description = "Keep the same proposal after restart",
            capability = "review_external_agent_proposal",
            arguments = arguments,
            requiresApproval = true
        )
        assertEquals(first.id, replay.id)
        assertEquals(InboxTaskStatus.WAITING_APPROVAL, replay.status)
        assertEquals(1, reopenedInbox.listTasks().count { it.id == first.id })
    }

    @Test
    fun `tasks survive a simulated restart`() = runBlocking {
        val dir = tempDir()
        val i1 = inbox(dir)
        val task = i1.submit("test", "Persistent work", "TASK_SUBMIT", emptyMap())

        // Simulated process death: new store, same storage.
        val i2 = inbox(dir)
        awaitCondition { i2.tasks.value.any { it.id == task.id } }
        val restored = i2.tasks.value.first { it.id == task.id }
        assertEquals("Persistent work", restored.description)
        assertEquals(InboxTaskStatus.PENDING, restored.status)
    }
}
