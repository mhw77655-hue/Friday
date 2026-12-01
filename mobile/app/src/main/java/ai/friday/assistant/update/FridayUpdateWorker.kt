package ai.friday.assistant.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.ServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import ai.friday.assistant.MainActivity
import kotlinx.coroutines.CancellationException

/**
 * Periodic signed-release check. It stages only a fully verified release, then uses
 * Shizuku's authorized privileged installer for background updates when available.
 * If that route is unavailable, it preserves the staged APK and surfaces the native
 * PackageInstaller fallback rather than claiming that installation succeeded.
 */
class FridayUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val state = FridayUpdateStateStore(applicationContext)
        return try {
            var retry = false
            var lastProgressNotificationAt = 0L
            state.recordProgress("checking")
            // Promote the user-triggered/periodic update to a visible data-sync
            // foreground operation before network work begins. Large APKs must
            // not spend their first minutes as an ordinary deferrable worker.
            publishProgress(
                title = "Checking for Friday updates",
                message = "Preparing a resumable, verified download.",
                progress = null
            )
            when (val result = FridayUpdateClient(applicationContext).checkAndStage { downloadedBytes, totalBytes ->
                state.recordProgress("downloading", downloadedBytes, totalBytes)
                val now = System.currentTimeMillis()
                if (now - lastProgressNotificationAt >= 1_000L ||
                    (totalBytes > 0L && downloadedBytes >= totalBytes)
                ) {
                    publishProgress(
                        title = "Downloading Friday update",
                        message = if (totalBytes > 0L) {
                            "${downloadedBytes / (1024L * 1024L)} / ${totalBytes / (1024L * 1024L)} MB verified stream"
                        } else {
                            "${downloadedBytes / (1024L * 1024L)} MB downloaded"
                        },
                        progress = if (totalBytes > 0L) {
                            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else null
                    )
                    lastProgressNotificationAt = now
                }
            }) {
                is FridayUpdateClient.Result.UpToDate -> {
                    if (state.clearStagedUnlessRecoveryRequired()) {
                        state.recordProgress("current")
                        state.recordStatus("Friday is up to date (version code ${result.installedVersionCode}).")
                    } else {
                        val previous = state.lastStatus()
                        val message = when {
                            state.hasPendingHealthCheck() ->
                                "Update verification is still pending. Friday will not replace or clear the candidate until the install outcome is known. $previous"
                            state.hasRetryableStagedCandidate() ->
                                "The update was not installed; its verified APK remains staged for retry. $previous"
                            state.hasFailedRecoveryEvidence() ->
                                "RECOVERY REQUIRED: failed-release evidence is retained separately. Routine cleanup is blocked until a higher-version signed repair passes its post-install health check. $previous"
                            else ->
                                "Friday could not safely clear the staged update. The candidate is retained for inspection. $previous"
                        }
                        state.recordProgress(
                            when {
                                state.hasPendingHealthCheck() -> "awaiting_health"
                                state.hasRetryableStagedCandidate() -> "staged"
                                state.hasFailedRecoveryEvidence() -> "failed"
                                else -> "staged"
                            }
                        )
                        state.recordStatus(message)
                    }
                }
                is FridayUpdateClient.Result.Staged -> {
                    state.recordProgress("staged")
                    if (!state.saveStagedUnlessRecoveryRequired(result)) {
                        val retainedPath = state.loadStaged()?.apk?.canonicalPath
                        if (result.apk.canonicalPath != retainedPath) {
                            result.apk.delete()
                        }
                        val message = when {
                            state.hasPendingHealthCheck() ->
                                "A previous update install is still being verified. The new download was discarded; the existing candidate and marker are preserved."
                            state.hasFailedRecoveryEvidence() ->
                                "RECOVERY REQUIRED: retained failed-release evidence; this candidate is not a higher-version repair and was discarded."
                            else ->
                                "The candidate could not be staged safely; the existing verified update state was preserved."
                        }
                        state.recordStatus(message)
                    } else {
                    ai.friday.assistant.ShizukuBridge.init()
                    ai.friday.assistant.ShizukuBridge.refresh()
                    if (ai.friday.assistant.ShizukuBridge.isAvailable.value &&
                        ai.friday.assistant.ShizukuBridge.isGranted.value
                    ) {
                        if (!state.recordPendingHealthCheck(result.release)) {
                            val pending = state.hasPendingHealthCheck()
                            val message = if (pending) {
                                "A previous install outcome is still unresolved. This candidate was not installed; Friday must verify the earlier attempt before retrying."
                            } else {
                                "The post-install verification marker could not be committed. Installation was not attempted; the verified candidate remains staged."
                            }
                            state.recordProgress(if (pending) "awaiting_health" else "staged")
                            state.recordStatus(message)
                            if (pending) {
                                FridayUpdateNotifications.showProgress(
                                    applicationContext,
                                    "Friday update verification pending",
                                    message
                                )
                            } else {
                                notifyUpdateReady(result.release.versionName)
                            }
                        } else {
                            when (val install = FridayShizukuPackageInstaller(applicationContext).install(result) { phase, transferred, total ->
                                state.recordProgress(phase, transferred, total)
                                val now = System.currentTimeMillis()
                                if (now - lastProgressNotificationAt >= 1_000L ||
                                    (phase == "transferring" && total > 0L && transferred >= total)
                                ) {
                                    publishProgress(
                                        title = if (phase == "transferring") "Preparing Friday update" else "Installing Friday update",
                                        message = if (phase == "transferring") {
                                            "${transferred / (1024L * 1024L)} / ${total / (1024L * 1024L)} MB transferred to Android"
                                        } else {
                                            "Android PackageManager is installing Friday. This may take several minutes."
                                        },
                                        progress = if (phase == "transferring" && total > 0L) {
                                            ((transferred * 100L) / total).toInt().coerceIn(0, 100)
                                        } else null
                                    )
                                    lastProgressNotificationAt = now
                                }
                            }) {
                                is FridayShizukuPackageInstaller.Result.Installed -> {
                                    state.recordProgress("awaiting_health")
                                    state.recordStatus(
                                        "Friday update installed automatically through Shizuku UID ${install.uid}; post-update version/signer health check is pending process restart."
                                    )
                                    FridayUpdateNotifications.showResult(
                                        applicationContext,
                                        true,
                                        "Android installed Friday. Post-update identity verification will complete after restart."
                                    )
                                }
                                is FridayShizukuPackageInstaller.Result.Ambiguous -> {
                                    state.recordProgress("awaiting_health")
                                    val message = "Shizuku lost its reply after the install request. Friday will verify the actual installed package on its next launch; no second installer will be started. ${install.reason}"
                                    state.recordStatus(message)
                                    FridayUpdateNotifications.showProgress(
                                        applicationContext,
                                        "Verifying Friday update",
                                        message
                                    )
                                }
                                is FridayShizukuPackageInstaller.Result.Unavailable -> {
                                    if (state.clearPendingHealthCheck(retryableStaged = true)) {
                                        state.recordProgress("staged")
                                        state.recordStatus(
                                            "Verified update staged; privileged installer became unavailable before commit and the update remains queued: ${install.reason}"
                                        )
                                        notifyUpdateReady(result.release.versionName)
                                    } else {
                                        state.recordProgress("awaiting_health")
                                        val message = "Shizuku became unavailable before commit, but Friday could not clear the pending marker. Native fallback is blocked until verification completes."
                                        state.recordStatus(message)
                                        FridayUpdateNotifications.showProgress(
                                            applicationContext,
                                            "Friday update verification pending",
                                            message
                                        )
                                    }
                                }
                                is FridayShizukuPackageInstaller.Result.Rejected -> {
                                    if (state.clearPendingHealthCheck(retryableStaged = true)) {
                                        state.recordProgress("staged")
                                        state.recordStatus("Privileged update rejected; the verified candidate remains staged for retry: ${install.reason}")
                                        FridayUpdateNotifications.showReady(
                                            applicationContext,
                                            result.release.versionName
                                        )
                                    } else {
                                        state.recordProgress("awaiting_health")
                                        val message = "Android rejected the update, but Friday could not clear its pending verification marker. The outcome will be reconciled on next launch."
                                        state.recordStatus(message)
                                        FridayUpdateNotifications.showProgress(
                                            applicationContext,
                                            "Friday update verification pending",
                                            message
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val recoveryCandidate = state.hasFailedRecoveryEvidence()
                        state.recordStatus(
                            if (recoveryCandidate) {
                                "Verified recovery candidate Friday ${result.release.versionName} is staged. Failed-release evidence is retained until this candidate passes its post-install health check."
                            } else {
                                "Verified Friday ${result.release.versionName} is staged; no authorized Shizuku installer is available, so the native fallback is ready."
                            }
                        )
                        notifyUpdateReady(result.release.versionName)
                    }
                    }
                }
                is FridayUpdateClient.Result.Rejected -> {
                    state.recordProgress("failed")
                    state.recordStatus("Update check deferred: ${result.reason}")
                    // No published release yet is an ordinary state. Transport,
                    // server and integrity errors retry with WorkManager backoff.
                    retry = !result.reason.contains("HTTP 404")
                }
            }
            if (retry) Result.retry() else Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            state.recordProgress("failed")
            state.recordStatus("Update check failed: ${error.message ?: error.javaClass.simpleName}")
            Result.retry()
        }
    }

    private suspend fun publishProgress(title: String, message: String, progress: Int?) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Friday updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live progress for verified Friday updates"
            }
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(message)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress ?: 0, progress == null)
            .build()
        val foregroundInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
        setForeground(foregroundInfo)
    }

    private fun notifyUpdateReady(versionName: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Friday updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Verified Friday updates waiting for an authorized installer"
            }
        )
        val openFriday = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            openFriday,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Friday update ready")
            .setContentText("Verified $versionName is staged. Open Settings → Friday updates to install.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Friday verified update $versionName and staged it privately. Open Friday → Settings → Friday updates to review and install. Android may ask for approval."
                )
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(RESULT_NOTIFICATION_ID, notification)
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "friday-update-discovery-periodic"
        const val UNIQUE_INITIAL_WORK = "friday-update-discovery-initial"
        private const val CHANNEL_ID = "friday_updates"
        private const val NOTIFICATION_ID = 74021
        private const val RESULT_NOTIFICATION_ID = 74022
    }
}
