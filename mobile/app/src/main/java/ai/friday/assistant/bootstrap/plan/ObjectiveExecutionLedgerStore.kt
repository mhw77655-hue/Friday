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
class ObjectiveExecutionLedgerStore(context: Context) {
    private val directory = File(context.filesDir, "friday-development/plan")
    private val planFile = File(directory, "canonical-delivery-plan.md")
    private val ledgerFile = File(directory, "execution-ledger.json")

    @Synchronized
    fun reconcile(): JSONObject {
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

    @Synchronized
    fun ensurePhaseAssessmentPackets(): JSONObject {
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

    @Synchronized
    fun nextQueuedParentTask(): JSONObject? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        val queued = (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.takeIf {
                it.optString("status") == "QUEUED" &&
                    it.optString("task_type") in PARENT_TASK_TYPES
            }
        }
        return prioritizeBuilderObjectiveTask(queued)?.let { JSONObject(it.toString()) }
    }

    @Synchronized
    fun hasQueuedParentTasks(): Boolean = nextQueuedParentTask() != null

    @Synchronized
    fun recordDecomposition(
        parentTaskId: String,
        modelId: String,
        items: JSONArray
    ) {
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.getJSONArray("tasks")
        val parentIndex = (0 until tasks.length()).firstOrNull { index ->
            tasks.getJSONObject(index).optString("task_id") == parentTaskId
        } ?: error("Parent task no longer exists.")
        val parent = tasks.getJSONObject(parentIndex)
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


    @Synchronized
    fun nextQueuedChildTask(preferredObjectiveId: String? = null): JSONObject? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        val eligible = (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.takeIf { task ->
                task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" &&
                    task.optString("status") == "QUEUED" &&
                    !isAwaitingSupervisor(task, System.currentTimeMillis()) &&
                    task.optBoolean("reversible", false) &&
                    task.optString("risk") == "LOW" &&
                    !task.optBoolean("requires_owner_approval", true) &&
                    ObjectiveTaskDependencyGate.areSatisfied(task, tasks)
            }
        }
        val selected = if (preferredObjectiveId == null) eligible.firstOrNull()
        else eligible.firstOrNull { it.optString("objective_id") == preferredObjectiveId }
        return selected?.let { JSONObject(it.toString()) }
    }

    internal fun prioritizeBuilderObjectiveTask(tasks: List<JSONObject>): JSONObject? =
        tasks.firstOrNull { it.optString("objective_id") == "F" } ?: tasks.firstOrNull()

    @Synchronized
    fun recordCandidatePublished(taskId: String, candidate: JSONObject) {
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


    @Synchronized
    fun nextSupervisorConsultation(nowEpochMs: Long = System.currentTimeMillis()): JSONObject? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        val pending = (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.let { task ->
                val consultation = task.optJSONObject("supervisor_consultation") ?: return@let null
                if (task.optString("status") != "QUEUED" ||
                    task.optString("task_type") != "BOUNDED_DEVELOPMENT_STEP" ||
                    task.optString("risk") != "LOW" ||
                    !task.optBoolean("reversible", false) ||
                    task.optBoolean("requires_owner_approval", true) ||
                    consultation.optString("state") != "REQUESTED" ||
                    consultation.optLong("expires_at_epoch_ms") <= nowEpochMs
                ) return@let null
                task to consultation
            }
        }.minByOrNull { it.second.optLong("created_at_epoch_ms") } ?: return null
        val (task, consultation) = pending
        return JSONObject()
            .put("available", true)
            .put("task_id", task.optString("task_id"))
            .put("objective_id", task.optString("objective_id"))
            .put("repair_attempt", task.optInt("repair_attempt"))
            .put("goal", task.optString("goal").take(1_000))
            .put("acceptance_criteria", JSONArray(task.optJSONArray("acceptance_criteria")?.toString() ?: "[]"))
            .put("request", JSONObject(consultation.toString()))
            .put("candidate", JSONObject()
                .put("commit_sha", consultation.optString("candidate_sha"))
                .put("number", consultation.opt("candidate_pr_number") ?: JSONObject.NULL)
                .put("url", consultation.optString("candidate_url").take(300))
                .put("branch", consultation.optString("candidate_branch").take(120)))
            .put("private_phone_data_included", false)
            .put("conversation_history_included", false)
    }

    @Synchronized
    fun recordSupervisorResponse(
        taskId: String,
        requestId: String,
        candidateSha: String,
        responseId: String,
        provider: String,
        response: JSONObject,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        require(taskId.matches(Regex("[A-Za-z0-9._:-]{8,160}"))) { "supervisor_task_id_invalid" }
        require(requestId.matches(Regex("^sup-[0-9a-f]{32}$"))) { "supervisor_request_id_invalid" }
        require(candidateSha.matches(Regex("^[0-9a-f]{40}$"))) { "supervisor_candidate_sha_invalid" }
        require(responseId.matches(Regex("^[A-Za-z0-9._:-]{8,128}$"))) { "supervisor_response_id_invalid" }
        require(provider in setOf("CHATGPT", "CLAUDE")) { "supervisor_provider_invalid" }
        val requiredKeys = setOf(
            "diagnosis", "recommended_fix", "hypotheses", "regression_tests",
            "risk_notes", "evidence_requests", "confidence"
        )
        require(response.keys().asSequence().toSet() == requiredKeys) {
            "supervisor_response_schema_invalid"
        }
        fun boundedText(key: String, maximum: Int): String {
            val value = response.opt(key)
            require(value is String && value.isNotBlank() && value.length <= maximum) {
                "supervisor_response_field_invalid"
            }
            return value.trim()
        }
        fun boundedArray(key: String, minimumItems: Int, maximumItems: Int, maximumChars: Int): JSONArray {
            val source = response.optJSONArray(key)
                ?: throw IllegalArgumentException("supervisor_response_field_invalid")
            require(source.length() in minimumItems..maximumItems) { "supervisor_response_field_invalid" }
            val target = JSONArray()
            for (index in 0 until source.length()) {
                val value = source.opt(index)
                require(value is String && value.isNotBlank() && value.length <= maximumChars) {
                    "supervisor_response_field_invalid"
                }
                target.put(value.trim())
            }
            return target
        }
        val diagnosis = boundedText("diagnosis", 1_200)
        val recommendedFix = boundedText("recommended_fix", 1_600)
        val hypotheses = boundedArray("hypotheses", 0, 5, 500)
        val regressionTests = boundedArray("regression_tests", 1, 8, 400)
        val riskNotes = boundedText("risk_notes", 1_000)
        val evidenceRequests = boundedArray("evidence_requests", 0, 5, 400)
        val confidenceValue = response.opt("confidence")
        require(confidenceValue is Number && confidenceValue.toDouble() % 1.0 == 0.0 &&
            confidenceValue.toInt() in 0..100) { "supervisor_response_field_invalid" }
        val canonicalResponse = JSONObject()
            .put("diagnosis", diagnosis)
            .put("recommended_fix", recommendedFix)
            .put("hypotheses", hypotheses)
            .put("regression_tests", regressionTests)
            .put("risk_notes", riskNotes)
            .put("evidence_requests", evidenceRequests)
            .put("confidence", confidenceValue.toInt())
        require(!SUPERVISOR_SECRET_PATTERN.containsMatchIn(canonicalResponse.toString())) {
            "supervisor_response_sensitive_content_rejected"
        }
        val digest = sha256("$provider|$responseId|$candidateSha|$canonicalResponse")
        val ledger = snapshot() ?: error("Execution ledger is not initialized.")
        val tasks = ledger.optJSONArray("tasks") ?: error("Task ledger is missing.")
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId }
            ?: error("Supervisor task no longer exists.")
        require(task.optString("status") == "QUEUED" &&
            task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" &&
            task.optString("risk") == "LOW" && task.optBoolean("reversible", false) &&
            !task.optBoolean("requires_owner_approval", true)) {
            "supervisor_task_not_eligible"
        }
        val consultation = task.optJSONObject("supervisor_consultation")
            ?: throw IllegalStateException("Supervisor consultation is not attached to this task.")
        require(consultation.optString("request_id") == requestId &&
            consultation.optString("candidate_sha") == candidateSha) {
            "supervisor_request_identity_mismatch"
        }
        require(consultation.optLong("expires_at_epoch_ms") > nowEpochMs &&
            consultation.optString("state") in setOf("REQUESTED", "RESPONSE_RECEIVED")) {
            "supervisor_request_expired_or_closed"
        }
        val responses = consultation.optJSONArray("responses") ?: JSONArray()
        for (index in 0 until responses.length()) {
            val existing = responses.getJSONObject(index)
            if (existing.optString("provider") == provider) {
                require(existing.optString("response_id") == responseId &&
                    existing.optString("response_sha256") == digest) {
                    "supervisor_provider_already_responded"
                }
                return true
            }
        }
        require(responses.length() < 2) { "supervisor_response_limit_reached" }
        responses.put(canonicalResponse
            .put("provider", provider)
            .put("response_id", responseId)
            .put("candidate_sha", candidateSha)
            .put("response_sha256", digest)
            .put("received_at_epoch_ms", nowEpochMs))
        consultation.put("responses", responses)
            .put("state", "RESPONSE_RECEIVED")
            .put("updated_at_epoch_ms", nowEpochMs)
        task.put("supervisor_consultation", consultation)
            .put("checkpoint", JSONObject()
                .put("stage", "SUPERVISOR_GUIDANCE_RECEIVED")
                .put("updated_at_epoch_ms", nowEpochMs))
            .put("updated_at_epoch_ms", nowEpochMs)
        ledger.put("updated_at_epoch_ms", nowEpochMs)
            .put("execution_state", "SUPERVISOR_GUIDANCE_READY_FOR_BOUNDED_REPAIR")
        writeAtomically(ledgerFile, ledger.toString(2))
        return true
    }

    @Synchronized
    fun expireStaleSupervisorConsultations(nowEpochMs: Long = System.currentTimeMillis()): Int {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var expired = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            val consultation = task.optJSONObject("supervisor_consultation") ?: continue
            if (consultation.optString("state") == "REQUESTED" &&
                consultation.optLong("expires_at_epoch_ms") in 1 until nowEpochMs
            ) {
                consultation.put("state", "EXPIRED")
                    .put("expired_at_epoch_ms", nowEpochMs)
                task.put("supervisor_consultation", consultation)
                    .put("updated_at_epoch_ms", nowEpochMs)
                expired++
            }
        }
        if (expired > 0) {
            ledger.put("updated_at_epoch_ms", nowEpochMs)
                .put("execution_state", "SUPERVISOR_WAIT_EXPIRED_BUILDER_MAY_RESUME")
            writeAtomically(ledgerFile, ledger.toString(2))
        }
        return expired
    }

    @Synchronized
    fun nextAwaitingSupervisorTaskId(nowEpochMs: Long = System.currentTimeMillis()): String? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        return (0 until tasks.length()).mapNotNull { index ->
            tasks.optJSONObject(index)?.takeIf { isAwaitingSupervisor(it, nowEpochMs) }
                ?.optString("task_id")?.takeIf { it.isNotBlank() }
        }.firstOrNull()
    }

    private fun isAwaitingSupervisor(task: JSONObject, nowEpochMs: Long): Boolean {
        val consultation = task.optJSONObject("supervisor_consultation") ?: return false
        return task.optString("status") == "QUEUED" &&
            task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" &&
            consultation.optString("state") == "REQUESTED" &&
            consultation.optLong("expires_at_epoch_ms") > nowEpochMs
    }

    @Synchronized
    fun nextCandidateForVerification(): JSONObject? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("status") == "CANDIDATE_PUBLISHED") {
                return JSONObject(task.toString())
            }
        }
        return null
    }

    @Synchronized
    fun nextCandidateForSandbox(): JSONObject? {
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

    @Synchronized
    fun recordCandidateSandboxDispatched(taskId: String, runId: Long?) {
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

    @Synchronized
    fun recordCandidateSandboxResult(taskId: String, evidence: JSONObject) {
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

    @Synchronized
    fun nextCandidateForReview(): JSONObject? {
        val tasks = snapshot()?.optJSONArray("tasks") ?: return null
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("status") == "SANDBOX_PASSED_AWAITING_REVIEW") {
                return JSONObject(task.toString())
            }
        }
        return null
    }

    @Synchronized
    fun recordCandidateReview(taskId: String, review: JSONObject) {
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

    @Synchronized
    fun recordCandidateCiResult(taskId: String, checks: JSONObject) {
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
        val failedCandidate = failedTask.optJSONObject("candidate") ?: JSONObject()
        val candidateSha = failedCandidate.optString("commit_sha")
        val now = System.currentTimeMillis()
        val trigger = evidence.optString("trigger").take(80)
        val requestId = "sup-" + sha256(repairId + "|" + candidateSha + "|" + trigger).take(32)
        val sandbox = evidence.optJSONObject("sandbox") ?: JSONObject()
        val summary = sandbox.optJSONObject("summary") ?: JSONObject()
        val ci = evidence.optJSONObject("ci") ?: JSONObject()
        val review = evidence.optJSONObject("review") ?: JSONObject()
        repair.put("supervisor_consultation", JSONObject()
            .put("schema_version", 1)
            .put("request_id", requestId)
            .put("state", "REQUESTED")
            .put("candidate_sha", candidateSha)
            .put("candidate_pr_number", failedCandidate.opt("number") ?: JSONObject.NULL)
            .put("candidate_url", failedCandidate.optString("url").take(300))
            .put("candidate_branch", failedCandidate.optString("branch").take(120))
            .put("trigger", trigger)
            .put("ci_state", ci.optString("state").take(20))
            .put("failure_classification", summary.optString("failure_classification").take(32))
            .put("test_profile", summary.optString("test_profile").take(80))
            .put("failure_summary", buildString {
                append("Exact candidate isolated-test classification: ")
                append(summary.optString("failure_classification", "UNKNOWN").take(32))
                append("; evidence=")
                append(summary.optString("failure_evidence_kind", "NONE").take(24))
                append("; test_failures=")
                append(summary.optInt("test_failure_count"))
                append("; compiler_diagnostics=")
                append(summary.optInt("compiler_diagnostic_count"))
                append("; lint_errors=")
                append(summary.optInt("lint_error_count"))
                if (review.optString("stance").isNotBlank()) {
                    append("; independent_review=")
                    append(review.optString("stance").take(20))
                }
            }.take(600))
            .put("review_stance", review.optString("stance").take(20))
            .put("repair_context_sha256", sha256(repair.optString("repair_context")))
            .put("created_at_epoch_ms", now)
            .put("expires_at_epoch_ms", now + SUPERVISOR_CONSULTATION_TTL_MS)
            .put("responses", JSONArray()))
        tasks.put(repair)
        return true
    }

    @Synchronized
    fun recoverInterruptedTasks(processInstanceId: String, nowEpochMs: Long = System.currentTimeMillis()): Int {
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

    @Synchronized
    fun markChildTaskExecuting(taskId: String, processInstanceId: String): Boolean {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == taskId } ?: return false
        if (task.optString("status") != "QUEUED") return false
        require(processInstanceId.isNotBlank())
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

    /**
     * Record one failed Builder execution and return its durable attempt count.
     * After the bounded automatic budget, suspend the task instead of putting
     * it back in QUEUED where every follow-up worker could retry forever.
     */
    @Synchronized
    fun recordChildTaskFailure(taskId: String, reason: String): Int {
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

    /** Return a running remote-agent task to QUEUED without charging a failure attempt. */
    @Synchronized
    fun recordChildTaskDeferred(taskId: String, reason: String, stage: String = "REMOTE_AGENT_RUNNING"): Boolean {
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

    /**
     * A completed failed cloud Builder request may be retried after a bounded cooldown.
     * Each retry receives a new workflow task ID; the local objective task ID
     * remains stable and the retry budget survives process restarts.
     */
    @Synchronized
    fun recordChildTaskRemoteFailure(taskId: String, reason: String): Int {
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

    /** Suspend a terminal remote-agent failure without scheduling another identical run. */
    @Synchronized
    fun recordChildTaskBlocked(taskId: String, reason: String, stage: String = "REMOTE_AGENT_FAILED"): Boolean {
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

    @Synchronized
    fun recordDecompositionFailure(parentTaskId: String, reason: String): Int {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var attempts = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("task_id") != parentTaskId || task.optString("status") != "QUEUED") continue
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

    @Synchronized
    fun recordDecompositionBlocked(parentTaskId: String, reason: String, stage: String): Boolean {
        val ledger = snapshot() ?: return false
        val tasks = ledger.optJSONArray("tasks") ?: return false
        val task = (0 until tasks.length()).map { tasks.getJSONObject(it) }
            .firstOrNull { it.optString("task_id") == parentTaskId } ?: return false
        if (task.optString("status") != "QUEUED") return false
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

    /** A new owner-issued Builder kick grants one fresh bounded retry budget. */
    @Synchronized
    fun resumeBlockedTasksForOwnerKick(): Int {
        val ledger = snapshot() ?: return 0
        val tasks = ledger.optJSONArray("tasks") ?: return 0
        var resumed = 0
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            if (task.optString("status") != "BLOCKED" ||
                !task.optBoolean("resume_requires_owner_action", false)
            ) continue
            if (task.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" &&
                (!task.optBoolean("reversible", false) ||
                    task.optString("risk") != "LOW" ||
                    task.optBoolean("requires_owner_approval", true))
            ) continue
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

    @Synchronized
    fun snapshot(): JSONObject? = if (ledgerFile.isFile) {
        runCatching { JSONObject(ledgerFile.readText(Charsets.UTF_8)) }.getOrNull()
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
        internal const val PUBLIC_CLOUD_BUILDER_EXECUTOR = "CLOUD_OMNIROUTE"
        internal const val MAX_AUTOMATIC_BUILDER_ATTEMPTS = 3
        internal const val MAX_AUTOMATIC_DECOMPOSITION_ATTEMPTS = 6
        internal const val MAX_REMOTE_AGENT_POLL_ATTEMPTS = 40
        internal const val SUPERVISOR_CONSULTATION_TTL_MS = 6 * 60 * 60 * 1000L
        private val SUPERVISOR_SECRET_PATTERN = Regex(
            "(?i)(github_pat_[A-Za-z0-9_]{20,}|gh[pousr]_[A-Za-z0-9]{20,}|sk-(?:proj-)?[A-Za-z0-9_-]{20,}|bearer\\s+[A-Za-z0-9._-]{20,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)"
        )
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
    return when {
        entries.any { it.optString("status") == "CANDIDATE_PUBLISHED" } ->
            "CANDIDATE_PUBLISHED_AWAITING_INDEPENDENT_VERIFICATION"
        children.any { it.optString("status") == "EXECUTING" } ->
            "BUILDER_CHILD_EXECUTION_IN_PROGRESS"
        parents.any { it.optString("status") == "QUEUED" } ->
            "OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION"
        parents.any { it.optString("status") == "BLOCKED" } ->
            "OBJECTIVE_DECOMPOSITION_BLOCKED"
        children.any { it.optString("status") == "QUEUED" } ->
            "WORK_BREAKDOWN_READY_CLOUD_BUILDER"
        children.any { it.optString("status") == "BLOCKED" } ->
            "BUILDER_CHILD_EXECUTION_BLOCKED"
        else -> "ALL_OBJECTIVES_DECOMPOSED_AWAITING_EXECUTOR"
    }
}
