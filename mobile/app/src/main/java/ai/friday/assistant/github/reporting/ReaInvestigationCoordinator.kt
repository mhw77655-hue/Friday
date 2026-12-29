package ai.friday.assistant.github.reporting

import ai.friday.assistant.bootstrap.plan.ObjectiveExecutionLedgerStore
import ai.friday.assistant.bootstrap.plan.ReaTaskLedgerCodec
import android.content.Context
import java.util.UUID
import org.json.JSONObject

/**
 * Owner-triggered bridge from Friday's Builder to repository-owned REA workflows.
 *
 * Investigation state lives in ObjectiveExecutionLedgerStore. Each investigation
 * is an independent child task; starting one never replaces or cancels another.
 */
class ReaInvestigationCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val ledgerStore = ObjectiveExecutionLedgerStore(appContext)
    private val packetStore = ReaAssimilationPacketStore(appContext)

    data class Snapshot(
        val investigationId: String,
        val runId: Long?,
        val status: String,
        val conclusion: String?,
        val url: String?,
        val summary: String?,
        val workflowKind: String = WORKFLOW_ANDROID,
        val packetAvailable: Boolean = false,
        val packetError: String? = null,
        val headSha: String? = null
    )

    /** Most recent active investigation, falling back to the latest historical task. */
    fun current(): Snapshot? =
        ReaTaskLedgerCodec.current(ledgerStore.reaInvestigations())?.let(::snapshot)

    /** All investigations, oldest first, for a multi-task UI or coordinator. */
    fun list(): List<Snapshot> = ledgerStore.reaInvestigations().map(::snapshot)

    fun get(investigationId: String): Snapshot? =
        ledgerStore.reaInvestigation(investigationId)?.let(::snapshot)

    /** Dispatch the fixed Android APK REA workflow as a child objective. */
    fun start(): Snapshot {
        val client = authorizedClient()
        val id = newInvestigationId()
        ledgerStore.enqueueReaInvestigation(
            taskId = id,
            targetKind = "android-apk-batch",
            targetLocator = "repository:mhw77655-hue/Friday@main",
            targetSha256 = null,
            workflowKind = WORKFLOW_ANDROID,
            workflowFile = ANDROID_WORKFLOW_FILE,
            ownerApproved = true
        )
        try {
            val runId = client.dispatchReaInvestigation(id)
            ledgerStore.updateReaInvestigation(
                taskId = id,
                status = "QUEUED",
                runId = runId,
                checkpoint = "WORKFLOW_DISPATCHED"
            )
        } catch (failure: Exception) {
            ledgerStore.updateReaInvestigation(
                taskId = id,
                status = "BLOCKED",
                lastError = failure.message ?: "GitHub rejected the REA workflow dispatch.",
                checkpoint = "DISPATCH_FAILED"
            )
            throw failure
        }
        ReaInvestigationPollWorker.check(appContext, id)
        return get(id) ?: error("REA task was dispatched but could not be read from the objective ledger.")
    }

    /** Dispatch the reviewed Neomas reference investigation as an independent child objective. */
    fun startNeomas(targetUrl: String = "https://neomas.app/"): Snapshot {
        val client = authorizedClient()
        val id = newInvestigationId()
        ledgerStore.enqueueReaInvestigation(
            taskId = id,
            targetKind = "website",
            targetLocator = targetUrl,
            targetSha256 = null,
            workflowKind = WORKFLOW_NEOMAS,
            workflowFile = NEOMAS_WORKFLOW_FILE,
            ownerApproved = true
        )
        try {
            val runId = client.dispatchNeomasInvestigation(id, targetUrl)
            ledgerStore.updateReaInvestigation(
                taskId = id,
                status = "QUEUED",
                runId = runId,
                checkpoint = "WORKFLOW_DISPATCHED"
            )
        } catch (failure: Exception) {
            ledgerStore.updateReaInvestigation(
                taskId = id,
                status = "BLOCKED",
                lastError = failure.message ?: "GitHub rejected the Neomas REA workflow dispatch.",
                checkpoint = "DISPATCH_FAILED"
            )
            throw failure
        }
        ReaInvestigationPollWorker.check(appContext, id)
        return get(id) ?: error("REA task was dispatched but could not be read from the objective ledger.")
    }

    /** Compatibility overload: refresh the most recent active investigation. */
    fun refresh(): Snapshot? = current()?.let { refresh(it.investigationId) }

    /**
     * Refresh exactly one investigation. Polling one task cannot affect any other
     * task, and a fast workflow may be observed first in its terminal state.
     */
    fun refresh(investigationId: String): Snapshot? {
        val before = get(investigationId) ?: return null
        if (before.status in setOf("failed", "cancelled")) return before
        if (before.status == "completed") {
            val evidenceReady = if (before.workflowKind == WORKFLOW_NEOMAS) {
                before.packetAvailable
            } else {
                !before.summary.isNullOrBlank()
            }
            if (evidenceReady) return before
        }

        val client = authorizedClient()
        val workflowFile = if (before.workflowKind == WORKFLOW_NEOMAS) {
            NEOMAS_WORKFLOW_FILE
        } else {
            ANDROID_WORKFLOW_FILE
        }
        val run = before.runId?.let { runId ->
            runCatching { client.getReaWorkflowRun(runId, workflowFile) }.getOrNull()
        } ?: if (before.workflowKind == WORKFLOW_NEOMAS) {
            client.findNeomasInvestigationRun(investigationId)
        } else {
            client.findReaInvestigationRun(investigationId)
        } ?: return before

        val nextStatus = when (run.status.lowercase()) {
            "queued", "waiting", "requested" -> "QUEUED"
            "in_progress" -> "IN_PROGRESS"
            "completed" -> when (run.conclusion?.lowercase()) {
                "success" -> "COMPLETED"
                "cancelled" -> "CANCELLED"
                else -> "FAILED"
            }
            else -> null
        }

        var summary = before.summary
        var packetAvailable = before.packetAvailable
        var packetId: String? = null
        var packetError: String? = before.packetError
        var lastError: String? = null
        var checkpoint = when (nextStatus) {
            "COMPLETED" -> "WORKFLOW_SUCCEEDED"
            "FAILED" -> "WORKFLOW_FAILED"
            "CANCELLED" -> "WORKFLOW_CANCELLED"
            "IN_PROGRESS" -> "WORKFLOW_RUNNING"
            "QUEUED" -> "WORKFLOW_QUEUED"
            else -> null
        }

        if (run.status == "completed" && run.conclusion == "success") {
            if (before.workflowKind == WORKFLOW_NEOMAS) {
                try {
                    // A packet saved before a failed assimilation is retried locally.
                    // This avoids downloading the same untrusted evidence again.
                    val packetJson = if (packetStore.exists(investigationId)) {
                        checkNotNull(packetStore.read(investigationId)) {
                            "Previously stored REA packet could not be read."
                        }
                    } else {
                        client.downloadNeomasAssimilationPacket(run.id)
                    }
                    val stored = packetStore.save(investigationId, packetJson)
                    val assimilated = ai.friday.assistant.FridayEngine.assimilateReaEvidence(packetJson)
                    val evidenceOnly = assimilated.candidates.isEmpty()
                    summary = JSONObject()
                        .put("packet_id", stored.packetId)
                        .put("target_locator", stored.targetLocator)
                        .put("finding_count", stored.findingCount)
                        .put("evidence_count", stored.evidenceCount)
                        .put("candidate_count", stored.candidateCount)
                        .put("mechanisms_assimilated", assimilated.storedCount)
                        .put("mechanism_candidates", assimilated.candidates.size)
                        .put("mechanism_source", "REA")
                        .put(
                            "mechanism_status",
                            if (evidenceOnly) "EVIDENCE_ONLY_NO_PROPOSALS"
                            else "HYPOTHESIS_REQUIRES_INDEPENDENT_VERIFICATION"
                        )
                        .toString()
                    packetAvailable = true
                    packetId = stored.packetId
                    packetError = ""
                    checkpoint = if (evidenceOnly) {
                        "PACKET_ASSIMILATED_EVIDENCE_ONLY"
                    } else {
                        "PACKET_ASSIMILATED_AS_UNVERIFIED_HYPOTHESES"
                    }
                } catch (failure: Exception) {
                    packetError = failure.message ?: "Friday could not assimilate the REA evidence packet."
                    lastError = packetError
                    checkpoint = "PACKET_ASSIMILATION_PENDING"
                }
            } else if (before.workflowKind == WORKFLOW_ANDROID && summary == null) {
                summary = runCatching { client.downloadReaInvestigationSummary(run.id) }
                    .onFailure { lastError = it.message ?: "Could not download Android REA summary." }
                    .getOrNull()
            }
        }

        ledgerStore.updateReaInvestigation(
            taskId = investigationId,
            status = nextStatus,
            runId = run.id,
            runUrl = run.url,
            headSha = run.headSha.takeIf { it.matches(Regex("[a-fA-F0-9]{40}")) },
            conclusion = run.conclusion,
            summary = summary,
            packetAvailable = packetAvailable,
            packetId = packetId,
            packetError = packetError,
            lastError = lastError,
            checkpoint = checkpoint
        )
        return get(investigationId)
    }

    /** Return the validated private packet for a specific investigation. */
    fun readAssimilationPacket(investigationId: String): String? {
        val task = get(investigationId) ?: return null
        if (task.workflowKind != WORKFLOW_NEOMAS || !task.packetAvailable) return null
        return packetStore.read(investigationId)
    }

    /** Compatibility overload: read the latest validated packet. */
    fun readAssimilationPacket(): String? =
        list().lastOrNull { it.packetAvailable }?.let { readAssimilationPacket(it.investigationId) }

    /** Cancel only the named investigation; retain its history in the shared ledger. */
    fun clear(investigationId: String) {
        ledgerStore.cancelReaInvestigation(investigationId)
        ReaInvestigationPollWorker.cancel(appContext, investigationId)
    }

    /** Compatibility overload: cancel the most recent active investigation only. */
    fun clear() {
        current()?.let { clear(it.investigationId) }
    }

    private fun authorizedClient(): GitHubDevelopmentRepositoryClient {
        val token = GitHubCredentialStore(appContext).read()
            ?: throw IllegalStateException("Save Friday's GitHub token before starting or refreshing REA.")
        return GitHubDevelopmentRepositoryClient(token)
    }

    private fun snapshot(task: JSONObject): Snapshot {
        val workflow = task.optJSONObject("workflow") ?: JSONObject()
        val packet = task.optJSONObject("evidence_packet") ?: JSONObject()
        val status = when (task.optString("status")) {
            "DISPATCH_PENDING" -> "dispatched"
            "QUEUED" -> "queued"
            "IN_PROGRESS" -> "in_progress"
            "COMPLETED" -> "completed"
            "FAILED" -> "failed"
            "BLOCKED" -> "blocked"
            "CANCELLED" -> "cancelled"
            else -> task.optString("status").lowercase()
        }
        val id = task.optString("task_id")
        return Snapshot(
            investigationId = id,
            runId = workflow.optLong("run_id", -1L).takeIf { it > 0L },
            status = status,
            conclusion = workflow.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
            url = workflow.optString("run_url").takeIf { it.isNotBlank() && it != "null" },
            summary = task.optString("summary").takeIf { it.isNotBlank() && it != "null" },
            workflowKind = workflow.optString("kind", WORKFLOW_ANDROID),
            packetAvailable = packet.optBoolean("available", false) || packetStore.exists(id),
            packetError = packet.optString("error").takeIf { it.isNotBlank() && it != "null" },
            headSha = workflow.optString("head_sha").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun newInvestigationId() = UUID.randomUUID().toString().replace("-", "")

    companion object {
        private const val WORKFLOW_ANDROID = "android"
        private const val WORKFLOW_NEOMAS = "neomas"
        private const val ANDROID_WORKFLOW_FILE = ".github/workflows/rea-investigation.yml"
        private const val NEOMAS_WORKFLOW_FILE = ".github/workflows/rea-neomas-investigation.yml"
    }
}
