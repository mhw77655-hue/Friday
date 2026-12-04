package ai.friday.assistant.update

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.ForegroundInfo

/**
 * Single source of truth for the service type used by Friday's long-running
 * verified update worker. Android 14+ rejects a foreground worker whose type
 * is NONE or does not match the merged WorkManager service declaration.
 */
object FridayUpdateForegroundInfo {
    fun create(
        notificationId: Int,
        notification: Notification,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): ForegroundInfo {
        require(notificationId > 0) { "Notification ID must be positive." }
        return if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }
}
