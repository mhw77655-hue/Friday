package ai.friday.assistant.bootstrap.plan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Durable execution ledger independent of plan-sync metadata.
 *
 * Syncing a newer plan must never reset accepted work, checkpoints or task
 * history. A changed phase is explicitly returned to reassessment instead.
 */
internal fun builderTaskApprovalDigest(task: JSONObject): String {
    val canonical = JSONObject()
        .put("task_id", task.optString("task_id"))
        .put("task_type", task.optString("task_type"))
        .put("objective_id", task.optString("objective_id"))
        .put("phase_id", task.opt("phase_id") ?: JSONObject.NULL)
        .put("plan_sha256", task.optString("plan_sha256"))
        .put("goal", task.optString("goal"))
        .put("instructions", task.optString("instructions"))
        .put("dependency_state", task.optString("dependency_state"))
        .put("risk", task.optString("risk"))
        .put("reversible", task.optBoolean("reversible", false))
        .put("requires_owner_approval", task.optBoolean("requires_owner_approval", true))
        .put("acceptance_criteria", task.optJSONArray("acceptance_criteria")?.toString() ?: "[]")
        .put("evidence_needed", task.optJSONArray("evidence_needed")?.toString() ?: "[]")
        .put("dependencies", task.optJSONArray("dependencies")?.toString() ?: "[]")
    return MessageDigest.getInstance("SHA-256")
        .digest(canonical.toString().toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

internal fun isBuilderOwnerApprovalValid(task: JSONObject): Boolean =
    task.optString("owner_approval_status") == "APPROVED" &&
        task.optString("owner_approval_id").isNotBlank() &&
        task.optString("owner_approval_digest") == builderTaskApprovalDigest(task)

internal fun isEligibleForAutomaticBuilderExecution(task: JSONObject): Boolean {
    if (task.optString("task_type") != "BOUNDED_DEVELOPMENT_STEP" ||
        task.optString("status") != "QUEUED" ||
        !task.optBoolean("reversible", false)
    ) return false
    val approvalRequired = task.optBoolean("requires_owner_approval", true)
    val approved = isBuilderOwnerApprovalValid(task)
    return when (task.optString("risk")) {
        "LOW" -> !approvalRequired || approved
        "MEDIUM" -> approvalRequired && approved
        else -> false
    }
}

/** Recheck the complete policy and dependency gate at the atomic claim boundary. */
internal fun isClaimableAutomaticBuilderTask(task: JSONObject, allTasks: JSONArray): Boolean =
    isEligibleForAutomaticBuilderExecution(task) &&
        ObjectiveTaskDependencyGate.areSatisfied(task, allTasks)

private const val MAX_AUTOMATIC_RESOURCE_RECOVERY_POOLS = 4
private val REA_EXECUTION_LEDGER_PROCESS_LOCK = Any()
private val RESOURCE_FAILURE_MARKERS = listOf(
    "free builder resources are rate-limited",
    "no authorized no-additional-payment builder resource is available",
    "no cloud builder resource is available"
)

internal fun shouldResumeBlockedParentForResourceChange(task: JSONObject, resourceFingerprint: String): Boolean {
    if (resourceFingerprint.isBlank() ||
        task.optString("status") != "BLOCKED" ||
        !task.optBoolean("resume_requires_owner_action", false) ||
        task.optString("task_type") !in setOf("OBJECTIVE_SCOPE_ASSESSMENT", "PHASE_EVIDENCE_ASSESSMENT")
    ) return false
    val reason = task.optString("last_decomposition_error").lowercase()
    if (RESOURCE_FAILURE_MARKERS.none { reason.contains(it) }) return false
    val prior = task.optJSONArray("resource_resume_fingerprints") ?: JSONArray()
    if (prior.length() >= MAX_AUTOMATIC_RESOURCE_RECOVERY_POOLS) return false
    return (0 until prior.length()).none { prior.optString(it) == resourceFingerprint }
}

class ObjectiveExecutionLedgerStore(context: Context) {
    private val directory = File(context.filesDir, "friday-development/plan")
    private val planFile = File(directory, "canonical-delivery-plan.md")
    private val ledgerFile = File(directory, "execution-ledger.json")

    @Synchronized
    fun reconcile(): JSONObject {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        require(planFile.isFile) { "Canonical local objectives plan is not imported yet." }
        val markdown = planFile.readText(Charsets.UTF_8)
        val objectives = ObjectivePlanParser.parse(markdown)
        val phases = ObjectivePlanParser.parseObjectiveOnePhases(markdown)
        val planHash = sha256(markdown)
        val previous = if (ledgerFile.isFile) runCatching {
            JSONObject(ledgerFile.readText(Charsets.UTF_8))
        }.getOrElse {
            // Never replace a damaged execution ledger with a clean-looking one:
            // the old task history/checkpoints may be the only recovery evidence.
            throw java.io.IOException("Execution ledger is damaged; preserving it for recovery.", it)
        } else null
        val planMetadataFile = File(directory, "objective-ledger.json")
        if (!planMetadataFile.isFile) throw java.io.IOException("Plan metadata is not committed yet.")
        val planMetadata = runCatching {
            JSONObject(planMetadataFile.readText(Charsets.UTF_8))
        }.getOrElse { throw java.io.IOException("Plan metadata is unreadable.", it) }
        if (planMetadata.optString("content_sha256") != planHash) {
            throw java.io.IOException("Canonical plan and its integrity ledger do not match yet.")
        }
        val oldPhases = previous?.optJSONArray("phases") ?: JSONArray()
        val oldObjectives = previous?.optJSONArray("objectives") ?: JSONArray()
        val oldById = (0 until oldPhases.length()).associate { index ->
            val phase = oldPhases.getJSONObject(index)
            phase.getInt("id") to phase
        }
        val oldObjectivesById = (0 until oldObjectives.length()).associate { index ->
            val objective = oldObjectives.getJSONObject(index)
            objective.optString("id") to objective
        }
        val nextObjectives = JSONArray()
        objectives.forEach { objective ->
            val old = oldObjectivesById[objective.id]
            val hash = sha256(objective.markdown)
            val changed = old != null && old.optString("content_sha256").isNotBlank() &&
                old.optString("content_sha256") != hash
            nextObjectives.put(JSONObject()
                .put("id", objective.id)
                .put("title", objective.title)
                .put("status", if (changed) "REASSESSMENT_REQUIRED" else old?.optString("status") ?: "UNASSESSED")
                .put("content_sha256", hash)
                .put("scope_markdown", objective.markdown)
                .put("previous_status", if (changed) old?.optString("status") else JSONObject.NULL))
        }
        val nextPhases = JSONArray()
        phases.forEach { phase ->
            val old = oldById[phase.id]
            val oldHash = old?.optString("content_sha256").orEmpty()
            val changed = old != null && oldHash.isNotBlank() && oldHash != sha256(phase.markdown)
            val status = when {
                old == null -> "UNASSESSED"
                changed && old.optString("status") == "ACCEPTED" -> "REASSESSMENT_REQUIRED"
                changed -> "REASSESSMENT_REQUIRED"
                else -> old.optString("status", "UNASSESSED")
            }
            nextPhases.put(JSONObject()
                .put("id", phase.id)
                .put("title", phase.title)
                .put("status", status)
                .put("content_sha256", sha256(phase.markdown))
                .put("exit_evidence", phase.exitEvidence)
                .put("scope_markdown", phase.markdown)
                .put("previous_status", if (changed) old?.optString("status") else JSONObject.NULL)
                .put("last_verified_at_epoch_ms", if (changed) JSONObject.NULL else old?.opt("last_verified_at_epoch_ms") ?: JSONObject.NULL)
                .put("evidence_refs", if (changed) JSONArray() else old?.optJSONArray("evidence_refs") ?: JSONArray()))
        }
        val ledger = JSONObject()
            .put("schema_version", 1)
            .put("plan_sha256", planHash)
            .put("source_revision", planMetadata?.optString("source_revision_at_install")
                ?: previous?.optString("source_revision") ?: "unknown")
            .put("created_at_epoch_ms", previous?.optLong("created_at_epoch_ms") ?: System.currentTimeMillis())
            .put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("objective_count", objectives.size)
            .put("objectives", nextObjectives)
            .put("phase_count", phases.size)
            .put("phases", nextPhases)
            .put("tasks", previous?.optJSONArray("tasks") ?: JSONArray())
            .put("active_task_id", previous?.opt("active_task_id") ?: JSONObject.NULL)
            .put("execution_state", "PLAN_RECONCILED_TASKS_REQUIRE_REAL_EVIDENCE")
        writeAtomically(ledgerFile, ledger.toString(2))
        return ledger
        }
    }

    @Synchronized
    fun ensurePhaseAssessmentPackets(): JSONObject {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = if (ledgerFile.isFile) {
            JSONObject(ledgerFile.readText(Charsets.UTF_8))
        } else reconcile()
        val phases = ledger.getJSONArray("phases")
        val objectives = ledger.getJSONArray("objectives")
        val tasks = ledger.optJSONArray("tasks") ?: JSONArray()
        val activeTaskHashes = mutableSetOf<String>()
        val activeObjectiveHashes = mutableSetOf<String>()
        val phaseById = (0 until phases.length()).associate { index ->
            val phase = phases.getJSONObject(index)
            phase.getInt("id") to phase
        }
        val objectiveById = (0 until objectives.length()).associate { index ->
            val objective = objectives.getJSONObject(index)
            objective.getString("id") to objective
        }
        for (index in 0 until tasks.length()) {
            val task = tasks.getJSONObject(index)
            if (!ReaTaskLedgerCodec.isPlanAssessmentTask(task.optString("task_type"))) continue
            val taskStatus = task.optString("status")
            val objectiveId = task.optString("objective_id")
            val phaseId = task.optInt("phase_id", -1)
            if (taskStatus in TERMINAL_TASK_STATES) {
                if (taskStatus == "DECOMPOSED") {
                    if (phaseId >= 0) {
                        val hash = phaseById[phaseId]?.optString("content_sha256").orEmpty()
                        if (hash.isNotBlank() && task.optString("phase_content_sha256") == hash) {
                            activeTaskHashes += "$phaseId:$hash"
                        }
                    } else {
                        val hash = objectiveById[objectiveId]?.optString("content_sha256").orEmpty()
                        if (hash.isNotBlank() && task.optString("scope_content_sha256") == hash) {
                            registerObjectiveAssessmentScope(objectiveId, hash, activeObjectiveHashes)
                        }
                    }
                }
                continue
            }
            if (phaseId >= 0) {
                val phase = phaseById[phaseId]
                val currentHash = phase?.optString("content_sha256").orEmpty()
                when {
                    phase == null || phase.optString("status") == "ACCEPTED" ->
                        task.put("status", "CANCELLED")
                            .put("updated_at_epoch_ms", System.currentTimeMillis())
                    task.optString("phase_content_sha256") != currentHash ->
                        task.put("status", "STALE_PLAN_CHANGED")
                            .put("updated_at_epoch_ms", System.currentTimeMillis())
                    else -> activeTaskHashes += "$phaseId:$currentHash"
                }
            } else {
                val objective = objectiveById[objectiveId]
                val currentHash = objective?.optString("content_sha256").orEmpty()
                when {
                    objective == null || objective.optString("status") == "ACCEPTED" ->
                        task.put("status", "CANCELLED")
                            .put("updated_at_epoch_ms", System.currentTimeMillis())
                    task.optString("scope_content_sha256") != currentHash ->
                        task.put("status", "STALE_PLAN_CHANGED")
                            .put("updated_at_epoch_ms", System.currentTimeMillis())
                    else -> activeObjectiveHashes += "$objectiveId:$currentHash"
                }
            }
        }
        for (index in 0 until phases.length()) {
            val phase = phases.getJSONObject(index)
            val phaseId = phase.getInt("id")
            val phaseHash = phase.getString("content_sha256")
            if (phase.optString("status") == "ACCEPTED" ||
                "$phaseId:$phaseHash" in activeTaskHashes
            ) continue
            tasks.put(JSONObject()
                .put("task_id", "objective-a-phase-$phaseId-assess-${phaseHash.take(8)}")
                .put("objective_id", "A")
                .put("phase_id", phaseId)
                .put("phase_content_sha256", phaseHash)
                .put("plan_sha256", ledger.getString("plan_sha256"))
                .put("task_type", "PHASE_EVIDENCE_ASSESSMENT")
                .put("goal", "Assess Phase $phaseId against its canonical exit evidence and current repository/device proof.")
                .put("acceptance_criteria", phase.getString("exit_evidence"))
                .put("scope_markdown", phase.getString("scope_markdown"))
                .put("status", "QUEUED")
                .put("executor", "NOT_ASSIGNED")
                .put("requires_repository_access", true)
                .put("dependencies", JSONArray())
                .put("dependency_state", "NOT_EXTRACTED_FROM_CANONICAL_PLAN")
                .put("checkpoint", JSONObject().put("stage", "NOT_STARTED"))
                .put("created_at_epoch_ms", System.currentTimeMillis())
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            activeTaskHashes += "$phaseId:$phaseHash"
        }
        // Objectives B-G remain independently tracked. No dependencies are
        // fabricated: the canonical plan must be reconciled before scheduling.
        for (index in 0 until objectives.length()) {
            val objective = objectives.getJSONObject(index)
            val objectiveId = objective.getString("id")
            if (objectiveId == "A" || objective.optString("status") == "ACCEPTED") continue
            val hash = objective.getString("content_sha256")
            if ("$objectiveId:$hash" in activeObjectiveHashes) continue
            tasks.put(JSONObject()
                .put("task_id", "objective-$objectiveId-assess-${hash.take(8)}")
                .put("objective_id", objectiveId)
                .put("phase_id", JSONObject.NULL)
                .put("scope_content_sha256", hash)
                .put("plan_sha256", ledger.getString("plan_sha256"))
                .put("task_type", "OBJECTIVE_SCOPE_ASSESSMENT")
                .put("goal", "Map Objective $objectiveId (${objective.getString("title")}) into evidence-backed, dependency-aware work packets.")
                .put("acceptance_criteria", "Extract the objective's actual success criteria, dependencies, blockers and measurable evidence without inventing any.")
                .put("scope_markdown", objective.getString("scope_markdown"))
                .put("status", "QUEUED")
                .put("executor", "NOT_ASSIGNED")
                .put("requires_repository_access", true)
                .put("dependencies", JSONArray())
                .put("dependency_state", "NOT_EXTRACTED_FROM_CANONICAL_PLAN")
                .put("checkpoint", JSONObject().put("stage", "NOT_STARTED"))
                .put("created_at_epoch_ms", System.currentTimeMillis())
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            // Register the scope immediately. Without this, the next Builder
            // pass sees no active hash and appends another identical parent
            // assessment forever, starving child execution and burning quota.
            activeObjectiveHashes += "$objectiveId:$hash"
        }
        ledger.put("tasks", tasks)
            .put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("execution_state", deriveObjectiveExecutionState(tasks))
        writeAtomically(ledgerFile, ledger.toString(2))
        return ledger
        }
    }

    @Synchronized
    fun nextQueuedParentTask(): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        val queued = (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.takeIf {
                it.optString("status") == "QUEUED" &&
                    it.optString("task_type") in PARENT_TASK_TYPES
            }
        }
        return prioritizeBuilderObjectiveTask(queued)?.let { JSONObject(it.toString()) }
        }
    }

    @Synchronized
    fun hasQueuedParentTasks(): Boolean = nextQueuedParentTask() != null

    @Synchronized
    fun recordDecomposition(
        parentTaskId: String,
        modelId: String,
        items: JSONArray
    ) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.getJSONArray("tasks")
        val parentIndex = (0 until tasks.length()).firstOrNull { index ->
            tasks.getJSONObject(index).optString("task_id") == parentTaskId
        } ?: error("Parent task no longer exists.")
        val parent = tasks.getJSONObject(parentIndex)
        require(ReaTaskLedgerCodec.isDecomposableParentTask(parent.optString("task_type"))) {
            "Only a parent objective/phase assessment can be decomposed."
        }
        require(parent.optString("status") == "QUEUED") {
            "Parent task is no longer queued for decomposition."
        }
        require(items.length() in 1..4) { "A decomposition must contain one to four bounded work items." }
        val itemIds = (0 until items.length()).map { items.getJSONObject(it).getString("id") }.toSet()
        require(itemIds.size == items.length()) { "Decomposition contains duplicate child ids." }
        val childIds = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val childId = parentTaskId + "-" + item.getString("id")
            val dependencies = item.optJSONArray("dependencies") ?: JSONArray()
            for (depIndex in 0 until dependencies.length()) {
                require(dependencies.getString(depIndex) in itemIds) {
                    "A child dependency points outside this decomposition batch."
                }
            }
            val childDependencies = JSONArray()
            for (depIndex in 0 until dependencies.length()) {
                childDependencies.put(parentTaskId + "-" + dependencies.getString(depIndex))
            }
            val child = JSONObject()
                .put("task_id", childId)
                .put("parent_task_id", parentTaskId)
                .put("objective_id", parent.optString("objective_id"))
                .put("phase_id", parent.opt("phase_id") ?: JSONObject.NULL)
                .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
                .put("goal", item.getString("goal"))
                .put("acceptance_criteria", item.getJSONArray("acceptance_criteria"))
                .put("evidence_needed", item.getJSONArray("evidence_needed"))
                .put("risk", item.getString("risk"))
                .put("reversible", item.getBoolean("reversible"))
                .put("requires_owner_approval", item.getBoolean("requires_owner_approval"))
                .put("status", "QUEUED")
                .put("executor", PUBLIC_CLOUD_BUILDER_EXECUTOR)
                .put("requires_repository_access", true)
                .put("dependencies", childDependencies)
                .put("dependency_state", item.optString("dependency_state", "UNRESOLVED"))
                .put("source_model_id", modelId)
                .put("checkpoint", JSONObject().put("stage", "NOT_STARTED"))
                .put("created_at_epoch_ms", System.currentTimeMillis())
                .put("updated_at_epoch_ms", System.currentTimeMillis())
            if ((0 until tasks.length()).none { tasks.getJSONObject(it).optString("task_id") == childId }) {
                tasks.put(child)
            }
            childIds.put(childId)
        }
        parent.put("status", "DECOMPOSED")
            .put("child_task_ids", childIds)
            .put("decomposed_by_model", modelId)
            .put("decomposed_at_epoch_ms", System.currentTimeMillis())
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("tasks", tasks)
            .put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("execution_state", deriveObjectiveExecutionState(tasks))
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }


    @Synchronized
    fun ownerApprovalTasks(): List<JSONObject> {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return emptyList()
        return (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .filter { task ->
                task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" &&
                    task.optString("status") == "QUEUED" &&
                    task.optBoolean("requires_owner_approval", true) &&
                    task.optBoolean("reversible", false) &&
                    task.optString("risk") in setOf("LOW", "MEDIUM") &&
                    !isBuilderOwnerApprovalValid(task)
            }
            .map { JSONObject(it.toString()) }
        }
    }

    @Synchronized
    fun recordOwnerApprovalRequest(
        taskId: String,
        digest: String,
        approvalInboxId: String,
        generation: Int
    ): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        require(taskId.isNotBlank() && digest.matches(Regex("[a-f0-9]{64}")) && approvalInboxId.isNotBlank() && generation >= 0)
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (task.optString("status") != "QUEUED" ||
            !task.optBoolean("requires_owner_approval", true) ||
            !task.optBoolean("reversible", false) ||
            task.optString("risk") !in setOf("LOW", "MEDIUM") ||
            builderTaskApprovalDigest(task) != digest
        ) return false
        if (isBuilderOwnerApprovalValid(task)) return false
        task.put("owner_approval_id", approvalInboxId)
            .put("owner_approval_digest", digest)
            .put("owner_approval_generation", generation)
            .put("owner_approval_status", "PENDING")
            .put("owner_approval_decision", "")
            .put("owner_approval_decision_id", "")
            .put("owner_approval_decided_at_epoch_ms", 0L)
            .put("owner_approval_requested_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
        }
    }

    @Synchronized
    fun recordOwnerApprovalDecision(
        taskId: String,
        digest: String,
        approvalInboxId: String,
        approved: Boolean
    ): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (!task.optBoolean("requires_owner_approval", true) ||
            task.optString("owner_approval_id") != approvalInboxId ||
            task.optString("owner_approval_digest") != digest ||
            builderTaskApprovalDigest(task) != digest
        ) return false
        val expectedDecision = if (approved) "APPROVE" else "DENY"
        if (task.optString("owner_approval_decision_id") == approvalInboxId &&
            task.optString("owner_approval_decision") == expectedDecision &&
            task.optLong("owner_approval_decided_at_epoch_ms", 0L) > 0L
        ) return true
        val existing = task.optString("owner_approval_status")
        if (existing == "APPROVED") return approved && isBuilderOwnerApprovalValid(task)
        if (existing == "DENIED") return !approved && task.optString("status") == "BLOCKED"
        if (task.optString("status") != "QUEUED" || existing != "PENDING") return false
        val now = System.currentTimeMillis()
        task.put("owner_approval_status", if (approved) "APPROVED" else "DENIED")
            .put("owner_approval_decision", if (approved) "APPROVE" else "DENY")
            .put("owner_approval_decision_id", approvalInboxId)
            .put("owner_approval_decided_at_epoch_ms", now)
        if (!approved) {
            task.put("status", "BLOCKED")
                .put("resume_requires_owner_action", false)
                .put("last_builder_error", "Owner declined this bounded Builder task.")
        }
        ledger.put("updated_at_epoch_ms", now)
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
        }
    }

    @Synchronized
    fun nextQueuedChildTask(preferredObjectiveId: String? = null): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        val eligible = (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.takeIf { task ->
                isClaimableAutomaticBuilderTask(task, tasks)
            }
        }
        val selected = if (preferredObjectiveId == null) eligible.firstOrNull()
        else eligible.firstOrNull { it.optString("objective_id") == preferredObjectiveId }
        return selected?.let { JSONObject(it.toString()) }
        }
    }

    internal fun prioritizeBuilderObjectiveTask(tasks: List<JSONObject>): JSONObject? =
        tasks.firstOrNull { it.optString("objective_id") == "F" } ?: tasks.firstOrNull()

    @Synchronized
    fun recordCandidatePublished(taskId: String, candidate: JSONObject) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Builder task no longer exists.")
        require(task.optString("status") == "EXECUTING") {
            "Builder task is no longer executing."
        }
        task.put("status", "CANDIDATE_PUBLISHED")
            .put("candidate", candidate)
            .put("checkpoint", JSONObject()
                .put("stage", "PULL_REQUEST_OPENED_CI_PENDING")
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("execution_state", "CANDIDATE_PUBLISHED_AWAITING_CI_SANDBOX_AND_SECOND_PASS_REVIEW")
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }

    @Synchronized
    fun nextCandidateForVerification(): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("status") == "CANDIDATE_PUBLISHED") {
                return JSONObject(task.toString())
            }
        }
        return null
        }
    }

    @Synchronized
    fun nextCandidateForSandbox(): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            val status = task.optString("status")
            val sandbox = task.optJSONObject("sandbox")
            val awaitingSandbox = status in setOf("CI_PASSED_AWAITING_SANDBOX", "CI_PASSED_AWAITING_REVIEW") ||
                (status == "CI_FAILED_AWAITING_SANDBOX_TRIAGE" && sandbox?.optString("status").isNullOrBlank())
            if (awaitingSandbox) return JSONObject(task.toString())
        }
        return null
        }
    }

    @Synchronized
    fun recordCandidateSandboxDispatched(taskId: String, runId: Long?) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Builder task no longer exists.")
        require(task.optString("status") in setOf(
            "CI_PASSED_AWAITING_SANDBOX",
            "CI_PASSED_AWAITING_REVIEW",
            "CI_FAILED_AWAITING_SANDBOX_TRIAGE"
        )) { "Candidate is not awaiting isolated sandbox verification." }
        val ciFailed = task.optJSONObject("ci")?.optString("state") == "FAILURE"
        task.put("status", if (ciFailed) "CI_FAILED_AWAITING_SANDBOX_TRIAGE" else "CI_PASSED_AWAITING_SANDBOX")
            .put("sandbox", JSONObject()
                .put("state", "DISPATCHED")
                .put("run_id", runId ?: JSONObject.NULL)
                .put("dispatched_at_epoch_ms", System.currentTimeMillis()))
            .put("checkpoint", JSONObject()
                .put("stage", "ISOLATED_SANDBOX_DISPATCHED")
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }

    @Synchronized
    fun recordCandidateSandboxResult(taskId: String, evidence: JSONObject) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Builder task no longer exists.")
        require(task.optString("status") in setOf(
            "CI_PASSED_AWAITING_SANDBOX",
            "CI_PASSED_AWAITING_REVIEW",
            "CI_FAILED_AWAITING_SANDBOX_TRIAGE"
        )) { "Candidate is not awaiting isolated sandbox verification." }
        val ciFailed = task.optJSONObject("ci")?.optString("state") == "FAILURE"
        val candidateSha = task.optJSONObject("candidate")?.optString("commit_sha").orEmpty()
        val disposition = CandidateRepairPlanner.classifySandboxOutcome(candidateSha, ciFailed, evidence)
        val actionableDefect = disposition.queueRepair
        val nextStatus = disposition.taskStatus
        task.put("status", nextStatus)
            .put("sandbox", evidence)
            .put("checkpoint", JSONObject()
                .put("stage", nextStatus)
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        val repairQueued = if (actionableDefect) appendRepairTask(
            tasks,
            task,
            JSONObject()
                .put("trigger", if (ciFailed) "candidate_ci_and_confirmed_sandbox_defect" else "candidate_sandbox_defect")
                .put("ci", task.optJSONObject("ci") ?: JSONObject())
                .put("sandbox", evidence)
        ) else false
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("execution_state", if (repairQueued) "FAILED_CANDIDATE_REPAIR_QUEUED" else nextStatus)
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }

    @Synchronized
    fun nextCandidateForReview(): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("status") == "SANDBOX_PASSED_AWAITING_REVIEW") {
                return JSONObject(task.toString())
            }
        }
        return null
        }
    }

    @Synchronized
    fun recordCandidateReview(taskId: String, review: JSONObject) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Builder task no longer exists.")
        require(task.optString("status") in setOf(
            "CI_PASSED_AWAITING_REVIEW",
            "SANDBOX_PASSED_AWAITING_REVIEW"
        )) { "Candidate is not awaiting the second-pass model review." }
        val stance = review.optString("stance")
        val nextStatus = when (stance) {
            "AGREE" -> "VERIFIED_CANDIDATE_AWAITING_OWNER_REVIEW"
            "DISPUTE", "ADD" -> "REVIEW_REQUIRES_REWORK"
            else -> "REVIEW_INCOMPLETE"
        }
        task.put("status", nextStatus)
            .put("second_pass_review", review)
            .put("review_independence", "NOT_INDEPENDENT")
            .put("checkpoint", JSONObject()
                .put("stage", nextStatus)
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        val repairQueued = if (stance == "DISPUTE" || stance == "ADD") appendRepairTask(
            tasks,
            task,
            JSONObject()
                .put("trigger", "second_pass_model_review")
                .put("ci", task.optJSONObject("ci") ?: JSONObject())
                .put("sandbox", task.optJSONObject("sandbox") ?: JSONObject())
                .put("review", review)
        ) else false
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("execution_state", if (repairQueued) "REVIEW_REPAIR_QUEUED" else nextStatus)
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }

    @Synchronized
    fun recordCandidateCiResult(taskId: String, checks: JSONObject) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Builder task no longer exists.")
        require(task.optString("status") == "CANDIDATE_PUBLISHED") {
            "Candidate is no longer awaiting CI."
        }
        val state = checks.optString("state")
        require(state in setOf("PENDING", "SUCCESS", "FAILURE")) { "Unknown CI state." }
        if (state != "PENDING") {
            task.put("status", if (state == "SUCCESS") "CI_PASSED_AWAITING_SANDBOX" else "CI_FAILED_AWAITING_SANDBOX_TRIAGE")
        }
        task.put("ci", checks)
            .put("checkpoint", JSONObject()
                .put("stage", when (state) {
                    "SUCCESS" -> "CI_PASSED_AWAITING_ISOLATED_SANDBOX"
                    "FAILURE" -> "CI_FAILED_REPAIR_REQUIRED"
                    else -> "CI_PENDING"
                })
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        }
    }

    private fun appendRepairTask(
        tasks: JSONArray,
        failedTask: JSONObject,
        evidence: JSONObject
    ): Boolean {
        val repair = CandidateRepairPlanner.createRepairTask(failedTask, evidence) ?: return false
        val repairId = repair.optString("task_id")
        if ((0 until tasks.length()).any { tasks.optJSONObject(it)?.optString("task_id") == repairId }) {
            return false
        }
        tasks.put(repair)
        return true
    }

    @Synchronized
    fun recoverInterruptedTasks(processInstanceId: String, nowEpochMs: Long = System.currentTimeMillis()): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        require(processInstanceId.isNotBlank())
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var recovered = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            val recordedProcess = task.optString("execution_process_id")
            val updatedAt = task.optLong("updated_at_epoch_ms", 0L)
            if (!ObjectiveTaskRecoveryPolicy.shouldRecover(
                    status = task.optString("status"),
                    recordedProcessId = recordedProcess,
                    currentProcessId = processInstanceId,
                    updatedAtEpochMs = updatedAt,
                    nowEpochMs = nowEpochMs,
                    staleAfterMs = EXECUTION_LEASE_STALE_MS
                )
            ) continue
            task.put("status", "QUEUED")
                .put("last_recovery_reason", "Recovered an interrupted Builder task after process-generation change or stale execution lease.")
                .put("checkpoint", JSONObject()
                    .put("stage", "RECOVERED_AFTER_INTERRUPTION")
                    .put("updated_at_epoch_ms", nowEpochMs))
                .put("updated_at_epoch_ms", nowEpochMs)
            recovered++
        }
        if (recovered > 0) {
            ledger.put("tasks", tasks)
                .put("updated_at_epoch_ms", nowEpochMs)
                .put("execution_state", "INTERRUPTED_TASKS_RECOVERED")
            writeAtomically(ledgerFile, ledger.toString(2))
        }
        return recovered
        }
    }

    @Synchronized
    fun markChildTaskExecuting(taskId: String, processInstanceId: String): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (!isClaimableAutomaticBuilderTask(task, tasks)) return false
        require(processInstanceId.isNotBlank())
        if (task.optBoolean("requires_owner_approval", true)) {
            task.put("owner_approval_status", "CONSUMED")
                .put("owner_approval_consumed_at_epoch_ms", System.currentTimeMillis())
        }
        task.put("status", "EXECUTING")
            .put("execution_process_id", processInstanceId)
            .put("checkpoint", JSONObject()
                .put("stage", "LOCAL_CANDIDATE_GENERATION")
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
        }
    }

    /**
     * Record one failed Builder execution and return its durable attempt count.
     * After the bounded automatic budget, suspend the task instead of putting
     * it back in QUEUED where every follow-up worker could retry forever.
     */
    @Synchronized
    fun recordChildTaskFailure(taskId: String, reason: String): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return 0
        val previousAttempts = task.optInt("builder_attempts", 0).coerceAtLeast(0)
        if (task.optString("status") != "EXECUTING") return previousAttempts

        val attempts = previousAttempts + 1
        val exhausted = attempts >= MAX_AUTOMATIC_BUILDER_ATTEMPTS
        task.put("status", if (exhausted) "BLOCKED" else "QUEUED")
            .put("last_builder_error", reason.take(400))
            .put("builder_attempts", attempts)
            .put("automatic_retry_exhausted", exhausted)
            .put("resume_requires_owner_action", exhausted)
            .put("checkpoint", JSONObject()
                .put("stage", if (exhausted) "AUTOMATIC_RETRY_BUDGET_EXHAUSTED" else "RETRYABLE_FAILURE")
                .put("attempt", attempts)
                .put("maximum_automatic_attempts", MAX_AUTOMATIC_BUILDER_ATTEMPTS)
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return attempts
        }
    }

    /** Return a running remote-agent task to QUEUED without charging a failure attempt. */
    @Synchronized
    fun recordChildTaskDeferred(taskId: String, reason: String, stage: String = "REMOTE_AGENT_RUNNING"): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (task.optString("status") != "EXECUTING") return false
        val polls = task.optInt("remote_agent_poll_attempts", 0).coerceAtLeast(0) + 1
        val pollBudgetExhausted = polls >= MAX_REMOTE_AGENT_POLL_ATTEMPTS
        task.put("status", if (pollBudgetExhausted) "BLOCKED" else "QUEUED")
            .put("last_builder_defer", reason.take(400))
            .put("remote_agent_poll_attempts", polls)
            .put("automatic_retry_exhausted", pollBudgetExhausted)
            .put("resume_requires_owner_action", pollBudgetExhausted)
            .put("checkpoint", JSONObject()
                .put("stage", if (pollBudgetExhausted) "REMOTE_AGENT_POLL_BUDGET_EXHAUSTED" else stage.take(80))
                .put("poll_attempt", polls)
                .put("maximum_poll_attempts", MAX_REMOTE_AGENT_POLL_ATTEMPTS)
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return !pollBudgetExhausted
        }
    }

    /**
     * A completed failed cloud Builder request may be retried after a bounded cooldown.
     * Each retry receives a new workflow task ID; the local objective task ID
     * remains stable and the retry budget survives process restarts.
     */
    @Synchronized
    fun recordChildTaskRemoteFailure(taskId: String, reason: String): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return 0
        val previousAttempts = task.optInt("remote_agent_attempts", 0).coerceAtLeast(0)
        if (task.optString("status") != "EXECUTING") return previousAttempts

        val attempts = previousAttempts + 1
        val exhausted = attempts >= MAX_AUTOMATIC_BUILDER_ATTEMPTS
        task.put("status", if (exhausted) "BLOCKED" else "QUEUED")
            .put("last_builder_error", reason.take(400))
            .put("remote_agent_attempts", attempts)
            .put("remote_agent_poll_attempts", 0)
            .put("automatic_retry_exhausted", exhausted)
            .put("resume_requires_owner_action", exhausted)
            .put("checkpoint", JSONObject()
                .put("stage", if (exhausted) "REMOTE_AGENT_RETRY_BUDGET_EXHAUSTED" else "REMOTE_AGENT_RETRYABLE_FAILURE")
                .put("attempt", attempts)
                .put("maximum_automatic_attempts", MAX_AUTOMATIC_BUILDER_ATTEMPTS)
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return attempts
        }
    }

    /** Suspend a terminal remote-agent failure without scheduling another identical run. */
    @Synchronized
    fun recordChildTaskBlocked(taskId: String, reason: String, stage: String = "REMOTE_AGENT_FAILED"): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (task.optString("status") != "EXECUTING") return false
        task.put("status", "BLOCKED")
            .put("last_builder_error", reason.take(400))
            .put("automatic_retry_exhausted", true)
            .put("resume_requires_owner_action", true)
            .put("checkpoint", JSONObject()
                .put("stage", stage.take(80))
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
        }
    }

    @Synchronized
    fun recordDecompositionFailure(parentTaskId: String, reason: String): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var attempts = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("task_id") != parentTaskId ||
                !ReaTaskLedgerCodec.isDecomposableParentTask(task.optString("task_type")) ||
                task.optString("status") != "QUEUED"
            ) continue
            attempts = task.optInt("decomposition_attempts", 0).coerceAtLeast(0) + 1
            val exhausted = attempts >= MAX_AUTOMATIC_DECOMPOSITION_ATTEMPTS
            task.put("status", if (exhausted) "BLOCKED" else "QUEUED")
                .put("decomposition_attempts", attempts)
                .put("last_decomposition_error", reason.take(400))
                .put("automatic_retry_exhausted", exhausted)
                .put("resume_requires_owner_action", exhausted)
                .put("checkpoint", JSONObject()
                    .put("stage", if (exhausted) "DECOMPOSITION_RETRY_BUDGET_EXHAUSTED" else "DECOMPOSITION_RETRYABLE_FAILURE")
                    .put("attempt", attempts)
                    .put("maximum_automatic_attempts", MAX_AUTOMATIC_DECOMPOSITION_ATTEMPTS)
                    .put("updated_at_epoch_ms", System.currentTimeMillis()))
                .put("updated_at_epoch_ms", System.currentTimeMillis())
            break
        }
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return attempts
        }
    }

    @Synchronized
    fun recordDecompositionBlocked(parentTaskId: String, reason: String, stage: String): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == parentTaskId } ?: return false
        if (task.optString("task_type") !in PARENT_TASK_TYPES ||
            task.optString("status") != "QUEUED"
        ) return false
        task.put("status", "BLOCKED")
            .put("last_decomposition_error", reason.take(400))
            .put("automatic_retry_exhausted", true)
            .put("resume_requires_owner_action", true)
            .put("checkpoint", JSONObject()
                .put("stage", stage.take(80))
                .put("updated_at_epoch_ms", System.currentTimeMillis()))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
        }
    }

    /** A new owner-issued Builder kick grants one fresh bounded retry budget. */
    /**
     * A newly eligible no-additional-payment provider pool may unblock a parent
     * that exhausted retries solely because no Builder resource/quota existed.
     * Each distinct pool grants one fresh bounded decomposition budget; unrelated
     * failures and owner-gated child work still require an explicit owner kick.
     */
    @Synchronized
    fun resumeBlockedParentsForResourceChange(resourceIds: List<String>): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val normalized = resourceIds.map(String::trim).filter(String::isNotEmpty).distinct().sorted()
        if (normalized.isEmpty()) return 0
        val fingerprint = sha256(normalized.joinToString("\n"))
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var resumed = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (!shouldResumeBlockedParentForResourceChange(task, fingerprint)) continue
            val prior = task.optJSONArray("resource_resume_fingerprints") ?: JSONArray()
            prior.put(fingerprint)
            task.put("resource_resume_fingerprints", prior)
                .put("status", "QUEUED")
                .put("decomposition_generation", task.optInt("decomposition_generation", 0).coerceAtLeast(0) + 1)
                .put("decomposition_attempts", 0)
                .put("automatic_retry_exhausted", false)
                .put("resume_requires_owner_action", false)
                .put("last_resource_resume_at_epoch_ms", System.currentTimeMillis())
                .put("checkpoint", JSONObject()
                    .put("stage", "NEW_BUILDER_RESOURCE_POOL_GRANTED_BOUNDED_RETRY")
                    .put("resource_pool_sha256", fingerprint)
                    .put("updated_at_epoch_ms", System.currentTimeMillis()))
                .put("updated_at_epoch_ms", System.currentTimeMillis())
            resumed++
        }
        if (resumed > 0) {
            ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
            writeAtomically(ledgerFile, ledger.toString(2))
        }
        return resumed
        }
    }

    @Synchronized
    fun resumeBlockedTasksForOwnerKick(): Int {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var resumed = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("task_type") !in PARENT_TASK_TYPES &&
                task.optString("task_type") != "BOUNDED_DEVELOPMENT_STEP"
            ) continue
            if (task.optString("status") != "BLOCKED" ||
                !task.optBoolean("resume_requires_owner_action", false)
            ) continue
            if (task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP") {
                val risk = task.optString("risk")
                val requiresApproval = task.optBoolean("requires_owner_approval", true)
                if (!task.optBoolean("reversible", false) ||
                    risk !in setOf("LOW", "MEDIUM") ||
                    (risk == "MEDIUM" && !requiresApproval) ||
                    (requiresApproval && task.optString("owner_approval_status") != "CONSUMED")
                ) continue
            }
            task.put("status", "QUEUED")
                .put(
                    "decomposition_generation",
                    task.optInt("decomposition_generation", 0).coerceAtLeast(0) +
                        (if (task.optString("task_type") in PARENT_TASK_TYPES) 1 else 0)
                )
                .put(
                    "remote_agent_generation",
                    task.optInt("remote_agent_generation", 0).coerceAtLeast(0) +
                        (if (task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP") 1 else 0)
                )
                .put("decomposition_attempts", 0)
                .put("builder_attempts", 0)
                .put("remote_agent_attempts", 0)
                .put("remote_agent_poll_attempts", 0)
                .put("automatic_retry_exhausted", false)
                .put("resume_requires_owner_action", false)
                .put("last_owner_resume_at_epoch_ms", System.currentTimeMillis())
                .put("checkpoint", JSONObject()
                    .put("stage", "OWNER_KICK_GRANTED_FRESH_RETRY_BUDGET")
                    .put("updated_at_epoch_ms", System.currentTimeMillis()))
                .put("updated_at_epoch_ms", System.currentTimeMillis())
            resumed++
        }
        if (resumed > 0) {
            ledger.put("updated_at_epoch_ms", System.currentTimeMillis())
                .put("execution_state", "OWNER_KICK_RESUMED_BLOCKED_TASKS")
            writeAtomically(ledgerFile, ledger.toString(2))
        }
        return resumed
        }
    }

    @Synchronized
    fun enqueueReaInvestigation(
        taskId: String,
        targetKind: String,
        targetLocator: String,
        targetSha256: String?,
        workflowKind: String,
        workflowFile: String,
        ownerApproved: Boolean,
        risk: String = "LOW"
    ): JSONObject {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = reconcile()
        val tasks = ledger.optJSONArray("tasks") ?: JSONArray()
        val existing = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
        if (existing != null) {
            val target = existing.optJSONObject("target") ?: JSONObject()
            val workflow = existing.optJSONObject("workflow") ?: JSONObject()
            require(
                existing.optString("task_type") == ReaTaskLedgerCodec.TASK_TYPE &&
                    target.optString("kind") == targetKind &&
                    target.optString("locator") == targetLocator &&
                    target.opt("sha256").takeUnless { it == JSONObject.NULL }?.toString() == targetSha256?.lowercase() &&
                    workflow.optString("kind") == workflowKind &&
                    workflow.optString("file") == workflowFile
            ) { "REA task id already belongs to a different target." }
            return JSONObject(existing.toString())
        }
        val objectives = ledger.getJSONArray("objectives")
        val objective = (0 until objectives.length()).map { objectives.getJSONObject(it) }
            .firstOrNull { it.optString("id") == "F" }
            ?: error("Objective F is missing from the canonical plan.")
        val planHash = ledger.optString("plan_sha256")
        val scopeHash = objective.optString("content_sha256")
        val task = ReaTaskLedgerCodec.create(
            taskId = taskId,
            targetKind = targetKind,
            targetLocator = targetLocator,
            targetSha256 = targetSha256,
            workflowKind = workflowKind,
            workflowFile = workflowFile,
            planSha256 = planHash,
            objectiveScopeSha256 = scopeHash,
            ownerApproved = ownerApproved,
            risk = risk,
            nowEpochMs = System.currentTimeMillis()
        )
        tasks.put(task)
        ledger.put("tasks", tasks)
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return JSONObject(task.toString())
        }
    }

    @Synchronized
    fun updateReaInvestigation(
        taskId: String,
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
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Execution ledger has no task collection.")
        val task = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("REA investigation task no longer exists.")
        val updated = ReaTaskLedgerCodec.update(
            task = task,
            nowEpochMs = System.currentTimeMillis(),
            status = status,
            runId = runId,
            runUrl = runUrl,
            headSha = headSha,
            conclusion = conclusion,
            summary = summary,
            packetAvailable = packetAvailable,
            packetId = packetId,
            packetError = packetError,
            lastError = lastError,
            checkpoint = checkpoint
        )
        ledger.put("tasks", tasks)
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomically(ledgerFile, ledger.toString(2))
        return JSONObject(updated.toString())
        }
    }

    @Synchronized
    fun reaInvestigation(taskId: String): JSONObject? {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        return (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .firstOrNull {
                it.optString("task_type") == ReaTaskLedgerCodec.TASK_TYPE &&
                    it.optString("task_id") == taskId
            }?.let { JSONObject(it.toString()) }
        }
    }

    @Synchronized
    fun reaInvestigations(): List<JSONObject> {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return emptyList()
        return (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .filter { it.optString("task_type") == ReaTaskLedgerCodec.TASK_TYPE }
            .sortedBy { it.optLong("created_at_epoch_ms") }
            .map { JSONObject(it.toString()) }
        }
    }

    @Synchronized
    fun cancelReaInvestigation(taskId: String): Boolean {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        val task = reaInvestigation(taskId) ?: return false
        if (ReaTaskLedgerCodec.isTerminal(task.optString("status"))) return false
        updateReaInvestigation(taskId, status = "CANCELLED", checkpoint = "OWNER_CANCELLED")
        return true
        }
    }

    fun snapshot(): JSONObject? = if (ledgerFile.isFile) {
        synchronized(REA_EXECUTION_LEDGER_PROCESS_LOCK) {
        runCatching { JSONObject(ledgerFile.readText(Charsets.UTF_8)) }.getOrNull()
        }
    } else null

    private fun writeAtomically(file: File, content: String) {
        if (!directory.exists() && !directory.mkdirs()) error("Cannot create execution ledger directory.")
        val temp = File(directory, file.name + ".tmp")
        temp.writeText(content, Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private val TERMINAL_TASK_STATES = setOf("ACCEPTED", "REJECTED", "CANCELLED", "STALE_PLAN_CHANGED", "DECOMPOSED")
        private val PARENT_TASK_TYPES = setOf("PHASE_EVIDENCE_ASSESSMENT", "OBJECTIVE_SCOPE_ASSESSMENT")
        internal const val PUBLIC_CLOUD_BUILDER_EXECUTOR = "CLOUD_NO_ADDITIONAL_PAYMENT"
        internal const val MAX_AUTOMATIC_BUILDER_ATTEMPTS = 3
        internal const val MAX_AUTOMATIC_DECOMPOSITION_ATTEMPTS = 6
        internal const val MAX_REMOTE_AGENT_POLL_ATTEMPTS = 40
        private const val EXECUTION_LEASE_STALE_MS = 6 * 60 * 60 * 1000L
    }
}


/** Returns true only once for each canonical objective scope in a ledger pass. */
internal fun registerObjectiveAssessmentScope(
    objectiveId: String,
    contentHash: String,
    activeObjectiveHashes: MutableSet<String>
): Boolean = activeObjectiveHashes.add("$objectiveId:$contentHash")


/**
 * Derive the ledger's summary from durable task states. Never label queued
 * parent assessments as decomposed merely because reconciliation completed.
 */
internal fun deriveObjectiveExecutionState(tasks: JSONArray): String {
    val parentTypes = setOf("PHASE_EVIDENCE_ASSESSMENT", "OBJECTIVE_SCOPE_ASSESSMENT")
    val entries = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
    val parents = entries.filter { it.optString("task_type") in parentTypes }
    val children = entries.filter { it.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" }
    val queuedChildren = children.filter { it.optString("status") == "QUEUED" }
    val eligibleChildren = queuedChildren.filter { task ->
        isClaimableAutomaticBuilderTask(task, tasks)
    }
    val ownerApprovalRequired = queuedChildren.any { task ->
        task.optBoolean("reversible", false) &&
            task.optString("risk") in setOf("LOW", "MEDIUM") &&
            task.optBoolean("requires_owner_approval", true) &&
            !isBuilderOwnerApprovalValid(task)
    }
    val waitingForDependencies = queuedChildren.any { task ->
        isEligibleForAutomaticBuilderExecution(task) &&
            !ObjectiveTaskDependencyGate.areSatisfied(task, tasks)
    }
    return when {
        children.any { it.optString("status") == "EXECUTING" } ->
            "BUILDER_CHILD_EXECUTION_IN_PROGRESS"
        parents.any { it.optString("status") == "QUEUED" } ->
            "OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION"
        parents.any { it.optString("status") == "BLOCKED" } ->
            "OBJECTIVE_DECOMPOSITION_BLOCKED"
        eligibleChildren.isNotEmpty() ->
            "WORK_BREAKDOWN_READY_CLOUD_BUILDER"
        ownerApprovalRequired ->
            "WAITING_FOR_OWNER_APPROVAL"
        waitingForDependencies ->
            "WAITING_FOR_TASK_DEPENDENCIES"
        queuedChildren.isNotEmpty() ->
            "BUILDER_CHILD_EXECUTION_BLOCKED"
        children.any { it.optString("status") == "BLOCKED" } ->
            "BUILDER_CHILD_EXECUTION_BLOCKED"
        entries.any { it.optString("status") == "CANDIDATE_PUBLISHED" } ->
            "CANDIDATE_PUBLISHED_AWAITING_INDEPENDENT_VERIFICATION"
        else -> "ALL_OBJECTIVES_DECOMPOSED_AWAITING_EXECUTOR"
    }
}
