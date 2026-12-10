package ai.friday.assistant.model

/**
 * A live snapshot of device resources at wake-admission time.
 *
 * Implementations: [AndroidResourceSnapshot] reads real device values
 * (ActivityManager / BatteryManager / PowerManager thermal / /proc/stat) for
 * production; deterministic unit tests inject a fake snapshot so
 * ResourceGovernor.admit is fully deterministic.
 */
interface ResourceSnapshot {
    /** Memory headroom presented to model admission; production hosts may subtract Friday-specific reserves. */
    val availableMemoryMb: Long
    /** Raw host-available RAM before Friday's admission reserves; used for pressure/reclaim decisions. */
    val rawAvailableMemoryMb: Long get() = availableMemoryMb
    val cpuLoadPercent: Double
    /** Whether cpuLoadPercent came from a valid two-sample /proc/stat delta. */
    val cpuLoadStatus: String get() = "unknown"
    val thermalLevel: Int // 0 = normal, 1 = throttled, 2 = critical; fallback is conservative.
    /** Whether thermalLevel is an actual Android Thermal API reading or a fallback. */
    val thermalStatus: String get() = "unknown"
    val batteryPercent: Int // 0..100
    val isCharging: Boolean
    /** True when Android reports system-wide low-memory pressure. */
    val isLowMemory: Boolean get() = false
    /** Total physical RAM, not storage-backed RAM expansion. */
    val totalMemoryMb: Long get() = 0L
    /** Android's low-memory threshold. */
    val memoryThresholdMb: Long get() = 0L
    /** Fresh Shizuku PSI pressure bucket: null means unavailable/stale, 0 normal, 1 elevated, 2 severe. */
    val shizukuMemoryPressureLevel: Int? get() = null
    /** Age of the supplemental Shizuku sample at snapshot capture time. */
    val shizukuMemoryTelemetryAgeMs: Long get() = Long.MAX_VALUE
    val recentOomKills: Long get() = 0L
    /** LOW_MEMORY and EXCESSIVE_RESOURCE exits for Friday's processes in the adaptation window. */
    val recentResourceExitCount: Long get() = 0L
    val psiSomeAvg10: Double? get() = null
    val psiFullAvg10: Double? get() = null
    val swapTotalMb: Long? get() = null
    val swapFreeMb: Long? get() = null
    val oomKillCount: Long? get() = null

    companion object {
        /** Neutral all-clear fallback used by ResourceGovernor's unwired default. */
        fun alwaysHealthy(): ResourceSnapshot = object : ResourceSnapshot {
            override val availableMemoryMb: Long = Long.MAX_VALUE
            override val cpuLoadPercent: Double = 0.0
            override val thermalLevel: Int = 0
            override val batteryPercent: Int = 100
            override val isCharging: Boolean = true
        }
    }
}