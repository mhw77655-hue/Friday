package ai.friday.assistant.android

import ai.friday.assistant.ScreenBridge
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
import java.security.MessageDigest

/**
 * Read-only AppOps audit for one explicitly selected package. The UserService
 * returns only operation names and modes; raw timing/history fields are dropped.
 */
class AndroidAppOpsAuditCapability(
    private val queryProvider: suspend (String) -> String? = { packageName ->
        ScreenBridge.queryAppOps(packageName)
    }
) : Capability {

    override val descriptor = CapabilityDescriptor(
        id = "android.appops_audit",
        name = "Android AppOps audit",
        description = "Operation appops.audit reads the current AppOps modes for one explicitly requested package. Set arg:package_name to a validated package ID. This operation never changes AppOps state.",
        category = "device.permissions",
        riskLevel = RiskLevel.LOW,
        supportedOperations = setOf(OPERATION),
        availability = Availability.ONLINE
    )

    override suspend fun invoke(request: ActionRequest): ExecutionResult = withContext(Dispatchers.IO) {
        if (request.action != OPERATION) {
            return@withContext ExecutionResult.fail(ActionFailure.Unsupported(request.action))
        }
        val packageName = packageName(request)
            ?: return@withContext failure("APPOPS_PACKAGE_INVALID", "A valid arg:package_name is required.")
        val snapshot = query(packageName)
            ?: return@withContext failure(
                "APPOPS_AUDIT_UNAVAILABLE",
                "Friday could not verify AppOps state for the requested package.",
                recoverable = true
            )
        ExecutionResult.ok(
            output = mapOf(
                "package_name" to snapshot.packageName,
                "ops_json" to snapshot.opsJson,
                "count" to snapshot.count.toString(),
                "uid" to snapshot.uid.toString(),
                "sdk" to snapshot.sdk.toString(),
                "truncated" to snapshot.truncated.toString(),
                "ops_sha256" to snapshot.digest
            ),
            evidence = mapOf(
                "backend" to "appops_command",
                "package_name" to snapshot.packageName,
                "uid" to snapshot.uid.toString(),
                "count" to snapshot.count.toString(),
                "ops_sha256" to snapshot.digest,
                "evidence_scope" to "package_appops_modes"
            )
        )
    }

    override suspend fun verifyPostcondition(request: ActionRequest, result: ExecutionResult): Boolean {
        if (!result.success || request.action != OPERATION) return false
        val packageName = packageName(request) ?: return false
        if (result.output["package_name"] != packageName) return false
        val expectedUid = result.output["uid"]?.toIntOrNull() ?: return false
        val expectedDigest = result.output["ops_sha256"] ?: return false
        val fresh = query(packageName) ?: return false
        return fresh.uid == expectedUid && fresh.digest == expectedDigest
    }

    private suspend fun query(packageName: String): Snapshot? {
        val raw = runCatching { queryProvider(packageName) }.getOrNull() ?: return null
        return parse(raw, packageName)
    }

    private fun parse(raw: String, expectedPackage: String): Snapshot? = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("schema", -1) != 1) return null
        if (root.optString("status") != "verified") return null
        if (root.optString("backend") != BACKEND) return null
        if (root.optString("evidence_scope") != EVIDENCE_SCOPE) return null
        if (root.optString("package") != expectedPackage) return null
        val uid = root.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return null
        val sdk = root.optInt("sdk", -1)
        if (sdk < 23) return null
        val ops = root.optJSONArray("ops") ?: return null
        val count = root.optInt("count", -1)
        if (count !in 0..MAX_OP_COUNT || ops.length() != count) return null
        val seen = HashSet<String>(count)
        for (index in 0 until count) {
            val item = ops.optJSONObject(index) ?: return null
            val operation = item.optString("operation")
            val mode = item.optString("mode")
            if (!OP_NAME.matches(operation) || !seen.add(operation)) return null
            if (!MODE_NAME.matches(mode)) return null
        }
        val opsJson = ops.toString()
        Snapshot(
            packageName = expectedPackage,
            uid = uid,
            sdk = sdk,
            count = count,
            truncated = root.optBoolean("truncated", false),
            opsJson = opsJson,
            digest = digest(opsJson)
        )
    }.getOrNull()

    private fun packageName(request: ActionRequest): String? =
        request.context["arg:package_name"]?.takeIf(PACKAGE_NAME::matches)

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun failure(code: String, message: String, recoverable: Boolean = false) =
        ExecutionResult.fail(ActionFailure.Error(code, message, recoverable))

    private data class Snapshot(
        val packageName: String,
        val uid: Int,
        val sdk: Int,
        val count: Int,
        val truncated: Boolean,
        val opsJson: String,
        val digest: String
    )

    companion object {
        const val OPERATION = "appops.audit"
        private const val BACKEND = "appops_command"
        private const val EVIDENCE_SCOPE = "package_appops_modes"
        private const val MAX_OP_COUNT = 256
        private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
        private val OP_NAME = Regex("[A-Za-z][A-Za-z0-9_()]*")
        private val MODE_NAME = Regex("[a-z_-]+")
    }
}
