package ai.friday.assistant.github.reporting

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Durable supervisor for all Friday-owned REA investigations.
 *
 * Unlike the one-shot per-investigation poll, this schedule survives ordinary
 * process death and revisits active or evidence-incomplete tasks. It only
 * retrieves/validates evidence; it cannot authorize repairs or promote code.
 */
class ReaInvestigationSupervisorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val coordinator = ReaInvestigationCoordinator(applicationContext)
            val pending = coordinator.list().filter(::needsReconciliation)
            if (pending.isEmpty()) return@withContext Result.success()

            var retryNeeded = false
            for (task in pending.take(MAX_TASKS_PER_PASS)) {
                try {
                    val refreshed = coordinator.refresh(task.investigationId)
                    if (refreshed != null && needsReconciliation(refreshed)) retryNeeded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: IOException) {
                    retryNeeded = true
                } catch (_: Exception) {
                    // Keep the durable task pending. The next constrained pass
                    // can recover from temporary GitHub/auth/network failures.
                    retryNeeded = true
                }
            }
            if (pending.size > MAX_TASKS_PER_PASS) retryNeeded = true
            if (retryNeeded) Result.retry() else Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "friday-rea-investigation-supervisor"
        private const val INTERVAL_MINUTES = 15L
        private const val MAX_TASKS_PER_PASS = 20

        internal fun needsReconciliation(snapshot: ReaInvestigationCoordinator.Snapshot): Boolean =
            when (snapshot.status) {
                "dispatched", "queued", "in_progress", "blocked" -> true
                "completed" -> if (snapshot.workflowKind == "neomas") {
                    !snapshot.packetAvailable
                } else {
                    snapshot.summary.isNullOrBlank()
                }
                else -> false
            }

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReaInvestigationSupervisorWorker>(
                INTERVAL_MINUTES, TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
