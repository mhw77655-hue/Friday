package ai.friday.assistant.business

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ai.friday.assistant.MainActivity
import java.util.concurrent.TimeUnit

class BusinessFollowUpWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val due = runCatching {
            val database = BusinessLedgerDatabase(applicationContext)
            try { database.dueFollowUps() } finally { database.close() }
        }.getOrElse { return Result.retry() }
        if (due.isEmpty()) {
            NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID)
            return Result.success()
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return Result.success()
        createChannel()
        val names = due.take(3).joinToString(", ") { it.leadName }.take(180)
        val intent = Intent(applicationContext, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_BUSINESS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pending = PendingIntent.getActivity(
            applicationContext, 7311, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("${due.size} business follow-up(s) due")
            .setContentText(names.ifBlank { "Open Friday Business Workspace to review." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(names))
            .setContentIntent(pending)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification) }
        return Result.success()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Business follow-ups", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    companion object {
        const val EXTRA_OPEN_BUSINESS = "friday_open_business_workspace"
        private const val CHANNEL_ID = "friday_business_followups"
        private const val NOTIFICATION_ID = 7311
    }
}

object BusinessFollowUpScheduler {
    private const val UNIQUE_WORK = "friday_business_followup_scan"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BusinessFollowUpWorker>(12, TimeUnit.HOURS)
            .setInitialDelay(30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
