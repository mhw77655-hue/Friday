package ai.friday.assistant.model

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import ai.friday.assistant.diagnostics.ProcessExitDiagnostics
import java.io.File

/**
 * Real Android-backed [ResourceSnapshot] — production implementation.
 *
 * Reads live device values:
 *  - RAM: [ActivityManager.getMemoryInfo] available bytes
 *  - CPU load: two /proc/stat samples 200ms apart (busy-delta / total-delta)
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

    override val availableMemoryMb: Long get() = memoryInfo().availMem / (1024 * 1024)
    override val totalMemoryMb: Long get() = memoryInfo().totalMem / (1024 * 1024)
    override val memoryThresholdMb: Long get() = memoryInfo().threshold / (1024 * 1024)
    override val isLowMemory: Boolean get() = memoryInfo().lowMemory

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
        get() = lastCpuLoadStatus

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

    // Delta against the previous sample; never sleep inside a model-admission
    // call. The first sample seeds the counter and reports neutral load.
    @Volatile private var previousCpuSample: ProcStat? = null

    @Synchronized
    private fun readCpuLoad(): Double {
        val current = readProcStat()
        if (current == null) {
            lastCpuLoadStatus = "proc_stat_unreadable_or_malformed"
            return 100.0 // Conservative admission fallback; status marks this as unknown, not measured load.
        }
        val previous = previousCpuSample
        previousCpuSample = current
        if (previous == null) {
            lastCpuLoadStatus = "awaiting_second_sample"
            return 0.0
        }
        val idleDelta = current.idle - previous.idle
        val totalDelta = current.total - previous.total
        if (totalDelta <= 0 || idleDelta < 0 || idleDelta > totalDelta) {
            lastCpuLoadStatus = "invalid_counter_delta"
            return 100.0 // Conservative admission fallback; status marks this as unknown, not measured load.
        }
        lastCpuLoadStatus = "available"
        return (((totalDelta - idleDelta) * 100.0) / totalDelta).coerceIn(0.0, 100.0)
    }

    private data class ProcStat(val idle: Long, val total: Long)

    companion object {
        private const val OOM_RECOVERY_WINDOW_MS = 15L * 60L * 1000L
        private const val RESOURCE_ADAPTATION_WINDOW_MS = 24L * 60L * 60L * 1000L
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
