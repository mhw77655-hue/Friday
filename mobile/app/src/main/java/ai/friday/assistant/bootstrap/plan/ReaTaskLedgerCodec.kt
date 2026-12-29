package ai.friday.assistant.bootstrap.plan

import org.json.JSONObject

/**
 * Pure JSON codec for REA child objectives stored inside the existing objective ledger.
 * This is not a second queue or task authority.
 */
internal object ReaTaskLedgerCodec {
    const val TASK_TYPE = "REA_INVESTIGATION"

    private val terminal = setOf("COMPLETED", "FAILED", "CANCELLED")
    private val transitions = mapOf(
        "DISPATCH_PENDING" to setOf("QUEUED", "IN_PROGRESS", "COMPLETED", "BLOCKED", "FAILED", "CANCELLED"),
        "QUEUED" to setOf("IN_PROGRESS", "COMPLETED", "BLOCKED", "FAILED", "CANCELLED"),
        "IN_PROGRESS" to setOf("COMPLETED", "BLOCKED", "FAILED", "CANCELLED"),
        "BLOCKED" to setOf("QUEUED", "IN_PROGRESS", "COMPLETED", "FAILED", "CANCELLED")
    )

    fun create(
        taskId: String,
        targetKind: String,
        targetLocator: String,
        targetSha256: String?,
        workflowKind: String,
        workflowFile: String,
        planSha256: String,
        objectiveScopeSha256: String,
        ownerApproved: Boolean,
        risk: String = "LOW",
        nowEpochMs: Long
    ): JSONObject {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) { "Invalid REA task id" }
        require(targetKind.matches(Regex("[a-z][a-z0-9-]{0,63}"))) { "Invalid REA target kind" }
        require(targetLocator.isNotBlank() && targetLocator.length <= 2048) { "Invalid REA target locator" }
        require(targetSha256 == null || targetSha256.matches(Regex("[a-fA-F0-9]{64}"))) {
            "Invalid REA target SHA-256"
        }
        require(workflowKind.matches(Regex("[a-z][a-z0-9-]{0,31}"))) { "Invalid REA workflow kind" }
        require(workflowFile.matches(Regex("[A-Za-z0-9._/-]{1,160}")) && !workflowFile.contains("..")) {
            "Invalid REA workflow path"
        }
        require(planSha256.matches(Regex("[a-fA-F0-9]{64}"))) { "Invalid plan SHA-256" }
        require(objectiveScopeSha256.matches(Regex("[a-fA-F0-9]{64}"))) {
            "Invalid objective scope SHA-256"
        }
        require(risk in setOf("LOW", "MEDIUM", "HIGH")) { "Invalid REA task risk" }

        val approvedAt = if (ownerApproved) nowEpochMs else JSONObject.NULL
        return JSONObject()
            .put("task_id", taskId)
            .put("task_type", TASK_TYPE)
            .put("objective_id", "F")
            .put("phase_id", JSONObject.NULL)
            .put("scope_content_sha256", objectiveScopeSha256.lowercase())
            .put("plan_sha256", planSha256.lowercase())
            .put("goal", "Investigate authorized target: $targetKind")
            .put("status", if (ownerApproved) "DISPATCH_PENDING" else "BLOCKED")
            .put("risk", risk)
            .put("reversible", true)
            .put("requires_owner_approval", true)
            .put("owner_approval", JSONObject()
                .put("status", if (ownerApproved) "APPROVED" else "PENDING")
                .put("scope", "READ_ONLY_RESEARCH")
                .put("approved_at_epoch_ms", approvedAt))
            .put("target", JSONObject()
                .put("kind", targetKind)
                .put("locator", targetLocator)
                .put("sha256", targetSha256?.lowercase() ?: JSONObject.NULL))
            .put("workflow", JSONObject()
                .put("kind", workflowKind)
                .put("file", workflowFile)
                .put("run_id", JSONObject.NULL)
                .put("run_url", JSONObject.NULL)
                .put("head_sha", JSONObject.NULL)
                .put("conclusion", JSONObject.NULL))
            .put("evidence_packet", JSONObject()
                .put("available", false)
                .put("packet_id", JSONObject.NULL)
                .put("error", JSONObject.NULL))
            .put("checkpoint", JSONObject().put("stage", if (ownerApproved) "CREATED" else "OWNER_APPROVAL_REQUIRED"))
            .put("attempts", 0)
            .put("retry_budget", 3)
            .put("last_error", JSONObject.NULL)
            .put("created_at_epoch_ms", nowEpochMs)
            .put("updated_at_epoch_ms", nowEpochMs)
    }

    fun update(
        task: JSONObject,
        nowEpochMs: Long,
        status: String? = null,
        runId: Long? = null,
        runUrl: String? = null,
        headSha: String? = null,
        conclusion: String? = null,
        summary: String? = null,
        packetAvailable: Boolean? = null,
        packetId: String? = null,
        packetError: String? = null,
        lastError: String? = null,
        checkpoint: String? = null
    ): JSONObject {
        require(task.optString("task_type") == TASK_TYPE) { "Not a REA investigation task" }
        val current = task.optString("status")
        if (status != null) {
            val next = status.uppercase()
            require(next == current || next in transitions[current].orEmpty()) {
                "Invalid REA task transition: $current -> $next"
            }
            task.put("status", next)
        }
        if (runId != null) task.getJSONObject("workflow").put("run_id", runId)
        if (headSha != null) require(headSha.matches(Regex("[a-fA-F0-9]{40}"))) { "Invalid REA workflow head SHA" }
        if (runUrl != null) task.getJSONObject("workflow").put("run_url", runUrl)
        if (headSha != null) task.getJSONObject("workflow").put("head_sha", headSha)
        if (conclusion != null) task.getJSONObject("workflow").put("conclusion", conclusion)
        if (summary != null) task.put("summary", summary)
        if (packetAvailable != null) task.getJSONObject("evidence_packet").put("available", packetAvailable)
        if (packetId != null) task.getJSONObject("evidence_packet").put("packet_id", packetId)
        if (packetError != null) task.getJSONObject("evidence_packet").put("error", packetError)
        if (lastError != null) task.put("last_error", lastError)
        if (checkpoint != null) task.getJSONObject("checkpoint").put("stage", checkpoint)
        task.put("updated_at_epoch_ms", nowEpochMs)
        return task
    }

    fun isTerminal(status: String): Boolean = status.uppercase() in terminal

    fun current(tasks: List<JSONObject>): JSONObject? {
        val active = tasks.filter { it.optString("status") in setOf(
            "DISPATCH_PENDING", "QUEUED", "IN_PROGRESS", "BLOCKED"
        ) }
        return (active.maxByOrNull { it.optLong("updated_at_epoch_ms") }
            ?: tasks.maxByOrNull { it.optLong("updated_at_epoch_ms") })
            ?.let { JSONObject(it.toString()) }
    }

    fun isPlanAssessmentTask(taskType: String): Boolean =
        taskType in setOf("OBJECTIVE_SCOPE_ASSESSMENT", "PHASE_SCOPE_ASSESSMENT", "BOUNDED_DEVELOPMENT_STEP")

    fun isBuilderOwnerKickTask(taskType: String): Boolean =
        taskType in setOf("OBJECTIVE_SCOPE_ASSESSMENT", "PHASE_SCOPE_ASSESSMENT", "BOUNDED_DEVELOPMENT_STEP")

    fun isDecomposableParentTask(taskType: String): Boolean =
        taskType in setOf("OBJECTIVE_SCOPE_ASSESSMENT", "PHASE_EVIDENCE_ASSESSMENT")
}
