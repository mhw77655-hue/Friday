package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.FridayEngine
import ai.friday.assistant.model.ModelTier
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.NetworkType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/**
 * Local-first Objective plan reconciler and work decomposer.
 *
 * It imports the canonical objectives, maintains durable evidence packets and,
 * when a verified local resident model is loaded, decomposes one parent packet
 * into bounded child tasks and executes isolated source candidates through
 * ObjectiveBuilderCandidateExecutor. It never marks an objective complete or
 * claims CI/physical-device evidence without recorded verification.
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
            val ledger = store.ensurePhaseAssessmentPackets()
            val manager = FridayEngine.modelManager
            val parent = store.nextQueuedParentTask()
            if (parent != null) {
                val localPlannerAvailable = manager?.let {
                    it.supportsPerRequestGenerationOptions() &&
                        (it.isTierAvailable(ModelTier.ON_DEMAND_REASONING) ||
                            it.isTierAvailable(ModelTier.RESIDENT))
                } == true
                if (!localPlannerAvailable || manager == null) {
                    val builderRouter = FridayEngine.builderCloudModelRouter
                    if (builderRouter != null && builderRouter.resourceIds().isNotEmpty()) {
                        ObjectiveCloudDecompositionWorker.enqueue(applicationContext, parent.getString("task_id"))
                        android.util.Log.i(TAG, "No resident model is installed; dispatched this PUBLIC objective digest to Friday's no-additional-payment cloud resource pool.")
                    } else {
                        android.util.Log.i(TAG, "Plan ledger ready; no eligible no-additional-payment cloud resource is available. The durable task remains queued.")
                    }
                    return@withContext Result.success()
                }
                try {
                    val decomposition = ObjectiveTaskDecomposer(manager).decompose(parent)
                    store.recordDecomposition(
                        parentTaskId = parent.getString("task_id"),
                        modelId = decomposition.modelId,
                        items = decomposition.items
                    )
                    android.util.Log.i(
                        TAG,
                        "Locally decomposed task " + parent.getString("task_id") +
                            " into " + decomposition.items.length() + " bounded work items."
                    )
                    enqueueFollowUp(applicationContext, parent.getString("task_id"))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (planningFailure: Exception) {
                    val parentTaskId = parent.optString("task_id")
                    store.recordDecompositionFailure(
                        parentTaskId = parentTaskId,
                        reason = planningFailure.message ?: planningFailure.javaClass.simpleName
                    )
                    val freeRouter = FridayEngine.builderCloudModelRouter
                    if (freeRouter != null && freeRouter.resourceIds().isNotEmpty()) {
                        // A loaded but underpowered or transiently failing local
                        // model must not strand the task while a no-additional-
                        // payment resource exists. The cloud worker independently
                        // verifies repository visibility and sends only a PUBLIC
                        // canonical-plan projection; it has no paid fallback.
                        ObjectiveCloudDecompositionWorker.enqueue(applicationContext, parentTaskId)
                        android.util.Log.i(
                            TAG,
                            "Local decomposition did not complete; queued the bounded public-only no-additional-payment cloud fallback."
                        )
                    } else {
                        android.util.Log.w(
                            TAG,
                            "Local task decomposition was deferred; no eligible free cloud fallback is registered.",
                            planningFailure
                        )
                    }
                }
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
                        android.util.Log.i(TAG, "Dispatched isolated cloud sandbox for Builder task " + sandboxTaskId)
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

            // A green CI result is not the final review. Inspect the exact
            // published diff with a separate public Seat, only when repository
            // visibility permits disclosure. The Seat cannot merge or promote.
            val pendingReview = store.nextCandidateForReview()
            if (pendingReview != null) {
                val candidate = pendingReview.optJSONObject("candidate")
                val commitSha = candidate?.optString("commit_sha").orEmpty()
                val reviewTaskId = pendingReview.optString("task_id")
                if (token == null) {
                    android.util.Log.i(TAG, "Independent review is blocked on repository authorization; the durable review task remains queued for the credential event.")
                    return@withContext Result.success()
                }
                try {
                    val repository = ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token)
                    val review = ObjectiveBuilderCandidateExecutor(applicationContext, repository, FridayEngine.builderCloudModelRouter)
                        .reviewCandidate(pendingReview, commitSha)
                    val evidence = org.json.JSONObject()
                        .put("candidate_diff", runCatching { repository.readCommitDiff(commitSha) }.getOrNull()
                            ?.take(CandidateRepairPlanner.MAX_REPAIR_CONTEXT_CHARS / 2).orEmpty())
                        .put("seat_id", review.seatId)
                        .put("provider", review.provider)
                        .put("model", review.model)
                        .put("utterance", review.utterance ?: org.json.JSONObject.NULL)
                        .put("stance", review.stance.name)
                        .put("stance_reason", review.stanceReason ?: org.json.JSONObject.NULL)
                        .put("presence", review.presence.name)
                        .put("transport", review.transport)
                        .put("error", review.error ?: org.json.JSONObject.NULL)
                        .put("reviewed_at_epoch_ms", System.currentTimeMillis())
                    store.recordCandidateReview(reviewTaskId, evidence)
                    if (ai.friday.assistant.github.reporting.GitHubDeviceReportConsentStore(applicationContext).isEnabled()) {
                        ai.friday.assistant.github.reporting.GitHubDeviceReportWorker.enqueue(
                            applicationContext, "builder-cycle"
                        )
                    }
                    enqueueFollowUp(applicationContext, reviewTaskId)
                    android.util.Log.i(TAG, "Candidate independent review recorded: " + review.stance.name)
                } catch (reviewFailure: Exception) {
                    android.util.Log.w(TAG, "Independent candidate review deferred.", reviewFailure)
                    enqueueFollowUp(applicationContext, reviewTaskId, initialDelaySeconds = 600)
                }
                return@withContext Result.success()
            }

            // Once parent packets have been decomposed, a resident model is preferred.
            // Otherwise the same bounded candidate contract uses only the separate
            // no-additional-payment Builder resource pool on public repository data.
            val child = store.nextQueuedChildTask()
                ?: return@withContext Result.success()
            if (token == null) {
                android.util.Log.i(TAG, "Builder is blocked on repository authorization; the durable task remains queued for the credential event.")
                return@withContext Result.success()
            }
            val taskId = child.optString("task_id")
            val localModelReady = manager?.let {
                it.supportsPerRequestGenerationOptions() &&
                    (it.isTierAvailable(ModelTier.ON_DEMAND_REASONING) ||
                        it.isTierAvailable(ModelTier.RESIDENT))
            } == true
            val cloudReady = !localModelReady &&
                FridayEngine.builderCloudModelRouter?.resourceIds()?.isNotEmpty() == true &&
                runCatching { ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token).isRepositoryPublic() }.getOrDefault(false)
            if (!localModelReady && !cloudReady) {
                android.util.Log.i(TAG, "Builder candidate has no eligible generation resource currently authorized; the durable task remains queued for a resource-authorization event.")
                return@withContext Result.success()
            }
            if (!store.markChildTaskExecuting(taskId, PROCESS_INSTANCE_ID)) {
                return@withContext Result.success()
            }
            try {
                val repository = ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token)
                val recoveryTitle = "Friday candidate: " + child.optString("goal").take(120)
                val recovered = repository.recoverExistingCandidate(
                    taskId = taskId,
                    title = recoveryTitle,
                    recoveryBody = "Recovered the exact existing immutable candidate branch after an interrupted Android execution. No source was regenerated. Re-run CI and independent review before any promotion."
                )
                if (recovered != null) {
                    val recoveredRecord = org.json.JSONObject()
                        .put("number", recovered.number)
                        .put("url", recovered.url)
                        .put("branch", recovered.branch)
                        .put("commit_sha", recovered.commitSha)
                        .put("files", 0)
                        .put("recovered_existing_branch", true)
                    store.recordCandidatePublished(taskId, recoveredRecord)
                    android.util.Log.i(TAG, "Recovered existing candidate PR #" + recovered.number)
                    enqueueFollowUp(applicationContext, taskId)
                } else {
                    val candidate = ObjectiveBuilderCandidateExecutor(applicationContext, repository, FridayEngine.builderCloudModelRouter).execute(child)
                    store.recordCandidatePublished(
                        taskId,
                        candidate.toJson().put("recovered_existing_branch", false)
                    )
                    android.util.Log.i(TAG, "Builder opened candidate PR #" + candidate.number)
                    enqueueFollowUp(applicationContext, taskId)
                }
            } catch (cancelled: CancellationException) {
                store.recordChildTaskFailure(taskId, "Builder operation was cancelled.")
                throw cancelled
            } catch (pending: BuilderRemoteTaskPendingException) {
                val shouldPollAgain = store.recordChildTaskDeferred(
                    taskId,
                    pending.message ?: "OpenCode remote task is still running."
                )
                if (shouldPollAgain) {
                    android.util.Log.i(TAG, "OpenCode task remains active remotely; checkpointed without consuming a failure attempt.")
                    enqueueFollowUp(applicationContext, taskId, initialDelaySeconds = 90)
                } else {
                    android.util.Log.w(TAG, "OpenCode task status polling reached its hard limit; task is BLOCKED with the remote checkpoint preserved.")
                }
                return@withContext Result.success()
            } catch (remoteFailed: BuilderRemoteTaskFailedException) {
                val attempts = store.recordChildTaskRemoteFailure(
                    taskId,
                    remoteFailed.message ?: "OpenCode remote task failed."
                )
                if (attempts in 1 until ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_BUILDER_ATTEMPTS) {
                    val delaySeconds = 600L * (1L shl (attempts - 1).coerceAtMost(2))
                    android.util.Log.w(
                        TAG,
                        "OpenCode run failed; preserving its evidence and scheduling bounded retry $attempts/${ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_BUILDER_ATTEMPTS} after $delaySeconds seconds.",
                        remoteFailed
                    )
                    enqueueFollowUp(applicationContext, taskId, initialDelaySeconds = delaySeconds)
                } else {
                    android.util.Log.w(
                        TAG,
                        "OpenCode remote retry budget exhausted; task is BLOCKED with its checkpoint preserved.",
                        remoteFailed
                    )
                }
                return@withContext Result.success()
            } catch (rateLimited: BuilderCloudRateLimitedException) {
                val attempts = store.recordChildTaskFailure(
                    taskId,
                    "No-additional-payment Builder resources are rate-limited; durable work was deferred."
                )
                if (attempts in 1 until ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_BUILDER_ATTEMPTS) {
                    val delaySeconds = 600L * (1L shl (attempts - 1).coerceAtMost(2))
                    android.util.Log.i(
                        TAG,
                        "Builder task rate-limited; scheduling bounded retry $attempts/${ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_BUILDER_ATTEMPTS} after $delaySeconds seconds."
                    )
                    enqueueFollowUp(applicationContext, taskId, initialDelaySeconds = delaySeconds)
                } else {
                    android.util.Log.w(
                        TAG,
                        "Builder task reached its automatic retry budget and is BLOCKED with its checkpoint preserved; no further request will be sent."
                    )
                }
                return@withContext Result.success()
            } catch (builderFailure: Exception) {
                val attempts = store.recordChildTaskFailure(
                    taskId,
                    builderFailure.message ?: builderFailure.javaClass.simpleName
                )
                android.util.Log.w(TAG, "Builder candidate was not published; its durable failure checkpoint was preserved.", builderFailure)
                if (attempts in 1 until ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_BUILDER_ATTEMPTS) {
                    val delaySeconds = 60L * (1L shl (attempts - 1).coerceAtMost(2))
                    enqueueFollowUp(applicationContext, taskId, initialDelaySeconds = delaySeconds)
                } else {
                    android.util.Log.w(TAG, "Builder task is suspended after exhausting its automatic retry budget.")
                }
            }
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
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build()
            )
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(UNIQUE_FOLLOWUP_TAG)
            .build()
        val uniqueName = UNIQUE_FOLLOWUP_PREFIX + completedParentTaskId +
            if (initialDelaySeconds > 0L) "-retry-" + (System.currentTimeMillis() / 60_000L) else ""
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName,
            ExistingWorkPolicy.KEEP,
            request
        )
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
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            val initial = initialRequest(constraints)
            manager.enqueueUniqueWork(
                UNIQUE_INITIAL_WORK,
                ExistingWorkPolicy.KEEP,
                initial
            )
            val periodic = PeriodicWorkRequestBuilder<ObjectiveExecutionWorker>(
                6, TimeUnit.HOURS
            ).setConstraints(constraints).addTag(UNIQUE_PERIODIC_WORK).build()
            manager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
        }

        /**
         * Explicit Builder kick: replace only a pending/blocked initial chain.
         * The command bridge refuses to call this while any Builder worker is
         * RUNNING, so a durable cloud request or candidate verification is not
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
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_INITIAL_WORK,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                initialRequest(constraints)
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
