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
 * Read-only probe of a fixed system-service Binder allowlist. Reachability is
 * deliberately not interpreted as permission to invoke or mutate a service.
 */
class AndroidSystemServiceProbeCapability(
    private val probeProvider: suspend () -> String?
) : Capability {

    override val descriptor = CapabilityDescriptor(
        id = "android.system_service_probe",
        name = "Android system-service availability",
        description = "Operation system.services.probe checks Binder reachability for Friday's fixed Android service allowlist. Reachability does not imply permission to call service transactions.",
        category = "device.system",
        riskLevel = RiskLevel.LOW,
        supportedOperations = setOf(OPERATION),
        availability = Availability.ONLINE
    )

    override suspend fun invoke(request: ActionRequest): ExecutionResult = withContext(Dispatchers.IO) {
        if (request.action != OPERATION) {
            return@withContext ExecutionResult.fail(ActionFailure.Unsupported(request.action))
        }
        val raw = runCatching { probeProvider() }.getOrNull()
            ?: return@withContext failure("SYSTEM_SERVICE_PROBE_UNAVAILABLE", "The verified Shizuku service probe is unavailable.", true)
        val snapshot = parse(raw)
            ?: return@withContext failure("SYSTEM_SERVICE_PROBE_UNVERIFIED", "The Binder probe returned malformed or untrusted evidence.", true)
        ExecutionResult.ok(
            output = mapOf(
                "services_json" to snapshot.servicesJson,
                "uid" to snapshot.uid.toString(),
                "sdk" to snapshot.sdk.toString(),
                "status" to snapshot.status
            ),
            evidence = mapOf(
                "backend" to "shizuku_service_manager",
                "uid" to snapshot.uid.toString(),
                "evidence_scope" to "binder_reachability_only",
                "status" to snapshot.status,
                "service_count" to snapshot.serviceCount.toString(),
                "probe_error_count" to snapshot.probeErrorCount.toString()
            )
        )
    }

    override suspend fun verifyPostcondition(request: ActionRequest, result: ExecutionResult): Boolean {
        if (!result.success || request.action != OPERATION) return false
        val expectedUid = result.output["uid"]?.toIntOrNull() ?: return false
        val fresh = runCatching { probeProvider() }.getOrNull()?.let(::parse) ?: return false
        return fresh.uid == expectedUid && fresh.serviceCount == EXPECTED_SERVICES.size
    }

    private data class Snapshot(
        val uid: Int,
        val sdk: Int,
        val status: String,
        val servicesJson: String,
        val serviceCount: Int,
        val probeErrorCount: Int
    )

    private fun parse(raw: String): Snapshot? = runCatching {
        val root = JSONObject(raw)
        val status = root.optString("status")
        if (status != "observed" && status != "partial") return null
        if (root.optString("evidence_scope") != "binder_reachability_only") return null
        val uid = root.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return null
        val sdk = root.optInt("sdk", -1)
        if (sdk < 23) return null
        val services = root.optJSONArray("services") ?: return null
        if (services.length() != EXPECTED_SERVICES.size) return null
        val observed = LinkedHashSet<String>()
        var errors = 0
        for (index in 0 until services.length()) {
            val item = services.optJSONObject(index) ?: return null
            val name = item.optString("name")
            val state = item.optString("state")
            if (name !in EXPECTED_SERVICES || !observed.add(name)) return null
            if (state !in ALLOWED_STATES) return null
            if (state == "probe_error") errors++
        }
        if (observed != EXPECTED_SERVICES) return null
        Snapshot(uid, sdk, status, services.toString(), services.length(), errors)
    }.getOrNull()

    private fun failure(code: String, message: String, recoverable: Boolean) =
        ExecutionResult.fail(ActionFailure.Error(code, message, recoverable))

    companion object {
        const val OPERATION = "system.services.probe"
        private val EXPECTED_SERVICES = linkedSetOf(
            "package", "activity", "user", "appops", "deviceidle", "power",
            "window", "audio", "connectivity", "batterystats", "thermalservice", "display"
        )
        private val ALLOWED_STATES = setOf("reachable", "missing", "probe_error", "unavailable")
    }
}
