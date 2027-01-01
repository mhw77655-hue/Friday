package ai.friday.assistant.runtime

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import ai.friday.assistant.FridayMic
import ai.friday.assistant.MainActivity
import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.ShizukuBridge
import ai.friday.assistant.companioncore.presence.CompanionCoreHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * User-visible host for Friday's model-independent runtime.
 *
 * This is a persistence aid, not an Android-kill-switch bypass. START_STICKY
 * asks Android to recreate the service when possible; the boot receiver can
 * restore the non-microphone core when the owner enabled it. Force-stop,
 * OEM task killers, permission revocation, thermal shutdown and OS policy
 * remain authoritative.
 *
 * Microphone capture is promoted only after an explicit start from a visible
 * activity with RECORD_AUDIO granted. A sticky restart or boot restore never
 * silently reopens the microphone.
 */
class FridayRuntimeService : Service() {

    private val runtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var microphoneOwned = false

    override fun onCreate() {
        super.onCreate()
        FridayRuntimeController.setMicrophoneServiceActive(this, false)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopOwnedMicrophone()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }

        if (!FridayRuntimeController.shouldKeepServiceAlive(this)) {
            stopOwnedMicrophone()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val microphonePermissionGranted =
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        val wantsMicrophone = when (intent?.action) {
            ACTION_START_WITH_MICROPHONE -> microphonePermissionGranted
            ACTION_START_CORE -> FridayRuntimeController.shouldPreserveMicrophoneForCoreRequest(
                ownerKeepAlive = FridayRuntimeController.isEnabled(this),
                microphoneAlreadyOwned = FridayRuntimeController.isMicrophoneServiceActive(this),
                microphonePermissionGranted = microphonePermissionGranted
            )
            else -> false
        }
        if (!wantsMicrophone) {
            // A core-only start (boot, sticky restart or revoked microphone
            // permission) must never leave an earlier capture loop running.
            stopOwnedMicrophone()
        }

        try {
            var type = 0
            // Microphone foreground-service typing has existed since Android
            // 11 (API 30); specialUse was added in Android 14 (API 34).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wantsMicrophone) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(wantsMicrophone),
                type
            )
        } catch (failure: RuntimeException) {
            Log.e(TAG, "Could not promote Friday runtime to foreground service", failure)
            FridayRuntimeController.recordStartFailure(this, failure.message ?: failure.javaClass.simpleName)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        // Live Control starts only under the owner's explicit grant; the
        // foreground service is the host that keeps it alive in the background.
        ai.friday.assistant.livecontrol.FridayLiveControlRuntime.start(applicationContext)

        runtimeScope.launch {
            runCatching {
                val core = CompanionCoreHolder.init(applicationContext)
                val appVisible = ProcessLifecycleOwner.get().lifecycle.currentState
                    .isAtLeast(Lifecycle.State.STARTED)
                if (appVisible) core.onForeground() else core.onBackground()
            }.onFailure { Log.e(TAG, "Companion Core restore failed", it) }

            // Reconnect the existing capability owner. Friday remains useful if
            // Shizuku is unavailable; no second device-control host is created.
            runCatching { ShizukuBridge.init() }
            if (ShizukuBridge.isGranted.value) {
                runCatching { ScreenBridge.bind(applicationContext) }
                    .onFailure { Log.w(TAG, "Shizuku reconnect deferred", it) }
            }

            if (wantsMicrophone) {
                // Multiple start intents can arrive during Activity onCreate /
                // onResume. Serialize the handoff so two coroutines cannot
                // race FridayMic.start() and create duplicate capture loops.
                synchronized(this@FridayRuntimeService) {
                    if (!microphoneOwned) {
                        // If the activity started capture just before enabling
                        // this service, migrate it to the service-owned scope.
                        if (FridayMic.isRecording.value) FridayMic.stop()
                        FridayMic.start(runtimeScope)
                        microphoneOwned = FridayMic.isRecording.value
                        FridayRuntimeController.setMicrophoneServiceActive(
                            this@FridayRuntimeService,
                            microphoneOwned
                        )
                    }
                }
            }
        }

        // Android may recreate a killed service with a null Intent. In that
        // case we restore only the core; microphone access needs a fresh,
        // visible user-initiated start on Android 14+.
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Deliberately do not stop on task removal. The foreground service is
        // independent of the launcher task while the owner has enabled it.
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        val appVisible = ProcessLifecycleOwner.get().lifecycle.currentState
            .isAtLeast(Lifecycle.State.STARTED)
        if (!appVisible) {
            // The host is gone and the app is not visible: close the socket. The
            // owner's grant is unchanged, so the next host start reconnects.
            ai.friday.assistant.livecontrol.FridayLiveControlRuntime.stop(applicationContext)
        }
        stopOwnedMicrophone()
        runtimeScope.cancel()
        super.onDestroy()
    }

    private fun stopOwnedMicrophone() {
        // Never stop an Activity-owned capture loop. This service may only
        // stop the microphone after it successfully took ownership during an
        // explicit visible ACTION_START_WITH_MICROPHONE handoff.
        if (microphoneOwned) {
            FridayMic.stop()
        }
        microphoneOwned = false
        FridayRuntimeController.setMicrophoneServiceActive(this, false)
    }

    private fun buildNotification(microphone: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, FridayRuntimeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val keepAlive = FridayRuntimeController.isEnabled(this)
        val liveControlActive = ai.friday.assistant.livecontrol.FridayLiveControlRuntime.isEnabled(this)
        val baseStatus = if (microphone) "Microphone in use"
            else if (keepAlive) "Persistent Friday runtime active"
            else "Owner-enabled connection service active"
        val connections = if (liveControlActive) "Live Control" else ""
        val content = listOf(baseStatus, connections.takeIf { it.isNotBlank() })
            .filterNotNull()
            .joinToString(" · ")
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Friday is active")
            .setContentText(content.take(120))
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop Friday", stop)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Friday runtime",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Friday's persistent runtime is enabled."
                setShowBadge(false)
            }
        )
    }

    companion object {
        private const val TAG = "FridayRuntime"
        private const val CHANNEL_ID = "friday_runtime"
        private const val NOTIFICATION_ID = 7401

        const val ACTION_START_CORE = "ai.friday.assistant.runtime.START_CORE"
        const val ACTION_START_WITH_MICROPHONE = "ai.friday.assistant.runtime.START_WITH_MICROPHONE"
        const val ACTION_STOP = "ai.friday.assistant.runtime.STOP"
    }
}

/** Owner-controlled lifecycle and battery-policy entry points. */
object FridayRuntimeController {
    private const val PREFS = "friday_runtime"
    private const val KEY_ENABLED = "keep_alive_enabled"
    private const val KEY_START_FAILURE = "last_start_failure"
    private const val KEY_MICROPHONE_ACTIVE = "microphone_service_active"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    /** External connections are individually owner-enabled and remain independent of microphone consent. */
    fun isExternalConnectionEnabled(context: Context): Boolean =
        ai.friday.assistant.livecontrol.FridayLiveControlRuntime.isEnabled(context)

    fun shouldKeepServiceAlive(context: Context): Boolean =
        shouldKeepServiceAlive(
            ownerKeepAlive = isEnabled(context),
            liveControlEnabled = ai.friday.assistant.livecontrol.FridayLiveControlRuntime.isEnabled(context)
        )

    internal fun shouldKeepServiceAlive(
        ownerKeepAlive: Boolean,
        liveControlEnabled: Boolean
    ): Boolean = ownerKeepAlive || liveControlEnabled

    internal fun shouldPreserveMicrophoneForCoreRequest(
        ownerKeepAlive: Boolean,
        microphoneAlreadyOwned: Boolean,
        microphonePermissionGranted: Boolean
    ): Boolean = ownerKeepAlive && microphoneAlreadyOwned && microphonePermissionGranted

    /** Starts a microphone-free foreground host after the owner explicitly enables an external connection in visible Settings. */
    fun startForExternalConnection(context: Context): Boolean =
        isExternalConnectionEnabled(context) && startCore(context)

    /** Stop only when neither the owner's persistent runtime nor an external connection still requires the foreground host. */
    fun stopIfNoPersistentOwner(context: Context) {
        if (shouldKeepServiceAlive(context)) return
        context.stopService(Intent(context, FridayRuntimeService::class.java))
    }

    /** True only while Android reports this app's foreground service running. */
    @Suppress("DEPRECATION")
    fun isServiceRunning(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return manager.getRunningServices(Int.MAX_VALUE).any {
            it.service.className == FridayRuntimeService::class.java.name
        }
    }

    fun enable(context: Context): Boolean {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, true).remove(KEY_START_FAILURE).apply()
        refreshBuilderCadence(context)
        return if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            // This method is called by the visible Settings screen after the
            // owner explicitly enables persistence; preserve the app's current
            // voice behavior under the foreground service.
            startWithMicrophone(context)
        } else {
            startCore(context)
        }
    }

    fun startCore(context: Context): Boolean {
        val intent = Intent(context, FridayRuntimeService::class.java)
            .setAction(FridayRuntimeService.ACTION_START_CORE)
        return startForegroundServiceSafely(context, intent, "core runtime")
    }

    /** Call only from a visible activity after RECORD_AUDIO is granted. */
    fun startWithMicrophone(context: Context): Boolean {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, true).remove(KEY_START_FAILURE).apply()
        val intent = Intent(context, FridayRuntimeService::class.java)
            .setAction(FridayRuntimeService.ACTION_START_WITH_MICROPHONE)
        return startForegroundServiceSafely(context, intent, "microphone runtime")
    }

    /**
     * Android/OEM foreground-service policy can reject a start synchronously.
     * Persist that result instead of letting a Settings click crash or appear
     * to do nothing. The owner preference remains enabled so the next visible
     * launch can retry and diagnostics can distinguish policy rejection from
     * the owner having disabled persistence.
     */
    private fun startForegroundServiceSafely(
        context: Context,
        intent: Intent,
        operation: String
    ): Boolean = try {
        ContextCompat.startForegroundService(context, intent)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_START_FAILURE).apply()
        true
    } catch (failure: RuntimeException) {
        val detail = "$operation start blocked: ${failure.javaClass.simpleName}: ${failure.message ?: "no platform detail"}"
        recordStartFailure(context, detail)
        Log.e("FridayRuntime", detail, failure)
        false
    }

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, false).apply()
        refreshBuilderCadence(context)
        if (isExternalConnectionEnabled(context)) {
            // Keep the owner-enabled Live Control host, but downgrade it
            // to the microphone-free core after Keep Friday Alive is disabled.
            startCore(context)
        } else {
            stopIfNoPersistentOwner(context)
        }
    }

    private fun refreshBuilderCadence(context: Context) {
        runCatching {
            ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.enqueue(context.applicationContext)
        }.onFailure {
            Log.w("FridayRuntime", "Builder reconciliation cadence could not be refreshed.", it)
        }
    }

    fun isMicrophoneServiceActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_MICROPHONE_ACTIVE, false)

    internal fun setMicrophoneServiceActive(context: Context, active: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_MICROPHONE_ACTIVE, active).apply()
    }

    fun lastStartFailure(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_START_FAILURE, "").orEmpty()

    internal fun recordStartFailure(context: Context, reason: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_START_FAILURE, reason.take(300)).apply()
    }

    fun batteryOptimizationIgnored(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

/**
 * Resume owner-enabled services after reboot or package replacement.
 * OmniRoute requires the separate Keep Friday Alive owner setting (Live Control
 * consent alone is not authorization to keep an external inference service running)
 * and a saved, encrypted inference key;
 * its service records Android policy failures independently from the core runtime.
 */
internal fun shouldResumeOmniRouteAfterBoot(
    ownerKeepAliveEnabled: Boolean,
    omniRouteConfigured: Boolean
): Boolean = ownerKeepAliveEnabled && omniRouteConfigured

class FridayRuntimeBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val persistentRuntimeEnabled = FridayRuntimeController.shouldKeepServiceAlive(context)
        if (!persistentRuntimeEnabled) return

        val omniRouteConfigured = runCatching {
            ai.friday.assistant.cloud.OmniRouteCredentialStore(context).isConfigured()
        }.getOrDefault(false)
        if (shouldResumeOmniRouteAfterBoot(
                ownerKeepAliveEnabled = FridayRuntimeController.isEnabled(context),
                omniRouteConfigured = omniRouteConfigured
            )
        ) {
            // This is a separately isolated :omniroute process. It owns no
            // microphone and has its own foreground notification and diagnostics.
            if (!OmniRouteRuntimeService.start(context)) {
                Log.w(
                    "FridayRuntime",
                    "OmniRoute boot resume was blocked: ${OmniRouteRuntimeService.lastError(context) ?: "Android did not start the service."}"
                )
            }
        }

        try {
            FridayRuntimeController.startCore(context)
        } catch (failure: RuntimeException) {
            FridayRuntimeController.recordStartFailure(
                context,
                "Automatic resume blocked: ${failure.message ?: failure.javaClass.simpleName}. Open Friday to resume."
            )
            Log.w("FridayRuntime", "Automatic boot resume was blocked by Android", failure)
        }
    }
}
