package ai.friday.assistant.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

/** One shared notification identity for every updater path (WorkManager, Shizuku and PackageInstaller). */
internal object FridayUpdateNotifications {
    const val CHANNEL_ID = "friday_updates"
    const val PROGRESS_NOTIFICATION_ID = 74021
    const val RESULT_NOTIFICATION_ID = 74022

    fun showProgress(context: Context, title: String, message: String, progressPercent: Int? = null) {
        val notification = builder(context, title, message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent ?: 0, progressPercent == null)
            .build()
        manager(context).notify(PROGRESS_NOTIFICATION_ID, notification)
    }

    fun showWaitingForApproval(context: Context) {
        val notification = builder(
            context,
            "Friday update needs approval",
            "Android is waiting for your approval to install the verified Friday update."
        )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()
        manager(context).cancel(PROGRESS_NOTIFICATION_ID)
        manager(context).notify(RESULT_NOTIFICATION_ID, notification)
    }

    fun showResult(context: Context, success: Boolean, message: String) {
        val notification = builder(
            context,
            if (success) "Friday update installed" else "Friday update failed",
            message
        )
            .setOngoing(false)
            .setAutoCancel(true)
            .setProgress(0, 0, false)
            .build()
        manager(context).cancel(PROGRESS_NOTIFICATION_ID)
        manager(context).notify(RESULT_NOTIFICATION_ID, notification)
    }

    fun showReady(context: Context, versionName: String) {
        val notification = builder(
            context,
            "Friday update ready",
            "Verified Friday $versionName is downloaded and ready to install from Settings."
        )
            .setOngoing(false)
            .setAutoCancel(true)
            .setProgress(0, 0, false)
            .build()
        manager(context).cancel(PROGRESS_NOTIFICATION_ID)
        manager(context).notify(RESULT_NOTIFICATION_ID, notification)
    }

    fun clear(context: Context) {
        manager(context).cancel(PROGRESS_NOTIFICATION_ID)
        manager(context).cancel(RESULT_NOTIFICATION_ID)
    }

    private fun builder(context: Context, title: String, message: String): NotificationCompat.Builder {
        ensureChannel(context)
        return NotificationCompat.Builder(context.applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
    }

    private fun manager(context: Context): NotificationManager =
        context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager(context).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Friday updates", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Verified Friday download and installation progress"
                }
            )
        }
    }
}
