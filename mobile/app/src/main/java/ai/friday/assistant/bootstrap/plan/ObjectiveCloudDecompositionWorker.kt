package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cloud-only objective decomposition for the engineering Builder.
 *
 * Phone-resident models are deliberately not consulted. Only the canonical
 * public objective/phase digest is sent. This worker uses the dedicated
 * no-additional-payment Builder resource pool; ChatGPT
 * background-use consent is not a prerequisite. Its digest-bound dispatch
 * authorization derives from the owner-approved canonical plan. It never
 * gives a cloud model execution, repository-write, merge or release authority.
 */
class ObjectiveCloudDecompositionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getString(KEY_TASK_ID)
            ?: return@withContext Result.failure(Data.Builder().putString("reason", "missing_task_id").build())
        val router = FridayEngine.builderCloudModelRouter
        if (router == null || router.resourceIds().isEmpty()) {
            android.util.Log.i(TAG, "No eligible no-additional-payment Builder resource is currently registered.")
            return@withContext Result.success(
                Data.Builder().putString("status", "waiting_for_builder_resource").putString("task_id", taskId).build()
            )
        }

        // A PUBLIC classification is not proof that the source repository is public.
        // Verify repository visibility before any objective scope leaves the handset.
        val repositoryToken = ai.friday.assistant.github.reporting.GitHubCredentialStore(
            applicationContext
        ).read()
        if (repositoryToken == null) {
            android.util.Log.i(TAG, "Cloud decomposition is waiting: repository visibility cannot be verified without owner-configured GitHub authorization.")
            return@withContext Result.success(
                Data.Builder().putString("status", "waiting_for_repository_visibility_verification")
                    .putString("task_id", taskId).build()
            )
        }
        val repository = ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(repositoryToken)
        val repositoryIsPublic = runCatching { repository.isRepositoryPublic() }.getOrDefault(false)
        if (!mayDispatchPublicProjection(repositoryToken != null, repositoryIsPublic)) {
            android.util.Log.i(TAG, "Cloud decomposition is blocked: repository is private or its public visibility could not be verified.")
            return@withContext Result.success(
                Data.Builder().putString("status", "blocked_non_public_or_unverified_repository")
                    .putString("task_id", taskId).build()
            )
        }

        val store = ObjectiveExecutionLedgerStore(applicationContext)
        val nextParent = store.nextQueuedParentTask()
        val parent = nextParent?.takeIf { it.optString("task_id") == taskId }
        if (parent == null) {
            val nextTaskId = nextParentTaskToEnqueue(
                requestedTaskId = taskId,
                nextQueuedParentTaskId = nextParent?.optString("task_id")
            )
            if (nextTaskId != null) {
                // A stale/out-of-order WorkManager request must not silently consume
                // the only wake-up for the durable queue head. Re-enqueue the actual
                // next parent under its unique work name; KEEP deduplicates concurrent
                // superseded workers and preserves any in-flight request.
                enqueue(applicationContext, nextTaskId)
                android.util.Log.i(TAG, "Superseded cloud work handed scheduling to the current queued parent.")
            }
            val status = if (nextParent == null) "no_queued_parent" else "superseded_parent_not_next"
            return@withContext Result.success(
                Data.Builder().putString("status", status).putString("task_id", taskId).build()
            )
        }
        val revision = BuildConfig.SOURCE_REVISION.takeIf { it.isNotBlank() } ?: "unknown"
        val projection = buildProjection(parent, revision)
        val cloud = BuilderCloudTaskWorker(applicationContext, router)
        val digest = projection.projectionDigest()

        var checkpointBeforeAttempt: ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.Checkpoint? = null
        var checkpointInspectionCompleted = false
        try {
            // Inspect by stable task ID before matching the current digest.
            // Older versions included the expiring approval timestamp in the
            // digest; their RUNNING/INCOMPLETE checkpoint must still block a
            // duplicate even when the newly generated digest differs.
            checkpointBeforeAttempt = cloud.latestCheckpoint(projection.taskId)
            checkpointInspectionCompleted = true
            if (checkpointBeforeAttempt != null && checkpointBeforeAttempt?.contextDigest != digest) {
                store.recordDecompositionBlocked(
                    taskId,
                    "A different projection owns this durable task journal; no duplicate request is safe.",
                    "DECOMPOSITION_CHECKPOINT_DIGEST_MISMATCH"
                )
                android.util.Log.w(TAG, "A different projection owns this durable task journal; task blocked with its checkpoint preserved.")
                return@withContext Result.success(
                    Data.Builder().putString("status", "blocked_checkpoint_digest_mismatch")
                        .putString("task_id", taskId).build()
                )
            }
            if (checkpointBeforeAttempt?.state ==
                    ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.RUNNING ||
                checkpointBeforeAttempt?.state ==
                    ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.INCOMPLETE
            ) {
                store.recordDecompositionBlocked(
                    taskId,
                    "The previous cloud request is RUNNING/INCOMPLETE and cannot be safely repeated.",
                    "DECOMPOSITION_AMBIGUOUS_PRIOR_REQUEST"
                )
                android.util.Log.w(TAG, "Cloud decomposition has an ambiguous prior request; task blocked and checkpoint preserved.")
                return@withContext Result.success(
                    Data.Builder().putString("status", "blocked_ambiguous_prior_request")
                        .putString("task_id", taskId).build()
                )
            }
            val checkpoint = cloud.recoverCheckpoint(projection.taskId, digest)

            if (checkpoint == null ||
                checkpoint.state == ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.RETRYABLE
            ) {
                // The parent objective is owner-approved and the projection is
                // PUBLIC. Dispatch authorization is digest-bound and renewed only after an
                // explicit no-cost provider quota rejection. The canonical plan authorizes
                // bounded assessment; this is not represented as a fresh owner interaction.
                cloud.authorizeDispatch(projection)
            }
            val result = cloud.execute(projection)
            val decomposition = ObjectiveTaskDecomposer.parseCloudResponse(
                result.output,
                "builder-cloud:" + result.model
            )
            store.recordDecomposition(
                parentTaskId = taskId,
                modelId = decomposition.modelId,
                items = decomposition.items
            )
            android.util.Log.i(TAG, "Provider-neutral Builder cloud worker decomposed " + taskId + " into " + decomposition.items.length() + " bounded work items.")
            // APPEND_OR_REPLACE guarantees a fresh executor pass even when an
            // initial or periodic reconciliation is still finishing.
            ObjectiveExecutionWorker.wakeAfterResourceChange(applicationContext)
            Result.success(
                Data.Builder()
                    .putString("status", "decomposed")
                    .putString("task_id", taskId)
                    .putString("model", result.model)
                    .build()
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (failure is BuilderCloudRateLimitedException) {
                BuilderCloudRequestPacer.markRateLimited(applicationContext)
            }
            // Retry automatically only when the journal proves no request was sent, or
            // every selected provider explicitly rejected before generation (quota).
            // The total failure budget lives in the objective ledger, so a later periodic
            // worker cannot reset it and turn a deferred task into an infinite retry loop.
            val checkpointAfterFailure = runCatching { cloud.latestCheckpoint(projection.taskId) }
            val after = checkpointAfterFailure.getOrNull()
            val ambiguousCheckpoint = !checkpointInspectionCompleted ||
                checkpointAfterFailure.isFailure ||
                after?.state == ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.RUNNING ||
                after?.state == ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.INCOMPLETE
            val completedButRejected = after?.state ==
                ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.COMPLETED
            val retryAttempt = inputData.getInt(KEY_SAFE_RETRY_ATTEMPT, 0)
            val attempts = if (ambiguousCheckpoint || completedButRejected) {
                store.recordDecompositionBlocked(
                    taskId,
                    failure.message ?: "Cloud result could not be accepted; no automatic replay is safe.",
                    if (completedButRejected) "DECOMPOSITION_OUTPUT_REJECTED" else "DECOMPOSITION_AMBIGUOUS_REQUEST_OUTCOME"
                )
                ObjectiveExecutionLedgerStore.MAX_AUTOMATIC_DECOMPOSITION_ATTEMPTS
            } else {
                store.recordDecompositionFailure(taskId, failure.message ?: failure.javaClass.simpleName)
            }
            val retryScheduled = canRetryAfterFailure(
                totalFailureAttempts = attempts,
                checkpointInspectionCompleted = checkpointInspectionCompleted,
                before = checkpointBeforeAttempt,
                after = after,
                retryAttempt = retryAttempt
            )
            if (retryScheduled) {
                enqueueSafeRetry(applicationContext, taskId, retryAttempt + 1)
                android.util.Log.i(TAG, "Cloud decomposition was safely deferred; scheduled bounded automatic retry ${retryAttempt + 1}/$MAX_SAFE_RETRIES.")
            } else {
                android.util.Log.w(TAG, "Cloud objective decomposition did not complete; its persisted retry budget or checkpoint state now controls whether it remains queued or is blocked.", failure)
            }
            // This attempt did not decompose the objective. Mark it failed in
            // WorkManager even when a separate, bounded retry was queued; SUCCESS
            // here hid rate-limit and provider failures from operational status.
            Result.failure(
                Data.Builder()
                    .putString("status", if (retryScheduled) "safe_retry_scheduled" else "deferred_or_blocked")
                    .putString("task_id", taskId)
                    .putString("reason", failure.javaClass.simpleName)
                    .putBoolean("automatic_retry_scheduled", retryScheduled)
                    .putInt("total_failure_attempts", attempts)
                    .build()
            )
        }
    }

    companion object {
        private const val TAG = "FridayObjectiveCloud"
        private const val KEY_TASK_ID = "task_id"
        private const val KEY_SAFE_RETRY_ATTEMPT = "safe_retry_attempt"
        private const val MAX_SAFE_RETRIES = 6
        private const val SAFE_RETRY_DELAY_SECONDS = 60L
        internal const val WORK_TAG_PREFIX = "friday-objective-cloud-decomposition-"

        internal fun buildProjection(parent: JSONObject, sourceRevision: String, now: Long = System.currentTimeMillis()): BuilderCloudTaskProjection {
            val parentTaskId = parent.optString("task_id")
            val generation = parent.optInt("decomposition_generation", 0).coerceAtLeast(0)
            // Each explicit owner resume gets a fresh journal identity. Automatic
            // cooldown retries keep the same generation and therefore cannot duplicate
            // an ambiguous request after process death.
            val taskId = parentTaskId.take(80) + "-g" + generation
            val publicContext = JSONObject()
                .put("objective_id", parent.optString("objective_id"))
                .put("phase_id", parent.opt("phase_id") ?: JSONObject.NULL)
                .put("plan_sha256", parent.optString("plan_sha256"))
                .put("acceptance_criteria", parent.optString("acceptance_criteria"))
                .put("canonical_scope_markdown", parent.optString("scope_markdown").take(6_000))
            return BuilderCloudTaskProjection(
                taskId = taskId,
                goal = parent.optString("goal").take(1_000),
                instructions = """
                    Decompose this canonical objective assessment into 1-4 bounded work items.
                    Return only JSON with this exact shape:
                    {"work_items":[{"id":"short-lowercase-id","goal":"one bounded outcome","acceptance_criteria":["observable criterion"],"evidence_needed":["specific proof"],"risk":"LOW|MEDIUM|HIGH","reversible":true,"requires_owner_approval":false,"dependencies":[],"dependency_state":"UNRESOLVED"}]}
                    Do not claim implementation, testing, acceptance or device evidence. Do not invent dependencies. Use dependencies only when explicitly stated in the supplied canonical scope. High-risk or irreversible work must require owner approval. No source patches, shell commands, secrets, permission changes, signing, releases, merges or execution.
                """.trimIndent(),
                context = publicContext.toString(),
                sourceRevision = sourceRevision.take(160).ifBlank { "unknown" },
                acceptanceCriteria = listOf(
                    "Return 1-4 work items matching the supplied JSON schema.",
                    "Every item has explicit acceptance criteria and evidence requirements.",
                    "Risk and owner-approval fields obey the protected execution policy."
                ),
                classification = BuilderCloudTaskProjection.Classification.PUBLIC,
                expiresAtEpochMs = now + TimeUnit.HOURS.toMillis(1)
            ).also { it.validate(now) }
        }

        internal fun nextParentTaskToEnqueue(
            requestedTaskId: String,
            nextQueuedParentTaskId: String?
        ): String? = nextQueuedParentTaskId
            ?.takeIf { it.isNotBlank() && it != requestedTaskId }

        internal fun mayDispatchPublicProjection(
            repositoryCredentialConfigured: Boolean,
            repositoryVisibilityVerifiedPublic: Boolean
        ): Boolean = repositoryCredentialConfigured && repositoryVisibilityVerifiedPublic

        internal fun canRetryAfterFailure(
            totalFailureAttempts: Int,
            checkpointInspectionCompleted: Boolean,
            before: ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.Checkpoint?,
            after: ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.Checkpoint?,
            retryAttempt: Int
        ): Boolean = totalFailureAttempts in 1 until MAX_SAFE_RETRIES &&
            canRetrySafely(checkpointInspectionCompleted, before, after, retryAttempt)

        internal fun canRetrySafely(
            checkpointInspectionCompleted: Boolean,
            before: ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.Checkpoint?,
            after: ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.Checkpoint?,
            retryAttempt: Int
        ): Boolean =
            checkpointInspectionCompleted &&
                retryAttempt in 0 until MAX_SAFE_RETRIES &&
                (
                    after?.state == ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.RETRYABLE ||
                    (
                        before == after &&
                        before?.state != ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.RUNNING &&
                        before?.state != ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore.State.INCOMPLETE
                    )
                )

        private fun enqueueSafeRetry(context: Context, taskId: String, attempt: Int) {
            val request = OneTimeWorkRequestBuilder<ObjectiveCloudDecompositionWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_TASK_ID, taskId)
                        .putInt(KEY_SAFE_RETRY_ATTEMPT, attempt)
                        .build()
                )
                .setInitialDelay(SAFE_RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresStorageNotLow(true)
                        .build()
                )
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .addTag(WORK_TAG_PREFIX)
                .addTag(WORK_TAG_PREFIX + taskId)
                .build()
            val uniqueName = WORK_TAG_PREFIX + taskId + "-safe-retry-" + attempt
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueName,
                ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun enqueue(context: Context, taskId: String) {
            require(taskId.isNotBlank() && taskId.length <= 96)
            val request = OneTimeWorkRequestBuilder<ObjectiveCloudDecompositionWorker>()
                .setInputData(Data.Builder().putString(KEY_TASK_ID, taskId).build())
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresStorageNotLow(true)
                        .build()
                )
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .addTag(WORK_TAG_PREFIX)
                .addTag(WORK_TAG_PREFIX + taskId)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_TAG_PREFIX + taskId,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
