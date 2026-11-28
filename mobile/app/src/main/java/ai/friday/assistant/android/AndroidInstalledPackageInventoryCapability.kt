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
 * Exposes Friday's local Shizuku package inventory to the shared CapabilityFabric.
 *
 * The direct IPackageManager Binder query is preferred. The existing fixed
 * `pm list packages` operation is an explicit fallback for Android releases
 * where the hidden method signature is unsupported or shell access is denied.
 * Package identifiers and metadata stay in the local invocation output; the
 * evidence ledger receives only count, backend, UID and a digest.
 */
class AndroidInstalledPackageInventoryCapability(
    private val directQuery: suspend (Boolean) -> String? = { includeSystem ->
        ScreenBridge.queryInstalledPackageMetadata(includeSystem)
    },
    private val commandFallback: suspend (Boolean) -> String? = { includeSystem ->
        ScreenBridge.listInstalledPackages(includeSystem)
    },
    private val identityProvider: () -> String? = { ScreenBridge.verifiedServiceIdentity() }
) : Capability {

    override val descriptor = CapabilityDescriptor(
        id = "android.package_inventory",
        name = "Android installed-package inventory",
        description = "Operation app.packages.list. Returns a bounded local inventory of installed package IDs and, when the direct Package Manager Binder is available, version and enabled metadata. Set arg:include_system_apps=true to include system apps; default is third-party apps only.",
        category = "device.app",
        riskLevel = RiskLevel.LOW,
        supportedOperations = setOf(OPERATION),
        availability = Availability.ONLINE
    )

    override suspend fun invoke(request: ActionRequest): ExecutionResult = withContext(Dispatchers.IO) {
        if (request.action != OPERATION) {
            return@withContext ExecutionResult.fail(ActionFailure.Unsupported(request.action))
        }
        val includeSystemApps = includeSystemApps(request)
            ?: return@withContext failure("PACKAGE_INVENTORY_ARGUMENT_INVALID", "include_system_apps must be true or false.")
        val snapshot = capture(includeSystemApps)
            ?: return@withContext failure(
                "PACKAGE_INVENTORY_UNAVAILABLE",
                "Friday could not verify an installed-package inventory through Shizuku.",
                recoverable = true
            )

        ExecutionResult.ok(
            output = mapOf(
                "backend" to snapshot.backend,
                "uid" to snapshot.uid.toString(),
                "sdk" to snapshot.sdk.toString(),
                "count" to snapshot.packages.size.toString(),
                "truncated" to snapshot.truncated.toString(),
                "include_system_apps" to includeSystemApps.toString(),
                "direct_status" to snapshot.directStatus,
                "packages_json" to snapshot.packagesJson,
                "metadata_json" to snapshot.metadataJson,
                "inventory_sha256" to snapshot.digest
            ),
            evidence = mapOf(
                "backend" to snapshot.backend,
                "uid" to snapshot.uid.toString(),
                "count" to snapshot.packages.size.toString(),
                "truncated" to snapshot.truncated.toString(),
                "inventory_sha256" to snapshot.digest,
                "direct_status" to snapshot.directStatus
            )
        )
    }

    override suspend fun verifyPostcondition(
        request: ActionRequest,
        result: ExecutionResult
    ): Boolean {
        if (!result.success || request.action != OPERATION) return false
        val includeSystemApps = includeSystemApps(request) ?: return false
        if (result.output["include_system_apps"] != includeSystemApps.toString()) return false
        val expectedDigest = result.output["inventory_sha256"] ?: return false
        val expectedBackend = result.output["backend"] ?: return false
        val expectedUid = result.output["uid"]?.toIntOrNull() ?: return false
        val fresh = capture(includeSystemApps) ?: return false
        return fresh.digest == expectedDigest &&
            fresh.backend == expectedBackend &&
            fresh.uid == expectedUid
    }

    private suspend fun capture(includeSystemApps: Boolean): Snapshot? {
        val directRaw = directQuery(includeSystemApps) ?: return null
        val direct = runCatching { JSONObject(directRaw) }.getOrNull() ?: return null
        val directStatus = direct.optString("status", "malformed")
        if (directStatus == "verified") {
            val directSnapshot = parseDirect(direct, directStatus) ?: return null
            return directSnapshot
        }
        if (directStatus == "rejected") return null
        if (directStatus !in FALLBACK_STATUSES) return null

        val fallbackRaw = commandFallback(includeSystemApps) ?: return null
        val fallback = runCatching { JSONObject(fallbackRaw) }.getOrNull() ?: return null
        if (fallback.optString("status") != "verified") return null
        val uid = parseUid(identityProvider()) ?: return null
        if (uid != 0 && uid != 2000) return null
        val array = fallback.optJSONArray("packages") ?: return null
        val packages = (0 until array.length())
            .map { array.optString(it) }
            .filter { PACKAGE_NAME.matches(it) }
            .distinct()
            .sorted()
        if (packages.isEmpty()) return null
        val count = fallback.optInt("count", packages.size)
        if (count != packages.size) return null
        val packagesJson = org.json.JSONArray(packages).toString()
        val metadataJson = "[]"
        return Snapshot(
            backend = "pm_command_fallback",
            uid = uid,
            sdk = direct.optInt("sdk", -1),
            packages = packages,
            truncated = fallback.optBoolean("truncated", false),
            directStatus = directStatus,
            packagesJson = packagesJson,
            metadataJson = metadataJson,
            digest = digest(packagesJson, metadataJson)
        )
    }

    private fun parseDirect(direct: JSONObject, directStatus: String): Snapshot? {
        if (direct.optString("backend") != "ipackage_manager_binder") return null
        if (direct.optString("evidence_scope") != "installed_package_metadata") return null
        val uid = direct.optInt("uid", -1)
        if (uid != 0 && uid != 2000) return null
        val packageArray = direct.optJSONArray("packages") ?: return null
        val packages = (0 until packageArray.length())
            .map { packageArray.optString(it) }
            .filter { PACKAGE_NAME.matches(it) }
            .distinct()
            .sorted()
        if (packages.isEmpty() || direct.optInt("count", -1) != packages.size) return null
        val metadataArray = direct.optJSONArray("metadata") ?: return null
        if (metadataArray.length() != packages.size) return null
        val metadataPackages = (0 until metadataArray.length()).map { index ->
            metadataArray.optJSONObject(index)?.optString("package_name").orEmpty()
        }
        if (metadataPackages != packages) return null
        return Snapshot(
            backend = "ipackage_manager_binder",
            uid = uid,
            sdk = direct.optInt("sdk", -1),
            packages = packages,
            truncated = direct.optBoolean("truncated", false),
            directStatus = directStatus,
            packagesJson = org.json.JSONArray(packages).toString(),
            metadataJson = metadataArray.toString(),
            digest = digest(org.json.JSONArray(packages).toString(), metadataArray.toString())
        )
    }

    private fun includeSystemApps(request: ActionRequest): Boolean? =
        when (request.context["arg:include_system_apps"]?.lowercase()) {
            null, "false" -> false
            "true" -> true
            else -> null
        }

    private fun parseUid(identity: String?): Int? =
        identity?.let { Regex("(?:^|;)uid=(\\d+)(?:;|$)").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    private fun digest(packagesJson: String, metadataJson: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$packagesJson\n$metadataJson".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun failure(code: String, message: String, recoverable: Boolean = false): ExecutionResult =
        ExecutionResult.fail(ActionFailure.Error(code, message, recoverable = recoverable))

    private data class Snapshot(
        val backend: String,
        val uid: Int,
        val sdk: Int,
        val packages: List<String>,
        val truncated: Boolean,
        val directStatus: String,
        val packagesJson: String,
        val metadataJson: String,
        val digest: String
    )

    companion object {
        const val OPERATION = "app.packages.list"
        private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
        private val FALLBACK_STATUSES = setOf(
            "unsupported", "unavailable", "permission_denied", "failed", "unverified"
        )
    }
}
