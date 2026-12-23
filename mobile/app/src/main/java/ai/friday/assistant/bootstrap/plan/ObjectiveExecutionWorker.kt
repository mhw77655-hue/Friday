package ai.friday.assistant.bootstrap.plan

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkInfo
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/**
 * Local-only Objective reconciler and GitHub CI evidence verifier.
 *
 * It imports canonical objectives and maintains durable evidence packets.
 * No remote AI provider is used for decomposition, candidate synthesis or
 * review. Until a verified local Builder backend and owner-approval path are
 * available, new source work remains explicitly blocked rather than falling
 * back to a hosted model. Existing candidate CI/sandbox evidence is still
 * reconciled; objectives are never marked complete without evidence.
 */
class ObjectiveExecutionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = ObjectiveExecutionLedgerStore(applicationContext)
        try {
            if (!hasVerifiedCanonicalPlan(applicationContext)) {
                // The plan sync worker owns import and remote refresh. Never
                // race it or create a second plan snapshot in the executor.
                ObjectivePlanSyncWorker.enqueue(applicationContext)
                if (runAttemptCount < MAX_TRANSIENT_WORKER_RETRIES) {
                    android.util.Log.i(TAG, "Canonical plan synchronization is pending; bounded Builder retry ${runAttemptCount + 1}/$MAX_TRANSIENT_WORKER_RETRIES.")
                    return@withContext Result.retry()
                }
                android.util.Log.w(TAG, "Canonical plan is still unavailable after bounded retries; execution is suspended until a plan-sync/resource event.")
                return@withContext Result.failure(
                    Data.Builder().putString("reason", "canonical_plan_unavailable_after_bounded_retries").build()
                )
            }
            store.reconcile()
            val recoveredTasks = store.recoverInterruptedTasks(PROCESS_INSTANCE_ID)
            if (recoveredTasks > 0) {
                android.util.Log.i(TAG, "Recovered $recoveredTasks interrupted Builder task(s) from durable checkpoints.")
            }
            store.ensurePhaseAssessmentPackets()
            val ownerApprovalChild = store.nextOwnerApprovalTask()
            if (ownerApprovalChild != null) {
                android.util.Log.i(
                    TAG,
                    "Builder work is queued for explicit owner approval; no model or remote provider may self-authorize source changes."
                )
                return@withContext Result.success()
            }
            // Objective F is the Builder's own capability-acquisition milestone.
            // Finish its ready child work before spending provider quota decomposing
            // unrelated roadmap objectives.
            val priorityBuilderChild = store.nextQueuedChildTask(preferredObjectiveId = "F")
            // Do not let additional decomposition starve already executable work
            // from another objective. Objective F remains first, then any eligible
            // child runs before the next parent requests local-model decomposition.
            val nextEligibleChild = priorityBuilderChild ?: store.nextQueuedChildTask()
            val parent = if (nextEligibleChild == null) store.nextQueuedParentTask() else null
            if (parent != null) {
                val parentId = parent.optString("task_id")
                store.recordDecompositionBlocked(
                    parentId,
                    "Local Builder decomposition backend is not yet available. Remote AI providers are disabled; no objective source or prompt was sent to a cloud model.",
                    "LOCAL_MODEL_UNAVAILABLE"
                )
                android.util.Log.i(TAG, "Objective parent remains blocked until a verified on-device Builder model is available.")
                return@withContext Result.success()
            }

            val token = ai.friday.assistant.github.reporting.GitHubCredentialStore(
                applicationContext
            ).read()

            // Poll the candidate's remote CI before generating another patch.
            val pendingCandidate = store.nextCandidateForVerification()
            if (pendingCandidate != null) {
                val candidate = pendingCandidate.optJSONObject("candidate")
                val commitSha = candidate?.optString("commit_sha").orEmpty()
                val candidateTaskId = pendingCandidate.optString("task_id")
                if (token == null) {
                    android.util.Log.i(TAG, "Candidate CI verification is blocked on repository authorization; the durable verification task remains queued for the credential event.")
                    return@withContext Result.success()
                }
                try {
                    val checks = ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token)
                        .inspectCandidateChecks(commitSha)
                    val evidence = org.json.JSONObject()
                        .put("state", checks.state)
                        .put("total", checks.total)
                        .put("completed", checks.completed)
                        .put("failed", checks.failed)
                        .put("details", org.json.JSONArray(checks.details))
                        .put("checked_at_epoch_ms", System.currentTimeMillis())
                    store.recordCandidateCiResult(candidateTaskId, evidence)
                    when (checks.state) {
                        "PENDING" -> enqueueFollowUp(applicationContext, candidateTaskId, initialDelaySeconds = 60)
                        "SUCCESS" -> enqueueFollowUp(applicationContext, candidateTaskId)
                        "FAILURE" -> enqueueFollowUp(applicationContext, candidateTaskId) // Run the isolated sandbox and collect repair evidence before generating a fix.
                    }
                    android.util.Log.i(TAG, "Candidate PR CI state: " + checks.state)
                } catch (checkFailure: Exception) {
                    android.util.Log.w(TAG, "Candidate CI inspection deferred.", checkFailure)
                    enqueueFollowUp(applicationContext, candidateTaskId, initialDelaySeconds = 600)
                }
                return@withContext Result.success()
            }

            // A green repository CI run is not sufficient evidence. Friday
            // dispatches a second, disposable hosted-runner sandbox against the
            // exact candidate commit and waits for its machine-readable proof.
            val pendingSandbox = store.nextCandidateForSandbox()
            if (pendingSandbox != null) {
                val candidate = pendingSandbox.optJSONObject("candidate")
                val candidateSha = candidate?.optString("commit_sha").orEmpty()
                val sandboxTaskId = pendingSandbox.optString("task_id")
                if (token == null) {
                    android.util.Log.i(TAG, "Candidate sandbox verification is blocked on repository authorization; the durable verification task remains queued for the credential event.")
                    return@withContext Result.success()
                }
                if (!candidateSha.matches(Regex("[0-9a-f]{40}"))) {
                    store.recordCandidateSandboxResult(
                        sandboxTaskId,
                        org.json.JSONObject()
                            .put("status", "FAIL")
                            .put("reason", "Candidate commit SHA is missing or malformed.")
                    )
                    enqueueFollowUp(applicationContext, sandboxTaskId)
                    return@withContext Result.success()
                }
                try {
                    val repository = ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token)
                    val priorSandbox = pendingSandbox.optJSONObject("sandbox")
                    val ci = pendingSandbox.optJSONObject("ci")
                    val ciFailed = ci?.optString("state") == "FAILURE"
                    val checkDetails = ci?.optJSONArray("details") ?: org.json.JSONArray()
                    val testProfile = repository.selectCandidateSandboxProfile(
                        (0 until checkDetails.length()).map { checkDetails.optString(it) }
                    )
                    var run = repository.findCandidateSandboxRun(sandboxTaskId)
                    if (priorSandbox?.optString("state") != "DISPATCHED" && run == null) {
                        val runId = repository.dispatchCandidateSandbox(
                            sandboxTaskId, candidateSha, ciFailed, testProfile
                        )
                        store.recordCandidateSandboxDispatched(sandboxTaskId, runId)
                        enqueueFollowUp(applicationContext, sandboxTaskId, initialDelaySeconds = 600)
                        android.util.Log.i(TAG, "Dispatched isolated GitHub Actions sandbox for Builder task " + sandboxTaskId)
                        return@withContext Result.success()
                    }
                    if (priorSandbox?.optString("state") != "DISPATCHED" && run != null) {
                        // Recover a dispatch whose HTTP response arrived just before Friday was closed.
                        store.recordCandidateSandboxDispatched(sandboxTaskId, run.id)
                    }
                    if (run == null || run.status != "completed") {
                        enqueueFollowUp(applicationContext, sandboxTaskId, initialDelaySeconds = 600)
                        android.util.Log.i(TAG, "Isolated candidate sandbox is queued or running.")
                        return@withContext Result.success()
                    }
                    val evidence = runCatching {
                        val summary = org.json.JSONObject(repository.downloadCandidateSandboxSummary(run.id))
                        val expected = summary.optString("expected_commit_sha")
                        val actual = summary.optString("checked_out_commit_sha")
                        val apkDigest = summary.optString("apk_sha256")
                        val reaSummary = summary.optJSONObject("rea_summary")
                        val reaIds = reaSummary?.optJSONArray("evidence_ids")
                        val reaProvenanceValid = summary.optString("rea_status") == "COMPLETED" &&
                            reaSummary != null &&
                            reaSummary.optInt("schema_version", -1) == 1 &&
                            reaSummary.optString("candidate_commit_sha") == candidateSha &&
                            reaSummary.optString("apk_sha256") == apkDigest &&
                            reaSummary.optString("rea_version") == "6.10.1" &&
                            reaSummary.optString("report_sha256") == summary.optString("rea_report_sha256") &&
                            reaIds != null && reaIds.length() > 0
                        if (summary.optString("rea_status") == "COMPLETED" && !reaProvenanceValid) {
                            // Retain the run record, but do not feed mismatched REA
                            // observations into repair synthesis as trusted evidence.
                            summary.put("rea_status", "REJECTED_PROVENANCE")
                            summary.remove("rea_summary")
                            summary.remove("rea_evidence_excerpt")
                        }
                        val valid = run.conclusion == "success" &&
                            summary.optInt("schema_version", -1) == 1 &&
                            summary.optString("task_id") == sandboxTaskId &&
                            expected == candidateSha && actual == candidateSha &&
                            summary.optString("test_profile") == testProfile &&
                            summary.optString("status") == "PASS" &&
                            apkDigest.matches(Regex("[0-9a-f]{64}"))
                        org.json.JSONObject()
                            .put("status", if (valid) "PASS" else "FAIL")
                            .put("run_id", run.id)
                            .put("run_url", run.url)
                            .put("run_conclusion", run.conclusion ?: org.json.JSONObject.NULL)
                            .put("expected_commit_sha", expected)
                            .put("checked_out_commit_sha", actual)
                            .put("test_profile", summary.optString("test_profile"))
                            .put("apk_sha256", apkDigest)
                            .put("summary", summary)
                            .put("reason", if (valid) "Exact candidate commit passed isolated $testProfile verification." else "Sandbox evidence was incomplete, mismatched or failed.")
                    }.getOrElse { failure ->
                        org.json.JSONObject()
                            .put("status", "FAIL")
                            .put("run_id", run.id)
                            .put("run_url", run.url)
                            .put("reason", "Sandbox evidence could not be validated: " + (failure.message ?: failure.javaClass.simpleName).take(300))
                    }
                    // Preserve the exact failed candidate diff alongside CI, sandbox and
                    // any REA evidence. The ledger turns this immutable episode into
                    // one bounded repair task; it never retries the same patch blindly.
                    val candidateDiff = runCatching { repository.readCommitDiff(candidateSha) }.getOrNull()
                    if (!candidateDiff.isNullOrBlank()) {
                        evidence.put("candidate_diff", candidateDiff.take(CandidateRepairPlanner.MAX_REPAIR_CONTEXT_CHARS / 2))
                    }
                    store.recordCandidateSandboxResult(sandboxTaskId, evidence)
                    enqueueFollowUp(applicationContext, sandboxTaskId)
                    android.util.Log.i(TAG, "Isolated candidate sandbox result: " + evidence.optString("status"))
                } catch (sandboxFailure: Exception) {
                    android.util.Log.w(TAG, "Isolated candidate sandbox inspection deferred.", sandboxFailure)
                    enqueueFollowUp(applicationContext, sandboxTaskId, initialDelaySeconds = 600)
                }
                return@withContext Result.success()
            }

            // Never replace the unavailable local second-pass review with a hosted
            // model. Record an incomplete review so this candidate cannot be
            // mistaken for a verified candidate or starve other queued work.
            val pendingReview = store.nextCandidateForReview()
            if (pendingReview != null) {
                val reviewTaskId = pendingReview.optString("task_id")
                store.recordCandidateReview(
                    reviewTaskId,
                    org.json.JSONObject()
                        .put("stance", "AWAY")
                        .put("presence", "AWAY")
                        .put("provider", "local-only")
                        .put("model", "unavailable")
                        .put("transport", "local-model-not-loaded")
                        .put("error", "Local second-pass review is unavailable. Remote AI providers are disabled; this is not a pass.")
                        .put("blocked_at_epoch_ms", System.currentTimeMillis())
                )
                return@withContext Result.success()
            }

            // Candidate synthesis is local-only. Until the on-device model and
            // owner-approval workflow are available, preserve the task as blocked.
            val child = nextEligibleChild ?: return@withContext Result.success()
            val taskId = child.optString("task_id")
            store.recordChildTaskBlocked(
                taskId,
                "Local Builder candidate synthesis and its owner-approval policy are not yet available. Remote AI providers are disabled; no source was sent to a hosted model.",
                "LOCAL_BUILDER_UNAVAILABLE"
            )
            android.util.Log.i(TAG, "Builder child task remains blocked; no cloud fallback was attempted.")
            Result.success()
        } catch (invalidPlan: IllegalArgumentException) {
            val planFile = File(
                File(applicationContext.filesDir, "friday-development/plan"),
                "canonical-delivery-plan.md"
            )
            if (!planFile.isFile && runAttemptCount < 8) Result.retry()
            else {
                android.util.Log.e(TAG, "Canonical Objective 1 plan is invalid", invalidPlan)
                Result.failure()
            }
        } catch (failure: java.io.IOException) {
            if (runAttemptCount < MAX_TRANSIENT_WORKER_RETRIES) Result.retry()
            else {
                android.util.Log.w(TAG, "Transient GitHub/IO work exhausted its bounded worker retry budget.", failure)
                Result.failure(Data.Builder().putString("reason", "io_retry_budget_exhausted").build())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.e(TAG, "Objective execution planning failed", failure)
            Result.failure()
        }
    }

    private fun enqueueFollowUp(context: Context, completedParentTaskId: String, initialDelaySeconds: Long = 0L) {
        val request = OneTimeWorkRequestBuilder<ObjectiveExecutionWorker>()
            .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(UNIQUE_FOLLOWUP_TAG)
            .build()
        val uniqueName = UNIQUE_FOLLOWUP_PREFIX + completedParentTaskId +
            if (initialDelaySeconds > 0L) "-retry-" + (System.currentTimeMillis() / 60_000L) else ""
        enqueueUniqueWorkReplacingBlocked(WorkManager.getInstance(context), uniqueName, request)
    }

    private fun hasVerifiedCanonicalPlan(context: Context): Boolean = runCatching {
        val directory = File(context.filesDir, "friday-development/plan")
        val planFile = File(directory, "canonical-delivery-plan.md")
        val metadataFile = File(directory, "objective-ledger.json")
        if (!planFile.isFile || !metadataFile.isFile) return@runCatching false
        val markdown = planFile.readText(Charsets.UTF_8)
        val objectives = ObjectivePlanParser.parse(markdown)
        val expected = ('A'..'G').map { it.toString() }.toSet()
        val metadata = JSONObject(metadataFile.readText(Charsets.UTF_8))
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(markdown.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        ObjectivePlanSyncPolicy.isCurrentPlan(
            existingPlanValid = objectives.map { it.id }.toSet().containsAll(expected),
            metadataMatches = metadata.optInt("schema_version") == 1 &&
                metadata.optString("content_sha256") == digest,
            installedSourceRevision = metadata.optString("source_revision_at_install"),
            currentSourceRevision = ai.friday.assistant.BuildConfig.SOURCE_REVISION
        )
    }.getOrDefault(false)

    companion object {
        private const val TAG = "FridayObjectivePlan"
        private const val MAX_TRANSIENT_WORKER_RETRIES = 3
        private val PROCESS_INSTANCE_ID = java.util.UUID.randomUUID().toString()
        const val UNIQUE_INITIAL_WORK = "friday-objective-execution-ledger-init"
        const val UNIQUE_PERIODIC_WORK = "friday-objective-execution-ledger-reconcile"
        private const val UNIQUE_FOLLOWUP_PREFIX = "friday-objective-decompose-after-"
        internal const val UNIQUE_FOLLOWUP_TAG = "friday-objective-decomposition"

        fun enqueue(context: Context) {
            val manager = WorkManager.getInstance(context)
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val initial = initialRequest(constraints)
            enqueueUniqueWorkReplacingBlocked(manager, UNIQUE_INITIAL_WORK, initial)
            val periodic = PeriodicWorkRequestBuilder<ObjectiveExecutionWorker>(
                6, TimeUnit.HOURS
            ).setConstraints(constraints).addTag(UNIQUE_PERIODIC_WORK).build()
            manager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodic
            )
        }

        /**
         * Explicit Builder kick: replace only a pending/blocked initial chain.
         * The command bridge refuses to call this while any Builder worker is
         * RUNNING, so a durable Builder or candidate-verification operation is not
         * interrupted. REPLACE clears stale WorkManager prerequisites/backoff
         * that KEEP would preserve forever.
         */
        fun kick(context: Context) {
            // Plan synchronization must finish before the objective executor
            // validates the installed plan revision. A unique chain also
            // replaces stale ENQUEUED/BLOCKED work left by earlier app builds.
            ObjectivePlanSyncWorker.enqueueThenBuilderExecution(context)
        }

        /**
         * A resource/authorization change is an event, not a periodic poll.
         * Append a fresh run behind any in-flight initial run so a credential
         * saved just after a worker checked its old state cannot be lost.
         */
        fun wakeAfterResourceChange(context: Context) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            enqueueUniqueWorkReplacingBlocked(
                WorkManager.getInstance(context),
                UNIQUE_INITIAL_WORK,
                initialRequest(constraints)
            )
        }

        /**
         * WorkManager persists constraints with an existing request. Refresh a
         * stale ENQUEUED/BLOCKED request after this app version removes the old
         * battery/storage gates, but never cancel a request already RUNNING.
         */
        internal fun enqueueUniqueWorkReplacingBlocked(
            manager: WorkManager,
            uniqueName: String,
            request: OneTimeWorkRequest
        ) {
            val alreadyRunning = runCatching {
                manager.getWorkInfosForUniqueWork(uniqueName)
                    .get(5, TimeUnit.SECONDS)
                    .any { it.state == WorkInfo.State.RUNNING }
            }.getOrDefault(true)
            manager.enqueueUniqueWork(
                uniqueName,
                if (alreadyRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,
                request
            )
        }

        private fun initialRequest(constraints: Constraints) =
            OneTimeWorkRequestBuilder<ObjectiveExecutionWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .addTag(UNIQUE_INITIAL_WORK)
                .build()
    }
}
