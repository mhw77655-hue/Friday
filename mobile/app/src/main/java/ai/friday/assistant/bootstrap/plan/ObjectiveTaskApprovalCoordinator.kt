package ai.friday.assistant.bootstrap.plan

import android.content.Context
import android.util.Log
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Bridges the canonical Builder ledger to Friday's existing local Task Inbox.
 * The ledger owns task state; the inbox is only the durable owner-review surface.
 * Review records never enter the executable inbox queue and never expire merely
 * because the owner is offline.
 */
internal object ObjectiveTaskApprovalCoordinator {

    suspend fun publishPendingApprovals(context: Context): Int = withContext(Dispatchers.IO) {
        val inbox = FridayEngine.taskInbox ?: return@withContext 0
        inbox.awaitReady()
        val store = ObjectiveExecutionLedgerStore(context)
        val pendingTasks = store.ownerApprovalTasks()
        var published = 0

        for (task in pendingTasks) {
            val taskId = task.optString("task_id")
            val digest = builderTaskApprovalDigest(task)
            val previousDigest = task.optString("owner_approval_digest")
            val previousStatus = task.optString("owner_approval_status")
            val previousGeneration = task.optInt("owner_approval_generation", -1)
            var generation = when {
                previousGeneration < 0 -> 0
                previousStatus == "PENDING" && previousDigest == digest -> previousGeneration
                else -> previousGeneration + 1
            }
            var approvalId = stableApprovalId(taskId, digest, generation)
            val priorRequest = inbox.getTask(approvalId)
            if (priorRequest != null && priorRequest.status != InboxTaskStatus.WAITING_APPROVAL) {
                generation += 1
                approvalId = stableApprovalId(taskId, digest, generation)
            }

            inbox.listTasks().filter { existing ->
                existing.source == SOURCE &&
                    existing.capability == CAPABILITY &&
                    existing.arguments["builder_task_id"] == taskId &&
                    (existing.arguments["approval_digest"] != digest ||
                        (existing.arguments["approval_generation"] as? Number)?.toInt() != generation) &&
                    (existing.status == InboxTaskStatus.WAITING_APPROVAL ||
                        existing.status == InboxTaskStatus.PENDING)
            }.forEach { stale ->
                inbox.cancel(stale.id)
            }

            val request = inbox.submitOnce(
                id = approvalId,
                source = SOURCE,
                description = task.optString("goal").take(500).ifBlank { "Review bounded Builder task $taskId" },
                capability = CAPABILITY,
                arguments = mapOf(
                    "builder_task_id" to taskId,
                    "approval_digest" to digest,
                    "approval_generation" to generation,
                    "objective_id" to task.optString("objective_id"),
                    "goal" to task.optString("goal").take(1_000),
                    "risk" to task.optString("risk"),
                    "reversible" to task.optBoolean("reversible", false),
                    "acceptance_criteria" to strings(task, "acceptance_criteria"),
                    "evidence_needed" to strings(task, "evidence_needed"),
                    "dependencies" to strings(task, "dependencies")
                ),
                requiresApproval = true
            )
            if (store.recordOwnerApprovalRequest(taskId, digest, request.id, generation)) {
                published += 1
            }
        }
        published
    }

    suspend fun review(
        context: Context,
        inbox: LocalTaskInbox,
        inboxTaskId: String,
        accepted: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            inbox.awaitReady()
            val request = inbox.getTask(inboxTaskId)
                ?: error("Builder approval request no longer exists.")
            require(request.source == SOURCE && request.capability == CAPABILITY) {
                "This is not a Builder task approval request."
            }
            require(request.status == InboxTaskStatus.WAITING_APPROVAL) {
                "This Builder task is no longer awaiting owner review."
            }
            val taskId = request.arguments["builder_task_id"] as? String
                ?: error("Builder approval request has no task identity.")
            val digest = request.arguments["approval_digest"] as? String
                ?: error("Builder approval request has no task digest.")
            val store = ObjectiveExecutionLedgerStore(context)
            check(store.recordOwnerApprovalDecision(taskId, digest, inboxTaskId, accepted)) {
                "The Builder task changed after this approval request was created. It remains blocked; a fresh review is required."
            }
            inbox.reviewBuilderTask(inboxTaskId, accepted).getOrThrow()
            if (accepted) {
                // This schedules the existing constrained executor. It does not
                // bypass its network, repository-visibility, dependency or claim gates.
                // The durable approval is already recorded; a scheduling failure
                // must not turn the owner's completed decision into a false failure.
                runCatching { ObjectiveExecutionWorker.kick(context) }
                    .onFailure { failure ->
                        Log.e("FridayBuilderApproval", "Approval was persisted; the existing periodic reconciliation will retry scheduling.", failure)
                    }
            }
        }
    }

    private fun strings(task: org.json.JSONObject, key: String): List<String> {
        val values = task.optJSONArray(key) ?: return emptyList()
        return (0 until values.length()).mapNotNull { index ->
            values.optString(index).takeIf { it.isNotBlank() }
        }
    }

    private fun stableApprovalId(taskId: String, digest: String, generation: Int): String {
        val value = "$taskId:$digest:$generation"
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "builder-approval-" + hash.take(32)
    }

    private const val SOURCE = "friday-builder"
    private const val CAPABILITY = "review_builder_task"
}
