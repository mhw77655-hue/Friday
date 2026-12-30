package ai.friday.assistant

import android.app.Application
import android.os.Build
import android.util.Log
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ai.friday.assistant.update.FridayUpdateWorker
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors

class FridayApplication : Application() {
    private val startupExecutor by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "FridayStartupIO").apply { isDaemon = true }
        }
    }
    private val maintenanceExecutor by lazy {
        Executors.newFixedThreadPool(2) { runnable ->
            Thread(runnable, "FridayMaintenanceIO").apply { isDaemon = true }
        }
    }
    private val shizukuExecutor by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "FridayShizukuInit").apply { isDaemon = true }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Preserve a sanitized crash signature for the next user-exported report.
        // Install in every process so isolated voice/inference crashes are visible too.
        ai.friday.assistant.diagnostics.CrashJournal.install(this)
        // Initialise bounded source-correlated tracing in every Android process.
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.initialize(
            filesDir,
            currentProcessName() ?: packageName,
            packageName
        )
        // All processes share this private file; only the main process writes
        // Shizuku samples, while :inference reads fresh samples for model admission.
        ai.friday.assistant.model.ShizukuMemoryTelemetry.initialize(filesDir)
        // Android creates a separate Application instance in every declared
        // process (:voice, :inference, assistant/session). CrashJournal is
        // process-aware and must observe all of them. The phone-action trace
        // journal is a single shared file and has one writer: the product
        // process. Installing its executor in every process created needless
        // cross-process file-lock contention and could starve Settings clears.
        if (currentProcessName() != packageName) return
        // Persist only closed-vocabulary conversation lifecycle evidence. The journal
        // never receives message text, prompts, transcripts, audio or personal memory.
        ai.friday.assistant.diagnostics.FridayTurnDiagnostics.initialize(filesDir)
        ai.friday.assistant.diagnostics.PhoneActionDiagnostics.install(this)
        // The conversation journal is owned by the main process only; secondary
        // processes must not append to the same JSONL stream concurrently.
        LocalTurnJournal.initialize(this)
        // Start the cognitive composition root without blocking Application.onCreate.
        ai.friday.assistant.model.ShizukuMemoryTelemetry.start()
        FridayEngine.initAsync(this)
        // Binder checks, package-state reads and WorkManager scheduling can touch
        // system services or persistent storage. Keep them off the first-frame lane.
        // A slow or unavailable Shizuku binder must not block plan/update scheduling.
        shizukuExecutor.execute {
            startupTask("Shizuku initialization") {
                ShizukuBridge.init(this@FridayApplication)
                ShizukuBridge.refresh()
            }
        }
        startupExecutor.execute {
            // Every main-process start (launcher, update/restart, WorkManager,
            // boot or package replacement) resumes Live Control when the owner
            // has authorized it. This is process-scoped, not activity-scoped.
            startupTask("Live Control resume") { resumeLiveControlIfAuthorized() }
            startupTask("embedded OmniRoute resume") {
                if (ai.friday.assistant.cloud.OmniRouteCredentialStore(this@FridayApplication)
                        .isConfigured()) {
                    ai.friday.assistant.runtime.OmniRouteRuntimeService.start(this@FridayApplication)
                }
            }
            startupTask("update scheduling") { scheduleFridayUpdates() }
            // Unique work keeps retries/resumes idempotent across launches.
            startupTask("host bootstrap scheduling") {
                ai.friday.assistant.bootstrap.host.HostBootstrapWorker.enqueue(this)
            }
            startupTask("objective plan synchronization scheduling") {
                ai.friday.assistant.bootstrap.plan.ObjectivePlanSyncWorker.enqueue(this)
            }
            startupTask("objective execution scheduling") {
                ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.enqueue(this)
            }
            startupTask("REA investigation supervision scheduling") {
                ai.friday.assistant.github.reporting.ReaInvestigationSupervisorWorker.enqueue(this)
            }
            startupTask("update health verification") {
                ai.friday.assistant.update.FridayUpdateStateStore(this).verifyPendingHealthCheck()
            }
        }
        // Best-effort diagnostics use a separate lane so a stuck system-history
        // Binder call cannot delay durable work scheduling or update verification.
        maintenanceExecutor.execute {
            maintenanceTask("process-exit diagnostics") {
                ai.friday.assistant.diagnostics.ProcessExitDiagnostics.capture(this)
            }
            maintenanceTask("crash history retention") {
                ai.friday.assistant.diagnostics.CrashJournal.pruneHistory(this)
            }
        }
        // Process-scoped background/foreground for the Companion Core (plan
        // §4.3, audit R-A3). ProcessLifecycleOwner fires ON_STOP only when the
        // LAST activity stops — i.e. the whole process backgrounds — so a
        // rotation or a config change (which stop/start the single activity)
        // cannot spurious-suspend the Presence Engine, and an off-screen orb
        // keeps rendering in split-screen until the entire process leaves the
        // foreground. The per-activity Human Core endSession hook stays in
        // MainActivity (M-4), guarded against config changes.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                val core = ai.friday.assistant.companioncore.presence.CompanionCoreHolder.instance()
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        core?.onBackground()
                        // Live Control is hosted by the owner-visible foreground
                        // service and is deliberately NOT stopped when the activity
                        // backgrounds: that is exactly when ChatGPT needs the phone.
                        // If the owner's grant is off, make sure no socket lingers.
                        if (!ai.friday.assistant.livecontrol.FridayLiveControlRuntime.isEnabled(this@FridayApplication)) {
                            ai.friday.assistant.livecontrol.FridayLiveControlRuntime.stop(this@FridayApplication)
                            // No remote consumer remains; explicitly destroy the privileged
                            // helper instead of leaving a daemon resident after idle.
                            shizukuExecutor.execute {
                                startupTask("Shizuku idle release") {
                                    ScreenBridge.unbind(this@FridayApplication)
                                }
                            }
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        core?.onForeground()
                        resumeLiveControlIfAuthorized()
                        shizukuExecutor.execute {
                            startupTask("Shizuku foreground rebind") { ShizukuBridge.refresh() }
                        }
                    }
                    else -> Unit
                }
            }
        })
    }


    /**
     * Start the single Live Control socket in this process when the owner's
     * grant is on, and ask for the visible foreground host so it survives
     * backgrounding. Android may refuse a background foreground-service start;
     * that is recorded as a status code and the in-process socket still runs
     * until Android reclaims the process.
     */
    private fun resumeLiveControlIfAuthorized() {
        if (!ai.friday.assistant.livecontrol.FridayLiveControlRuntime.start(this)) return
        val hosted = ai.friday.assistant.runtime.FridayRuntimeController.startForExternalConnection(this)
        if (!hosted) ai.friday.assistant.livecontrol.FridayLiveControlRuntime.recordForegroundServiceBlocked(this)
    }

    private fun startupTask(name: String, action: () -> Unit) {
        runCatching(action).onFailure { failure ->
            Log.e("FridayApplication", "Background startup task failed: $name", failure)
        }
    }

    private fun maintenanceTask(name: String, action: () -> Unit) {
        runCatching(action).onFailure { failure ->
            Log.w("FridayApplication", "Best-effort maintenance task failed: $name", failure)
        }
    }

    /**
     * Keep the signed-release discovery lane alive without Termux or a manual
     * command. WorkManager persists this schedule across process death/reboot;
     * Android still controls when constrained background work actually runs.
     */
    private fun scheduleFridayUpdates() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()
        val workManager = WorkManager.getInstance(this)

        val periodic = PeriodicWorkRequestBuilder<FridayUpdateWorker>(
            24, TimeUnit.HOURS
        ).setConstraints(constraints).build()
        workManager.enqueueUniquePeriodicWork(
            FridayUpdateWorker.UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )

        val schedulerPreferences = getSharedPreferences(
            "friday_update_scheduler",
            MODE_PRIVATE
        )
        if (!schedulerPreferences.getBoolean("initial_check_enqueued", false)) {
            val initial = OneTimeWorkRequestBuilder<FridayUpdateWorker>()
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniqueWork(
                FridayUpdateWorker.UNIQUE_INITIAL_WORK,
                ExistingWorkPolicy.KEEP,
                initial
            )
            schedulerPreferences.edit()
                .putBoolean("initial_check_enqueued", true)
                .apply()
        }
    }

    private fun currentProcessName(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return Application.getProcessName()
        // /proc/self/cmdline is a tiny kernel-provided value; avoid a
        // PackageManager/ActivityManager Binder call during Application.onCreate.
        return runCatching {
            File("/proc/self/cmdline").readText().substringBefore('\u0000').trim()
        }.getOrNull()
    }
}
