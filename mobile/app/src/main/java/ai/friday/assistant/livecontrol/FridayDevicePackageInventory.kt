package ai.friday.assistant.livecontrol

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.ScreenBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

/**
 * Background, Shizuku-backed installed-package inventory.
 *
 * This path deliberately does not use AccessibilityService or rootInActiveWindow:
 * package metadata is obtained from the verified PackageManager Binder and can
 * therefore be collected while Friday is not the foreground application.
 */
internal object FridayDevicePackageInventory {
    private const val SCHEMA = "friday-device-package-inventory-v1"
    private const val MAX_PACKAGES = 1_000
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024L
    private const val MAX_PAGE_SIZE = 30
    private const val INVENTORY_DIRECTORY = "friday-live-control"
    private const val INVENTORY_FILE = "device-package-inventory.json"
    private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    suspend fun scan(context: Context): JSONObject = withContext(Dispatchers.IO) {
        // A background Live Control command may arrive immediately after the
        // Android process is recreated, before Application startup has finished
        // rebinding the Shizuku UserService. Re-establish and verify the Binder
        // here rather than treating a transient not-yet-bound state as permanent.
        val bindingStatus = ScreenBridge.ensureVerifiedBinding(context)
        require(
            ScreenBridge.isVerifiedBound &&
                bindingStatus.startsWith("bound · verified Shizuku uid=")
        ) { "shizuku_not_verified" }
        val raw = ScreenBridge.queryInstalledPackageMetadata(includeSystemApps = true)
            ?: throw IllegalStateException("package_manager_inventory_unavailable")
        val response = JSONObject(raw)
        require(response.optString("status") == "verified") { "package_inventory_unverified" }
        require(response.optString("backend") == "ipackage_manager_binder") {
            "package_inventory_backend_untrusted"
        }
        require(response.optString("evidence_scope") == "installed_package_metadata") {
            "package_inventory_scope_invalid"
        }
        val uid = response.optInt("uid", -1)
        require(uid == 0 || uid == 2000) { "package_inventory_identity_untrusted" }
        val metadata = response.optJSONArray("metadata")
            ?: throw IllegalStateException("package_inventory_metadata_missing")
        val count = response.optInt("count", -1)
        require(count in 1..MAX_PACKAGES && metadata.length() == count) {
            "package_inventory_count_mismatch"
        }
        val seen = HashSet<String>(count)
        var systemCount = 0
        var userCount = 0
        for (index in 0 until metadata.length()) {
            val item = metadata.optJSONObject(index) ?: throw IllegalStateException("package_inventory_row_invalid")
            val name = item.optString("package_name")
            require(PACKAGE_NAME.matches(name) && seen.add(name)) { "package_inventory_identity_invalid" }
            if (item.optBoolean("system_app")) systemCount++ else userCount++
        }
        val capturedAt = System.currentTimeMillis()
        val truncated = response.optBoolean("truncated")
        val payload = JSONObject()
            .put("schema", SCHEMA)
            .put("captured_at_epoch_ms", capturedAt)
            .put("backend", "ipackage_manager_binder")
            .put("uid", uid)
            .put("count", count)
            .put("system_count", systemCount)
            .put("user_count", userCount)
            .put("truncated", truncated)
            .put("inventory_sha256", sha256(metadata.toString()))
            .put("metadata", metadata)
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_FILE_BYTES) { "package_inventory_too_large" }
        val destination = inventoryFile(context)
        val atomic = AtomicFile(destination)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
        JSONObject()
            .put("schema", SCHEMA)
            .put("captured_at_epoch_ms", capturedAt)
            .put("backend", "ipackage_manager_binder")
            .put("uid", uid)
            .put("count", count)
            .put("system_count", systemCount)
            .put("user_count", userCount)
            .put("truncated", truncated)
            .put("inventory_sha256", sha256(metadata.toString()))
            .put("pages", (count + MAX_PAGE_SIZE - 1) / MAX_PAGE_SIZE)
            .put("stored_locally", true)
    }

    fun page(context: Context, offset: Int, requestedLimit: Int): JSONObject {
        require(offset >= 0) { "package_inventory_offset_invalid" }
        require(requestedLimit in 1..MAX_PAGE_SIZE) { "package_inventory_limit_invalid" }
        val file = inventoryFile(context)
        require(file.isFile && file.length() in 1..MAX_FILE_BYTES) { "package_inventory_not_scanned" }
        // AtomicFile.openRead() restores the last committed backup after an
        // interrupted write. Reading the base File directly bypasses that
        // recovery guarantee and can expose a partial inventory.
        val atomic = AtomicFile(file)
        val root = atomic.openRead().bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        val metadata = validateStoredInventory(root)
        require(offset <= metadata.length()) { "package_inventory_offset_out_of_range" }
        val end = minOf(metadata.length(), offset + requestedLimit)
        val page = JSONArray()
        for (index in offset until end) page.put(metadata.getJSONObject(index))
        return JSONObject()
            .put("schema", SCHEMA)
            .put("captured_at_epoch_ms", root.optLong("captured_at_epoch_ms"))
            .put("inventory_sha256", root.optString("inventory_sha256"))
            .put("total_count", root.optInt("count"))
            .put("offset", offset)
            .put("returned_count", page.length())
            .put("next_offset", if (end < metadata.length()) end else JSONObject.NULL)
            .put("truncated", root.optBoolean("truncated"))
            .put("packages", page)
    }

    /**
     * Validate the persisted snapshot again before exposing any page. The file
     * is private app storage, but checksum and structural validation prevent a
     * partial/corrupt write from being mistaken for a complete package scan.
     */
    internal fun validateStoredInventory(root: JSONObject): JSONArray {
        require(root.optString("schema") == SCHEMA) { "package_inventory_schema_invalid" }
        require(root.optString("backend") == "ipackage_manager_binder") {
            "package_inventory_backend_untrusted"
        }
        val uid = root.optInt("uid", -1)
        require(uid == 0 || uid == 2000) { "package_inventory_identity_untrusted" }
        val capturedAt = root.optLong("captured_at_epoch_ms", -1L)
        require(capturedAt > 0L) { "package_inventory_timestamp_invalid" }
        require(root.has("truncated") && root.opt("truncated") is Boolean) {
            "package_inventory_truncation_state_invalid"
        }
        val metadata = root.optJSONArray("metadata")
            ?: throw IllegalStateException("package_inventory_metadata_missing")
        val count = root.optInt("count", -1)
        require(count in 1..MAX_PACKAGES && metadata.length() == count) {
            "package_inventory_count_mismatch"
        }
        val expectedDigest = root.optString("inventory_sha256")
        require(expectedDigest.matches(Regex("^[0-9a-f]{64}$")) &&
            sha256(metadata.toString()) == expectedDigest
        ) { "package_inventory_digest_mismatch" }

        val seen = HashSet<String>(count)
        var systemCount = 0
        var userCount = 0
        for (index in 0 until metadata.length()) {
            val item = metadata.optJSONObject(index)
                ?: throw IllegalStateException("package_inventory_row_invalid")
            val name = item.optString("package_name")
            require(PACKAGE_NAME.matches(name) && seen.add(name)) {
                "package_inventory_identity_invalid"
            }
            require(item.has("system_app") && item.opt("system_app") is Boolean) {
                "package_inventory_system_flag_invalid"
            }
            if (item.optBoolean("system_app")) systemCount++ else userCount++
        }
        require(root.optInt("system_count", -1) == systemCount &&
            root.optInt("user_count", -1) == userCount
        ) { "package_inventory_classification_counts_mismatch" }
        return metadata
    }

    /**
     * Resolve storage from Android's trusted filesDir, canonicalizing the
     * platform path first. Some valid Android devices expose filesDir through
     * a canonical alias (for example /data/data -> /data/user/0); comparing
     * that lexical path directly with canonicalFile incorrectly rejects it.
     * The dedicated child and inventory file must still remain non-symlinked
     * direct children of the canonical app-private directory.
     */
    internal fun resolveInventoryFile(filesDirectory: File): File {
        val privateRoot = filesDirectory.canonicalFile
        require(privateRoot.isDirectory) { "package_inventory_private_root_unavailable" }

        val directory = File(privateRoot, INVENTORY_DIRECTORY)
        require(directory.mkdirs() || directory.isDirectory) {
            "package_inventory_storage_unavailable"
        }
        val canonicalDirectory = directory.canonicalFile
        require(
            !Files.isSymbolicLink(directory.toPath()) &&
                canonicalDirectory.parentFile == privateRoot &&
                canonicalDirectory.name == INVENTORY_DIRECTORY
        ) { "package_inventory_storage_invalid" }

        val file = File(canonicalDirectory, INVENTORY_FILE)
        require(
            !Files.isSymbolicLink(file.toPath()) &&
                file.canonicalFile.parentFile == canonicalDirectory
        ) { "package_inventory_file_path_invalid" }
        return file
    }

    private fun inventoryFile(context: Context): File =
        resolveInventoryFile(context.applicationContext.filesDir)

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
