package ai.friday.assistant.omniroute

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Process
import androidx.core.app.ServiceCompat
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Debug-only isolated-process host used to prove the embedded Node runtime
 * against the Android emulator before Friday starts the full OmniRoute server.
 */
class OmniRouteNodeSmokeService : Service() {
    private val started = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // This service lives in :omniroute_smoke, so SIGTERM cannot kill
            // Friday's UI/identity process. The Node script handles SIGTERM,
            // closes SQLite and its HTTP listener, then exits.
            Process.sendSignal(Process.myPid(), SIGNAL_TERM)
            return START_NOT_STICKY
        }

        if (started.compareAndSet(false, true)) {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= 34) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            val root = File(noBackupFilesDir, "omniroute-smoke").apply { mkdirs() }
            val home = File(root, "home").apply { mkdirs() }
            val data = File(root, "data").apply { mkdirs() }
            val temporary = File(cacheDir, "omniroute-smoke/tmp").apply { mkdirs() }
            val compileCache = File(cacheDir, "omniroute-smoke/compile-cache").apply { mkdirs() }
            val script = File(root, "smoke.mjs")
            assets.open("omniroute-smoke/smoke.mjs").use { input ->
                script.outputStream().buffered().use { output -> input.copyTo(output) }
            }

            Thread({
                runCatching {
                    OmniRouteNodeRunner.startNodeNative(
                        arguments = arrayOf(
                            "node",
                            "--max-old-space-size=128",
                            "--experimental-sqlite",
                            script.absolutePath
                        ),
                        homeDirectory = home.absolutePath,
                        temporaryDirectory = temporary.absolutePath,
                        dataDirectory = data.absolutePath,
                        compileCacheDirectory = compileCache.absolutePath,
                        workingDirectory = root.absolutePath
                    )
                }
                stopSelf()
            }, "FridayNodeSmoke").start()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Friday embedded runtime test",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun buildNotification(): Notification =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Friday embedded runtime test")
                .setContentText("Checking the Android-owned Node runtime.")
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Friday embedded runtime test")
                .setContentText("Checking the Android-owned Node runtime.")
                .setOngoing(true)
                .build()
        }

    companion object {
        const val ACTION_STOP = "ai.friday.assistant.omniroute.NODE_SMOKE_STOP"
        private const val CHANNEL_ID = "friday_omniroute_node_smoke"
        private const val NOTIFICATION_ID = 24128
        private const val SIGNAL_TERM = 15
    }
}
