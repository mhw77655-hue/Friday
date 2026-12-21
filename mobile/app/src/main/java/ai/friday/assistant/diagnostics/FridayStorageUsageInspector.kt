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
    val filesDirBytes: Long,
    val modelVaultBytes: Long,
    val importedModelBytes: Long,
    val modelPartialBytes: Long,
    val voiceModelBytes: Long,
    val diagnosticsBytes: Long,
    val developmentBytes: Long,
    val databaseBytes: Long,
    val sharedPreferencesBytes: Long,
    val noBackupFilesBytes: Long,
    val omniRouteRuntimeBytes: Long,
    val omniRouteDataBytes: Long,
    val omniRouteHomeBytes: Long,
    val omniRouteStagingBytes: Long,
    val omniRouteRuntimeStateBytes: Long,
    val cacheDirectoryBytes: Long,
    val omniRouteTempBytes: Long,
    val omniRouteV8CacheBytes: Long,
    val externalAppFilesBytes: Long,
    val otherFilesDirBytes: Long,
    val scanTruncated: Boolean
) {
    fun toJson(): JSONObject = JSONObject()
        .put("app_code_bytes", appCodeBytes ?: JSONObject.NULL)
        .put("app_data_bytes", appDataBytes ?: JSONObject.NULL)
        .put("app_cache_bytes", appCacheBytes ?: JSONObject.NULL)
        .put("files_dir_bytes", filesDirBytes)
        .put("model_vault_bytes", modelVaultBytes)
        .put("imported_model_bytes", importedModelBytes)
        .put("model_partial_bytes", modelPartialBytes)
        .put("voice_model_bytes", voiceModelBytes)
        .put("diagnostics_bytes", diagnosticsBytes)
        .put("development_bytes", developmentBytes)
        .put("database_bytes", databaseBytes)
        .put("shared_preferences_bytes", sharedPreferencesBytes)
        .put("no_backup_files_bytes", noBackupFilesBytes)
        .put("omniroute_runtime_bytes", omniRouteRuntimeBytes)
        .put("omniroute_data_bytes", omniRouteDataBytes)
        .put("omniroute_home_bytes", omniRouteHomeBytes)
        .put("omniroute_staging_bytes", omniRouteStagingBytes)
        .put("omniroute_runtime_state_bytes", omniRouteRuntimeStateBytes)
        .put("cache_directory_bytes", cacheDirectoryBytes)
        .put("omniroute_temp_bytes", omniRouteTempBytes)
        .put("omniroute_v8_cache_bytes", omniRouteV8CacheBytes)
        .put("external_app_files_bytes", externalAppFilesBytes)
        .put("other_files_dir_bytes", otherFilesDirBytes)
        .put("scan_truncated", scanTruncated)
        .put("totals_are_overlapping_not_additive", true)
        .put("semantics", "aggregate_bytes_only_no_paths_or_filenames")
}

internal object FridayStorageUsageInspector {
    private const val MAX_ENTRIES = 50_000
    private const val MAX_DEPTH = 16

    fun capture(context: Context): FridayStorageUsageSnapshot {
        val files = context.filesDir
        val filesDir = scanDirectory(files)
        val models = scanDirectory(File(files, "models"))
        val importedRoot = File(files, "models/imported")
        val imported = scanDirectory(importedRoot)
        val partial = scanMatchingFiles(importedRoot) { it.name.matches(Regex("[0-9a-fA-F-]{36}\\.partial")) }
        val voice = scanDirectory(File(files, "voice"))
        val diagnostics = scanDirectory(File(files, "diagnostics"))
        val development = scanDirectory(File(files, "friday-development"))
        val databases = scanDirectory(File(context.applicationInfo.dataDir, "databases"))
        val preferences = scanDirectory(File(context.applicationInfo.dataDir, "shared_prefs"))
        val noBackupRoot = context.noBackupFilesDir
        val noBackup = scanDirectory(noBackupRoot)
        val omniRuntime = scanDirectory(File(noBackupRoot, "omniroute-runtime"))
        val omniData = scanDirectory(File(noBackupRoot, "omniroute-data"))
        val omniHome = scanDirectory(File(noBackupRoot, "omniroute-home"))
        val omniStaging = scanDirectory(File(noBackupRoot, "omniroute-runtime-staging"))
        val omniState = scanMatchingFiles(noBackupRoot) { it.name == "omniroute-runtime-state.json" }
        val cacheRoot = context.cacheDir
        val cache = scanDirectory(cacheRoot)
        val omniTemp = scanDirectory(File(cacheRoot, "omniroute-tmp"))
        val omniV8Cache = scanDirectory(File(cacheRoot, "omniroute-v8-cache"))
        val external = context.getExternalFilesDir(null)?.let(::scanDirectory) ?: ScanResult(0L, false)
        val accounted = listOf(models, voice, diagnostics, development).sumOf { it.bytes }
        val other = (filesDir.bytes - accounted).coerceAtLeast(0L)
        val stats = queryPackageStats(context)
        val truncated = listOf(
            filesDir, models, imported, partial, voice, diagnostics, development,
            databases, preferences, noBackup, omniRuntime, omniData, omniHome,
            omniStaging, omniState, cache, omniTemp, omniV8Cache, external
        ).any { it.truncated }
        return FridayStorageUsageSnapshot(
            appCodeBytes = stats?.appBytes,
            appDataBytes = stats?.dataBytes,
            appCacheBytes = stats?.cacheBytes,
            filesDirBytes = filesDir.bytes,
            modelVaultBytes = models.bytes,
            importedModelBytes = imported.bytes,
            modelPartialBytes = partial.bytes,
            voiceModelBytes = voice.bytes,
            diagnosticsBytes = diagnostics.bytes,
            developmentBytes = development.bytes,
            databaseBytes = databases.bytes,
            sharedPreferencesBytes = preferences.bytes,
            noBackupFilesBytes = noBackup.bytes,
            omniRouteRuntimeBytes = omniRuntime.bytes,
            omniRouteDataBytes = omniData.bytes,
            omniRouteHomeBytes = omniHome.bytes,
            omniRouteStagingBytes = omniStaging.bytes,
            omniRouteRuntimeStateBytes = omniState.bytes,
            cacheDirectoryBytes = cache.bytes,
            omniRouteTempBytes = omniTemp.bytes,
            omniRouteV8CacheBytes = omniV8Cache.bytes,
            externalAppFilesBytes = external.bytes,
            otherFilesDirBytes = other,
            scanTruncated = truncated
        )
    }

    internal data class ScanResult(val bytes: Long, val truncated: Boolean)

    internal fun scanDirectory(root: File, maxEntries: Int = MAX_ENTRIES, maxDepth: Int = MAX_DEPTH): ScanResult {
        if (!root.exists() || Files.isSymbolicLink(root.toPath()) ||
            !Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS)
        ) {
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
            val children = runCatching { Files.newDirectoryStream(directory.toPath()) }.getOrNull()
            if (children == null) {
                truncated = true
                continue
            }
            try {
                children.use { entries ->
                    for (entry in entries) {
                        visited++
                        if (visited > maxEntries) {
                            truncated = true
                            return ScanResult(bytes, truncated)
                        }
                        if (Files.isSymbolicLink(entry)) continue
                        val canonical = runCatching { entry.toFile().canonicalFile }.getOrNull()
                        if (canonical == null) {
                            truncated = true
                            continue
                        }
                        if (!canonical.toPath().startsWith(canonicalRoot.toPath())) continue
                        when {
                            Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS) -> {
                                if (depth >= maxDepth) truncated = true
                                else pending.add(entry.toFile() to depth + 1)
                            }
                            Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS) ->
                                bytes = (bytes + runCatching { Files.size(entry) }.getOrDefault(0L).coerceAtLeast(0L))
                                    .coerceAtLeast(0L)
                        }
                    }
                }
            } catch (_: Exception) {
                truncated = true
            }
        }
        return ScanResult(bytes, truncated)
    }

    private fun scanMatchingFiles(root: File, predicate: (File) -> Boolean): ScanResult {
        if (!root.exists() || Files.isSymbolicLink(root.toPath()) ||
            !Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS)
        ) {
            return ScanResult(0L, false)
        }
        val children = runCatching { Files.newDirectoryStream(root.toPath()) }.getOrNull()
            ?: return ScanResult(0L, true)
        var bytes = 0L
        var visited = 0
        var truncated = false
        try {
            children.use { entries ->
                for (entry in entries) {
                    visited++
                    if (visited > MAX_ENTRIES) {
                        truncated = true
                        break
                    }
                    val file = entry.toFile()
                    if (!Files.isSymbolicLink(entry) &&
                        Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS) &&
                        predicate(file)
                    ) {
                        bytes = (bytes + runCatching { Files.size(entry) }.getOrDefault(0L).coerceAtLeast(0L))
                            .coerceAtLeast(0L)
                    }
                }
            }
        } catch (_: Exception) {
            truncated = true
        }
        return ScanResult(bytes, truncated)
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
