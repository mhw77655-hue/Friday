package ai.friday.assistant.android

import android.content.Context
import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.diagnostics.PhoneActionDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * One-tap, bounded Shizuku acceptance sequence for the owner's physical phone.
 *
 * It verifies remote identity and diagnostics, exercises both Doze transitions
 * while restoring the owner's original whitelist state, then launches Android
 * Settings as a harmless foreground-activity verification.
 */
class ShizukuDeviceAcceptanceRunner {
    suspend fun run(context: Context): String {
        val checks = JSONArray()
        val started = System.nanoTime()
        val previousDaemonIdentity = ScreenBridge.previousDaemonIdentity(context.applicationContext)
        val existingDaemonVersion = runCatching {
            ScreenBridge.peekExistingUserServiceVersion(context.applicationContext)
        }.getOrNull()

        fun add(name: String, passed: Boolean, detail: String) {
            checks.put(JSONObject()
                .put("name", name)
                .put("passed", passed)
                .put("detail", detail.take(500)))
            PhoneActionDiagnostics.record(
                action = "shizuku_acceptance_" + name,
                route = "shizuku_user_service",
                outcome = if (passed) "verified" else "failed",
                durationMs = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L),
                verificationState = if (passed) "verified" else "not_independently_verified",
                verificationStage = if (passed) "VERIFIED" else "UNKNOWN"
            )
        }

        val binding = runCatching {
            ScreenBridge.ensureVerifiedBinding(context.applicationContext)
        }.getOrElse {
            add("remote_identity", false, "Shizuku binding failed.")
            return report(checks, started)
        }
        val uid = Regex("uid=(\\d+)").find(binding)?.groupValues?.get(1)?.toIntOrNull()
        val identityOk = binding.startsWith("bound · verified Shizuku uid=") && (uid == 0 || uid == 2000)
        add("remote_identity", identityOk, if (identityOk) binding else "Remote identity was not verified: " + binding)
        if (!identityOk) return report(checks, started)

        val currentDaemonIdentity = ScreenBridge.verifiedServiceIdentity()
        if (!ScreenBridge.hasDaemonInstanceToken(previousDaemonIdentity)) {
            val saved = ScreenBridge.persistCurrentDaemonIdentity(context.applicationContext)
            add(
                "daemon_continuity_baseline",
                saved,
                if (saved) {
                    "Baseline saved. Now force-stop Friday from Android Settings, reopen Friday, and rerun this acceptance test to verify the same Shizuku daemon survived."
                } else {
                    "Could not persist the verified daemon identity; continuity cannot be measured."
                }
            )
        } else {
            val sameDaemon = existingDaemonVersion != null && existingDaemonVersion >= 0 &&
                ScreenBridge.isSameDaemonIdentity(previousDaemonIdentity, currentDaemonIdentity)
            val detail = when {
                existingDaemonVersion == null ->
                    "Shizuku peekUserService was unavailable; continuity is unverified."
                existingDaemonVersion < 0 ->
                    "No existing UserService was running before binding; Friday had to create a new daemon."
                sameDaemon ->
                    "The same Shizuku daemon PID and instance token were reused from the previous Friday process."
                else ->
                    "A UserService exists, but its PID/instance token differs from the previous baseline."
            }
            add("daemon_survived_previous_process", sameDaemon, detail)
            val saved = ScreenBridge.persistCurrentDaemonIdentity(context.applicationContext)
            add("daemon_identity_persisted", saved, if (saved) "Current daemon identity saved." else "Could not save current daemon identity.")
        }

        val diagnostics = runCatching { ScreenBridge.diagnosticsSnapshot() }.getOrNull()
        val diagnosticsUid = runCatching { JSONObject(diagnostics.orEmpty()).optInt("uid", -1) }.getOrDefault(-1)
        val diagnosticsOk = diagnostics != null && diagnosticsUid == uid
        add(
            "privileged_diagnostics",
            diagnosticsOk,
            if (diagnosticsOk) "Remote diagnostics returned from the same verified UID." else "Diagnostics were missing or reported a different remote UID."
        )

        val inventoryText = runCatching { ScreenBridge.listInstalledPackages(includeSystemApps = false) }.getOrNull()
        val inventory = runCatching { JSONObject(inventoryText.orEmpty()) }.getOrNull()
        val inventoryPackages = inventory?.optJSONArray("packages")
        val ownPackagePresent = inventoryPackages != null &&
            (0 until inventoryPackages.length()).any { inventoryPackages.optString(it) == context.packageName }
        val inventoryOk = inventory?.optString("status") == "verified" && ownPackagePresent
        add(
            "package_inventory",
            inventoryOk,
            if (inventoryOk) {
                "Third-party package inventory returned ${inventoryPackages?.length() ?: 0} package identifiers and included Friday."
            } else {
                "Package inventory was unavailable or did not include Friday; package identifiers were not added to the acceptance report."
            }
        )

        val serviceProbeText = runCatching { ScreenBridge.probeSystemServices() }.getOrNull()
        val serviceProbe = runCatching { JSONObject(serviceProbeText.orEmpty()) }.getOrNull()
        val serviceEntries = serviceProbe?.optJSONArray("services")
        val packageBinderReachable = serviceEntries != null && (0 until serviceEntries.length()).any { index ->
            val entry = serviceEntries.optJSONObject(index)
            entry != null && entry.optString("name") == "package" && entry.optString("state") == "reachable"
        }
        val serviceProbeUid = serviceProbe?.optInt("uid", -1) ?: -1
        val serviceProbeOk = serviceProbe?.optString("evidence_scope") == "binder_reachability_only" &&
            serviceProbeUid == uid && packageBinderReachable
        add(
            "system_service_binder_inventory",
            serviceProbeOk,
            if (serviceProbeOk) {
                "Allowlisted system-service Binder inventory ran under the verified UID; package Binder is reachable. This proves reachability only, not permission for individual operations."
            } else {
                "System-service Binder inventory was unavailable, used a different UID, or could not reach the package service."
            }
        )

        val directPackageText = runCatching {
            ScreenBridge.queryInstalledPackageMetadata(includeSystemApps = false)
        }.getOrNull()
        val directPackageResult = runCatching { JSONObject(directPackageText.orEmpty()) }.getOrNull()
        val directPackages = directPackageResult?.optJSONArray("packages")
        val directOwnPackagePresent = directPackages != null &&
            (0 until directPackages.length()).any { index ->
                directPackages.optString(index) == context.packageName
            }
        val directPackageOk = directPackageResult?.optString("status") == "verified" &&
            directPackageResult.optString("backend") == "ipackage_manager_binder" &&
            directPackageResult.optInt("uid", -1) == uid && directOwnPackagePresent
        add(
            "direct_package_manager_query",
            directPackageOk,
            if (directPackageOk) {
                "Typed IPackageManager query returned bounded local package metadata under the verified UID and included Friday; identifiers are omitted from this report."
            } else {
                "Direct Package Manager query was unsupported, denied, incomplete, or returned a different UID; fixed-command inventory remains a separate fallback."
            }
        )

        val originalStateText = runCatching { ScreenBridge.isDozeWhitelisted() }.getOrNull()
        val originalState = parseVerifiedDozeState(originalStateText)
        if (originalState == null) {
            add("doze_state_read", false, "Could not read Friday's original Doze whitelist state; no whitelist mutation was attempted.")
        } else {
            add("doze_state_read", true, "Original Friday Doze whitelist state: " + originalState)
            var enabledVerified = false
            try {
                val enableResult = ScreenBridge.setDozeWhitelist(true)
                enabledVerified = parseVerifiedDozeState(enableResult) == true
                add("doze_add", enabledVerified, enableResult ?: "No response from the Shizuku service.")

                val disableResult = ScreenBridge.setDozeWhitelist(false)
                val disabledVerified = parseVerifiedDozeState(disableResult) == false
                add("doze_remove", disabledVerified, disableResult ?: "No response from the Shizuku service.")
            } finally {
                val restoreResult = runCatching {
                    ScreenBridge.setDozeWhitelist(originalState)
                }.getOrNull()
                val restored = parseVerifiedDozeState(restoreResult) == originalState
                add(
                    "doze_restore",
                    restored,
                    restoreResult ?: "Could not restore the original whitelist state; inspect Android battery settings."
                )
            }
        }

        val launchResult = runCatching {
            withContext(Dispatchers.IO) { ScreenBridge.launchApp("com.android.settings") }
        }.getOrNull()
        val launchVerified = launchResult?.contains("status=verified") == true
        add(
            "harmless_app_launch",
            launchVerified,
            launchResult ?: "No response from the Shizuku service."
        )

        return report(checks, started)
    }

    private fun report(checks: JSONArray, startedAtNanos: Long): String {
        val passed = (0 until checks.length()).count { checks.optJSONObject(it)?.optBoolean("passed") == true }
        val total = checks.length()
        return JSONObject()
            .put("report_type", "FRIDAY_SHIZUKU_DEVICE_ACCEPTANCE")
            .put("schema_version", 1)
            .put("passed", passed)
            .put("total", total)
            .put("duration_ms", ((System.nanoTime() - startedAtNanos) / 1_000_000L).coerceAtLeast(0L))
            .put("checks", checks)
            .toString(2)
    }

    companion object {
        internal fun parseVerifiedDozeState(value: String?): Boolean? {
            if (value == null || !value.startsWith("status=verified;")) return null
            return Regex("(?:^|;\\s*)enabled=(true|false)(?:;|$)")
                .find(value)
                ?.groupValues
                ?.get(1)
                ?.toBooleanStrictOrNull()
        }
    }
}
