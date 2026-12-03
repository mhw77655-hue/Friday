package ai.friday.assistant.tunnel

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.diagnostics.FridayInspectionSnapshotProvider
import ai.friday.assistant.update.FridayUpdateStateStore
import org.json.JSONObject
import java.io.File

/**
 * Publishes only FridayInspectionSnapshot's strict privacy projection to a
 * private app-internal file that the embedded Go MCP tool can read by path.
 * The file is never placed in shared/external storage.
 */
object FridayTunnelSnapshotStore {
    fun file(context: Context): File =
        File(context.applicationContext.filesDir, "friday-tunnel/inspection-snapshot.json")

    fun refresh(context: Context): File {
        val destination = file(context)
        check(destination.parentFile?.mkdirs() == true || destination.parentFile?.isDirectory == true) {
            "Could not create Friday's private tunnel snapshot directory."
        }
        val app = context.applicationContext
        val inspection = FridayInspectionSnapshotProvider.capture(app).toRemoteJson()
        val updateStore = FridayUpdateStateStore(app)
        val progress = updateStore.progressSnapshot()
        val update = progress?.let { progress ->
            progress.phase.toInspectionStatus() to summarizeUpdateStatus(updateStore.lastStatus()).second
        } ?: summarizeUpdateStatus(updateStore.lastStatus())
        val payload = JSONObject()
            .put("schema", DIRECT_SCHEMA)
            .put("captured_at_epoch_ms", System.currentTimeMillis())
            .put("source_revision", ai.friday.assistant.BuildConfig.SOURCE_REVISION.lowercase())
            .put("inspection", inspection)
            .put("update", JSONObject()
                .put("status", update.first)
                .put("target_version_code", updateStore.loadStaged()?.release?.versionCode ?: -1L)
                .put("progress_percent", progress?.percent ?: -1)
                .put("failure_code", update.second))
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_SNAPSHOT_BYTES) {
            "Friday inspection snapshot exceeds the private tunnel size limit."
        }
        val atomic = AtomicFile(destination)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
        return destination
    }

    private fun summarizeUpdateStatus(status: String): Pair<String, String> {
        val value = status.lowercase()
        val state = when {
            value.startsWith("post-update health check passed") -> "healthy"
            value.startsWith("post-update health check failed") -> "failed"
            value.contains("awaiting first-launch continuity verification") ||
                value.contains("packagemanager is installing") ||
                value.contains("update submitted to android packageinstaller") -> "installing"
            value.contains("staged") -> "staged"
            value.contains("up to date") -> "current"
            value.contains("not installed") || value.contains("rejected") ||
                value.contains("update failed") || value.contains("installation failed") || value.contains("check failed") ||
                value.contains("package-manager-timeout") -> "failed"
            else -> "unknown"
        }
        val failure = if (state != "failed") "none" else when {
            value.contains("package-manager-timeout") -> "package_manager_timeout"
            value.contains("timeout") -> "timeout"
            value.contains("signature") || value.contains("certificate") -> "signature"
            value.contains("checksum") || value.contains("sha-256") -> "checksum"
            value.contains("permission") -> "permission"
            value.contains("storage") || value.contains("space") -> "storage"
            value.contains("network") || value.contains("http") -> "network"
            else -> "other"
        }
        return state to failure
    }

    private fun String.toInspectionStatus(): String = when (this) {
        "checking" -> "checking"
        "downloading" -> "downloading"
        "staged" -> "staged"
        "transferring" -> "transferring"
        "installing" -> "installing"
        "awaiting_approval" -> "awaiting_approval"
        "awaiting_health" -> "awaiting_health"
        "healthy" -> "healthy"
        "failed" -> "failed"
        "current" -> "current"
        else -> "unknown"
    }

    const val DIRECT_SCHEMA = "friday-android-direct-inspection-v1"
    private const val MAX_SNAPSHOT_BYTES = 64 * 1024
}
