package ai.friday.assistant.bootstrap.plan

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Compatibility shim for WorkManager requests persisted by older Friday builds.
 *
 * This class name is retained so an old scheduled cloud-decomposition request
 * cannot crash WorkManager after upgrade. It performs no network or model call;
 * it records that the legacy cloud path is disabled by FridayLocalOnlyPolicy.
 * New work must use a future verified on-device Builder backend.
 */
class ObjectiveCloudDecompositionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getString(KEY_TASK_ID)
        if (!taskId.isNullOrBlank()) {
            runCatching {
                ObjectiveExecutionLedgerStore(applicationContext).recordDecompositionBlocked(
                    taskId,
                    LEGACY_DISABLED_REASON,
                    "LOCAL_ONLY_POLICY"
                )
            }
        }
        Result.success(Data.Builder().putString("status", "LEGACY_CLOUD_WORK_DISABLED").build())
    }

    companion object {
        private const val KEY_TASK_ID = "task_id"
        internal const val WORK_TAG_PREFIX = "friday-objective-cloud-decomposition-"
        private const val LEGACY_DISABLED_REASON =
            "Legacy hosted Builder decomposition is disabled. No source, prompt or task was sent to a remote AI provider."

        /**
         * Compatibility entry point. Deliberately does not enqueue any network
         * worker; it only marks the durable task blocked under local-only policy.
         */
        fun enqueue(context: Context, taskId: String) {
            runCatching {
                ObjectiveExecutionLedgerStore(context.applicationContext).recordDecompositionBlocked(
                    taskId,
                    LEGACY_DISABLED_REASON,
                    "LOCAL_ONLY_POLICY"
                )
            }
        }
    }
}
