package ai.friday.assistant.ui.screens

import ai.friday.assistant.ScreenBridge
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class DeviceScanResult(
    val packages: List<DevicePackageRow>,
    val capturedAt: Long,
    val historyCount: Int,
    val truncated: Boolean
)

private data class DevicePackageRow(
    val packageName: String,
    val applicationLabel: String,
    val versionName: String,
    val versionCode: Long,
    val isSystem: Boolean,
    val updatedSystemApp: Boolean,
    val enabled: Boolean,
    val uid: Int,
    val targetSdkVersion: Int,
    val requestedPermissionCount: Int,
    val grantedPermissionCount: Int,
    val activityCount: Int,
    val serviceCount: Int,
    val receiverCount: Int,
    val providerCount: Int
)

private const val DEVICE_INTELLIGENCE_PREFS = "friday_device_intelligence"
private const val KEY_LATEST_INVENTORY = "latest_inventory"
private const val KEY_INVENTORY_HISTORY = "inventory_history"

/**
 * First installed-app surface for Friday Device Intelligence & Recovery.
 *
 * It deliberately starts read-only: enumerate every installed package through
 * the verified Shizuku PackageManager Binder, retain a bounded local history,
 * and allow a user-triggered AppOps audit per package. It never disables,
 * force-stops, or uninstalls anything.
 */
@Composable
fun DeviceIntelligencePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) {
        context.applicationContext.getSharedPreferences(DEVICE_INTELLIGENCE_PREFS, 0)
    }
    var rows by remember { mutableStateOf<List<DevicePackageRow>>(emptyList()) }
    var status by remember { mutableStateOf("No device inventory has been captured yet.") }
    var loading by remember { mutableStateOf(false) }
    var auditingPackage by remember { mutableStateOf<String?>(null) }
    var auditResult by remember { mutableStateOf("") }
    var historyCount by remember { mutableStateOf(0) }
    var inventoryTruncated by remember { mutableStateOf(false) }

    LaunchedEffect(preferences) {
        val cached = preferences.getString(KEY_LATEST_INVENTORY, null)
        if (!cached.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(cached)
                rows = withContext(Dispatchers.IO) { parseRows(root.optJSONArray("metadata") ?: JSONArray(), context) }
                inventoryTruncated = root.optBoolean("truncated")
                status = "Restored local inventory from " +
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(root.optLong("captured_at")))
                historyCount = runCatching {
                    JSONArray(preferences.getString(KEY_INVENTORY_HISTORY, "[]")).length()
                }.getOrDefault(0)
            }.onFailure {
                status = "Saved inventory could not be read; run a fresh scan."
            }
        }
    }

    fun scanAllPackages() {
        if (loading) return
        loading = true
        auditResult = ""
        status = "Reading all installed packages, including system and manufacturer apps…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    check(ScreenBridge.isVerifiedBound) { "Verified Shizuku connection is required." }
                    val raw = ScreenBridge.queryInstalledPackageMetadata(includeSystemApps = true)
                        ?: error("PackageManager inventory did not respond.")
                    val response = JSONObject(raw)
                    check(response.optString("status") == "verified") {
                        "PackageManager inventory was not verified (" + response.optString("status", "unknown") + ")."
                    }
                    val metadata = response.optJSONArray("metadata")
                        ?: error("PackageManager returned no metadata array.")
                    val parsed = parseRows(metadata, context)
                    check(parsed.isNotEmpty()) { "The verified inventory contained no package records." }
                    val truncated = response.optBoolean("truncated")
                    val capturedAt = System.currentTimeMillis()
                    val latest = JSONObject()
                        .put("schema", 1)
                        .put("captured_at", capturedAt)
                        .put("count", parsed.size)
                        .put("system_count", parsed.count { it.isSystem })
                        .put("user_count", parsed.count { !it.isSystem })
                        .put("truncated", truncated)
                        .put("metadata", metadata)
                    val oldHistory = runCatching {
                        JSONArray(preferences.getString(KEY_INVENTORY_HISTORY, "[]"))
                    }.getOrDefault(JSONArray())
                    val nextHistory = JSONArray()
                    nextHistory.put(
                        JSONObject()
                            .put("captured_at", capturedAt)
                            .put("count", parsed.size)
                            .put("system_count", parsed.count { it.isSystem })
                            .put("user_count", parsed.count { !it.isSystem })
                    )
                    for (index in 0 until minOf(oldHistory.length(), 11)) {
                        nextHistory.put(oldHistory.getJSONObject(index))
                    }
                    preferences.edit()
                        .putString(KEY_LATEST_INVENTORY, latest.toString())
                        .putString(KEY_INVENTORY_HISTORY, nextHistory.toString())
                        .apply()
                    DeviceScanResult(parsed, capturedAt, nextHistory.length(), truncated)
                }
            }
            result.onSuccess { value ->
                rows = value.packages
                historyCount = value.historyCount
                inventoryTruncated = value.truncated
                status = "Verified " + rows.size + " packages at " +
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(value.capturedAt)) +
                    if (inventoryTruncated) ". Inventory is truncated by the 1,000-package safety cap." else
                    ". Inventory history: " + historyCount + " snapshots."
            }.onFailure { failure ->
                status = "Inventory scan failed: " + (failure.message ?: failure.javaClass.simpleName)
            }
            loading = false
        }
    }

    fun auditPackage(packageName: String) {
        if (auditingPackage != null) return
        auditingPackage = packageName
        auditResult = "Reading AppOps for " + packageName + "…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = ScreenBridge.queryAppOps(packageName)
                        ?: error("AppOps audit did not respond.")
                    val response = JSONObject(raw)
                    check(response.optString("status") == "verified") {
                        "AppOps audit was not verified (" + response.optString("status", "unknown") + ")."
                    }
                    val ops = response.optJSONArray("ops") ?: JSONArray()
                    val details = (0 until minOf(ops.length(), 8)).map { index ->
                        val item = ops.getJSONObject(index)
                        item.optString("operation") + ": " + item.optString("mode")
                    }
                    packageName + ": " + ops.length() + " AppOps entries" +
                        if (details.isEmpty()) "" else "\n" + details.joinToString("\n")
                }
            }
            auditResult = result.getOrElse {
                packageName + ": audit unavailable — " + (it.message ?: it.javaClass.simpleName)
            }
            auditingPackage = null
        }
    }

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("FRIDAY DEVICE INTELLIGENCE & RECOVERY")
            Text("Read-only inventory of every installed package, including manufacturer and Android system components.")
            Button(
                onClick = { scanAllPackages() },
                enabled = !loading && ScreenBridge.isVerifiedBound,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Scanning installed packages…" else "Scan every app on this phone")
            }
            Text(status)
            if (rows.isNotEmpty()) {
                Text(rows.size.toString() + " packages · " +
                    rows.count { it.isSystem } + " system · " +
                    rows.count { !it.isSystem } + " user-installed · " +
                    historyCount + " saved snapshots" +
                    if (inventoryTruncated) " · TRUNCATED" else "")
                if (auditResult.isNotBlank()) Text(auditResult)
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(rows, key = { it.packageName }) { app ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(app.applicationLabel.ifBlank { app.packageName })
                            Text(app.packageName)
                            Text(
                                (if (app.isSystem) {
                                    if (app.updatedSystemApp) "UPDATED SYSTEM APP" else "SYSTEM / MANUFACTURER"
                                } else "USER INSTALLED") + " · " +
                                    (if (app.enabled) "enabled" else "disabled") + " · " +
                                    "v" + app.versionName.ifBlank { app.versionCode.toString() }
                            )
                            Text("UID " + app.uid + " · target SDK " + app.targetSdkVersion)
                            Text(
                                "Permissions " + app.grantedPermissionCount + "/" +
                                    app.requestedPermissionCount + " granted · components " +
                                    app.activityCount + " activities, " + app.serviceCount +
                                    " services, " + app.receiverCount + " receivers, " +
                                    app.providerCount + " providers"
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Button(
                                    onClick = { auditPackage(app.packageName) },
                                    enabled = auditingPackage == null
                                ) {
                                    Text(if (auditingPackage == app.packageName) "Auditing…" else "Audit AppOps")
                                }
                            }
                        }
                    }
                }
                Text("Purpose and removal safety are not inferred from package names alone. No app is automatically disabled or removed.")
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun parseRows(metadata: JSONArray, context: Context): List<DevicePackageRow> =
    (0 until metadata.length()).mapNotNull { index ->
        val item = metadata.optJSONObject(index) ?: return@mapNotNull null
        val packageName = item.optString("package_name")
        if (!PACKAGE_NAME.matches(packageName)) return@mapNotNull null
        DevicePackageRow(
            packageName = packageName,
            applicationLabel = runCatching {
                val applicationInfo = context.packageManager.getApplicationInfo(packageName, 0)
                context.packageManager.getApplicationLabel(applicationInfo).toString()
            }.getOrDefault(packageName),
            versionName = item.optString("version_name"),
            versionCode = item.optLong("version_code"),
            isSystem = item.optBoolean("system_app"),
            updatedSystemApp = item.optBoolean("updated_system_app"),
            enabled = item.optBoolean("enabled"),
            uid = item.optInt("uid", -1),
            targetSdkVersion = item.optInt("target_sdk", -1),
            requestedPermissionCount = item.optInt("requested_permission_count"),
            grantedPermissionCount = item.optInt("granted_permission_count"),
            activityCount = item.optInt("activities_count"),
            serviceCount = item.optInt("services_count"),
            receiverCount = item.optInt("receivers_count"),
            providerCount = item.optInt("providers_count")
        )
    }.distinctBy { it.packageName }.sortedWith(
        compareByDescending<DevicePackageRow> { it.isSystem }.thenBy { it.packageName }
    )

private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
