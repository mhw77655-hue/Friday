package ai.friday.assistant.tunnel

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.diagnostics.FridayTaskProposal
import ai.friday.assistant.inbox.InboxTask
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Bounded, app-private handoff from the native MCP server into Friday's one
 * canonical LocalTaskInbox journal. Pending files are transport receipts only:
 * submitOnce persists the task before the handoff file is removed.
 */
internal object FridayTunnelTaskBridge {
    private val taskIdPattern = Regex("^chatgpt-[0-9a-f]{32}$")

    suspend fun run(context: Context) {
        val app = context.applicationContext
        val root = File(app.filesDir.canonicalFile, "friday-tunnel/task-inbox")
        val pending = File(root, "pending")
        val statuses = File(root, "status")
        ensurePrivateDirectory(root)
        ensurePrivateDirectory(pending)
        ensurePrivateDirectory(statuses)

        val inbox = awaitCanonicalInbox()

        var lastStatusRefreshAt = 0L
        while (currentCoroutineContext().isActive) {
            importPending(inbox, pending, statuses)
            val now = System.currentTimeMillis()
            if (now - lastStatusRefreshAt >= STATUS_REFRESH_MS) {
                refreshStatuses(inbox, statuses)
                lastStatusRefreshAt = now
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    private suspend fun awaitCanonicalInbox(): LocalTaskInbox {
        while (currentCoroutineContext().isActive) {
            FridayEngine.taskInboxSlot().value?.let { inbox ->
                inbox.awaitReady()
                return inbox
            }
            delay(250L)
        }
        throw kotlinx.coroutines.CancellationException("Direct task inbox bridge stopped before Friday's engine became ready.")
    }

    internal suspend fun importPendingOnce(context: Context, inbox: LocalTaskInbox) {
        val app = context.applicationContext
        val root = File(app.filesDir.canonicalFile, "friday-tunnel/task-inbox")
        val pending = File(root, "pending")
        val statuses = File(root, "status")
        ensurePrivateDirectory(root)
        ensurePrivateDirectory(pending)
        ensurePrivateDirectory(statuses)
        importPending(inbox, pending, statuses)
        refreshStatuses(inbox, statuses)
    }

    private suspend fun importPending(
        inbox: LocalTaskInbox,
        pending: File,
        statuses: File
    ) {
        // Reclaim expired approval-only proposals before applying the active
        // inbox capacity gate. Do not rely solely on the periodic status loop:
        // imports can arrive immediately after process restart or bridge wake.
        expireExpiredExternalProposals(inbox)
        pending.listFiles().orEmpty()
            .asSequence()
            .filter { it.name.endsWith(".json") }
            .take(MAX_IMPORTS_PER_CYCLE)
            .forEach { file ->
                val taskId = file.name.removeSuffix(".json")
                if (!taskIdPattern.matches(taskId) || !isPrivateRegularFile(file, pending, MAX_PROPOSAL_BYTES)) {
                    return@forEach
                }
                val payload = runCatching { file.readBytes() }.getOrNull() ?: return@forEach
                if (payload.isEmpty() || payload.size > MAX_PROPOSAL_BYTES) {
                    if (writeTerminalStatus(
                        statuses, taskId, "REJECTED", System.currentTimeMillis(), "proposal_too_large", sha256(payload)
                    )) file.delete()
                    return@forEach
                }

                val proposalJson = try {
                    JSONObject(String(payload, Charsets.UTF_8))
                } catch (_: Exception) {
                    if (writeTerminalStatus(
                        statuses, taskId, "REJECTED", System.currentTimeMillis(),
                        "proposal_invalid", sha256(payload)
                    )) file.delete()
                    return@forEach
                }
                val proposalDigest = runCatching {
                    FridayTaskProposal.identitySha256(proposalJson)
                }.getOrElse { sha256(payload) }
                val proposal = try {
                    FridayTaskProposal.parse(proposalJson, BuildConfig.SOURCE_REVISION.lowercase())
                } catch (failure: Exception) {
                    val message = failure.message.orEmpty()
                    val expired = message.contains("expiry", ignoreCase = true)
                    if (writeTerminalStatus(
                        statuses,
                        taskId,
                        if (expired) "EXPIRED" else "REJECTED",
                        System.currentTimeMillis(),
                        if (expired) "proposal_expired" else "proposal_invalid",
                        proposalDigest
                    )) file.delete()
                    return@forEach
                }

                val existingTask = inbox.getTask(proposal.taskId)
                if (existingTask == null && inbox.listTasks().count {
                        it.source == "chatgpt-cloud" &&
                            it.capability == "review_external_agent_proposal" &&
                            it.status in setOf(
                                InboxTaskStatus.WAITING_APPROVAL,
                                InboxTaskStatus.PENDING,
                                InboxTaskStatus.RUNNING
                            )
                    } >= MAX_ACTIVE_EXTERNAL_TASKS
                ) {
                    if (writeTerminalStatus(
                        statuses, taskId, "REJECTED", proposal.createdAtEpochMs,
                        "task_inbox_capacity", proposalDigest
                    )) file.delete()
                    return@forEach
                }

                try {
                    val task = inbox.submitOnce(
                        id = proposal.taskId,
                        source = "chatgpt-cloud",
                        description = proposal.goal,
                        capability = "review_external_agent_proposal",
                        arguments = proposal.inboxArguments() + ("proposal_sha256" to proposalDigest),
                        requiresApproval = true,
                        createdAtEpochMs = proposal.createdAtEpochMs
                    )
                    if (writeTaskStatus(statuses, task)) {
                        // Delete only after LocalTaskInbox has durably persisted
                        // and the status projection has been committed. A crash
                        // before this point safely replays through submitOnce.
                        file.delete()
                    }
                } catch (_: IllegalArgumentException) {
                    if (writeTerminalStatus(
                        statuses, taskId, "REJECTED", proposal.createdAtEpochMs, "task_id_content_conflict",
                        proposalDigest
                    )) file.delete()
                } catch (_: IOException) {
                    // The canonical journal is temporarily unavailable. Keep
                    // the transport receipt and retry without acknowledging it.
                }
            }
    }

    private suspend fun expireExpiredExternalProposals(
        inbox: LocalTaskInbox,
        now: Long = System.currentTimeMillis()
    ) {
        inbox.listTasks().asSequence()
            .filter {
                it.source == "chatgpt-cloud" &&
                    it.capability == "review_external_agent_proposal" &&
                    it.status == InboxTaskStatus.WAITING_APPROVAL
            }
            .forEach { task ->
                val expiresAt = (task.arguments["expires_at_epoch_ms"] as? Number)?.toLong()
                if (expiresAt != null && now >= expiresAt) {
                    inbox.expireExternalProposal(task.id, now)
                }
            }
    }

    private suspend fun refreshStatuses(inbox: LocalTaskInbox, statuses: File) {
        inbox.quarantineExternalProposals()
        expireExpiredExternalProposals(inbox)
        val external = inbox.listTasks().filter {
            it.source == "chatgpt-cloud" && it.capability == "review_external_agent_proposal"
        }
        val current = external.mapNotNull { inbox.getTask(it.id) }
        val active = current.filter {
            it.status in setOf(
                InboxTaskStatus.WAITING_APPROVAL,
                InboxTaskStatus.PENDING,
                InboxTaskStatus.RUNNING
            )
        }
        val terminal = current
            .filter { it.status !in setOf(
                InboxTaskStatus.WAITING_APPROVAL,
                InboxTaskStatus.PENDING,
                InboxTaskStatus.RUNNING
            ) }
            .sortedByDescending { it.completedAt ?: it.createdAt }
            .take(MAX_RETAINED_TERMINAL_TASKS)
        val projected = active + terminal
        val projectedIds = projected.mapTo(mutableSetOf()) { it.id }
        val externalIds = external.mapTo(mutableSetOf()) { it.id }
        // Keep the canonical JSONL journal as the full history. The MCP-facing
        // status directory is only a bounded projection: active tasks plus the
        // newest terminal records. Pre-import REJECTED/EXPIRED receipts remain
        // queryable until the native bridge's own bounded retention prunes them.
        statuses.listFiles().orEmpty()
            .filter { it.name.endsWith(".json") }
            .forEach { file ->
                if (!isPrivateRegularFile(file, statuses, MAX_STATUS_BYTES)) {
                    file.delete()
                    return@forEach
                }
                val taskId = file.name.removeSuffix(".json")
                if (taskId !in externalIds) {
                    val state = runCatching { JSONObject(file.readText()).optString("status") }.getOrDefault("")
                    if (state !in setOf("REJECTED", "EXPIRED")) file.delete()
                } else if (taskId !in projectedIds) {
                    file.delete()
                }
            }
        projected.forEach { task -> writeTaskStatus(statuses, task) }
    }

    private fun writeTaskStatus(directory: File, task: InboxTask): Boolean {
        val proposalSha256 = (task.arguments["proposal_sha256"] as? String)
            ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            ?: return false
        val decision = (task.result?.get("decision") as? String)
            ?.takeIf { it in setOf("accepted_for_consideration", "declined", "expired") }
        val state = when (task.status) {
            InboxTaskStatus.WAITING_APPROVAL -> "WAITING_APPROVAL"
            InboxTaskStatus.PENDING -> "WAITING_APPROVAL"
            InboxTaskStatus.RUNNING -> "RUNNING"
            InboxTaskStatus.COMPLETED -> "COMPLETED"
            InboxTaskStatus.FAILED -> if (decision == "expired") "EXPIRED" else "FAILED"
            InboxTaskStatus.CANCELLED -> "CANCELLED"
        }
        val failureCode = when {
            decision == "declined" -> "owner_declined"
            decision == "expired" -> "proposal_expired"
            task.status == InboxTaskStatus.FAILED -> "task_failed"
            else -> null
        }
        val json = JSONObject()
            .put("task_id", task.id)
            .put("status", state)
            .put("proposal_sha256", proposalSha256)
            .put("created_at_epoch_ms", task.createdAt)
        task.startedAt?.let { json.put("started_at_epoch_ms", it) }
        task.completedAt?.let { json.put("completed_at_epoch_ms", it) }
        decision?.let { json.put("decision", it) }
        failureCode?.let { json.put("failure_code", it) }
        return writeAtomic(directory, task.id, json)
    }

    private fun writeTerminalStatus(
        directory: File,
        taskId: String,
        status: String,
        createdAt: Long,
        failureCode: String,
        proposalSha256: String
    ): Boolean {
        if (!taskIdPattern.matches(taskId)) return false
        val json = JSONObject()
            .put("task_id", taskId)
            .put("status", status)
            .put("created_at_epoch_ms", createdAt.coerceAtLeast(1L))
            .put("proposal_sha256", proposalSha256)
            .put("failure_code", failureCode)
        return writeAtomic(directory, taskId, json)
    }

    private fun writeAtomic(directory: File, taskId: String, json: JSONObject): Boolean {
        if (!taskIdPattern.matches(taskId)) return false
        return runCatching {
            val destination = File(directory, "$taskId.json")
            val bytes = json.toString().toByteArray(Charsets.UTF_8)
            require(bytes.isNotEmpty() && bytes.size <= MAX_STATUS_BYTES)
            check(destination.canonicalPath == destination.absolutePath) {
                "Task status destination must not be a symbolic link."
            }
            check(!destination.exists() || destination.isFile) {
                "Task status destination is not a regular file."
            }
            if (destination.isFile && destination.length() == bytes.size.toLong() &&
                destination.readBytes().contentEquals(bytes)
            ) {
                return@runCatching
            }
            val atomic = AtomicFile(destination)
            val output = atomic.startWrite()
            try {
                output.write(bytes)
                atomic.finishWrite(output)
            } catch (failure: Throwable) {
                atomic.failWrite(output)
                throw failure
            }
        }.isSuccess
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun ensurePrivateDirectory(directory: File) {
        check(directory.mkdirs() || directory.isDirectory) {
            "Friday's private task handoff directory is unavailable."
        }
        check(directory.canonicalPath == directory.absolutePath) {
            "Friday's private task handoff path must not contain a symbolic link."
        }
        check(directory.isDirectory && !directory.isFile) {
            "Friday's private task handoff path is not a directory."
        }
    }

    private fun isPrivateRegularFile(file: File, parent: File, maxBytes: Int): Boolean =
        runCatching {
            file.isFile &&
                file.length() in 1L..maxBytes.toLong() &&
                file.canonicalFile.parentFile == parent.canonicalFile &&
                file.canonicalPath == file.absolutePath
        }.getOrDefault(false)

    private const val POLL_INTERVAL_MS = 750L
    private const val STATUS_REFRESH_MS = 5_000L
    private const val MAX_IMPORTS_PER_CYCLE = 32
    private const val MAX_ACTIVE_EXTERNAL_TASKS = 128
    private const val MAX_RETAINED_TERMINAL_TASKS = 320
    private const val MAX_PROPOSAL_BYTES = 8 * 1024
    private const val MAX_STATUS_BYTES = 2 * 1024
}
