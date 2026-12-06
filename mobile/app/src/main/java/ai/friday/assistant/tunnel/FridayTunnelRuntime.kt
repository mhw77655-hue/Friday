package ai.friday.assistant.tunnel

import android.content.Context
import ai.friday.assistant.diagnostics.FridayInspectionRelayRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.File

/** Owns the embedded OpenAI tunnel lifecycle and keeps its read-only snapshot fresh. */
object FridayTunnelRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var supervisor: Job? = null
    @Volatile private var activeStore: FridayTunnelCredentialStore? = null
    @Volatile private var nativeStopJob: Job? = null
    @Volatile private var taskBridgeJob: Job? = null
    @Volatile private var engineeringCommandBridgeJob: Job? = null

    fun isEnabled(context: Context): Boolean =
        FridayTunnelCredentialStore(context).isEnabled()

    fun status(context: Context): String {
        val store = FridayTunnelCredentialStore(context)
        if (!store.isEnabled()) return store.status()
        if (!TunnelNative.isAvailable()) return "native_library_unavailable"
        return when (runCatching { TunnelNative.nativeStatus() }.getOrDefault(-1)) {
            2 -> "ready"
            1 -> "starting"
            -1 -> "failed"
            else -> store.status()
        }
    }

    /** Human-readable, API-key-redacted native error retained through reconnect attempts. */
    fun lastError(context: Context): String {
        val store = FridayTunnelCredentialStore(context)
        val persisted = store.lastError()
        if (persisted.isNotBlank()) return persisted
        if (TunnelNative.isAvailable() && runCatching { TunnelNative.nativeStatus() }.getOrDefault(0) == -1) {
            return store.redactDiagnostic(runCatching { TunnelNative.nativeLastError() }.getOrNull().orEmpty())
        }
        return ""
    }

    @Synchronized
    fun start(context: Context) {
        val app = context.applicationContext
        val store = FridayTunnelCredentialStore(app)
        if (!store.isEnabled()) return
        if (!TunnelNative.isAvailable()) {
            store.setLastError("Friday tunnel native library is not packaged for this device ABI.")
            store.setStatus("native_library_unavailable")
            return
        }
        if (taskBridgeJob?.isActive != true) {
            val previousTaskBridge = taskBridgeJob
            taskBridgeJob = scope.launch {
                previousTaskBridge?.join()
                while (isActive && store.isEnabled()) {
                    runCatching { FridayTunnelTaskBridge.run(app) }
                    if (isActive && store.isEnabled()) delay(2_000L)
                }
            }
        }
        if (engineeringCommandBridgeJob?.isActive != true) {
            val previousEngineeringBridge = engineeringCommandBridgeJob
            engineeringCommandBridgeJob = scope.launch {
                previousEngineeringBridge?.join()
                while (isActive && store.isEnabled()) {
                    runCatching { FridayEngineeringCommandBridge.run(app) }
                    if (isActive && store.isEnabled()) delay(2_000L)
                }
            }
        }
        // The owner already enabled this direct tunnel. Reuse that authorization
        // for the separately enrolled Live Control channel; no second pairing
        // or expired inspection-consent toggle is required.
        runCatching { FridayInspectionRelayRuntime.startFromExistingTunnelAuthorization(app) }
        if (supervisor?.isActive == true) return
        activeStore = store
        val pendingStop = nativeStopJob
        supervisor = scope.launch {
            // Serialize a quick foreground/background transition: never start a
            // second native client while the previous one is still shutting down.
            pendingStop?.join()
            if (TunnelNative.isAvailable() && TunnelNative.nativeStatus() != 0) {
                val detail = runCatching { TunnelNative.nativeLastError() }.getOrNull().orEmpty()
                store.setLastError(detail.ifBlank { "A previous native tunnel session did not stop cleanly." })
                store.setStatus("failed")
                return@launch
            }
            if (!TunnelNative.isAvailable()) {
                store.setLastError("Friday tunnel native library is not packaged for this device ABI.")
                store.setStatus("native_library_unavailable")
                return@launch
            }
            var retryDelayMs = 2_000L
            while (isActive && store.isEnabled()) {
                val credentials = store.read()
                if (credentials == null) {
                    store.setStatus("credentials_removed")
                    break
                }
                try {
                    val snapshotFile: File = FridayTunnelSnapshotStore.refresh(app)
                    runCatching { FridayEngineeringInventoryStore.refresh(app) }
                    val result = TunnelNative.nativeStart(
                        credentials.tunnelId,
                        credentials.apiKey,
                        credentials.organizationId,
                        ai.friday.assistant.BuildConfig.SOURCE_REVISION.lowercase(),
                        snapshotFile.canonicalPath
                    )
                    if (result != 0 && result != 2) {
                        store.setLastError("Friday native tunnel start was rejected (code $result).")
                        store.setStatus("failed")
                        delay(retryDelayMs)
                        retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                        continue
                    }
                    store.setStatus("starting")
                    while (isActive && store.isEnabled()) {
                        when (TunnelNative.nativeStatus()) {
                            2 -> {
                                store.setStatus("ready")
                                runCatching { FridayTunnelSnapshotStore.refresh(app) }
                                runCatching { FridayEngineeringInventoryStore.refresh(app) }
                                retryDelayMs = 2_000L
                                delay(SNAPSHOT_REFRESH_MS)
                            }
                            1 -> {
                                store.setStatus("starting")
                                delay(500L)
                            }
                            -1 -> {
                                val detail = runCatching { TunnelNative.nativeLastError() }.getOrNull().orEmpty()
                                store.setLastError(detail.ifBlank { "The OpenAI tunnel client stopped without an error detail." })
                                store.setStatus("failed")
                                break
                            }
                            else -> break
                        }
                    }
                    if (isActive && store.isEnabled()) {
                        runCatching { TunnelNative.nativeStop() }
                        delay(retryDelayMs)
                        retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                    }
                } catch (failure: Exception) {
                    store.setLastError(failure.message ?: failure.javaClass.simpleName)
                    store.setStatus("failed")
                    runCatching { TunnelNative.nativeStop() }
                    delay(retryDelayMs)
                    retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        FridayInspectionRelayRuntime.stopFromExistingTunnelAuthorization()
        supervisor?.cancel()
        supervisor = null
        taskBridgeJob?.cancel()
        engineeringCommandBridgeJob?.cancel()
        activeStore?.setStatus(if (activeStore?.isEnabled() == true) "paused" else "disabled")
        if (nativeStopJob?.isActive != true && TunnelNative.isAvailable()) {
            val store = activeStore
            nativeStopJob = scope.launch {
                val result = runCatching { TunnelNative.nativeStop() }.getOrDefault(1)
                if (result != 0 || TunnelNative.nativeStatus() != 0) {
                    // Do not silently restart over a native client that failed
                    // to stop; this could retain an old credential in memory.
                    store?.setStatus("failed")
                }
            }
        }
    }

    suspend fun clearCredentials(context: Context) {
        val previousSupervisor = supervisor
        val previousTaskBridge = taskBridgeJob
        val previousEngineeringBridge = engineeringCommandBridgeJob
        stop()
        withTimeout(STOP_TIMEOUT_MS) {
            previousSupervisor?.join()
            previousTaskBridge?.join()
            previousEngineeringBridge?.join()
            nativeStopJob?.join()
        }
        if (TunnelNative.isAvailable() && runCatching { TunnelNative.nativeStatus() }.getOrDefault(-1) != 0) {
            throw IllegalStateException("The native tunnel did not confirm shutdown; encrypted credentials were retained.")
        }
        FridayTunnelCredentialStore(context.applicationContext).clear()
    }

    private const val SNAPSHOT_REFRESH_MS = 15_000L
    private const val STOP_TIMEOUT_MS = 10_000L
}
