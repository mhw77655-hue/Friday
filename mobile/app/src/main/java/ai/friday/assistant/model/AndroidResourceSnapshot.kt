package ai.friday.assistant.model

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import ai.friday.assistant.diagnostics.ProcessExitDiagnostics
import java.io.File

/**
 * Real Android-backed [ResourceSnapshot] — production implementation.
 *
 * Reads live device values:
 *  - RAM: [ActivityManager.getMemoryInfo] available bytes
 *  - CPU load: cached, time-separated /proc/stat deltas; unavailable is never reported as 100%
 *  - Thermal: [PowerManager.getCurrentThermalStatus] mapped to 0/1/2
 *  - Battery level + charging: sticky [Intent.ACTION_BATTERY_CHANGED] broadcast
 *
 * Only constructible on-device; the unit-test JVM cannot build it (no Android
 * runtime). It is proven by the separate on-device instrumented fixture
 * (AndroidResourceSnapshotInstrumentedFixture), NOT by the deterministic unit
 * tests, which use an injectable fake snapshot.
 */
class AndroidResourceSnapshot(private val context: Context) : ResourceSnapshot {

    private fun memoryInfo(): ActivityManager.MemoryInfo {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
    }

    // One coherent ActivityManager sample is shared briefly across all memory fields.
    // This avoids mixing avail/total/threshold/lowMemory from different IPC snapshots.
    @Volatile private var cachedMemoryInfo: ActivityManager.MemoryInfo? = null
    @Volatile private var cachedMemoryCapturedAtMs: Long = 0L

    @Synchronized
    private fun currentMemoryInfo(): ActivityManager.MemoryInfo {
        val now = SystemClock.elapsedRealtime()
        val cached = cachedMemoryInfo
        if (cached != null && now - cachedMemoryCapturedAtMs < MEMORY_SAMPLE_CACHE_MS) return cached
        return memoryInfo().also {
            cachedMemoryInfo = it
            cachedMemoryCapturedAtMs = now
        }
    }

    override val availableMemoryMb: Long get() = currentMemoryInfo().availMem / BYTES_PER_MB
    override val totalMemoryMb: Long get() = currentMemoryInfo().totalMem / BYTES_PER_MB
    override val memoryThresholdMb: Long get() = currentMemoryInfo().threshold / BYTES_PER_MB
    override val isLowMemory: Boolean get() = currentMemoryInfo().lowMemory

    override val recentOomKills: Long
        get() = ProcessExitDiagnostics.recentLowMemoryKillCount(
            context,
            OOM_RECOVERY_WINDOW_MS
        )

    override val recentResourceExitCount: Long
        get() = ProcessExitDiagnostics.recentResourceExitCount(
            context,
            RESOURCE_ADAPTATION_WINDOW_MS
        )

    @Volatile private var lastCpuLoadStatus: String = "not_sampled"

    override val cpuLoadPercent: Double
        get() = readCpuLoad()

    override val cpuLoadStatus: String
        get() {
            // Status and value form one measurement contract. A status read
            // must advance the sampler too, including ResourceGovernor's
            // status-first short-circuit path.
            readCpuLoad()
            return lastCpuLoadStatus
        }

    @Volatile private var lastThermalStatus: String = "not_sampled"

    override val thermalLevel: Int
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                lastThermalStatus = "unsupported_api_conservative_fallback"
                return 1
            }
            return try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                val status = pm.currentThermalStatus
                if (status !in 0..6) {
                    lastThermalStatus = "invalid_api_value_conservative_fallback"
                    2
                } else {
                    lastThermalStatus = "available"
                    mapAndroidThermalStatus(status)
                }
            } catch (_: Exception) {
                lastThermalStatus = "api_error_conservative_fallback"
                2
            }
        }

    override val thermalStatus: String
        get() = lastThermalStatus

    override val batteryPercent: Int
        get() {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            return if (level >= 0 && scale > 0) (level * 100) / scale else -1
        }

    override val isCharging: Boolean
        get() {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            return status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        }

    // CPU counters are cumulative. Sample no more than once per second so
    // adjacent property reads cannot manufacture a zero-delta -> 100% reading.
    // Unknown/invalid measurements retain the last value but carry an explicit
    // non-available status; consumers must not treat that value as a measurement.
    @Volatile private var previousCpuSample: ProcStat? = null
    @Volatile private var cachedCpuLoadPercent: Double = 0.0
    @Volatile private var lastCpuSampleAtMs: Long = 0L

    @Synchronized
    private fun readCpuLoad(): Double {
        val now = SystemClock.elapsedRealtime()
        if (lastCpuSampleAtMs != 0L && now - lastCpuSampleAtMs < CPU_SAMPLE_INTERVAL_MS) {
            return cachedCpuLoadPercent
        }
        if (lastCpuSampleAtMs != 0L && now - lastCpuSampleAtMs > MAX_CPU_SAMPLE_GAP_MS) {
            // Do not average across a long unreadable/suspended interval.
            previousCpuSample = null
        }
        val current = readProcStat()
        lastCpuSampleAtMs = now
        if (current == null) {
            // Some Android builds deny the app UID direct /proc/stat access even
            // while Friday's already-authorized Shizuku UserService can read the
            // same aggregate counters. Reuse only a fresh, completed Shizuku CPU
            // measurement; never substitute an estimate or a stale sample.
            val kernelCpu = ShizukuMemoryTelemetry.current()
                ?.takeIf { it.cpuLoadStatus == "available" }
                ?.cpuLoadPercent
            if (kernelCpu != null && kernelCpu.isFinite()) {
                previousCpuSample = null
                cachedCpuLoadPercent = kernelCpu.coerceIn(0.0, 100.0)
                lastCpuLoadStatus = "available"
                return cachedCpuLoadPercent
            }
            lastCpuLoadStatus = "proc_stat_unreadable_or_malformed"
            return cachedCpuLoadPercent
        }
        val previous = previousCpuSample
        previousCpuSample = current
        if (previous == null) {
            lastCpuLoadStatus = "awaiting_second_sample"
            return cachedCpuLoadPercent
        }
        val idleDelta = current.idle - previous.idle
        val totalDelta = current.total - previous.total
        if (totalDelta <= 0L || idleDelta < 0L || idleDelta > totalDelta) {
            lastCpuLoadStatus = "invalid_counter_delta"
            return cachedCpuLoadPercent
        }
        cachedCpuLoadPercent = (((totalDelta - idleDelta) * 100.0) / totalDelta)
            .coerceIn(0.0, 100.0)
        lastCpuLoadStatus = "available"
        return cachedCpuLoadPercent
    }

    private data class ProcStat(val idle: Long, val total: Long)

    companion object {
        private const val OOM_RECOVERY_WINDOW_MS = 15L * 60L * 1000L
        private const val RESOURCE_ADAPTATION_WINDOW_MS = 24L * 60L * 60L * 1000L
        private const val BYTES_PER_MB = 1024L * 1024L
        private const val MEMORY_SAMPLE_CACHE_MS = 1_000L
        private const val CPU_SAMPLE_INTERVAL_MS = 1_000L
        private const val MAX_CPU_SAMPLE_GAP_MS = 30_000L
    }

    private fun readProcStat(): ProcStat? = try {
        val firstLine = File("/proc/stat").useLines { lines -> lines.firstOrNull() }
            ?: return null
        val tokens = firstLine.trim().split(Regex("\\s+"))
        if (tokens.firstOrNull() != "cpu" || tokens.size < 5) return null
        val ticks = tokens.drop(1).map { token -> token.toLongOrNull() ?: return null }
        // user, nice, system and idle are mandatory; iowait is optional.
        if (ticks.size < 4) return null
        val idle = Math.addExact(ticks[3], ticks.getOrElse(4) { 0L })
        // Linux guest/guest_nice counters are already included in user/nice;
        // summing them again would double-count CPU time.
        val total = ticks.take(8).fold(0L) { sum, value -> Math.addExact(sum, value) }
        if (total <= 0L || idle > total) return null
        ProcStat(idle = idle, total = total)
    } catch (_: Exception) {
        null
    }
}

/**
 * Android thermal status: NONE=0, LIGHT=1, MODERATE=2, SEVERE=3,
 * CRITICAL=4, EMERGENCY=5, SHUTDOWN=6. Friday uses three buckets.
 */
internal fun mapAndroidThermalStatus(status: Int): Int = when (status) {
    0 -> 0
    1, 2 -> 1
    in 3..6 -> 2
    else -> 2 // Unknown values fail closed.
}
