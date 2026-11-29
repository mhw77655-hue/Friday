package ai.friday.assistant.diagnostics

import android.content.Context
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.env.AndroidHostSnapshot
import ai.friday.assistant.update.FridayUpdateStateStore

/**
 * Captures only the strict live-inspection projection. It never exports the
 * richer support report or raw diagnostic/failure content; event evidence is
 * reduced to fixed enums and numeric timing/correlation fields.
 */
object FridayInspectionSnapshotProvider {
    fun capture(context: Context): FridayInspectionSnapshot {
        val host = AndroidHostSnapshot.capture(context.applicationContext, BuildConfig.SOURCE_REVISION)
        val health = FridayEngine.modelManager?.providerHealth?.value
        val modelStatus = when {
            health?.modelLoaded == true && health.isHealthy -> "ready"
            health?.isHealthy == true -> "starting"
            health == null -> "unknown"
            else -> "unavailable"
        }
        val batteryStatus = when {
            host.batteryPercent == null -> "unknown"
            host.batteryPercent >= 15 -> "ready"
            else -> "unavailable"
        }
        // Only aggregate counts cross the inspection boundary. Read the bounded
        // lifecycle journal and filenames/metadata; never forward raw event or
        // crash contents, exception text, stack traces or conversation data.
        val diagnosticsDirectory = java.io.File(context.applicationContext.filesDir, "diagnostics")
        val turnEvents = runCatching {
            TurnDiagnosticJournal(diagnosticsDirectory).snapshot()
        }.getOrDefault(emptyList())
        val eventCount = turnEvents.size
        val stageCounts = TurnDiagnosticJournal.Stage.values().associate { stage ->
            stage.name to turnEvents.count { it.stage == stage }
        }
        val routeCounts = TurnDiagnosticJournal.Route.values().associate { route ->
            route.name to turnEvents.count { it.route == route }
        }
        val outcomeCounts = TurnDiagnosticJournal.Outcome.values().associate { outcome ->
            outcome.name to turnEvents.count { it.outcome == outcome }
        }
        val crashCount = diagnosticsDirectory.listFiles { file ->
            file.isFile && file.name.startsWith("last-crash-") && file.name.endsWith(".json")
        }?.size ?: 0
        val processExitRecords = runCatching {
            ProcessExitDiagnostics.readSummary(context.applicationContext)
        }.getOrElse { org.json.JSONArray() }
        val processExitCount = processExitRecords.length()
        val exitReasons = listOf(
            "ANR", "CRASH", "NATIVE_CRASH", "LOW_MEMORY", "EXCESSIVE_RESOURCE",
            "INITIALIZATION_FAILURE", "DEPENDENCY_DIED", "APP_FREEZER", "PERMISSION_CHANGE",
            "PACKAGE_UPDATED", "USER_REQUESTED", "USER_STOPPED", "OS_SIGNAL", "SELF_EXIT", "OTHER"
        )
        val exitReasonCounts = exitReasons.associateWith { reason ->
            (0 until processExitRecords.length()).count { index ->
                val raw = processExitRecords.optJSONObject(index)?.optString("reason").orEmpty()
                (raw.takeIf { it in exitReasons } ?: "OTHER") == reason
            }
        }
        val counts = aggregateDiagnosticCounts(eventCount, crashCount, processExitCount)
        val updateStore = FridayUpdateStateStore(context.applicationContext)
        val updateStatusSummary = summarizeUpdateStatus(updateStore.lastStatus())
        val stagedVersionCode = updateStore.loadStaged()?.release?.versionCode ?: -1L
        return FridayInspectionSnapshot(
            capturedAtEpochMs = System.currentTimeMillis(),
            deviceCaptureAtEpochMs = host.capturedAtEpochMs,
            sourceRevision = host.sourceRevision.takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) }
                ?.lowercase() ?: "unknown",
            appVersionName = host.appVersionName.takeIf {
                it.matches(Regex("[A-Za-z0-9.+_-]{1,40}"))
            } ?: "unknown",
            appVersionCode = host.appVersionCode,
            androidApi = host.apiLevel,
            network = if (host.networkTransport == "offline") "unavailable" else "ready",
            battery = batteryStatus,
            shizuku = if (host.shizukuBinderReachable) "ready" else "unavailable",
            microphonePermission = if (host.permissions["record_audio"] == true) "ready" else "permission_required",
            speechRecognition = "unknown",
            voiceRuntime = "unknown",
            modelRuntime = modelStatus,
            availableMemoryBytes = host.availableRamBytes,
            availableStorageBytes = host.appStorageAvailableBytes,
            eventCount = counts.first,
            failureCount = counts.second,
            updateStatus = updateStatusSummary.first,
            updateTargetVersionCode = stagedVersionCode,
            updateProgressPercent = -1,
            updateFailureCode = updateStatusSummary.second,
            turnStageCounts = stageCounts,
            turnRouteCounts = routeCounts,
            turnOutcomeCounts = outcomeCounts,
            processExitReasonCounts = exitReasonCounts,
            recentTurnEvents = turnEvents.takeLast(FridayInspectionSnapshot.MAX_REMOTE_TURN_EVENTS)
        )
    }

    /** Reduce private updater text to a fixed remote status and failure category. */
    internal fun summarizeUpdateStatus(status: String): Pair<String, String> {
        val value = status.lowercase()
        val state = when {
            value.startsWith("post-update health check passed") -> "healthy"
            value.startsWith("post-update health check failed") -> "failed"
            value.contains("awaiting first-launch continuity verification") ||
                value.contains("packageManager is installing".lowercase()) ||
                value.contains("update submitted to android packageinstaller") -> "installing"
            value.contains("staged") -> "staged"
            value.contains("up to date") -> "current"
            value.contains("not installed") || value.contains("rejected") ||
                value.contains("installation failed") || value.contains("check failed") ||
                value.contains("package-manager-timeout") -> "failed"
            else -> "unknown"
        }
        val failure = if (state != "failed") "none" else when {
            value.contains("package-manager-timeout") -> "package_manager_timeout"
            value.contains("timeout") -> "timeout"
            value.contains("signature") || value.contains("certificate") -> "signature"
            value.contains("checksum") || value.contains("sha-256") -> "checksum"
            value.contains("permission") -> "permission"
            value.contains("storage") || value.contains("space") -> "storage"
            value.contains("network") || value.contains("http") -> "network"
            else -> "other"
        }
        return state to failure
    }

    /** Pure projection used by tests; only aggregate counts leave the handset. */
    internal fun aggregateDiagnosticCounts(
        turnEvents: Int,
        crashRecords: Int,
        processExitRecords: Int
    ): Pair<Int, Int> =
        turnEvents.coerceAtLeast(0) to
            (crashRecords.coerceAtLeast(0) + processExitRecords.coerceAtLeast(0))
}
