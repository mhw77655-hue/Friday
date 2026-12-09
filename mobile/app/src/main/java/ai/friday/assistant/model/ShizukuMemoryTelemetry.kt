package ai.friday.assistant.model

import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.diagnostics.PhoneMemoryPressureAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal data class ProcStatCpuCounters(val idleTicks: Long, val totalTicks: Long)

/** Parse only Linux's aggregate first CPU row; per-core and process counters are ignored. */
internal fun parseProcStatCpuCounters(raw: String): ProcStatCpuCounters? {
    return try {
        val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        val tokens = firstLine.split(Regex("\\s+"))
        if (tokens.firstOrNull() != "cpu" || tokens.size < 5) return null
        val ticks = tokens.drop(1).map { it.toLongOrNull() ?: return null }
        if (ticks.size < 4 || ticks.any { it < 0L }) return null
        val idle = Math.addExact(ticks[3], ticks.getOrElse(4) { 0L })
        val total = ticks.take(8).fold(0L) { sum, value -> Math.addExact(sum, value) }
        if (total <= 0L || idle > total) null else ProcStatCpuCounters(idle, total)
    } catch (_: Exception) {
        null
    }
}

internal fun calculateProcStatCpuLoad(
    previous: ProcStatCpuCounters,
    current: ProcStatCpuCounters
): Double? {
    val totalDelta = current.totalTicks - previous.totalTicks
    val idleDelta = current.idleTicks - previous.idleTicks
    if (totalDelta <= 0L || idleDelta < 0L || idleDelta > totalDelta) return null
    return (((totalDelta - idleDelta) * 100.0) / totalDelta).coerceIn(0.0, 100.0)
}

/**
 * Cached, lightweight Shizuku kernel telemetry for model admission.
 *
 * The monitor reads only /proc/meminfo, PSI and selected vmstat counters.
 * It deliberately does not run dumpsys meminfo or enumerate other apps.
 */
object ShizukuMemoryTelemetry {
    data class Snapshot(
        val uid: Int,
        val capturedAtMs: Long,
        val totalMemoryMb: Long?,
        val availableMemoryMb: Long?,
        val swapTotalMb: Long?,
        val swapFreeMb: Long?,
        val psiSomeAvg10: Double?,
        val psiFullAvg10: Double?,
        val oomKills: Long?,
        val recentOomKills: Long,
        val directPageScans: Long?,
        val pressureLevel: Int?,
        val ageMs: Long,
        val cpuLoadPercent: Double? = null,
        val cpuLoadStatus: String = "not_sampled",
        val cpuIdleTicks: Long? = null,
        val cpuTotalTicks: Long? = null
    )

    private const val MAX_SNAPSHOT_AGE_MS = 90_000L
    private const val MAX_ACCEPTED_AGE_MS = 120_000L
    private const val REFRESH_INTERVAL_MS = 60_000L
    private val latest = AtomicReference<Snapshot?>(null)
    private val snapshotFile = AtomicReference<File?>(null)
    private val started = AtomicBoolean(false)
    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Every Friday process points at the same private file. Only the main process
     * writes it; the isolated inference process reads it without binding Shizuku.
     */
    fun initialize(storageDir: File) {
        snapshotFile.set(File(File(storageDir, "diagnostics"), "shizuku-memory-snapshot.json"))
    }

    /** Starts one process-scoped monitor. Call only in the main process that owns ScreenBridge. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        monitorScope.launch {
            ScreenBridge.status.collectLatest { status ->
                if (!ScreenBridge.isVerifiedShizukuStatus(status)) return@collectLatest
                refreshNow()
                while (isActive && ScreenBridge.isVerifiedBound) {
                    delay(REFRESH_INTERVAL_MS)
                    refreshNow()
                }
            }
        }
    }

    /** Fetch one lightweight snapshot. Safe to call from an IO coroutine. */
    suspend fun refreshNow(): Boolean {
        val raw = runCatching { ScreenBridge.memoryPressureSnapshot() }.getOrNull() ?: return false
        return accept(raw)
    }

    /** Exposes only fresh telemetry; stale Shizuku data never overrides live Android APIs. */
    fun current(nowMs: Long = System.currentTimeMillis()): Snapshot? {
        val value = latest.get()
        if (value != null) {
            val age = nowMs - value.capturedAtMs
            if (age in 0L..MAX_SNAPSHOT_AGE_MS) return value.copy(ageMs = age)
        }
        val persisted = readPersisted(nowMs) ?: return null
        latest.set(persisted.copy(ageMs = 0L))
        return persisted.copy(ageMs = nowMs - persisted.capturedAtMs)
    }

    internal fun accept(raw: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return false
        if (root.optInt("schema", -1) != 1 || root.optString("status") != "observed") return false
        val uid = root.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return false
        if (root.optInt("sdk", -1) < 23) return false
        val capturedAt = root.optLong("capturedAt", -1L)
        if (capturedAt <= 0L || capturedAt > nowMs + 5_000L || nowMs - capturedAt > MAX_ACCEPTED_AGE_MS) return false
        val meminfo = root.optString("meminfo")
        if (meminfo.isBlank() || meminfo.startsWith("unavailable:")) return false
        val psi = root.optString("memoryPressure")
        val vmstat = root.optString("vmstat")
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = meminfo,
            psi = psi,
            vmstat = vmstat,
            memoryProcesses = ""
        )
        if (report.totalMb == null || report.availableMb == null) return false
        val previous = latest.get() ?: readPersisted(nowMs)
        if (previous != null && capturedAt < previous.capturedAtMs) return false
        val cpuCounters = parseProcStatCpuCounters(root.optString("procStat"))
        val previousCpuCounters = previous?.takeIf {
            capturedAt > it.capturedAtMs &&
                capturedAt - it.capturedAtMs <= REFRESH_INTERVAL_MS * 2
        }?.let { old ->
            if (old.cpuIdleTicks != null && old.cpuTotalTicks != null) {
                ProcStatCpuCounters(old.cpuIdleTicks, old.cpuTotalTicks)
            } else null
        }
        val cpuLoad = when {
            cpuCounters == null || previousCpuCounters == null -> null
            else -> calculateProcStatCpuLoad(previousCpuCounters, cpuCounters)
        }
        val cpuStatus = when {
            cpuCounters == null -> "proc_stat_unreadable_or_malformed"
            previousCpuCounters == null -> "awaiting_second_sample"
            cpuLoad == null -> "invalid_counter_delta"
            else -> "available"
        }
        val recentOomKills = if (
            previous != null &&
            previous.oomKills != null &&
            report.oomKills != null &&
            capturedAt >= previous.capturedAtMs &&
            capturedAt - previous.capturedAtMs <= REFRESH_INTERVAL_MS * 2 &&
            report.oomKills >= previous.oomKills
        ) {
            report.oomKills - previous.oomKills
        } else {
            0L
        }
        val pressureLevel = when {
            recentOomKills > 0L || report.assessment.startsWith("SEVERE") -> 2
            report.assessment.startsWith("ELEVATED") -> 1
            report.assessment.startsWith("NO SIGNIFICANT") -> 0
            else -> null
        }
        val snapshot = Snapshot(
            uid = uid,
            capturedAtMs = capturedAt,
            totalMemoryMb = report.totalMb,
            availableMemoryMb = report.availableMb,
            swapTotalMb = report.swapTotalMb,
            swapFreeMb = report.swapFreeMb,
            psiSomeAvg10 = report.someAvg10,
            psiFullAvg10 = report.fullAvg10,
            oomKills = report.oomKills,
            recentOomKills = recentOomKills,
            directPageScans = report.directPageScans,
            pressureLevel = pressureLevel,
            ageMs = 0L,
            cpuLoadPercent = cpuLoad,
            cpuLoadStatus = cpuStatus,
            cpuIdleTicks = cpuCounters?.idleTicks,
            cpuTotalTicks = cpuCounters?.totalTicks
        )
        latest.set(snapshot)
        persist(snapshot)
        return true
    }

    private fun persist(snapshot: Snapshot) {
        val file = snapshotFile.get() ?: return
        runCatching {
            val parent = file.parentFile ?: return@runCatching
            if (!parent.exists() && !parent.mkdirs()) return@runCatching
            val json = JSONObject()
                .put("schema", 1)
                .put("uid", snapshot.uid)
                .put("capturedAt", snapshot.capturedAtMs)
                .put("totalMemoryMb", snapshot.totalMemoryMb ?: JSONObject.NULL)
                .put("availableMemoryMb", snapshot.availableMemoryMb ?: JSONObject.NULL)
                .put("swapTotalMb", snapshot.swapTotalMb ?: JSONObject.NULL)
                .put("swapFreeMb", snapshot.swapFreeMb ?: JSONObject.NULL)
                .put("psiSomeAvg10", snapshot.psiSomeAvg10 ?: JSONObject.NULL)
                .put("psiFullAvg10", snapshot.psiFullAvg10 ?: JSONObject.NULL)
                .put("oomKills", snapshot.oomKills ?: JSONObject.NULL)
                .put("recentOomKills", snapshot.recentOomKills)
                .put("directPageScans", snapshot.directPageScans ?: JSONObject.NULL)
                .put("pressureLevel", snapshot.pressureLevel ?: JSONObject.NULL)
                .put("cpuLoadPercent", snapshot.cpuLoadPercent ?: JSONObject.NULL)
                .put("cpuLoadStatus", snapshot.cpuLoadStatus)
                .put("cpuIdleTicks", snapshot.cpuIdleTicks ?: JSONObject.NULL)
                .put("cpuTotalTicks", snapshot.cpuTotalTicks ?: JSONObject.NULL)
            val temporary = File(parent, file.name + ".tmp")
            temporary.writeText(json.toString())
            if (!temporary.renameTo(file)) {
                file.writeText(json.toString())
                temporary.delete()
            }
        }
    }

    private fun readPersisted(nowMs: Long): Snapshot? {
        val file = snapshotFile.get() ?: return null
        val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return null
        if (root.optInt("schema", -1) != 1) return null
        val uid = root.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return null
        val capturedAt = root.optLong("capturedAt", -1L)
        if (capturedAt <= 0L || capturedAt > nowMs + 5_000L ||
            nowMs - capturedAt > MAX_SNAPSHOT_AGE_MS
        ) return null
        fun nullableLong(key: String): Long? =
            if (root.isNull(key)) null else root.optLong(key)
        fun nullableDouble(key: String): Double? =
            if (root.isNull(key)) null else root.optDouble(key)
        val total = nullableLong("totalMemoryMb") ?: return null
        val available = nullableLong("availableMemoryMb") ?: return null
        val pressure = if (root.isNull("pressureLevel")) null else {
            root.optInt("pressureLevel").takeIf { it in 0..2 }
        }
        val cpuLoad = if (root.isNull("cpuLoadPercent")) null else {
            root.optDouble("cpuLoadPercent").takeIf { it.isFinite() && it in 0.0..100.0 }
        }
        val cpuStatus = root.optString("cpuLoadStatus", "not_sampled")
            .takeIf { it in setOf("available", "awaiting_second_sample", "proc_stat_unreadable_or_malformed", "invalid_counter_delta") }
            ?: "not_sampled"
        val cpuIdle = nullableLong("cpuIdleTicks")
        val cpuTotal = nullableLong("cpuTotalTicks")
        return Snapshot(
            uid = uid,
            capturedAtMs = capturedAt,
            totalMemoryMb = total,
            availableMemoryMb = available,
            swapTotalMb = nullableLong("swapTotalMb"),
            swapFreeMb = nullableLong("swapFreeMb"),
            psiSomeAvg10 = nullableDouble("psiSomeAvg10"),
            psiFullAvg10 = nullableDouble("psiFullAvg10"),
            oomKills = nullableLong("oomKills"),
            recentOomKills = nullableLong("recentOomKills")?.coerceAtLeast(0L) ?: 0L,
            directPageScans = nullableLong("directPageScans"),
            pressureLevel = pressure,
            ageMs = nowMs - capturedAt,
            cpuLoadPercent = cpuLoad,
            cpuLoadStatus = cpuStatus,
            cpuIdleTicks = cpuIdle,
            cpuTotalTicks = cpuTotal
        )
    }

    internal fun clearMemoryCacheForTest() {
        latest.set(null)
    }

    internal fun clearForTest() {
        latest.set(null)
        snapshotFile.getAndSet(null)?.delete()
    }
}

/** Adds fresh Shizuku kernel evidence without replacing Android's live resource readings. */
class ShizukuAugmentedResourceSnapshot(
    private val base: ResourceSnapshot,
    private val telemetryProvider: () -> ShizukuMemoryTelemetry.Snapshot?
) : ResourceSnapshot by base {
    constructor(base: ResourceSnapshot, telemetry: ShizukuMemoryTelemetry.Snapshot) :
        this(base, { telemetry })

    private val telemetry: ShizukuMemoryTelemetry.Snapshot?
        get() = telemetryProvider()

    override val cpuLoadPercent: Double
        get() = telemetry?.cpuLoadPercent ?: base.cpuLoadPercent
    override val cpuLoadStatus: String
        get() {
            val sample = telemetry
            return if (sample?.cpuLoadPercent != null) sample.cpuLoadStatus else base.cpuLoadStatus
        }
    override val shizukuMemoryPressureLevel: Int? get() = telemetry?.pressureLevel
    override val shizukuMemoryTelemetryAgeMs: Long get() = telemetry?.ageMs ?: Long.MAX_VALUE
    override val recentOomKills: Long get() = telemetry?.recentOomKills ?: base.recentOomKills
    override val psiSomeAvg10: Double? get() = telemetry?.psiSomeAvg10
    override val psiFullAvg10: Double? get() = telemetry?.psiFullAvg10
    override val swapTotalMb: Long? get() = telemetry?.swapTotalMb
    override val swapFreeMb: Long? get() = telemetry?.swapFreeMb
    override val oomKillCount: Long? get() = telemetry?.oomKills
}
