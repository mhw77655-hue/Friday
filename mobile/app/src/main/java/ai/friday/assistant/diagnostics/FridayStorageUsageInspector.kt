package ai.friday.assistant.diagnostics

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Aggregate-only app storage inventory. No paths, filenames, model names or
 * user content leave the device. StorageStatsManager reports Android's package
 * totals; bounded directory scans explain the private files contribution.
 */
internal data class FridayStorageUsageSnapshot(
    val appCodeBytes: Long?,
    val appDataBytes: Long?,
    val appCacheBytes: Long?,
    val privateFilesBytes: Long,
    val modelVaultBytes: Long,
    val importedModelBytes: Long,
    val modelPartialBytes: Long,
    val voiceModelBytes: Long,
    val diagnosticsBytes: Long,
    val developmentBytes: Long,
    val databaseBytes: Long,
    val sharedPreferencesBytes: Long,
    val cacheDirectoryBytes: Long,
    val externalAppFilesBytes: Long,
    val otherPrivateFilesBytes: Long,
    val scanTruncated: Boolean
) {
    fun toJson(): JSONObject = JSONObject()
        .put("app_code_bytes", appCodeBytes ?: JSONObject.NULL)
        .put("app_data_bytes", appDataBytes ?: JSONObject.NULL)
        .put("app_cache_bytes", appCacheBytes ?: JSONObject.NULL)
        .put("private_files_bytes", privateFilesBytes)
        .put("model_vault_bytes", modelVaultBytes)
        .put("imported_model_bytes", importedModelBytes)
        .put("model_partial_bytes", modelPartialBytes)
        .put("voice_model_bytes", voiceModelBytes)
        .put("diagnostics_bytes", diagnosticsBytes)
        .put("development_bytes", developmentBytes)
        .put("database_bytes", databaseBytes)
        .put("shared_preferences_bytes", sharedPreferencesBytes)
        .put("cache_directory_bytes", cacheDirectoryBytes)
        .put("external_app_files_bytes", externalAppFilesBytes)
        .put("other_private_files_bytes", otherPrivateFilesBytes)
        .put("scan_truncated", scanTruncated)
        .put("totals_are_overlapping_not_additive", true)
        .put("semantics", "aggregate_bytes_only_no_paths_or_filenames")
}

internal object FridayStorageUsageInspector {
    private const val MAX_ENTRIES = 50_000
    private const val MAX_DEPTH = 16

    fun capture(context: Context): FridayStorageUsageSnapshot {
        val files = context.filesDir
        val private = scanDirectory(files)
        val models = scanDirectory(File(files, "models"))
        val importedRoot = File(files, "models/imported")
        val imported = scanDirectory(importedRoot)
        val partial = scanMatchingFiles(importedRoot) { it.name.matches(Regex("[0-9a-fA-F-]{36}\\.partial")) }
        val voice = scanDirectory(File(files, "voice"))
        val diagnostics = scanDirectory(File(files, "diagnostics"))
        val development = scanDirectory(File(files, "friday-development"))
        val databases = scanDirectory(File(context.applicationInfo.dataDir, "databases"))
        val preferences = scanDirectory(File(context.applicationInfo.dataDir, "shared_prefs"))
        val cache = scanDirectory(context.cacheDir)
        val external = context.getExternalFilesDir(null)?.let(::scanDirectory) ?: ScanResult(0L, false)
        val accounted = listOf(models, voice, diagnostics, development).sumOf { it.bytes }
        val other = (private.bytes - accounted).coerceAtLeast(0L)
        val stats = queryPackageStats(context)
        val truncated = listOf(
            private, models, imported, partial, voice, diagnostics, development,
            databases, preferences, cache, external
        ).any { it.truncated }
        return FridayStorageUsageSnapshot(
            appCodeBytes = stats?.appBytes,
            appDataBytes = stats?.dataBytes,
            appCacheBytes = stats?.cacheBytes,
            privateFilesBytes = private.bytes,
            modelVaultBytes = models.bytes,
            importedModelBytes = imported.bytes,
            modelPartialBytes = partial.bytes,
            voiceModelBytes = voice.bytes,
            diagnosticsBytes = diagnostics.bytes,
            developmentBytes = development.bytes,
            databaseBytes = databases.bytes,
            sharedPreferencesBytes = preferences.bytes,
            cacheDirectoryBytes = cache.bytes,
            externalAppFilesBytes = external.bytes,
            otherPrivateFilesBytes = other,
            scanTruncated = truncated
        )
    }

    internal data class ScanResult(val bytes: Long, val truncated: Boolean)

    internal fun scanDirectory(root: File, maxEntries: Int = MAX_ENTRIES, maxDepth: Int = MAX_DEPTH): ScanResult {
        if (!root.exists() || Files.isSymbolicLink(root.toPath()) || !root.isDirectory) {
            return ScanResult(0L, false)
        }
        val canonicalRoot = runCatching { root.canonicalFile }.getOrNull() ?: return ScanResult(0L, true)
        val pending = ArrayDeque<Pair<File, Int>>()
        pending.add(canonicalRoot to 0)
        var bytes = 0L
        var visited = 0
        var truncated = false
        while (pending.isNotEmpty()) {
            val (directory, depth) = pending.removeLast()
            val children = directory.listFiles()
            if (children == null) {
                truncated = true
                continue
            }
            for (child in children) {
                visited++
                if (visited > maxEntries) {
                    truncated = true
                    return ScanResult(bytes, truncated)
                }
                if (Files.isSymbolicLink(child.toPath())) continue
                val canonical = runCatching { child.canonicalFile }.getOrNull()
                if (canonical == null) {
                    truncated = true
                    continue
                }
                if (!canonical.toPath().startsWith(canonicalRoot.toPath())) continue
                when {
                    child.isDirectory -> {
                        if (depth >= maxDepth) truncated = true
                        else pending.add(child to depth + 1)
                    }
                    child.isFile -> bytes = (bytes + child.length().coerceAtLeast(0L)).coerceAtLeast(0L)
                }
            }
        }
        return ScanResult(bytes, truncated)
    }

    private fun scanMatchingFiles(root: File, predicate: (File) -> Boolean): ScanResult {
        if (!root.exists() || Files.isSymbolicLink(root.toPath()) || !root.isDirectory) {
            return ScanResult(0L, false)
        }
        val children = root.listFiles() ?: return ScanResult(0L, true)
        var bytes = 0L
        children.take(MAX_ENTRIES).forEach { file ->
            if (!Files.isSymbolicLink(file.toPath()) &&
                Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                predicate(file)
            ) {
                bytes = (bytes + file.length().coerceAtLeast(0L)).coerceAtLeast(0L)
            }
        }
        return ScanResult(bytes, children.size > MAX_ENTRIES)
    }

    private data class PackageStats(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long)

    private fun queryPackageStats(context: Context): PackageStats? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        // Android documents package storage queries as potentially slow.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return null
        return runCatching {
            val manager = context.getSystemService(StorageStatsManager::class.java)
            val stats = manager.queryStatsForPackage(
                StorageManager.UUID_DEFAULT,
                context.packageName,
                Process.myUserHandle()
            )
            PackageStats(
                appBytes = stats.appBytes.coerceAtLeast(0L),
                dataBytes = stats.dataBytes.coerceAtLeast(0L),
                cacheBytes = stats.cacheBytes.coerceAtLeast(0L)
            )
        }.getOrNull()
    }
}
