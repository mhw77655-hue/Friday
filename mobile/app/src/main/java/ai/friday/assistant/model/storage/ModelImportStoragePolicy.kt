package ai.friday.assistant.model.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Bounded cleanup and deduplication rules for the private imported-model vault.
 * Only UUID-named partials older than the retention window are eligible for
 * cleanup; symlinks, directories and unknown files are never touched.
 */
internal object ModelImportStoragePolicy {
    const val STALE_PARTIAL_RETENTION_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_PARTIAL_CLEANUP_ENTRIES = 50_000

    fun cleanupStalePartials(
        directory: File,
        nowEpochMs: Long,
        retentionMs: Long = STALE_PARTIAL_RETENTION_MS
    ): Long {
        require(retentionMs > 0L)
        val root = runCatching { directory.canonicalFile }.getOrNull() ?: return 0L
        if (!root.isDirectory || Files.isSymbolicLink(directory.toPath())) return 0L
        var reclaimed = 0L
        val candidates = runCatching { Files.newDirectoryStream(root.toPath()) }.getOrNull() ?: return 0L
        try {
            candidates.use { entries ->
                var visited = 0
                for (entry in entries) {
                    visited++
                    if (visited > MAX_PARTIAL_CLEANUP_ENTRIES) break
                    val file = entry.toFile()
                    val safeChild = runCatching {
                        file.absoluteFile.parentFile == root &&
                            file.canonicalFile.parentFile == root &&
                            !Files.isSymbolicLink(entry) &&
                            Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS) &&
                            file.name.matches(Regex("[0-9a-fA-F-]{36}\\.partial"))
                    }.getOrDefault(false)
                    if (!safeChild) continue
                    val age = nowEpochMs - file.lastModified()
                    if (age < retentionMs || age < 0L) continue
                    val size = runCatching { Files.size(entry) }.getOrDefault(0L).coerceAtLeast(0L)
                    if (file.delete()) reclaimed = (reclaimed + size).coerceAtLeast(0L)
                }
            }
        } catch (_: Exception) {
            // Cleanup is best-effort. Import remains available when the directory
            // cannot be enumerated; no unknown file is removed.
        }
        return reclaimed
    }


    fun matchesPinnedAsset(asset: OfflineModelAsset, sha256: String, bytes: Long): Boolean {
        val expected = asset.sha256 ?: return false
        return bytes > 0L &&
            asset.expectedBytes == bytes &&
            expected.matches(Regex("[0-9a-fA-F]{64}")) &&
            expected.equals(sha256, ignoreCase = true)
    }

    fun matchingImportedCandidates(
        records: List<ImportedGguf>,
        sha256: String,
        bytes: Long
    ): List<ImportedGguf> {
        if (!sha256.matches(Regex("[0-9a-fA-F]{64}")) || bytes <= 0L) return emptyList()
        return records.filter {
            it.bytes == bytes && it.sha256.equals(sha256, ignoreCase = true)
        }
    }
}
