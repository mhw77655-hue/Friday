package ai.friday.assistant

import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.Context
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.view.Surface
import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.xmlpull.v1.XmlPullParser
import rikka.shizuku.Shizuku
import java.io.StringReader

/** Only Shizuku's documented -1 sentinel means absent; all other results are handled conservatively. */
internal fun shouldReplaceExistingShizukuUserService(version: Int?): Boolean =
    version != null && version != -1

internal fun isValidShizukuPackageName(packageName: String): Boolean =
    Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+").matches(packageName)

object ScreenBridge {
    // Binder callbacks publish this reference from a Binder-managed thread;
    // UI and IO callers consume it from different dispatchers.
    @Volatile private var service: IFridayShellService? = null
    private var userServiceArgs: Shizuku.UserServiceArgs? = null
    @Volatile private var verifiedUid: Int? = null
    @Volatile private var verifiedIdentity: String? = null
    @Volatile private var bindingInProgress: Boolean = false
    @Volatile private var deathLinkedBinder: IBinder? = null
    @Volatile private var connectingBinder: IBinder? = null
    /** Remote UserService exits when this app-process Binder dies, including Android force-stop. */
    private val appLifetimeToken = Binder()

    private val _status = MutableStateFlow("not bound")
    val status: StateFlow<String> = _status.asStateFlow()

    /** True only for a connected UserService whose shell/root UID was verified. */
    val isVerifiedBound: Boolean
        get() = service != null && deathLinkedBinder?.isBinderAlive == true &&
            (verifiedUid == 0 || verifiedUid == 2000) && isVerifiedShizukuStatus(_status.value)

    internal fun isVerifiedShizukuStatus(status: String): Boolean =
        status.startsWith("bound · verified Shizuku uid=")

    /** Shared, strict package-name boundary for the read-only AppOps bridge. */
    internal fun isValidAppOpsPackageName(packageName: String): Boolean =
        isValidShizukuPackageName(packageName)

    private const val USER_SERVICE_VERSION = 15
    private const val DAEMON_PROBE_PREFS = "friday_shizuku_daemon_probe"
    private const val KEY_LAST_DAEMON_IDENTITY = "last_verified_daemon_identity"

    private val _lastScreenText = MutableStateFlow("")
    val lastScreenText: StateFlow<String> = _lastScreenText.asStateFlow()

    private val probeConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) = Unit
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (!bindingInProgress && service?.asBinder()?.isBinderAlive == true) return
            val candidate = IFridayShellService.Stub.asInterface(binder)
            if (candidate == null) {
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant("shizuku.binder.null", "shizuku_bridge")
                rejectUserService("null service binder")
                return
            }
            // A Binder connection alone is not proof of privilege. Ask the
            // remote UserService to report its actual Linux UID and accept
            // only Android shell (2000) or root (0).
            val identity = runCatching { candidate.identity() }.getOrNull().orEmpty()
            val uid = Regex("(?:^|;)uid=(\\d+)(?:;|$)").find(identity)?.groupValues?.get(1)?.toIntOrNull()
            if (uid != 0 && uid != 2000) {
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "shizuku.identity.rejected", "shizuku_bridge", IllegalStateException("unverified_identity")
                )
                rejectUserService(
                    "rejected Shizuku identity: ${if (uid == null) "unverified" else "uid=$uid"}"
                )
                return
            }
            // A callback can arrive after ensureVerifiedBinding timed out and
            // requested removal. Never publish a late service into the live slot.
            if (!bindingInProgress) {
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "shizuku.connection.late", "shizuku_bridge", IllegalStateException("late_connection")
                )
                if (service?.asBinder()?.isBinderAlive != true) {
                    rejectUserService("late UserService connection after cancellation")
                }
                return
            }
            val remoteBinder = candidate.asBinder()
            connectingBinder = remoteBinder
            val deathRecipient = IBinder.DeathRecipient {
                val stillCurrent = service?.asBinder() === remoteBinder || connectingBinder === remoteBinder
                if (stillCurrent) rejectUserService("Shizuku helper binder died")
            }
            if (runCatching { remoteBinder.linkToDeath(deathRecipient, 0) }.isFailure) {
                rejectUserService("Shizuku helper binder already dead")
                return
            }
            val ownerResult = runCatching {
                candidate.initFridayVirtualScreen(appLifetimeToken)
            }.getOrNull()
            synchronized(this@ScreenBridge) {
                if (ownerResult?.startsWith("status=verified") != true ||
                    !bindingInProgress || !remoteBinder.isBinderAlive) {
                    rejectUserService("Shizuku helper lifetime ownership failed")
                    return
                }
                deathLinkedBinder = remoteBinder
                service = candidate
                connectingBinder = null
                verifiedUid = uid
                verifiedIdentity = identity
                bindingInProgress = false
                _status.value = "bound · verified Shizuku uid=$uid"
            }
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                "shizuku.user_service.verified", "shizuku_bridge", captureMemory = true
            )
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            if (service?.asBinder()?.isBinderAlive == true) return
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant("shizuku.user_service.disconnected", "shizuku_bridge")
            rejectUserService("disconnected")
        }
        override fun onBindingDied(name: ComponentName?) {
            if (service?.asBinder()?.isBinderAlive == true) return
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant("shizuku.user_service.binding_died", "shizuku_bridge")
            rejectUserService("binding died")
        }
        override fun onNullBinding(name: ComponentName?) {
            if (service?.asBinder()?.isBinderAlive == true) return
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant("shizuku.user_service.null_binding", "shizuku_bridge")
            rejectUserService("empty binding")
        }
    }

    /**
     * A connected but untrusted UserService must not be left resident. Shizuku's
     * remove=true path invokes the UserService destroy transaction; the service
     * also has a bounded local cleanup implementation for its active transfers.
     */
    @Synchronized
    private fun rejectUserService(reason: String) {
        val args = userServiceArgs
        service = null
        deathLinkedBinder = null
        connectingBinder = null
        verifiedUid = null
        verifiedIdentity = null
        bindingInProgress = false
        ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.onHelperDied()
        val removed = args != null && runCatching {
            Shizuku.unbindUserService(args, connection, true)
        }.isSuccess
        _status.value = if (removed) "${reason}; UserService teardown requested" else reason
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
            if (removed) "shizuku.teardown.requested" else "shizuku.teardown.failed",
            "shizuku_bridge",
            if (removed) null else IllegalStateException("teardown_unavailable")
        )
    }

    @Synchronized
    fun bind(context: Context) {
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant("shizuku.bind.requested", "shizuku_bridge")
        val binderAvailable = runCatching { Shizuku.pingBinder() }.getOrElse { failure ->
            bindingInProgress = false
            _status.value = "Shizuku availability check failed: ${failure.javaClass.simpleName}"
            Log.w("ScreenBridge", "Could not query Shizuku binder availability", failure)
            return
        }
        if (!binderAvailable) {
            bindingInProgress = false
            _status.value = "Shizuku not running"
            return
        }
        val permissionGranted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrElse { failure ->
            bindingInProgress = false
            _status.value = "Shizuku permission check failed: ${failure.javaClass.simpleName}"
            Log.w("ScreenBridge", "Could not query Shizuku permission", failure)
            return
        }
        if (!permissionGranted) {
            bindingInProgress = false
            _status.value = "Shizuku permission not granted"
            return
        }
        if (service != null) {
            _status.value = verifiedUid?.let { "bound · verified Shizuku uid=$it" } ?: "bound · identity unverified"
            return
        }
        if (bindingInProgress) return
        val args = createUserServiceArgs(context)
        userServiceArgs = args
        bindingInProgress = true

        // A force-stopped app can leave a non-daemon Shizuku UserService record
        // whose shell process was re-parented to init. Never silently attach to
        // that possibly stale helper on the next launch: inspect and remove the
        // record, then verify it is absent before binding a fresh service.
        val existingVersion = peekExistingUserServiceVersion(context)
        if (existingVersion == null) {
            bindingInProgress = false
            _status.value = "could not verify existing Shizuku UserService state; refusing an unsafe rebind"
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                "shizuku.stale_user_service.probe_failed",
                "shizuku_bridge",
                IllegalStateException("existing_user_service_state_unknown")
            )
            return
        }
        if (shouldReplaceExistingShizukuUserService(existingVersion)) {
            val removal = runCatching {
                Shizuku.unbindUserService(args, connection, true)
            }
            if (removal.isFailure) {
                bindingInProgress = false
                _status.value = "existing Shizuku UserService cleanup failed: ${removal.exceptionOrNull()?.javaClass?.simpleName ?: "unknown"}"
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "shizuku.stale_user_service.cleanup_failed",
                    "shizuku_bridge",
                    removal.exceptionOrNull() ?: IllegalStateException("stale_user_service_cleanup_failed")
                )
                return
            }
            val remainingVersion = peekExistingUserServiceVersion(context)
            if (remainingVersion != -1) {
                bindingInProgress = false
                _status.value = "existing Shizuku UserService removal could not be verified; refusing to attach to a possibly stale helper"
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "shizuku.stale_user_service.cleanup_unverified",
                    "shizuku_bridge",
                    IllegalStateException("existing_user_service_removal_unverified")
                )
                return
            }
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                "shizuku.stale_user_service.removed",
                "shizuku_bridge",
                captureMemory = true
            )
        }
        try {
            _status.value = "binding Shizuku UserService..."
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            rejectUserService("bind failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * Explicitly remove Friday's privileged UserService when no remote consumer
     * remains. FridayShellService implements Shizuku's destroy transaction.
     */
    @Synchronized
    fun unbind(context: Context) {
        val args = userServiceArgs ?: createUserServiceArgs(context).also { userServiceArgs = it }
        val result = runCatching { Shizuku.unbindUserService(args, connection, true) }
        service = null
        deathLinkedBinder = null
        connectingBinder = null
        bindingInProgress = false
        verifiedUid = null
        verifiedIdentity = null
        ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.onHelperDied()
        _status.value = if (result.isSuccess) {
            "unbound"
        } else {
            "unbind failed: ${result.exceptionOrNull()?.javaClass?.simpleName ?: "unknown"}"
        }
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
            if (result.isSuccess) "shizuku.unbind.completed" else "shizuku.unbind.failed",
            "shizuku_bridge",
            result.exceptionOrNull()
        )
    }

    /** Refresh the verified identity, including the current helper-process inventory. */
    fun currentIdentity(): String? {
        val svc = service ?: return null
        val identity = runCatching { svc.identity() }.getOrNull() ?: return null
        val uid = Regex("(?:^|;)uid=(\\d+)(?:;|$)")
            .find(identity)?.groupValues?.get(1)?.toIntOrNull()
        if (uid != verifiedUid || (uid != 0 && uid != 2000)) return null
        verifiedIdentity = identity
        return identity
    }

    private fun createUserServiceArgs(context: Context): Shizuku.UserServiceArgs =
        Shizuku.UserServiceArgs(ComponentName(context, FridayShellService::class.java))
            .processNameSuffix("device-capability")
            .daemon(false)
            .tag("friday-device-capability-core")
            .version(USER_SERVICE_VERSION)

    /**
     * Query the existing daemon without starting one or attaching the main
     * ScreenBridge connection. Returns the running version, -1 when absent,
     * or null when unsupported/unavailable. Shizuku shares one connection
     * multiplexer per UserServiceArgs; unbind(remove=false) clears every
     * callback in that multiplexer, not just the supplied callback. Therefore
     * this one no-op probe connection intentionally remains registered for the
     * lifetime of ScreenBridge and is never unbound independently.
     */
    @Synchronized
    fun peekExistingUserServiceVersion(context: Context): Int? {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) return null
        if (runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false).not()) {
            return null
        }
        val args = createUserServiceArgs(context)
        return try {
            Shizuku.peekUserService(args, probeConnection)
        } catch (failure: Exception) {
            Log.w("ScreenBridge", "Could not peek existing Shizuku UserService", failure)
            null
        }
    }

    /** Full identity reported by the remote daemon after UID verification. */
    fun verifiedServiceIdentity(): String? = verifiedIdentity

    /** Last verified daemon identity saved by Friday before the prior process exited. */
    fun previousDaemonIdentity(context: Context): String? =
        context.applicationContext.getSharedPreferences(DAEMON_PROBE_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_DAEMON_IDENTITY, null)

    /** Persist the current remote daemon identity so a later launch can compare it. */
    fun persistCurrentDaemonIdentity(context: Context): Boolean {
        val identity = verifiedIdentity ?: return false
        return context.applicationContext.getSharedPreferences(DAEMON_PROBE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_DAEMON_IDENTITY, identity)
            .commit()
    }

    internal fun hasDaemonInstanceToken(identity: String?): Boolean =
        !identity.isNullOrBlank() && Regex("(?:^|;)instance=([^;]+)").containsMatchIn(identity)

    internal fun isSameDaemonIdentity(previous: String?, current: String?): Boolean {
        if (previous.isNullOrBlank() || current.isNullOrBlank()) return false
        val previousInstance = Regex("(?:^|;)instance=([^;]+)").find(previous)?.groupValues?.get(1)
        val currentInstance = Regex("(?:^|;)instance=([^;]+)").find(current)?.groupValues?.get(1)
        val previousPid = Regex("(?:^|;)pid=(\\d+)(?:;|$)").find(previous)?.groupValues?.get(1)
        val currentPid = Regex("(?:^|;)pid=(\\d+)(?:;|$)").find(current)?.groupValues?.get(1)
        val previousUid = Regex("(?:^|;)uid=(\\d+)(?:;|$)").find(previous)?.groupValues?.get(1)
        val currentUid = Regex("(?:^|;)uid=(\\d+)(?:;|$)").find(current)?.groupValues?.get(1)
        return previousInstance != null && currentInstance != null &&
            previousInstance == currentInstance && previousPid == currentPid && previousUid == currentUid
    }

    fun onShizukuUnavailable() {
        bindingInProgress = false
        service = null
        deathLinkedBinder = null
        connectingBinder = null
        verifiedUid = null
        verifiedIdentity = null
        ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.onHelperDied()
        _status.value = "Shizuku unavailable"
        _lastScreenText.value = "not bound"
    }

    /**
     * Dumps whatever is currently on-screen — this reads whichever app is in
     * the foreground at the moment it's called, not FRIDAY specifically.
     * If FRIDAY itself is in front (e.g. you triggered this by voice while
     * looking at FRIDAY), you'll see FRIDAY's own UI, since that's genuinely
     * what's on-screen. To read another app, switch to it first, then say
     * "Friday check the screen".
     *
     * Uses a real XmlPullParser rather than regex over raw text: uiautomator
     * dumps can carry visible text under either the "text" or "content-desc"
     * attribute depending on how the app (Compose in particular) exposes its
     * accessibility tree, and a hand-rolled regex has no principled way to
     * pick up both plus handle XML entity escaping correctly.
     */
    /**
     * Synchronous because DeviceControlRouter requires verification evidence
     * from this exact capture, not a stale StateFlow value from a previous call.
     * Call this capability from a background execution lane.
     */
    fun captureScreenSummary(): String {
        val svc = service
        if (svc == null) {
            _lastScreenText.value = "not bound"
            return _lastScreenText.value
        }
        val raw = try {
            svc.captureScreenSummary()
        } catch (e: Exception) {
            _lastScreenText.value = "read failed: ${e.message}"
            return _lastScreenText.value
        }
        val texts = try {
            extractVisibleText(raw)
        } catch (e: Exception) {
            _lastScreenText.value = "parse failed: ${e.message}"
            return _lastScreenText.value
        }
        _lastScreenText.value = if (texts.isNotEmpty()) {
            texts.joinToString("\\n")
        } else {
            "(no visible text found)"
        }
        return _lastScreenText.value
    }

    /**
     * Bind from a foreground-safe main-thread handoff and wait for the remote
     * UserService to prove its actual shell/root UID. A live Shizuku server or
     * a granted permission alone never satisfies this contract.
     */
    suspend fun ensureVerifiedBinding(context: Context, timeoutMillis: Long = 12_000): String {
        withContext(Dispatchers.IO) {
            synchronized(this@ScreenBridge) {
                if (isVerifiedBound || bindingInProgress) return@synchronized
                val staleArgs = userServiceArgs
                val hadStaleService = service != null || deathLinkedBinder != null
                service = null
                deathLinkedBinder = null
                connectingBinder = null
                verifiedUid = null
                verifiedIdentity = null
                bindingInProgress = false
                _status.value = "not bound"
                if (hadStaleService && staleArgs != null) {
                    runCatching { Shizuku.unbindUserService(staleArgs, connection, true) }
                }
                bind(context)
            }
        }
        val result = withTimeoutOrNull(timeoutMillis) {
            _status.first { status ->
                (status.startsWith("bound · verified Shizuku uid=") && isVerifiedBound) ||
                    status.startsWith("Shizuku not running") ||
                    status.startsWith("Shizuku permission not granted") ||
                    status.startsWith("rejected Shizuku identity") ||
                    status.startsWith("bind failed") ||
                    status.startsWith("Shizuku helper") ||
                    status.startsWith("disconnected") ||
                    status.startsWith("binding died") || status.startsWith("empty binding")
            }
        }
        if (result != null) {
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                if (result.startsWith("bound · verified")) "shizuku.binding.verified" else "shizuku.binding.rejected",
                "shizuku_bridge",
                if (result.startsWith("bound · verified")) null else IllegalStateException("binding_not_verified")
            )
            return result
        }
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
            "shizuku.binding.timeout", "shizuku_bridge", IllegalStateException("binding_timeout")
        )
        synchronized(this) {
            // A timeout is not proof that the remote start was cancelled. Remove
            // the pending UserService so a later retry cannot accumulate another
            // orphan beside a late connection from this attempt.
            val args = userServiceArgs
            service = null
            deathLinkedBinder = null
            connectingBinder = null
            verifiedUid = null
            verifiedIdentity = null
            bindingInProgress = false
            ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.onHelperDied()
            val removed = args != null && runCatching {
                Shizuku.unbindUserService(args, connection, true)
            }.isSuccess
            _status.value = if (removed) {
                "Shizuku binding verification timed out; UserService teardown requested"
            } else {
                "Shizuku binding verification timed out; teardown unavailable"
            }
        }
        return _status.value
    }

    /** Reassert the app-lifetime death token before any virtual-display operation. */
    suspend fun ensureFridayHelperLifetime(): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.initFridayVirtualScreen(appLifetimeToken) }
                .onFailure { _status.value = "Shizuku helper lifetime binding failed: ${it.javaClass.simpleName}" }
                .getOrNull()
        }
    }

    /** Actual UID proved by the connected UserService, not inferred from a running server. */
    fun verifiedShizukuUid(): Int? = verifiedUid

    /** Begin a bounded APK byte transfer to shell-owned temporary storage. */
    suspend fun beginApkInstall(expectedSize: Long, expectedSha256: String): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(10_000) {
                runCatching { svc.beginApkInstall(expectedSize, expectedSha256) }
                    .onFailure { _status.value = "APK transfer start failed: ${it.javaClass.simpleName}" }
                    .getOrNull()
            } ?: run { _status.value = "APK transfer start timed out"; null }
        }

    /** Send one sequential chunk; callers must use chunks no larger than 128 KiB. */
    suspend fun writeApkInstallChunk(transferId: String, offset: Long, chunk: ByteArray): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(8_000) {
                runCatching { svc.writeApkInstallChunk(transferId, offset, chunk) }
                    .onFailure { _status.value = "APK transfer chunk failed: ${it.javaClass.simpleName}" }
                    .getOrNull()
            } ?: run { _status.value = "APK transfer chunk timed out"; null }
        }

    /**
     * Commit only a complete, digest-verified Friday APK through the fixed package-manager operation.
     * PackageManager may need several minutes to scan, verify and optimize a large APK; the
     * transport deadline must exceed the privileged service's own install deadline.
     */
    suspend fun commitApkInstall(transferId: String): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(630_000) {
                runCatching { svc.commitApkInstall(transferId) }
                    .onFailure { _status.value = "Privileged APK install failed: ${it.javaClass.simpleName}" }
                    .getOrNull()
            } ?: run { _status.value = "Privileged APK install timed out"; null }
        }

    suspend fun cancelApkInstall(transferId: String): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(8_000) {
                runCatching { svc.cancelApkInstall(transferId) }.getOrNull()
            } ?: run { _status.value = "APK transfer cancellation timed out"; null }
        }

    /** Launches an installed app by package name through a typed Shizuku operation. */
    fun launchApp(packageName: String): String? {
        val svc = service ?: return null
        return runCatching { svc.launchApp(packageName) }
            .onFailure { _status.value = "app launch failed: ${it.message}" }
            .getOrNull()
    }

    /** Independent readback used by the capability postcondition verifier. */
    suspend fun isPackageForeground(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (!packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) return@withContext false
        val svc = service ?: return@withContext false
        withTimeoutOrNull(8_000) {
            runCatching { svc.isPackageForeground(packageName) }.getOrDefault(false)
        } ?: false
    }

    /**
     * Returns package identifiers only. This stays local to Friday and is not
     * sent to cloud inspection or diagnostic exports. Third-party apps are the
     * default; system packages are included only when explicitly requested.
     */
    suspend fun listInstalledPackages(includeSystemApps: Boolean = false): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(20_000) {
            runCatching { svc.listInstalledPackages(includeSystemApps) }
                .onFailure { _status.value = "package inventory failed: ${it.javaClass.simpleName}" }
                .getOrNull()
        } ?: run { _status.value = "package inventory timed out"; null }
    }

    /** Query bounded installed-package metadata through the framework IPackageManager Binder. */
    suspend fun queryInstalledPackageMetadata(includeSystemApps: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(20_000) {
                runCatching { svc.queryInstalledPackageMetadata(includeSystemApps) }
                    .onFailure { _status.value = "Package Manager Binder query failed: ${it.javaClass.simpleName}" }
                    .getOrNull()
            } ?: run { _status.value = "Package Manager Binder query timed out"; null }
        }

    /** Read-only, bounded AppOps mode audit for one validated package identifier. */
    suspend fun queryAppOps(packageName: String): String? = withContext(Dispatchers.IO) {
        if (!isValidAppOpsPackageName(packageName)) {
            return@withContext null
        }
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.queryAppOps(packageName) }
                .onFailure { _status.value = "AppOps query failed: " + it.javaClass.simpleName }
                .getOrNull()
        } ?: run { _status.value = "AppOps query timed out"; null }
    }

    /** Read-only system Binder inventory; this proves reachability, not per-operation permission. */
    suspend fun probeSystemServices(): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(12_000) {
            runCatching { svc.probeSystemServices() }
                .onFailure { _status.value = "system-service probe failed: ${it.javaClass.simpleName}" }
                .getOrNull()
        } ?: run { _status.value = "system-service probe timed out"; null }
    }

    /** Reads bounded device diagnostics through the same privileged UserService. */
    /** Lightweight kernel-only memory telemetry; no dumpsys or process enumeration. */
    suspend fun memoryPressureSnapshot(): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(3_000) {
            runCatching { svc.memoryPressureSnapshot() }
                .onFailure { _status.value = "Memory telemetry failed: " + it.javaClass.simpleName }
                .getOrNull()
        } ?: run { _status.value = "Memory telemetry timed out"; null }
    }

    suspend fun diagnosticsSnapshot(): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(15_000) {
                runCatching { svc.diagnosticsSnapshot() }
                    .onFailure { _status.value = "diagnostics failed: ${it.message}" }
                    .getOrNull()
            } ?: run { _status.value = "diagnostics timed out"; null }
    }

    /**
     * Adds/removes only Friday's own package from Android's Device Idle
     * whitelist through a fixed Shizuku command. No caller-supplied shell
     * command or package path crosses the Binder boundary.
     */
    suspend fun setDozeWhitelist(enabled: Boolean): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(10_000) {
                runCatching { svc.setDozeWhitelist(enabled) }
                    .onFailure { _status.value = "Doze whitelist update failed: ${it.message}" }
                    .getOrNull()
            } ?: run { _status.value = "Doze whitelist update timed out"; null }
    }

    /** Enable only Friday's own AccessibilityService via the verified Shizuku shell helper. */
    suspend fun enableFridayAccessibilityService(allowExistingServices: Boolean): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(10_000) {
            runCatching { svc.enableFridayAccessibilityService(allowExistingServices) }
                .onFailure { _status.value = "Accessibility enable failed: ${it.message}" }
                .getOrNull()
        } ?: run { _status.value = "Accessibility enable timed out"; null }
    }

    suspend fun initFridayVirtualScreen(ownerToken: IBinder): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.initFridayVirtualScreen(ownerToken) }
                .onFailure { _status.value = "Virtual screen owner binding failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun createFridayVirtualDisplay(width: Int, height: Int, densityDpi: Int, surface: Surface): String? =
        withContext(Dispatchers.IO) {
            val svc = service ?: return@withContext null
            withTimeoutOrNull(20_000) {
                runCatching { svc.createFridayVirtualDisplay(width, height, densityDpi, surface) }
                    .onFailure { _status.value = "Virtual display creation failed: ${it.message}" }
                    .getOrNull()
            }
        }

    suspend fun releaseFridayVirtualDisplay(displayId: Int): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(20_000) {
            runCatching { svc.releaseFridayVirtualDisplay(displayId) }
                .onFailure { _status.value = "Virtual display release failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun launchFridayOnVirtualDisplay(displayId: Int): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(20_000) {
            runCatching { svc.launchFridayOnVirtualDisplay(displayId) }
                .onFailure { _status.value = "Friday virtual display launch failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun tapFridayVirtualDisplay(displayId: Int, x: Int, y: Int): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.tapFridayVirtualDisplay(displayId, x, y) }
                .onFailure { _status.value = "Virtual display input failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun swipeFridayVirtualDisplay(
        displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
    ): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.swipeFridayVirtualDisplay(displayId, x1, y1, x2, y2, durationMs) }
                .onFailure { _status.value = "Virtual display swipe failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun keyFridayVirtualDisplay(displayId: Int, keyCode: Int): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
            runCatching { svc.keyFridayVirtualDisplay(displayId, keyCode) }
                .onFailure { _status.value = "Virtual display key failed: ${it.message}" }
                .getOrNull()
        }
    }

    suspend fun typeFridayVirtualDisplay(displayId: Int, text: String): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(20_000) {
            runCatching { svc.typeFridayVirtualDisplay(displayId, text) }
                .onFailure { _status.value = "Virtual display text input failed: ${it.message}" }
                .getOrNull()
        }
    }

    /** Read the current Friday-only Doze exemption without changing device state. */
    suspend fun isDozeWhitelisted(): String? = withContext(Dispatchers.IO) {
        val svc = service ?: return@withContext null
        withTimeoutOrNull(8_000) {
                runCatching { svc.isDozeWhitelisted() }
                    .onFailure { _status.value = "Doze whitelist read failed: ${it.message}" }
                    .getOrNull()
            } ?: run { _status.value = "Doze whitelist read timed out"; null }
    }

    /**
     * Convert the real uiautomator hierarchy returned by the Shizuku UserService
     * into the same bounded semantic-node format consumed by Friday's phone
     * action planner. Never export text from editable or password fields.
     */
    private fun extractVisibleText(xml: String): List<String> {
        val parser: XmlPullParser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val nodes = mutableListOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && nodes.size < 80) {
            if (event == XmlPullParser.START_TAG && parser.name == "node") {
                fun attr(name: String): String = parser.getAttributeValue(null, name).orEmpty()
                val className = attr("class")
                val editable = className.contains("EditText", ignoreCase = true)
                val password = attr("password").equals("true", ignoreCase = true)
                val visibleText = if (editable || password) "" else attr("text").trim()
                val description = attr("content-desc").trim()
                val resourceId = attr("resource-id").trim()
                val labels = listOf(visibleText, description, resourceId)
                    .filter { it.isNotBlank() }
                    .distinct()
                if (labels.isNotEmpty()) {
                    nodes += "node=${labels.joinToString(" | ")}" +
                        ";clickable=${attr("clickable") == "true"}" +
                        ";editable=$editable" +
                        ";focused=${attr("focused") == "true"}" +
                        ";scrollable=${attr("scrollable") == "true"}"
                }
            }
            event = parser.next()
        }
        return nodes
    }
}
