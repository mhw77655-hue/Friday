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

    fun cleanupStalePartials(
        directory: File,
        nowEpochMs: Long,
        retentionMs: Long = STALE_PARTIAL_RETENTION_MS
    ): Long {
        require(retentionMs > 0L)
        val root = runCatching { directory.canonicalFile }.getOrNull() ?: return 0L
        if (!root.isDirectory || Files.isSymbolicLink(directory.toPath())) return 0L
        var reclaimed = 0L
        val candidates = root.listFiles() ?: return 0L
        candidates.forEach { file ->
            val safeChild = runCatching {
                file.absoluteFile.parentFile == root &&
                    file.canonicalFile.parentFile == root &&
                    !Files.isSymbolicLink(file.toPath()) &&
                    Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                    file.name.matches(Regex("[0-9a-fA-F-]{36}\\.partial"))
            }.getOrDefault(false)
            if (!safeChild) return@forEach
            val age = nowEpochMs - file.lastModified()
            if (age < retentionMs || age < 0L) return@forEach
            val size = file.length().coerceAtLeast(0L)
            if (file.delete()) reclaimed = (reclaimed + size).coerceAtLeast(0L)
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
