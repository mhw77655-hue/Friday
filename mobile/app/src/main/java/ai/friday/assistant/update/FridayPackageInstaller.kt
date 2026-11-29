package ai.friday.assistant.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File

/**
 * Submits a previously verified Friday APK to Android's PackageInstaller.
 *
 * This never attempts to bypass Android's package/signature checks. If this
 * source is not trusted, the caller receives the exact system settings intent
 * that the owner must approve once.
 */
class FridayPackageInstaller(context: Context) {
    private val appContext = context.applicationContext

    sealed interface Result {
        data class Submitted(val sessionId: Int) : Result
        data class PermissionRequired(val settingsIntent: Intent) : Result
        data class Blocked(val reason: String, val verificationPending: Boolean) : Result
        data class Ambiguous(val reason: String) : Result
        data class Rejected(val reason: String) : Result
    }

    fun install(staged: FridayUpdateClient.Result.Staged): Result {
        val apk = runCatching { staged.apk.canonicalFile }.getOrElse {
            return Result.Rejected("The staged APK path could not be resolved.")
        }
        val expectedDirectory = File(
            appContext.noBackupFilesDir,
            "friday-update-staging"
        ).canonicalFile
        if (apk.parentFile != expectedDirectory || !apk.isFile || apk.length() <= 0L) {
            return Result.Rejected("Only a non-empty APK in Friday's private verified staging directory can be installed.")
        }
        val integrityProblem = FridayUpdateClient(appContext).verifyStagedArtifact(staged)
        if (integrityProblem != null) return Result.Rejected(integrityProblem)
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            return Result.PermissionRequired(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        if (staged.release.packageId != appContext.packageName) {
            return Result.Rejected("The staged update targets a different Android application ID.")
        }

        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply {
                setAppPackageName(staged.release.packageId)
                setSize(apk.length())
            }

        var sessionId = -1
        var ownsPendingMarker = false
        var commitAttempted = false
        val stateStore = FridayUpdateStateStore(appContext)
        try {
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FridayUpdateNotifications.showProgress(
                    appContext,
                    "Preparing Friday update",
                    "Copying the verified APK into Android PackageInstaller.",
                    0
                )
                apk.inputStream().buffered().use { input ->
                    session.openWrite("friday.apk", 0L, apk.length()).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        var transferred = 0L
                        var lastProgressAt = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            transferred += count
                            stateStore.recordProgress("transferring", transferred, apk.length())
                            val now = System.currentTimeMillis()
                            if (now - lastProgressAt >= 400L || transferred >= apk.length()) {
                                val percent = ((transferred * 100L) / apk.length()).toInt().coerceIn(0, 100)
                                FridayUpdateNotifications.showProgress(
                                    appContext,
                                    "Preparing Friday update",
                                    "Transferring verified APK · ${transferred / (1024L * 1024L)} / ${apk.length() / (1024L * 1024L)} MB",
                                    percent
                                )
                                lastProgressAt = now
                            }
                        }
                        session.fsync(output)
                    }
                }
                // PackageInstaller attaches its status and any required
                // confirmation Intent to this mutable PendingIntent.
                val statusIntent = Intent(
                    appContext,
                    FridayPackageInstallStatusActivity::class.java
                ).apply {
                    action = ACTION_INSTALL_STATUS
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_SESSION_ID, sessionId)
                }
                val statusPendingIntent = PendingIntent.getActivity(
                    appContext,
                    sessionId,
                    statusIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                )
                if (!stateStore.recordPendingHealthCheck(staged.release)) {
                    val pending = stateStore.hasPendingHealthCheck()
                    runCatching { installer.abandonSession(sessionId) }
                    stateStore.recordProgress(if (pending) "awaiting_health" else "staged")
                    return Result.Blocked(
                        if (pending) {
                            "A previous install outcome is still unresolved; verify it before starting another PackageInstaller session."
                        } else {
                            "Friday could not durably save the post-install verification marker; installation was not attempted."
                        },
                        verificationPending = pending
                    )
                }
                ownsPendingMarker = true
                stateStore.recordProgress("installing")
                FridayUpdateNotifications.showProgress(
                    appContext,
                    "Installing Friday update",
                    "Android PackageManager is installing Friday. Follow any approval prompt.",
                    null
                )
                commitAttempted = true
                try {
                    session.commit(statusPendingIntent.intentSender)
                } catch (error: Exception) {
                    return Result.Ambiguous(
                        "Android may have received the install request but its reply was lost: " +
                            (error.message?.take(160) ?: error.javaClass.simpleName)
                    )
                }
            }
            return Result.Submitted(sessionId)
        } catch (error: Exception) {
            val reason = error.message?.take(160) ?: error.javaClass.simpleName
            if (commitAttempted) {
                stateStore.recordProgress("awaiting_health")
                val message = "Android PackageInstaller may have committed Friday but its final reply was lost. Verify the installed package before retrying. $reason"
                stateStore.recordStatus(message)
                FridayUpdateNotifications.showProgress(appContext, "Verifying Friday update", message)
                return Result.Ambiguous(message)
            }
            if (ownsPendingMarker) stateStore.clearPendingHealthCheck(retryableStaged = true)
            stateStore.recordProgress("staged")
            FridayUpdateNotifications.clear(appContext)
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            return Result.Rejected(reason)
        }
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "ai.friday.assistant.action.UPDATE_INSTALL_STATUS"
        const val EXTRA_SESSION_ID = "friday.update.session_id"
    }
}
