package ai.friday.assistant.bootstrap.plan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.Data
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Seeds the canonical plan from the APK asset before attempting optional network
 * synchronization. A fresh install can therefore import and inspect the plan
 * without internet; GitHub is a refresh source, not a boot dependency.
 */
class ObjectivePlanSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        var planChanged = false
        try {
            val root = File(applicationContext.filesDir, "friday-development")
            val planDir = File(root, "plan").apply {
                if (!exists() && !mkdirs()) error("Cannot create local plan directory")
            }
            val planFile = File(planDir, "canonical-delivery-plan.md")
            val ledgerFile = File(planDir, "objective-ledger.json")
            val bundled = applicationContext.assets.open(BUNDLED_PLAN_ASSET)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            validatePlan(bundled)

            // A valid local plan can still belong to an older APK. Treat the
            // build revision as part of the seed identity; never let KEEP on a
            // previous install silently preserve an obsolete canonical plan.
            val existingMarkdown = if (planFile.isFile) {
                runCatching {
                    planFile.readText(Charsets.UTF_8).also { validatePlan(it) }
                }.getOrNull()
            } else null
            val existingMetadata = if (ledgerFile.isFile) {
                runCatching { JSONObject(ledgerFile.readText(Charsets.UTF_8)) }.getOrNull()
            } else null
            val ledgerMatches = existingMarkdown != null &&
                existingMetadata?.optInt("schema_version") == 1 &&
                existingMetadata.optString("content_sha256") == sha256(existingMarkdown)
            val installedRevision = existingMetadata?.optString("source_revision_at_install")
                ?.takeIf { it.isNotBlank() }

            if (ObjectivePlanSyncPolicy.shouldSeedBundledPlan(
                    existingPlanValid = existingMarkdown != null,
                    metadataMatches = ledgerMatches,
                    installedSourceRevision = installedRevision,
                    currentSourceRevision = ai.friday.assistant.BuildConfig.SOURCE_REVISION
                )
            ) {
                writePlan(
                    planDir = planDir,
                    markdown = bundled,
                    source = "apk_asset:$BUNDLED_PLAN_ASSET",
                    sourceType = "BUNDLED_APK_ASSET",
                    remoteSyncStatus = "NOT_YET_SYNCED",
                    etag = "",
                    lastModified = ""
                )
                planChanged = true
            }

            // Network is only an enhancement. If the phone is offline or lacks
            // validated internet, the new APK seed is still authoritative for
            // this build and stale task packets are reconciled against it.
            // Reconcile the durable task ledger against the verified local
            // plan before any network refresh or Builder resource is needed.
            // This archives stale plan packets while preserving their checkpoints.
            if (hasVerifiedLocalPlan(planFile, ledgerFile)) {
                reconcileExecutionLedger()
            }

            if (!hasValidatedInternet()) {
                if (planChanged) scheduleExecutionReconciliation()
                return@withContext Result.success()
            }

            val request = Request.Builder()
                .url(CANONICAL_PLAN_URL)
                .header("Accept", "text/plain")
                .header("User-Agent", "Friday-Android-PlanBootstrap")
                .build()
            val response = CLIENT.newCall(request).execute()
            response.use { http ->
                if (!http.isSuccessful) {
                    if (planChanged) scheduleExecutionReconciliation()
                    val localPlanVerified = hasVerifiedLocalPlan(planFile, ledgerFile)
                    val shouldRetry = ObjectivePlanSyncPolicy.shouldRetryRemoteRefresh(
                        httpStatusCode = http.code,
                        localPlanVerified = localPlanVerified
                    )
                    when {
                        !shouldRetry -> Result.success() // A verified bundled/local plan is sufficient for execution.
                        runAttemptCount < MAX_REMOTE_REFRESH_RETRIES -> Result.retry()
                        else -> Result.failure(
                            Data.Builder().putString("reason", "remote_plan_refresh_retry_budget_exhausted").build()
                        )
                    }
                } else {
                    val markdown = http.body?.string().orEmpty()
                    validatePlan(markdown)
                    if (markdown != existingMarkdown) planChanged = true
                    writePlan(
                        planDir = planDir,
                        markdown = markdown,
                        source = CANONICAL_PLAN_URL,
                        sourceType = "REMOTE_GITHUB_REFRESH",
                        remoteSyncStatus = "SYNCED",
                        etag = http.header("ETag").orEmpty(),
                        lastModified = http.header("Last-Modified").orEmpty()
                    )
                    reconcileExecutionLedger()
                    if (planChanged) scheduleExecutionReconciliation()
                    Result.success()
                }
            }
        } catch (_: java.io.IOException) {
            if (planChanged) scheduleExecutionReconciliation()
            // If the bundled/local snapshot exists, offline operation remains valid.
            val planDir = File(applicationContext.filesDir, "friday-development/plan")
            val localPlan = File(planDir, "canonical-delivery-plan.md")
            val localLedger = File(planDir, "objective-ledger.json")
            when {
                hasVerifiedLocalPlan(localPlan, localLedger) -> Result.success()
                runAttemptCount < MAX_REMOTE_REFRESH_RETRIES -> Result.retry()
                else -> Result.failure(
                    Data.Builder().putString("reason", "remote_plan_refresh_io_retry_budget_exhausted").build()
                )
            }
        } catch (_: Exception) {
            if (planChanged) scheduleExecutionReconciliation()
            Result.failure()
        }
    }

    private fun reconcileExecutionLedger() {
        val store = ObjectiveExecutionLedgerStore(applicationContext)
        store.reconcile()
        store.ensurePhaseAssessmentPackets()
    }

    private fun scheduleExecutionReconciliation() {
        if (inputData.getBoolean(KEY_SKIP_EXECUTION_RECONCILIATION, false)) return
        runCatching {
            ObjectiveExecutionWorker.wakeAfterResourceChange(applicationContext)
        }
    }

    private fun validatePlan(markdown: String): List<ObjectivePlanParser.Objective> {
        val objectives = ObjectivePlanParser.parse(markdown)
        val expected = ('A'..'G').map { it.toString() }.toSet()
        require(objectives.map { it.id }.toSet().containsAll(expected)) {
            "Canonical plan snapshot is incomplete; expected Objectives A-G."
        }
        return objectives
    }

    private fun writePlan(
        planDir: File,
        markdown: String,
        source: String,
        sourceType: String,
        remoteSyncStatus: String,
        etag: String,
        lastModified: String
    ) {
        val objectives = validatePlan(markdown)
        val digest = sha256(markdown)
        writeAtomically(File(planDir, "canonical-delivery-plan.md"), markdown)
        val ledger = JSONObject()
            .put("schema_version", 1)
            .put("source", source)
            .put("source_type", sourceType)
            .put("source_revision_at_install", ai.friday.assistant.BuildConfig.SOURCE_REVISION)
            .put("content_sha256", digest)
            .put("etag", etag)
            .put("last_modified", lastModified)
            .put("synced_at_epoch_ms", System.currentTimeMillis())
            .put("remote_sync_status", remoteSyncStatus)
            .put("objective_count", objectives.size)
            .put("objectives", ObjectivePlanParser.toJson(objectives))
            .put("execution_status", "PLAN_IMPORTED_NOT_YET_EXECUTING")
        writeAtomically(File(planDir, "objective-ledger.json"), ledger.toString(2))
    }

    private fun hasValidatedInternet(): Boolean = runCatching {
        val manager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork
        network != null && manager.getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)

    private fun hasVerifiedLocalPlan(planFile: File, ledgerFile: File): Boolean = runCatching {
        if (!planFile.isFile || !ledgerFile.isFile) return@runCatching false
        val markdown = planFile.readText(Charsets.UTF_8)
        validatePlan(markdown)
        val metadata = JSONObject(ledgerFile.readText(Charsets.UTF_8))
        metadata.optInt("schema_version") == 1 &&
            metadata.optString("content_sha256") == sha256(markdown) &&
            metadata.optString("source_revision_at_install") == ai.friday.assistant.BuildConfig.SOURCE_REVISION
    }.getOrDefault(false)

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }

    private fun writeAtomically(target: File, value: String) {
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeText(value, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    companion object {
        const val UNIQUE_WORK = "friday-canonical-objectives-plan-sync"
        private const val MAX_REMOTE_REFRESH_RETRIES = 3
        private const val KEY_SKIP_EXECUTION_RECONCILIATION = "skip_execution_reconciliation"
        private const val BUNDLED_PLAN_ASSET = "friday/FRIDAY_DELIVERY_PLAN.md"
        private const val CANONICAL_PLAN_URL =
            "https://raw.githubusercontent.com/mhw77655-hue/Friday/main/.ralph/FRIDAY_DELIVERY_PLAN.md"
        private val CLIENT = OkHttpClient.Builder()
            .callTimeout(45, TimeUnit.SECONDS)
            .build()

        fun enqueue(context: Context) {
            val workManager = WorkManager.getInstance(context)
            // The initial seed has no network constraint; it must run offline.
            val seed = OneTimeWorkRequestBuilder<ObjectivePlanSyncWorker>()
                .addTag(UNIQUE_WORK)
                .build()
            val revisionScopedWork = ObjectivePlanSyncPolicy.oneTimeWorkName(
                UNIQUE_WORK,
                ai.friday.assistant.BuildConfig.SOURCE_REVISION
            )
            workManager.enqueueUniqueWork(revisionScopedWork, ExistingWorkPolicy.KEEP, seed)

            // Later refreshes are opportunistic and only run with connectivity.
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val refresh = PeriodicWorkRequestBuilder<ObjectivePlanSyncWorker>(
                7, TimeUnit.DAYS
            ).setConstraints(constraints).addTag(UNIQUE_WORK).build()
            workManager.enqueueUniquePeriodicWork(
                "${UNIQUE_WORK}-refresh",
                ExistingPeriodicWorkPolicy.UPDATE,
                refresh
            )
        }

        /**
         * Explicit Builder kick path. Import/refresh the canonical plan first,
         * then run the executor as a dependent WorkManager request. The sync
         * worker suppresses its normal follow-up enqueue in this chain so there
         * is exactly one ordered execution attempt.
         */
        fun enqueueThenBuilderExecution(context: Context) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val sync = OneTimeWorkRequestBuilder<ObjectivePlanSyncWorker>()
                .setInputData(
                    Data.Builder()
                        .putBoolean(KEY_SKIP_EXECUTION_RECONCILIATION, true)
                        .build()
                )
                .addTag(UNIQUE_WORK)
                .build()
            val execution = OneTimeWorkRequestBuilder<ObjectiveExecutionWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    15,
                    TimeUnit.MINUTES
                )
                .addTag(ObjectiveExecutionWorker.UNIQUE_INITIAL_WORK)
                .build()
            WorkManager.getInstance(context)
                .beginUniqueWork(
                    ObjectiveExecutionWorker.UNIQUE_INITIAL_WORK,
                    ExistingWorkPolicy.REPLACE,
                    sync
                )
                .then(execution)
                .enqueue()
        }
    }
}
