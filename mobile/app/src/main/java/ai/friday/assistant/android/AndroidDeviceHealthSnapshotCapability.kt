package ai.friday.assistant.android

import ai.friday.assistant.cognitive.capability.Availability
import ai.friday.assistant.cognitive.capability.Capability
import ai.friday.assistant.cognitive.capability.CapabilityDescriptor
import ai.friday.assistant.cognitive.capability.RiskLevel
import ai.friday.assistant.cognitive.execution.ActionFailure
import ai.friday.assistant.cognitive.execution.ActionRequest
import ai.friday.assistant.cognitive.execution.ExecutionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Local-only, read-only device health snapshot. The payload includes bounded
 * RAM, PSI, VM reclaim/OOM counters, per-process PSS, storage and battery data.
 * It is never uploaded by this capability.
 */
class AndroidDeviceHealthSnapshotCapability(
    private val snapshotProvider: suspend () -> String?
) : Capability {

    override val descriptor = CapabilityDescriptor(
        id = "android.device_health_snapshot",
        name = "Android device health snapshot",
        description = "Operation device.health.read returns a bounded local Shizuku snapshot of memory, pressure, reclaim/OOM counters, storage, battery and build state.",
        category = "device.health",
        riskLevel = RiskLevel.LOW,
        supportedOperations = setOf(OPERATION),
        availability = Availability.ONLINE
    )

    override suspend fun invoke(request: ActionRequest): ExecutionResult = withContext(Dispatchers.IO) {
        if (request.action != OPERATION) {
            return@withContext ExecutionResult.fail(ActionFailure.Unsupported(request.action))
        }
        val raw = runCatching { snapshotProvider() }.getOrNull()
            ?: return@withContext failure("DEVICE_HEALTH_UNAVAILABLE", "The verified Shizuku diagnostics service is unavailable.", true)
        val snapshot = parse(raw)
            ?: return@withContext failure("DEVICE_HEALTH_UNVERIFIED", "The device health snapshot is malformed or its remote identity is untrusted.", true)
        ExecutionResult.ok(
            output = mapOf(
                "snapshot_json" to raw,
                "uid" to snapshot.uid.toString(),
                "sdk" to snapshot.sdk.toString(),
                "captured_at" to snapshot.capturedAt.toString()
            ),
            evidence = mapOf(
                "backend" to "shizuku_user_service",
                "uid" to snapshot.uid.toString(),
                "captured_at" to snapshot.capturedAt.toString(),
                "memory_pressure_available" to snapshot.memoryPressureAvailable.toString(),
                "vmstat_available" to snapshot.vmstatAvailable.toString(),
                "process_memory_available" to snapshot.processMemoryAvailable.toString()
            )
        )
    }

    override suspend fun verifyPostcondition(request: ActionRequest, result: ExecutionResult): Boolean {
        if (!result.success || request.action != OPERATION) return false
        val expected = result.output["uid"]?.toIntOrNull() ?: return false
        val expectedTime = result.output["captured_at"]?.toLongOrNull() ?: return false
        val fresh = runCatching { snapshotProvider() }.getOrNull()?.let(::parse) ?: return false
        return fresh.uid == expected && fresh.capturedAt >= expectedTime
    }

    private data class Snapshot(
        val uid: Int,
        val sdk: Int,
        val capturedAt: Long,
        val memoryPressureAvailable: Boolean,
        val vmstatAvailable: Boolean,
        val processMemoryAvailable: Boolean
    )

    private fun parse(raw: String): Snapshot? = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("schema", -1) != 1) return null
        val uid = root.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return null
        val sdk = root.optString("sdk").toIntOrNull() ?: root.optInt("sdk", -1)
        if (sdk < 23) return null
        val meminfo = root.optString("meminfo")
        if (meminfo.isBlank() || meminfo.startsWith("unavailable:")) return null
        val capturedAt = root.optLong("capturedAt", -1L)
        if (capturedAt <= 0L) return null
        Snapshot(
            uid = uid,
            sdk = sdk,
            capturedAt = capturedAt,
            memoryPressureAvailable = root.optString("memoryPressure").let { it.isNotBlank() && !it.startsWith("unavailable:") },
            vmstatAvailable = root.optString("vmstat").let { it.isNotBlank() && !it.startsWith("unavailable:") },
            processMemoryAvailable = root.optString("memoryProcesses").let { it.isNotBlank() && !it.startsWith("unavailable:") }
        )
    }.getOrNull()

    private fun failure(code: String, message: String, recoverable: Boolean) =
        ExecutionResult.fail(ActionFailure.Error(code, message, recoverable))

    companion object {
        const val OPERATION = "device.health.read"
    }
}
