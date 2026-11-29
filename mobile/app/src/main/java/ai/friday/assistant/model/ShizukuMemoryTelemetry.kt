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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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
        val ageMs: Long
    )

    private const val MAX_SNAPSHOT_AGE_MS = 90_000L
    private const val MAX_ACCEPTED_AGE_MS = 120_000L
    private const val REFRESH_INTERVAL_MS = 60_000L
    private val latest = AtomicReference<Snapshot?>(null)
    private val started = AtomicBoolean(false)
    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Starts one process-scoped monitor. It samples only while the verified UserService is bound. */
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
        val value = latest.get() ?: return null
        val age = nowMs - value.capturedAtMs
        if (age < 0L || age > MAX_SNAPSHOT_AGE_MS) return null
        return value.copy(ageMs = age)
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
        val previous = latest.get()
        if (previous != null && capturedAt < previous.capturedAtMs) return false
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
        latest.set(
            Snapshot(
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
                ageMs = 0L
            )
        )
        return true
    }

    internal fun clearForTest() {
        latest.set(null)
    }
}

/** Adds fresh Shizuku memory-pressure evidence without replacing Android's live resource readings. */
class ShizukuAugmentedResourceSnapshot(
    private val base: ResourceSnapshot,
    private val telemetry: ShizukuMemoryTelemetry.Snapshot
) : ResourceSnapshot by base {
    override val shizukuMemoryPressureLevel: Int? = telemetry.pressureLevel
    override val shizukuMemoryTelemetryAgeMs: Long = telemetry.ageMs
    override val recentOomKills: Long = telemetry.recentOomKills
    override val psiSomeAvg10: Double? = telemetry.psiSomeAvg10
    override val psiFullAvg10: Double? = telemetry.psiFullAvg10
    override val swapTotalMb: Long? = telemetry.swapTotalMb
    override val swapFreeMb: Long? = telemetry.swapFreeMb
    override val oomKillCount: Long? = telemetry.oomKills
}
