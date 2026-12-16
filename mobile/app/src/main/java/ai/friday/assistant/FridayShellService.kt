package ai.friday.assistant

import android.os.Process
import android.os.Binder
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.view.Surface
import android.os.Build
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import android.content.pm.IPackageManager
import org.json.JSONObject
import java.io.File
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import java.security.MessageDigest
import java.util.UUID
import java.io.RandomAccessFile
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal data class AppOpMode(val operation: String, val mode: String)

internal fun parseAppOpsModes(output: String, limit: Int = 256): List<AppOpMode> {
    require(limit in 1..1_000)
    val linePattern = Regex("^(?:Uid mode:\\s*)?([A-Za-z][A-Za-z0-9_()]*):\\s*([A-Za-z_-]+)(?:\\s*;.*)?$")
    return output.lineSequence()
        .mapNotNull { line ->
            val match = line.trim().let(linePattern::matchEntire) ?: return@mapNotNull null
            val operation = match.groupValues[1]
            val mode = match.groupValues[2].lowercase()
            if (operation.isBlank() || mode.isBlank()) null else AppOpMode(operation, mode)
        }
        .distinctBy { it.operation }
        .sortedBy { it.operation }
        .take(limit)
        .toList()
}

internal fun parseInstalledPackageList(output: String, limit: Int = 1_000): List<String> {
    require(limit in 1..5_000)
    val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    return output.lineSequence()
        .map { it.trim().removePrefix("package:").substringBefore("=") }
        .filter { packagePattern.matches(it) }
        .distinct()
        .sorted()
        .take(limit)
        .toList()
}


internal val SHIZUKU_SYSTEM_SERVICE_ALLOWLIST = listOf(
    "package", "activity", "user", "appops", "deviceidle", "power",
    "window", "audio", "connectivity", "batterystats", "thermalservice", "display"
)

internal fun buildSystemServiceProbeJson(
    uid: Int,
    sdk: Int,
    observations: Map<String, String>
): String {
    val allowedStates = setOf("reachable", "missing", "probe_error", "unavailable")
    val services = org.json.JSONArray()
    SHIZUKU_SYSTEM_SERVICE_ALLOWLIST.forEach { name ->
        val state = observations[name]?.takeIf { it in allowedStates } ?: "probe_error"
        services.put(JSONObject().put("name", name).put("state", state))
    }
    val errors = SHIZUKU_SYSTEM_SERVICE_ALLOWLIST.count { observations[it] == "probe_error" }
    return JSONObject()
        .put("schema", 1)
        .put("status", if (uid == 0 || uid == 2000) if (errors == 0) "observed" else "partial" else "rejected")
        .put("evidence_scope", "binder_reachability_only")
        .put("uid", uid)
        .put("sdk", sdk)
        .put("service_count", services.length())
        .put("probe_error_count", errors)
        .put("services", services)
        .toString()
}

internal data class InstalledPackageMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val systemApp: Boolean,
    val enabled: Boolean,
    val updatedSystemApp: Boolean = false,
    val uid: Int = -1,
    val targetSdkVersion: Int = -1,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val requestedPermissionCount: Int = 0,
    val grantedPermissionCount: Int = 0,
    val activityCount: Int = 0,
    val serviceCount: Int = 0,
    val receiverCount: Int = 0,
    val providerCount: Int = 0
)

internal fun buildInstalledPackageMetadataJson(
    uid: Int,
    sdk: Int,
    includeSystemApps: Boolean,
    packages: List<InstalledPackageMetadata>,
    truncated: Boolean
): String {
    val trustedUid = uid == 0 || uid == 2000
    val valid = if (!trustedUid) emptyList() else packages
        .filter { it.packageName.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")) }
        .filter { includeSystemApps || !it.systemApp }
        .distinctBy { it.packageName }
        .sortedBy { it.packageName }
    val bounded = valid.take(1_000)
    val names = org.json.JSONArray()
    val metadata = org.json.JSONArray()
    bounded.forEach { item ->
        names.put(item.packageName)
        val classification = when {
            item.updatedSystemApp -> "updated_system"
            item.systemApp -> "system"
            else -> "user"
        }
        metadata.put(JSONObject()
            .put("package_name", item.packageName)
            .put("version_code", item.versionCode)
            .put("version_name", item.versionName.take(128))
            .put("classification", classification)
            .put("system_app", item.systemApp)
            .put("updated_system_app", item.updatedSystemApp)
            .put("enabled", item.enabled)
            .put("uid", item.uid)
            .put("target_sdk", item.targetSdkVersion)
            .put("first_install_time", item.firstInstallTime.coerceAtLeast(0L))
            .put("last_update_time", item.lastUpdateTime.coerceAtLeast(0L))
            .put("requested_permission_count", item.requestedPermissionCount.coerceIn(0, 10_000))
            .put("granted_permission_count", item.grantedPermissionCount.coerceIn(0, item.requestedPermissionCount.coerceIn(0, 10_000)))
            .put("activities_count", item.activityCount.coerceIn(0, 10_000))
            .put("services_count", item.serviceCount.coerceIn(0, 10_000))
            .put("receivers_count", item.receiverCount.coerceIn(0, 10_000))
            .put("providers_count", item.providerCount.coerceIn(0, 10_000)))
    }
    return JSONObject()
        .put("schema", 1)
        .put("status", if (uid == 0 || uid == 2000) if (bounded.isNotEmpty()) "verified" else "unverified" else "rejected")
        .put("backend", "ipackage_manager_binder")
        .put("evidence_scope", "installed_package_metadata")
        .put("uid", uid)
        .put("sdk", sdk)
        .put("include_system_apps", includeSystemApps)
        .put("count", bounded.size)
        .put("truncated", truncated || valid.size > bounded.size)
        .put("packages", names)
        .put("metadata", metadata)
        .toString()
}

internal fun packageMetadataFailureJson(status: String, uid: Int, sdk: Int, reason: String): String =
    JSONObject()
        .put("schema", 1)
        .put("status", status)
        .put("backend", "ipackage_manager_binder")
        .put("evidence_scope", "installed_package_metadata")
        .put("uid", uid)
        .put("sdk", sdk)
        .put("reason", reason.take(80))
        .put("packages", org.json.JSONArray())
        .put("metadata", org.json.JSONArray())
        .toString()

internal const val VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH = 1 shl 6
internal const val VIRTUAL_DISPLAY_FLAG_ROTATES_WITH_CONTENT = 1 shl 7
internal const val VIRTUAL_DISPLAY_FLAG_DESTROY_CONTENT_ON_REMOVAL = 1 shl 8
internal const val VIRTUAL_DISPLAY_FLAG_TRUSTED = 1 shl 10
internal const val VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP = 1 shl 11
internal const val VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED = 1 shl 12
internal const val VIRTUAL_DISPLAY_FLAG_TOUCH_FEEDBACK_DISABLED = 1 shl 13
internal const val VIRTUAL_DISPLAY_FLAG_DEVICE_DISPLAY_GROUP = 1 shl 15
internal const val VIRTUAL_DISPLAY_FLAG_OWN_FOCUS = 1 shl 14
internal const val VIRTUAL_DISPLAY_FLAG_STEAL_TOP_FOCUS_DISABLED = 1 shl 16

internal fun supportsPerDisplayWakeLock(sdk: Int): Boolean = sdk >= 31

internal fun fridayVirtualDisplayFlags(
    sdk: Int = Build.VERSION.SDK_INT,
    trusted: Boolean = true
): Int {
    var flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or
        DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
        DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
        VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH or
        VIRTUAL_DISPLAY_FLAG_ROTATES_WITH_CONTENT or
        VIRTUAL_DISPLAY_FLAG_DESTROY_CONTENT_ON_REMOVAL
    if (trusted) flags = flags or VIRTUAL_DISPLAY_FLAG_TRUSTED
    if (sdk >= 31) flags = flags or VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP
    // Keep Android's physical lock state and display-group isolation authoritative:
    // deliberately do not set ALWAYS_UNLOCKED or DEVICE_DISPLAY_GROUP.
    if (sdk >= 33) flags = flags or VIRTUAL_DISPLAY_FLAG_TOUCH_FEEDBACK_DISABLED
    if (sdk >= 34) flags = flags or VIRTUAL_DISPLAY_FLAG_OWN_FOCUS
    if (sdk >= 35 && trusted) flags = flags or VIRTUAL_DISPLAY_FLAG_STEAL_TOP_FOCUS_DISABLED
    return flags
}

internal fun parseOrphanedFridayHelperPids(psOutput: String, currentPid: Int): List<Int> =
    psOutput.lineSequence().mapNotNull { line ->
        val columns = line.trim().split(Regex("\\s+"))
        if (columns.size < 3 || columns.first() !in setOf("shell", "root") ||
            columns.last() != "ai.friday.assistant:device-capability") return@mapNotNull null
        columns.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 && it != currentPid }
    }.distinct().toList()

internal fun mergeEnabledAccessibilityServices(current: String?, component: String): String {
    require(component.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+/[A-Za-z][A-Za-z0-9_.$]*")))
    val services = current.orEmpty().split(':')
        .map(String::trim)
        .filter { it.isNotEmpty() && it != "null" }
        .distinctBy { it.lowercase() }
        .toMutableList()
    if (services.none { it.equals(component, ignoreCase = true) }) services += component
    return services.joinToString(":")
}

internal fun shouldRequireExistingAccessibilityConsent(
    masterSwitch: String,
    otherServiceCount: Int,
    allowExistingServices: Boolean
): Boolean = masterSwitch == "0" && otherServiceCount > 0 && !allowExistingServices

internal fun countOtherEnabledAccessibilityServices(current: String?, component: String): Int =
    current.orEmpty().split(':')
        .map(String::trim)
        .filter { it.isNotEmpty() && it != "null" && !it.equals(component, ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .size

internal fun removeEnabledAccessibilityService(current: String?, component: String): String {
    require(component.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+/[A-Za-z][A-Za-z0-9_.$]*")))
    return current.orEmpty().split(':')
        .map(String::trim)
        .filter { it.isNotEmpty() && it != "null" && !it.equals(component, ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .joinToString(":")
}

internal fun accessibilityServiceListContains(current: String?, component: String): Boolean =
    current.orEmpty().split(':').any { it.trim().equals(component, ignoreCase = true) }

internal fun summarizeWindowHierarchy(xml: String): String {
    val nodeCount = Regex("<node\\b").findAll(xml).count()
    return if (nodeCount == 0) {
        "status=unavailable; reason=empty-hierarchy; text_omitted=true"
    } else {
        "status=captured; node_count=$nodeCount; text_omitted=true"
    }
}

internal fun outputContainsExactToken(output: String, expected: String): Boolean =
    output.lineSequence()
        .flatMap { it.trim().split(Regex("[,\\s]+")).asSequence() }
        .map { it.removePrefix("+").removePrefix("-").trim() }
        .any { it == expected }

/**
 * Shizuku UserService running with the explicitly granted shell/root identity.
 *
 * The Binder contract is intentionally capability-based. No arbitrary command,
 * script, path, or caller-controlled process execution crosses this boundary.
 */
internal data class FridayUserServiceProcess(
    val user: String,
    val pid: Int,
    val parentPid: Int,
    val rssKb: Long,
    val processName: String
)

/** Returns null when ps output has no usable header; an empty list is a valid empty inventory. */
internal fun parseFridayUserServiceProcesses(
    output: String,
    expectedUser: String,
    expectedProcessName: String
): List<FridayUserServiceProcess>? {
    val lines = output.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val header = lines.firstOrNull()?.split(Regex("\\s+"))?.map(String::uppercase) ?: return null
    val userIndex = header.indexOfFirst { it == "USER" || it == "UID" }
    val pidIndex = header.indexOf("PID")
    val parentIndex = header.indexOf("PPID")
    val rssIndex = header.indexOf("RSS")
    val nameIndex = header.indexOf("NAME")
    val indexes = listOf(userIndex, pidIndex, parentIndex, rssIndex, nameIndex)
    if (indexes.any { it < 0 }) return null
    val maxIndex = indexes.maxOrNull() ?: return null
    return lines.drop(1).mapNotNull { line ->
        val fields = line.split(Regex("\\s+"))
        if (fields.size <= maxIndex) return@mapNotNull null
        val user = fields[userIndex]
        val name = fields[nameIndex]
        if (user != expectedUser || name != expectedProcessName) return@mapNotNull null
        val pid = fields[pidIndex].toIntOrNull() ?: return@mapNotNull null
        val parentPid = fields[parentIndex].toIntOrNull() ?: return@mapNotNull null
        val rssKb = fields[rssIndex].filter(Char::isDigit).toLongOrNull() ?: return@mapNotNull null
        FridayUserServiceProcess(user, pid, parentPid, rssKb, name)
    }
}

internal fun initParentedFridayUserServiceCandidates(
    processes: List<FridayUserServiceProcess>,
    currentPid: Int
): List<FridayUserServiceProcess> =
    processes.filter { it.pid > 1 && it.pid != currentPid && it.parentPid == 1 }

internal fun reapInitParentedFridayUserServiceCandidates(
    processes: List<FridayUserServiceProcess>,
    currentPid: Int,
    revalidate: (FridayUserServiceProcess) -> Boolean,
    terminate: (Int) -> Unit
): List<Int> {
    val requested = mutableListOf<Int>()
    initParentedFridayUserServiceCandidates(processes, currentPid)
        .take(MAX_INIT_PARENTED_HELPER_REAP_CANDIDATES)
        .forEach { candidate ->
            // A stale process can exit and its PID can be reused between the
            // inventory and signal. Re-read the exact PID's owner/name/PPID
            // immediately before signalling; fail closed if that check fails.
            val stillMatches = runCatching { revalidate(candidate) }.getOrDefault(false)
            if (!stillMatches) return@forEach
            runCatching { terminate(candidate.pid) }
                .onSuccess { requested += candidate.pid }
        }
    return requested
}

private const val MAX_INIT_PARENTED_HELPER_REAP_CANDIDATES = 128

/**
 * Drain a process pipe without allowing a concurrent process/stream close to
 * escape the reader thread. Android may surface that race as
 * InterruptedIOException; it is a normal shutdown condition, not a thread-fatal
 * application error. The output bound applies to retained bytes, while the
 * stream continues to be drained to avoid blocking the child process.
 */
internal fun drainBoundedProcessOutput(
    input: InputStream,
    output: ByteArrayOutputStream,
    maxBytes: Int
): IOException? {
    require(maxBytes >= 0)
    var retained = 0
    return try {
        input.use { source ->
            val buffer = ByteArray(2_048)
            while (true) {
                val count = source.read(buffer)
                if (count < 0) break
                val keep = minOf(count, maxBytes - retained)
                if (keep > 0) {
                    output.write(buffer, 0, keep)
                    retained += keep
                }
            }
        }
        null
    } catch (failure: IOException) {
        failure
    }
}

class FridayShellService private constructor(
    private val shizukuContext: Context?,
    @Suppress("UNUSED_PARAMETER") constructorMarker: Unit
) : IFridayShellService.Stub() {
    constructor() : this(null, Unit)
    /** Shizuku supplies the helper's context through this constructor. */
    @androidx.annotation.Keep
    constructor(context: Context) : this(context.applicationContext, Unit)

    private val virtualDisplays = ConcurrentHashMap<Int, VirtualDisplay>()
    private val virtualDisplaySurfaces = ConcurrentHashMap<Int, Surface>()
    private val virtualDisplayFlags = ConcurrentHashMap<Int, Int>()
    private val virtualDisplaySystem by lazy { FridayVirtualDisplaySystem() }
    private val helperMainHandler by lazy {
        Handler(Looper.getMainLooper() ?: throw IllegalStateException("helper_main_looper_unavailable"))
    }
    private val virtualScreenLock = Any()
    @Volatile private var virtualScreenOwnerUid: Int = -1
    @Volatile private var virtualScreenOwnerToken: IBinder? = null

    init {
        cleanupStaleFridayHelperProcesses()
    }

    /**
     * A prior Friday helper revision used the wrong Shizuku destroy transaction and
     * could survive force-stop/unbind. On a versioned helper restart, reap only
     * other shell/root processes with Friday's exact UserService process name.
     */
    private fun cleanupStaleFridayHelperProcesses() {
        if (Process.myUid() != 0 && Process.myUid() != 2000) return
        val processList = runFixed("ps", "-A", "-o", "USER,PID,NAME")
        if (processList.startsWith("unavailable:") || processList == "timeout") return
        val stale = parseOrphanedFridayHelperPids(processList, Process.myPid())
        if (stale.isEmpty()) return
        stale.forEach { runFixed("kill", "-TERM", it.toString()) }
        runCatching { Thread.sleep(150L) }
        val remaining = runFixed("ps", "-A")
        if (remaining.startsWith("unavailable:") || remaining == "timeout") return
        parseOrphanedFridayHelperPids(remaining, Process.myPid()).forEach {
            runFixed("kill", "-KILL", it.toString())
        }
    }
    private data class ApkTransfer(val file: File, val output: RandomAccessFile, val expectedSize: Long, val expectedSha256: String, var written: Long = 0L)
    private val apkTransfers = ConcurrentHashMap<String, ApkTransfer>()
    private val helperReapAttempted = AtomicBoolean(false)
    private val daemonStartedAtEpochMs = System.currentTimeMillis()
    private val daemonInstanceId = UUID.randomUUID().toString()

    /**
     * Proves the actual remote UID and exposes a per-process identity token.
     * Friday stores this before a force-stop; on next launch it can use
     * Shizuku.peekUserService() and compare the token without creating a new
     * service, proving whether the original daemon survived.
     */
    override fun identity(): String {
        val uid = Process.myUid()
        val pid = Process.myPid()
        if (uid != 0 && uid != 2000) {
            return "uid=$uid;pid=$pid;started_at=$daemonStartedAtEpochMs;instance=$daemonInstanceId" +
                ";helper_scan=rejected;helper_process_count=-1" +
                ";helper_termination_requested_pids=;helper_termination_verified_pids=" +
                ";helper_init_parented_candidate_count=-1" +
                ";helper_init_parented_candidate_rss_mb=-1;helper_init_parented_candidate_pids="
        }
        val expectedUser = if (uid == 0) "root" else "shell"
        val expectedName = BuildConfig.APPLICATION_ID + ":device-capability"
        val primaryPs = runFixed("ps", "-u", expectedUser, "-o", "USER,PID,PPID,RSS,NAME", timeoutMs = 1_000, readerJoinMs = 250)
        val initial = parseFridayUserServiceProcesses(primaryPs, expectedUser, expectedName)
        // A newly connected UserService is the single live service for this
        // stable Shizuku package/tag. Shizuku issue #2603 documents that server
        // restarts can leave old same-name UserService processes re-parented to
        // init. Sweep only exact same-UID/name PPID-1 candidates at bind time,
        // and revalidate each PID immediately before signalling it.
        val initialCandidates = initial?.let { initParentedFridayUserServiceCandidates(it, pid) }.orEmpty()
        val sweepAttempted = initial != null &&
            initialCandidates.isNotEmpty() &&
            helperReapAttempted.compareAndSet(false, true)
        val revalidatedCandidates = if (sweepAttempted) {
            val pidList = initialCandidates
                .take(MAX_INIT_PARENTED_HELPER_REAP_CANDIDATES)
                .joinToString(",") { it.pid.toString() }
            parseFridayUserServiceProcesses(
                runFixed("ps", "-p", pidList, "-o", "USER,PID,PPID,RSS,NAME", timeoutMs = 1_000, readerJoinMs = 250),
                expectedUser,
                expectedName
            ).orEmpty().associateBy { it.pid }
        } else {
            emptyMap()
        }
        val terminationRequested = if (sweepAttempted) {
            reapInitParentedFridayUserServiceCandidates(
                processes = initial.orEmpty(),
                currentPid = pid,
                revalidate = { candidate ->
                    revalidatedCandidates[candidate.pid]?.let {
                        it.user == expectedUser &&
                            it.processName == expectedName &&
                            it.parentPid == 1
                    } == true
                },
                terminate = { stalePid -> Process.killProcess(stalePid) }
            )
        } else {
            emptyList()
        }
        val parsed = if (sweepAttempted) {
            val refreshed = runFixed("ps", "-A", "-o", "USER,PID,PPID,RSS,NAME")
            parseFridayUserServiceProcesses(refreshed, expectedUser, expectedName)
        } else {
            initial
        }
        val finalPids = parsed?.map { it.pid }?.toSet()
        val terminationVerified = if (finalPids == null) emptyList()
            else terminationRequested.filterNot { it in finalPids }
        val initParented = parsed?.let { initParentedFridayUserServiceCandidates(it, pid) }.orEmpty()
        if (sweepAttempted && (parsed == null || initParented.isNotEmpty())) helperReapAttempted.set(false)
        val scan = if (parsed == null) "unavailable" else if (terminationRequested.isEmpty()) "observed" else "observed_after_cleanup_attempt"
        val helperCount = parsed?.size ?: -1
        val initParentedRssMb = initParented.sumOf { it.rssKb } / 1024L
        val initParentedPids = initParented.joinToString(",") { it.pid.toString() }
        val requestedPids = terminationRequested.joinToString(",")
        val verifiedPids = terminationVerified.joinToString(",")
        return "uid=$uid;pid=$pid;started_at=$daemonStartedAtEpochMs;instance=$daemonInstanceId" +
            ";helper_scan=$scan;helper_process_count=$helperCount" +
            ";helper_termination_requested_pids=$requestedPids" +
            ";helper_termination_verified_pids=$verifiedPids" +
            ";helper_init_parented_candidate_count=${if (parsed == null) -1 else initParented.size}" +
            ";helper_init_parented_candidate_rss_mb=${if (parsed == null) -1 else initParentedRssMb}" +
            ";helper_init_parented_candidate_pids=$initParentedPids"
    }

    /**
     * Lightweight memory-pressure telemetry for model admission. Unlike the
     * user-facing diagnostics snapshot this does not run dumpsys or enumerate
     * processes; it reads only bounded kernel counters and PSI files.
     */
    override fun memoryPressureSnapshot(): String {
        val uid = Process.myUid()
        val sdk = Build.VERSION.SDK_INT
        if (uid != 0 && uid != 2000) {
            return JSONObject()
                .put("schema", 1)
                .put("status", "rejected")
                .put("uid", uid)
                .put("sdk", sdk)
                .put("reason", "untrusted-user-service-uid")
                .toString()
        }
        return JSONObject()
            .put("schema", 1)
            .put("status", "observed")
            .put("uid", uid)
            .put("sdk", sdk)
            .put("meminfo", readFile("/proc/meminfo", 4_000))
            // Aggregate CPU counters only; no per-process names or usage leave the daemon.
            .put("procStat", readFile("/proc/stat", 512))
            .put("memoryPressure", readFile("/proc/pressure/memory", 1_500))
            .put("vmstat", readSelectedFileLines(
                "/proc/vmstat",
                setOf("oom_kill", "pgscan_direct", "pgscan_kswapd")
            ))
            .put("capturedAt", System.currentTimeMillis())
            .toString()
    }

    override fun diagnosticsSnapshot(): String {
        val result = JSONObject()
            .put("schema", 1)
            .put("uid", Process.myUid())
            .put("pid", Process.myPid())
            .put("meminfo", readFile("/proc/meminfo", 12_000))
            // PSI and reclaim counters distinguish genuine system-wide
            // memory stalls from an ordinary low "free" number.
            .put("memoryPressure", readFile("/proc/pressure/memory", 4_000))
            .put("vmstat", readSelectedFileLines(
                "/proc/vmstat",
                setOf("oom_kill", "pgscan_direct", "pgscan_kswapd")
            ))
            .put("deviceManufacturer", runFixed("getprop", "ro.product.manufacturer"))
            .put("deviceModel", runFixed("getprop", "ro.product.model"))
            .put("socManufacturer", runFixed("getprop", "ro.soc.manufacturer"))
            .put("socModel", runFixed("getprop", "ro.soc.model"))
            // Compact, read-only per-process PSS breakdown. Kept local to
            // Friday's System screen; never included in the privacy-filtered
            // cloud inspection snapshot.
            .put("memoryProcesses", runFixed("dumpsys", "meminfo", "-c"))
            // A single bounded top sample attributes current CPU pressure to
            // processes. This is read-only and remains in the local diagnostics
            // response; it is not included in cloud inspection exports.
            .put("cpuProcesses", runFixed("top", "-b", "-n", "3", "-d", "1", "-m", "20"))
            .put("dataFilesystem", runFixed("df", "-k", "/data"))
            .put("battery", runFixed("dumpsys", "battery"))
            .put("buildFingerprint", runFixed("getprop", "ro.build.fingerprint"))
            .put("securityPatch", runFixed("getprop", "ro.build.version.security_patch"))
            .put("androidRelease", runFixed("getprop", "ro.build.version.release"))
            .put("sdk", runFixed("getprop", "ro.build.version.sdk"))
            .put("capturedAt", System.currentTimeMillis())
        return result.toString()
    }

    override fun captureScreenSummary(): String {
        // The hierarchy contains private on-screen text. Keep it temporary,
        // derive only a structural count, and never return the XML itself.
        val path = "/data/local/tmp/friday-window-${UUID.randomUUID()}.xml"
        return try {
            val dump = runFixed("uiautomator", "dump", path)
            if (dump.startsWith("unavailable:") || dump == "timeout" ||
                dump.contains("ERROR", ignoreCase = true)
            ) {
                "status=unavailable; reason=hierarchy-dump-failed"
            } else {
                val hierarchy = runFixed("cat", path).take(MAX_COMMAND_OUTPUT_CHARS)
                if (hierarchy.startsWith("unavailable:") || hierarchy == "timeout") {
                    "status=unavailable; reason=hierarchy-read-failed"
                } else {
                    summarizeWindowHierarchy(hierarchy)
                }
            }
        } finally {
            runFixed("rm", "-f", path)
        }
    }

    /** Launch one installed application by package name and verify the resumed activity. */
    override fun launchApp(packageName: String): String {
        if (!PACKAGE_NAME.matches(packageName)) {
            return "status=rejected; reason=invalid-package-name"
        }
        val launch = runFixed(
            "am", "start",
            "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER",
            "-p", packageName
        )
        if (launch.startsWith("unavailable:") || launch == "timeout" ||
            launch.contains("Error:", ignoreCase = true)
        ) {
            return "status=failed; launch=$launch"
        }
        val activities = runFixed("dumpsys", "activity", "activities")
        if (activities.startsWith("unavailable:") || activities == "timeout") {
            return "status=unverified; launch=$launch; foreground=unavailable"
        }
        val resumed = activities.lineSequence().any { line ->
            line.contains(packageName) &&
                (line.contains("mResumedActivity", ignoreCase = true) ||
                 line.contains("topResumedActivity", ignoreCase = true))
        }
        return "status=${if (resumed) "verified" else "not-verified"}; package=$packageName; launch=${launch.take(500)}"
    }

    /**
     * Returns a bounded inventory of package identifiers only. No labels,
     * installer metadata, paths, or per-app private data cross this boundary.
     */
    override fun listInstalledPackages(includeSystemApps: Boolean): String {
        val output = if (includeSystemApps) {
            runFixed("pm", "list", "packages")
        } else {
            runFixed("pm", "list", "packages", "-3")
        }
        if (output.startsWith("unavailable:") || output == "timeout") {
            return JSONObject()
                .put("status", "unavailable")
                .put("reason", output.take(120))
                .put("packages", org.json.JSONArray())
                .toString()
        }
        val packages = parseInstalledPackageList(output, MAX_PACKAGE_COUNT)
        if (packages.isEmpty()) {
            return JSONObject()
                .put("status", "unverified")
                .put("reason", "package-manager-returned-no-valid-package-records")
                .put("packages", org.json.JSONArray())
                .toString()
        }
        val parsedCount = output.lineSequence()
            .count { it.trim().startsWith("package:") }
        return JSONObject()
            .put("status", "verified")
            .put("scope", if (includeSystemApps) "all-installed-packages" else "third-party-packages")
            .put("count", packages.size)
            .put("truncated", parsedCount > packages.size || output.length >= MAX_COMMAND_OUTPUT_CHARS)
            .put("packages", org.json.JSONArray(packages))
            .toString()
    }

    /**
     * Read-only AppOps audit for one explicitly requested package. Only the
     * fixed appops get verb is exposed; timing details and raw shell output are
     * discarded before crossing the Binder boundary.
     */
    override fun queryAppOps(packageName: String): String {
        val uid = Process.myUid()
        val sdk = Build.VERSION.SDK_INT
        if (!PACKAGE_NAME.matches(packageName)) {
            return JSONObject()
                .put("schema", 1)
                .put("status", "rejected")
                .put("backend", "appops_command")
                .put("evidence_scope", "package_appops_modes")
                .put("uid", uid)
                .put("sdk", sdk)
                .put("reason", "invalid-package-name")
                .put("package", packageName.take(128))
                .put("ops", org.json.JSONArray())
                .toString()
        }
        if (uid != 0 && uid != 2000) {
            return JSONObject()
                .put("schema", 1)
                .put("status", "rejected")
                .put("backend", "appops_command")
                .put("evidence_scope", "package_appops_modes")
                .put("uid", uid)
                .put("sdk", sdk)
                .put("reason", "untrusted-user-service-uid")
                .put("package", packageName)
                .put("ops", org.json.JSONArray())
                .toString()
        }
        val output = runFixed("appops", "get", packageName)
        if (output.startsWith("unavailable:") || output == "timeout" ||
            output.contains("Error:", ignoreCase = true) ||
            output.contains("Unknown package", ignoreCase = true) ||
            output.contains("unknown command", ignoreCase = true)
        ) {
            return JSONObject()
                .put("schema", 1)
                .put("status", "unavailable")
                .put("backend", "appops_command")
                .put("evidence_scope", "package_appops_modes")
                .put("uid", uid)
                .put("sdk", sdk)
                .put("reason", output.take(120))
                .put("package", packageName)
                .put("ops", org.json.JSONArray())
                .toString()
        }
        val parsed = parseAppOpsModes(output, MAX_APP_OP_COUNT + 1)
        val bounded = parsed.take(MAX_APP_OP_COUNT)
        val ops = org.json.JSONArray()
        bounded.forEach { item ->
            ops.put(JSONObject().put("operation", item.operation).put("mode", item.mode))
        }
        return JSONObject()
            .put("schema", 1)
            .put("status", "verified")
            .put("backend", "appops_command")
            .put("evidence_scope", "package_appops_modes")
            .put("uid", uid)
            .put("sdk", sdk)
            .put("package", packageName)
            .put("count", bounded.size)
            .put("truncated", parsed.size > MAX_APP_OP_COUNT || output.length >= MAX_COMMAND_OUTPUT_CHARS)
            .put("ops", ops)
            .toString()
    }

    /**
     * Read-only inventory of a fixed allowlist of Android system-service Binder
     * endpoints. This proves only Binder reachability, never permission to call
     * a particular transaction or mutate the associated subsystem.
     */
    override fun probeSystemServices(): String {
        val uid = Process.myUid()
        if (uid != 0 && uid != 2000) {
            return buildSystemServiceProbeJson(uid, android.os.Build.VERSION.SDK_INT, emptyMap())
        }
        val observations = SHIZUKU_SYSTEM_SERVICE_ALLOWLIST.associateWith { name ->
            runCatching {
                val binder = systemServiceBinder(name)
                when {
                    binder == null -> "missing"
                    binder.isBinderAlive && binder.pingBinder() -> "reachable"
                    else -> "unavailable"
                }
            }.getOrDefault("probe_error")
        }
        return buildSystemServiceProbeJson(uid, android.os.Build.VERSION.SDK_INT, observations)
    }

    /**
     * Query installed packages through the framework IPackageManager Binder.
     * This is read-only and returns bounded metadata only; the fixed pm command
     * remains a separate compatibility fallback for older or restricted builds.
     */
    override fun queryInstalledPackageMetadata(includeSystemApps: Boolean): String {
        val uid = Process.myUid()
        val sdk = Build.VERSION.SDK_INT
        if (uid != 0 && uid != 2000) {
            return packageMetadataFailureJson("rejected", uid, sdk, "untrusted-user-service-uid")
        }
        return try {
            val binder = systemServiceBinder("package")
                ?: return packageMetadataFailureJson("unavailable", uid, sdk, "package-service-missing")
            val packageManager = IPackageManager.Stub.asInterface(binder)
                ?: return packageMetadataFailureJson("unavailable", uid, sdk, "package-manager-interface-unavailable")
            val interfaceClass = Class.forName("android.content.pm.IPackageManager")
            val method = interfaceClass.methods.firstOrNull { candidate ->
                val types = candidate.parameterTypes
                candidate.name == "getInstalledPackages" &&
                    types.size == 2 &&
                    (types[0] == Integer.TYPE || types[0] == java.lang.Long.TYPE) &&
                    types[1] == Integer.TYPE
            } ?: return packageMetadataFailureJson("unsupported", uid, sdk, "getInstalledPackages-signature-not-found")
            // Ask PackageManager for compact structural/permission counts now.
            // Full permission names and component declarations are fetched per
            // package in the later detail-inspection operation, avoiding a
            // potentially multi-megabyte Binder response for the whole device.
            val requestedFlags = PackageManager.GET_ACTIVITIES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_SERVICES or
                PackageManager.GET_PROVIDERS or
                PackageManager.GET_PERMISSIONS
            val flags: Any = if (method.parameterTypes[0] == java.lang.Long.TYPE) {
                requestedFlags.toLong()
            } else requestedFlags
            val userId = currentUserId()
            val slice = method.invoke(packageManager, flags, userId)
                ?: return packageMetadataFailureJson("unverified", uid, sdk, "package-manager-returned-null")
            val rawPackages = if (slice is List<*>) {
                slice
            } else {
                slice.javaClass.getMethod("getList").invoke(slice) as? List<*>
                    ?: return packageMetadataFailureJson("unverified", uid, sdk, "package-list-slice-unreadable")
            }
            val records = rawPackages.asSequence().mapNotNull { item ->
                val info = item as? PackageInfo ?: return@mapNotNull null
                val appInfo = info.applicationInfo ?: return@mapNotNull null
                val packageName = info.packageName ?: return@mapNotNull null
                if (!PACKAGE_NAME.matches(packageName)) return@mapNotNull null
                val updatedSystemApp = appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
                val systemApp = appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 || updatedSystemApp
                if (!includeSystemApps && systemApp) return@mapNotNull null
                val requestedPermissionFlags = info.requestedPermissionsFlags
                    ?.map { permissionFlag -> permissionFlag.toInt() }
                    .orEmpty()
                val grantedPermissionMask = PackageInfo.REQUESTED_PERMISSION_GRANTED.toInt()
                InstalledPackageMetadata(
                    packageName = packageName,
                    versionCode = PackageInfoCompat.getLongVersionCode(info),
                    versionName = info.versionName.orEmpty(),
                    systemApp = systemApp,
                    enabled = appInfo.enabled,
                    updatedSystemApp = updatedSystemApp,
                    uid = appInfo.uid,
                    targetSdkVersion = appInfo.targetSdkVersion,
                    firstInstallTime = info.firstInstallTime,
                    lastUpdateTime = info.lastUpdateTime,
                    requestedPermissionCount = info.requestedPermissions?.size ?: 0,
                    grantedPermissionCount = requestedPermissionFlags.count { permissionFlag ->
                        (permissionFlag and grantedPermissionMask) != 0
                    },
                    activityCount = info.activities?.size ?: 0,
                    serviceCount = info.services?.size ?: 0,
                    receiverCount = info.receivers?.size ?: 0,
                    providerCount = info.providers?.size ?: 0
                )
            }.take(MAX_PACKAGE_COUNT + 1).toList()
            buildInstalledPackageMetadataJson(
                uid = uid,
                sdk = sdk,
                includeSystemApps = includeSystemApps,
                packages = records,
                truncated = records.size > MAX_PACKAGE_COUNT
            )
        } catch (failure: java.lang.reflect.InvocationTargetException) {
            val cause = failure.targetException ?: failure
            val status = if (cause is SecurityException) "permission_denied" else "failed"
            packageMetadataFailureJson(status, uid, sdk, cause.javaClass.simpleName)
        } catch (failure: SecurityException) {
            packageMetadataFailureJson("permission_denied", uid, sdk, failure.javaClass.simpleName)
        } catch (failure: NoSuchMethodException) {
            packageMetadataFailureJson("unsupported", uid, sdk, failure.javaClass.simpleName)
        } catch (failure: ClassNotFoundException) {
            packageMetadataFailureJson("unsupported", uid, sdk, failure.javaClass.simpleName)
        } catch (failure: Exception) {
            packageMetadataFailureJson("failed", uid, sdk, failure.javaClass.simpleName)
        } catch (failure: LinkageError) {
            packageMetadataFailureJson("unsupported", uid, sdk, failure.javaClass.simpleName)
        }
    }

    private fun systemServiceBinder(name: String): android.os.IBinder? {
        val method = Class.forName("android.os.ServiceManager")
            .getDeclaredMethod("getService", String::class.java)
            .apply { isAccessible = true }
        return method.invoke(null, name) as? android.os.IBinder
    }

    private fun currentUserId(): Int {
        val method = Class.forName("android.os.UserHandle")
            .getDeclaredMethod("myUserId")
            .apply { isAccessible = true }
        return method.invoke(null) as? Int
            ?: throw IllegalStateException("current-user-id-unavailable")
    }

    override fun isPackageForeground(packageName: String): Boolean {
        if (!PACKAGE_NAME.matches(packageName)) return false
        val activities = runFixed("dumpsys", "activity", "activities")
        if (activities.startsWith("unavailable:") || activities == "timeout") return false
        return activities.lineSequence().any { line ->
            line.contains(packageName) &&
                (line.contains("mResumedActivity", ignoreCase = true) ||
                 line.contains("topResumedActivity", ignoreCase = true))
        }
    }

    /**
     * Shizuku-backed Doze exemption for Friday only. The package name and
     * command shape are fixed in code; the Binder caller supplies only a
     * boolean. Read-back verification is required before reporting success.
     */
    override fun setDozeWhitelist(enabled: Boolean): String {
        val packageName = "ai.friday.assistant"
        val sign = if (enabled) "+" else "-"
        val commandResult = runFixed("cmd", "deviceidle", "whitelist", "$sign$packageName")
        if (commandResult.startsWith("unavailable:") || commandResult == "timeout") {
            return "status=unsupported; command=$commandResult"
        }
        val listing = runFixed("cmd", "deviceidle", "whitelist")
        if (listing.startsWith("unavailable:") || listing == "timeout") {
            return "status=unverified; command=$commandResult; readback=$listing"
        }
        val present = outputContainsExactToken(listing, packageName)
        val verified = present == enabled
        return "status=${if (verified) "verified" else "not-verified"}; enabled=$present; command=$commandResult"
    }

    /**
     * Create a shell-owned, public, own-content-only virtual display. It never mirrors
     * display 0. The caller supplies its ImageReader surface so frames return to Friday.
     */
    private fun expectedFridayUid(): Int = runCatching {
        shizukuContext?.packageManager?.getApplicationInfo(BuildConfig.APPLICATION_ID, 0)?.uid ?: -1
    }.getOrDefault(-1)

    private fun isFridayAppCaller(): Boolean {
        val expectedUid = expectedFridayUid()
        return expectedUid > 0 && Binder.getCallingUid() == expectedUid
    }

    override fun initFridayVirtualScreen(ownerToken: IBinder): String {
        if (Process.myUid() != 0 && Process.myUid() != 2000) {
            return "status=rejected; reason=untrusted_helper_uid"
        }
        val callerUid = Binder.getCallingUid()
        val expectedUid = expectedFridayUid()
        if (expectedUid <= 0 || callerUid != expectedUid) {
            return "status=rejected; reason=caller_not_friday"
        }
        synchronized(virtualScreenLock) {
            if (virtualScreenOwnerUid == callerUid && virtualScreenOwnerToken === ownerToken) {
                return "status=verified; owner_uid=" + callerUid
            }
            if (virtualScreenOwnerUid != -1 && virtualScreenOwnerUid != callerUid) {
                return "status=rejected; reason=virtual_screen_already_owned"
            }
            val previousOwnerToken = virtualScreenOwnerToken
            if (virtualScreenOwnerUid != -1 && previousOwnerToken !== ownerToken &&
                previousOwnerToken?.isBinderAlive == true) {
                return "status=rejected; reason=helper_owner_already_attached"
            }
            val previousOwnerUid = virtualScreenOwnerUid
            virtualScreenOwnerUid = callerUid
            virtualScreenOwnerToken = ownerToken
            try {
                ownerToken.linkToDeath({
                    synchronized(virtualScreenLock) {
                        // A dead token from a previous app process must not
                        // tear down a replacement owner that has already bound.
                        if (virtualScreenOwnerToken === ownerToken) {
                            runCatching { releaseAllVirtualDisplays() }
                            Process.killProcess(Process.myPid())
                        }
                    }
                }, 0)
            } catch (failure: Throwable) {
                virtualScreenOwnerUid = previousOwnerUid
                virtualScreenOwnerToken = previousOwnerToken
                return "status=failed; reason=owner_token_link_failed"
            }
        }
        return "status=verified; owner_uid=" + callerUid
    }

    private fun virtualScreenOwnerError(): String? {
        if (Process.myUid() != 0 && Process.myUid() != 2000) {
            return "status=rejected; reason=untrusted_helper_uid"
        }
        val ownerUid = virtualScreenOwnerUid
        if (ownerUid <= 0) return "status=rejected; reason=owner_not_initialized"
        if (Binder.getCallingUid() != ownerUid) return "status=rejected; reason=caller_not_owner"
        return null
    }

    private fun <T> onHelperMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val completed = CountDownLatch(1)
        var outcome: Result<T>? = null
        helperMainHandler.post {
            outcome = runCatching(block)
            completed.countDown()
        }
        if (!completed.await(15, TimeUnit.SECONDS)) {
            throw IllegalStateException("helper_main_thread_timeout")
        }
        return outcome?.getOrThrow() ?: throw IllegalStateException("helper_main_thread_no_result")
    }

    private fun releaseAllVirtualDisplays() {
        onHelperMain {
            virtualDisplays.entries.toList().forEach { entry ->
                virtualDisplays.remove(entry.key)
                runCatching { virtualDisplaySystem.releaseDisplayWakeLock(entry.key) }
                runCatching { entry.value.release() }
                runCatching { virtualDisplaySurfaces.remove(entry.key)?.release() }
                virtualDisplayFlags.remove(entry.key)
            }
            virtualDisplaySystem.releaseAllDisplayWakeLocks()
        }
        virtualScreenOwnerUid = -1
        virtualScreenOwnerToken = null
    }

    private fun failureToken(failure: Throwable): String =
        (failure.message ?: failure.javaClass.simpleName)
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(100)

    override fun createFridayVirtualDisplay(width: Int, height: Int, densityDpi: Int, surface: Surface): String {
        virtualScreenOwnerError()?.let { return it }
        if (width !in 320..1080 || height !in 640..2400 || densityDpi !in 120..640 || !surface.isValid) {
            return "status=rejected; reason=display_arguments_out_of_range"
        }
        if (virtualDisplays.isNotEmpty()) {
            val existing = virtualDisplays.entries.first()
            if (virtualDisplaySurfaces[existing.key] === surface) {
                val displayAwake = virtualDisplaySystem.acquireDisplayWakeLock(existing.key)
                return "status=already_running; display_id=" + existing.key +
                    "; display_awake=" + displayAwake +
                    "; wake_lock_scope=virtual_display_only"
            }
            onHelperMain {
                virtualDisplaySystem.releaseDisplayWakeLock(existing.key)
                virtualDisplays.remove(existing.key)?.release()
                virtualDisplaySurfaces.remove(existing.key)?.release()
                virtualDisplayFlags.remove(existing.key)
            }
        }
        return runCatching {
            val created = onHelperMain {
                virtualDisplaySystem.createDisplay(width, height, densityDpi, surface)
            }
            val displayAwake = virtualDisplaySystem.acquireDisplayWakeLock(created.id)
            virtualDisplays[created.id] = created.display
            virtualDisplaySurfaces[created.id] = surface
            virtualDisplayFlags[created.id] = created.flags
            "status=verified; display_id=" + created.id +
                "; width=" + width +
                "; height=" + height +
                "; density_dpi=" + densityDpi +
                "; flags=" + created.flags +
                "; trusted=" + created.trusted +
                "; ime_hidden=" + created.imeHidden +
                "; display_awake=" + displayAwake +
                "; wake_lock_scope=virtual_display_only" +
                "; own_content_only=true; mirrors_default_display=false"
        }.getOrElse { failure ->
            runCatching { surface.release() }
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun releaseFridayVirtualDisplay(displayId: Int): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0) return "status=rejected; reason=unknown_display"
        val display = virtualDisplays[displayId] ?: return "status=rejected; reason=unknown_display"
        return runCatching {
            onHelperMain {
                virtualDisplays.remove(displayId)
                virtualDisplaySystem.releaseDisplayWakeLock(displayId)
                display.release()
                virtualDisplaySurfaces.remove(displayId)?.release()
                virtualDisplayFlags.remove(displayId)
            }
            "status=verified; display_id=" + displayId + "; released=true"
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun launchFridayOnVirtualDisplay(displayId: Int): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0 || !virtualDisplays.containsKey(displayId)) {
            return "status=rejected; reason=unknown_display"
        }
        return runCatching {
            onHelperMain { virtualDisplaySystem.launchFriday(displayId) }
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun tapFridayVirtualDisplay(displayId: Int, x: Int, y: Int): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0 || !virtualDisplays.containsKey(displayId)) {
            return "status=rejected; reason=unknown_display"
        }
        if (x !in 0 until 540 || y !in 0 until 1200) {
            return "status=rejected; reason=coordinates_out_of_range"
        }
        return runCatching {
            if (virtualDisplaySystem.tap(displayId, x, y)) {
                "status=dispatched; display_id=" + displayId + "; x=" + x + "; y=" + y
            } else {
                "status=failed; reason=input_injection_rejected"
            }
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun swipeFridayVirtualDisplay(
        displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
    ): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0 || !virtualDisplays.containsKey(displayId)) {
            return "status=rejected; reason=unknown_display"
        }
        if (listOf(x1, x2).any { it !in 0 until 540 } ||
            listOf(y1, y2).any { it !in 0 until 1200 } ||
            durationMs !in 100..2_000) {
            return "status=rejected; reason=swipe_arguments_out_of_range"
        }
        return runCatching {
            if (virtualDisplaySystem.swipe(displayId, x1, y1, x2, y2, durationMs)) {
                "status=dispatched; display_id=" + displayId + "; duration_ms=" + durationMs
            } else {
                "status=failed; reason=input_injection_rejected"
            }
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun keyFridayVirtualDisplay(displayId: Int, keyCode: Int): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0 || !virtualDisplays.containsKey(displayId)) {
            return "status=rejected; reason=unknown_display"
        }
        if (keyCode !in setOf(4, 19, 20, 21, 22, 61, 62, 66, 67, 82)) {
            return "status=rejected; reason=key_code_not_allowlisted"
        }
        return runCatching {
            if (virtualDisplaySystem.key(displayId, keyCode)) {
                "status=dispatched; display_id=" + displayId + "; key_code=" + keyCode
            } else {
                "status=failed; reason=input_injection_rejected"
            }
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun typeFridayVirtualDisplay(displayId: Int, text: String): String {
        virtualScreenOwnerError()?.let { return it }
        if (displayId <= 0 || !virtualDisplays.containsKey(displayId)) {
            return "status=rejected; reason=unknown_display"
        }
        if (text.length !in 1..200 || text.any { it.code !in 0x20..0x7e }) {
            return "status=rejected; reason=text_out_of_range_or_unsupported"
        }
        return runCatching {
            if (virtualDisplaySystem.typeText(displayId, text)) {
                "status=dispatched; display_id=" + displayId + "; character_count=" + text.length
            } else {
                "status=failed; reason=key_injection_rejected"
            }
        }.getOrElse { failure ->
            "status=failed; reason=" + failureToken(failure)
        }
    }

    override fun enableFridayAccessibilityService(allowExistingServices: Boolean): String {
        val uid = Process.myUid()
        if (uid != 0 && uid != 2000) return "status=rejected; reason=untrusted_shizuku_uid"
        if (!isFridayAppCaller()) return "status=rejected; reason=caller_not_friday"
        val component = BuildConfig.APPLICATION_ID +
            "/ai.friday.assistant.voice.FridayAccessibilityService"
        val currentMaster = runFixed("settings", "get", "secure", "accessibility_enabled").trim()
        if (currentMaster !in setOf("0", "1")) {
            return "status=unsupported; reason=accessibility_master_switch_read_failed"
        }
        val current = runFixed("settings", "get", "secure", "enabled_accessibility_services")
        if (current.startsWith("unavailable:") || current == "timeout") {
            return "status=unsupported; reason=accessibility_services_read_failed"
        }
        val otherServiceCount = countOtherEnabledAccessibilityServices(current, component)
        if (shouldRequireExistingAccessibilityConsent(currentMaster, otherServiceCount, allowExistingServices)) {
            return "status=confirmation_required; reason=would_reactivate_other_accessibility_services; existing_service_count=$otherServiceCount"
        }
        val merged = runCatching { mergeEnabledAccessibilityServices(current, component) }
            .getOrElse { return "status=rejected; reason=component_invalid" }

        // If Friday is already listed and the master switch is on but the
        // AccessibilityService process is not bound, writing the identical
        // secure-setting value is not a reliable rebind signal. Toggle only
        // Friday's own component out and back in; every other service remains
        // in the list throughout, and the final state is read back below.
        if (currentMaster == "1" && accessibilityServiceListContains(current, component)) {
            val withoutFriday = removeEnabledAccessibilityService(current, component)
            val disableResult = runFixed(
                "settings", "put", "secure", "enabled_accessibility_services", withoutFriday
            )
            if (disableResult.startsWith("unavailable:") || disableResult == "timeout") {
                runFixed("settings", "put", "secure", "enabled_accessibility_services", merged)
                return "status=failed; reason=friday_accessibility_refresh_disable_failed"
            }
            val disabledReadback = runFixed(
                "settings", "get", "secure", "enabled_accessibility_services"
            )
            if (disabledReadback.startsWith("unavailable:") || disabledReadback == "timeout" ||
                accessibilityServiceListContains(disabledReadback, component)) {
                runFixed("settings", "put", "secure", "enabled_accessibility_services", merged)
                return "status=failed; reason=friday_accessibility_refresh_disable_unverified"
            }
        }

        val writeServices = runFixed("settings", "put", "secure", "enabled_accessibility_services", merged)
        if (writeServices.startsWith("unavailable:") || writeServices == "timeout") {
            // Best-effort restore the intended Friday component if the refresh
            // write failed after the temporary removal.
            runFixed("settings", "put", "secure", "enabled_accessibility_services", merged)
            return "status=failed; reason=accessibility_services_write_failed"
        }
        if (currentMaster == "0") {
            val writeEnabled = runFixed("settings", "put", "secure", "accessibility_enabled", "1")
            if (writeEnabled.startsWith("unavailable:") || writeEnabled == "timeout") {
                return "status=failed; reason=accessibility_master_switch_write_failed"
            }
        }
        val verifiedServices = runFixed("settings", "get", "secure", "enabled_accessibility_services")
        val verifiedMaster = runFixed("settings", "get", "secure", "accessibility_enabled").trim()
        val serviceEnabled = accessibilityServiceListContains(verifiedServices, component)
        val masterEnabled = verifiedMaster == "1"
        val otherServicesReactivated = currentMaster == "0" && otherServiceCount > 0
        return "status=${if (serviceEnabled && masterEnabled) "verified" else "not-verified"}; friday_service_enabled=$serviceEnabled; accessibility_master_enabled=$masterEnabled; existing_services_preserved=true; other_services_reactivated=$otherServicesReactivated"
    }

    /** Read-only state probe used to preserve the owner's existing Doze choice during acceptance. */
    override fun isDozeWhitelisted(): String {
        val listing = runFixed("cmd", "deviceidle", "whitelist")
        if (listing.startsWith("unavailable:") || listing == "timeout") {
            return "status=unsupported; readback=$listing"
        }
        val present = outputContainsExactToken(listing, "ai.friday.assistant")
        return "status=verified; enabled=$present"
    }

    private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    private fun readFile(path: String, maxChars: Int): String =
        runCatching { File(path).takeIf { it.isFile && it.canRead() }?.readText()?.take(maxChars) }
            .getOrNull().orEmpty()

    /** Read only named kernel counters so important values cannot be truncated. */
    private fun readSelectedFileLines(path: String, keys: Set<String>): String =
        runCatching {
            File(path).takeIf { it.isFile && it.canRead() }?.useLines { lines ->
                lines.filter { line -> keys.any { key -> line.startsWith("$key ") } }
                    .joinToString("\n")
            }.orEmpty()
        }.getOrDefault("")

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.uppercase()
    }

    /**
     * Runs only fixed executable/argument tuples authored in this class.
     * Drain output concurrently: waiting for process exit before reading a pipe
     * can deadlock when commands such as dumpsys produce more than pipe capacity.
     * Retain a strict output bound while continuing to drain excess bytes.
     */
    private fun runFixed(vararg command: String, timeoutMs: Long = 3_000, readerJoinMs: Long = 500): String {
        var process: java.lang.Process? = null
        var reader: Thread? = null
        var restoreInterrupt = false
        try {
            val started = ProcessBuilder(*command).redirectErrorStream(true).start()
            process = started
            val output = ByteArrayOutputStream(MAX_COMMAND_OUTPUT_CHARS)
            val processOutput = started.inputStream
            var readerFailure: IOException? = null
            val readerThread = Thread({
                // Closing a process pipe from another thread may surface as
                // InterruptedIOException. Capture it here; never let it escape
                // the reader and crash the privileged UserService process.
                readerFailure = drainBoundedProcessOutput(
                    processOutput,
                    output,
                    MAX_COMMAND_OUTPUT_CHARS
                )
            }, "FridayShellOutputReader").apply {
                isDaemon = true
            }
            reader = readerThread
            readerThread.start()

            val finished = started.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                started.destroyForcibly()
                started.waitFor(500, TimeUnit.MILLISECONDS)
                return "timeout"
            }

            readerThread.join(readerJoinMs)
            if (readerThread.isAlive) {
                // A child may have inherited stdout even after the direct process
                // exited. Close the pipe, then interrupt and join before returning.
                runCatching { processOutput.close() }
                readerThread.join(readerJoinMs)
            }
            if (readerThread.isAlive) {
                readerThread.interrupt()
                runCatching { processOutput.close() }
                readerThread.join(readerJoinMs)
            }

            return when {
                readerThread.isAlive -> "unavailable: output-reader-did-not-terminate"
                readerFailure != null ->
                    "unavailable: output-reader-" + readerFailure!!.javaClass.simpleName
                else -> String(output.toByteArray(), StandardCharsets.UTF_8)
                    .take(MAX_COMMAND_OUTPUT_CHARS)
            }
        } catch (_: InterruptedException) {
            restoreInterrupt = true
            return "unavailable: interrupted"
        } catch (failure: Exception) {
            return "unavailable: ${failure.javaClass.simpleName}"
        } finally {
            // No exceptional or cancelled path may leave a shell child running.
            process?.let { child ->
                if (child.isAlive) {
                    child.destroyForcibly()
                    runCatching { child.waitFor(500, TimeUnit.MILLISECONDS) }
                }
                runCatching { child.inputStream.close() }
            }
            reader?.let { outputReader ->
                if (outputReader.isAlive) {
                    outputReader.interrupt()
                    runCatching { outputReader.join(readerJoinMs) }
                }
            }
            if (restoreInterrupt) Thread.currentThread().interrupt()
        }
    }

    override fun beginApkInstall(expectedSize: Long, expectedSha256: String): String {
        if (Process.myUid() != 0 && Process.myUid() != 2000) {
            return "status=rejected; reason=untrusted-user-service-uid"
        }
        if (expectedSize !in 1L..MAX_APK_BYTES || !SHA256.matches(expectedSha256)) {
            return "status=rejected; reason=invalid-size-or-digest"
        }
        synchronized(apkTransfers) {
            if (apkTransfers.size >= MAX_ACTIVE_TRANSFERS) {
                return "status=rejected; reason=install-transfer-already-active"
            }
            var partialFile: File? = null
            return runCatching {
                val directory = File("/data/local/tmp")
                if (!directory.isDirectory && !directory.mkdirs()) error("temporary-directory-unavailable")
                val id = UUID.randomUUID().toString().replace("-", "")
                val file = File(directory, "friday-update-$id.apk")
                partialFile = file
                val output = RandomAccessFile(file, "rw")
                apkTransfers[id] = ApkTransfer(
                    file, output, expectedSize, expectedSha256.uppercase()
                )
                "status=ready; transfer_id=$id; max_chunk_bytes=$MAX_CHUNK_BYTES"
            }.getOrElse {
                partialFile?.delete()
                "status=error; reason=${it.javaClass.simpleName}"
            }
        }
    }

    override fun writeApkInstallChunk(transferId: String, offset: Long, chunk: ByteArray): String {
        if (!TRANSFER_ID.matches(transferId) || chunk.isEmpty() || chunk.size > MAX_CHUNK_BYTES) {
            return "status=rejected; reason=invalid-transfer-or-chunk"
        }
        val transfer = apkTransfers[transferId] ?: return "status=rejected; reason=unknown-transfer"
        return synchronized(transfer) {
            if (offset != transfer.written || transfer.written + chunk.size > transfer.expectedSize) {
                return@synchronized "status=rejected; reason=nonsequential-or-oversized-chunk"
            }
            runCatching {
                transfer.output.seek(offset)
                transfer.output.write(chunk)
                transfer.written += chunk.size
                "status=accepted; bytes_written=${transfer.written}"
            }.getOrElse { "status=error; reason=${it.javaClass.simpleName}" }
        }
    }

    override fun commitApkInstall(transferId: String): String {
        if (!TRANSFER_ID.matches(transferId)) return "status=rejected; reason=invalid-transfer-id"
        val transfer = apkTransfers.remove(transferId) ?: return "status=rejected; reason=unknown-transfer"
        val outputFile = File("/data/local/tmp/friday-update-$transferId.out")
        return try {
            synchronized(transfer) {
                transfer.output.close()
                if (transfer.written != transfer.expectedSize || transfer.file.length() != transfer.expectedSize) {
                    return "status=rejected; reason=incomplete-transfer"
                }
            }
            val digest = sha256(transfer.file)
            if (digest != transfer.expectedSha256) return "status=rejected; reason=transferred-apk-digest-mismatch"

            val process = ProcessBuilder("pm", "install", "-r", transfer.file.absolutePath)
                .redirectErrorStream(true)
                .redirectOutput(outputFile)
                .start()
            if (!process.waitFor(INSTALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                runCatching { process.waitFor(5, TimeUnit.SECONDS) }
                val partialOutput = runCatching {
                    outputFile.takeIf { it.isFile }?.readText()?.take(1_500)?.trim().orEmpty()
                }.getOrDefault("")
                return "status=failed; reason=package-manager-timeout; waited_seconds=$INSTALL_TIMEOUT_SECONDS; partial_output=" +
                    partialOutput.ifBlank { "none" }
            }
            val output = runCatching { outputFile.readText().take(2_000).trim() }.getOrDefault("")
            val exitCode = process.exitValue()
            if (exitCode == 0 && output.lineSequence().any { it.trim() == "Success" }) {
                "status=installed; package=ai.friday.assistant; uid=${Process.myUid()}; output=${output.take(500)}"
            } else {
                "status=failed; exit_code=$exitCode; output=${output.take(500)}"
            }
        } catch (error: Exception) {
            "status=error; reason=${error.javaClass.simpleName}"
        } finally {
            runCatching { transfer.output.close() }
            transfer.file.delete()
            outputFile.delete()
        }
    }

    override fun cancelApkInstall(transferId: String): String {
        if (!TRANSFER_ID.matches(transferId)) return "status=rejected; reason=invalid-transfer-id"
        val transfer = apkTransfers.remove(transferId) ?: return "status=already-closed"
        runCatching { transfer.output.close() }
        return "status=cancelled; deleted=${transfer.file.delete()}"
    }

    override fun destroy() {
        runCatching { releaseAllVirtualDisplays() }
        apkTransfers.keys.toList().forEach(::cancelApkInstall)
        Process.killProcess(Process.myPid())
    }

    private companion object {
        const val MAX_APK_BYTES = 200L * 1024L * 1024L
        const val MAX_ACTIVE_TRANSFERS = 1
        const val MAX_PACKAGE_COUNT = 1_000
        const val MAX_APP_OP_COUNT = 256
        const val MAX_COMMAND_OUTPUT_CHARS = 12_000
        const val MAX_CHUNK_BYTES = 128 * 1024
        // Large Friday APKs can require substantial package scanning and dex optimization.
        // Keep this bounded, but do not kill a legitimate install after only three minutes.
        const val INSTALL_TIMEOUT_SECONDS = 600L
        val SHA256 = Regex("[0-9a-fA-F]{64}")
        val TRANSFER_ID = Regex("[0-9a-f]{32}")
    }
}
