package ai.friday.assistant.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FridayStorageUsageInspectorTest {
    @Test
    fun storageJsonDeclaresNestedCategoryTotalsAsNonAdditive() {
        val json = FridayStorageUsageSnapshot(
            appCodeBytes = 1L,
            appDataBytes = 2L,
            appCacheBytes = 3L,
            filesDirBytes = 4L,
            modelVaultBytes = 5L,
            importedModelBytes = 6L,
            modelPartialBytes = 7L,
            voiceModelBytes = 8L,
            diagnosticsBytes = 9L,
            developmentBytes = 10L,
            databaseBytes = 11L,
            sharedPreferencesBytes = 12L,
            noBackupFilesBytes = 16L,
            omniRouteRuntimeBytes = 17L,
            omniRouteDataBytes = 18L,
            omniRouteHomeBytes = 19L,
            omniRouteStagingBytes = 20L,
            omniRouteRuntimeStateBytes = 21L,
            cacheDirectoryBytes = 13L,
            omniRouteTempBytes = 22L,
            omniRouteV8CacheBytes = 23L,
            externalAppFilesBytes = 14L,
            otherFilesDirBytes = 15L,
            scanTruncated = false
        ).toJson()

        assertTrue(json.getBoolean("totals_are_overlapping_not_additive"))
        assertEquals(17L, json.getLong("omniroute_runtime_bytes"))
        assertEquals(16L, json.getLong("no_backup_files_bytes"))
        assertEquals(22L, json.getLong("omniroute_temp_bytes"))
        assertEquals("aggregate_bytes_only_no_paths_or_filenames", json.getString("semantics"))
    }

    @Test
    fun directoryScanCountsNestedRegularFilesWithoutCountingDirectoryEntries() {
        val root = Files.createTempDirectory("friday-storage-scan").toFile()
        File(root, "models/imported").mkdirs()
        File(root, "models/resident.gguf").writeBytes(ByteArray(20))
        File(root, "models/imported/imported.gguf").writeBytes(ByteArray(30))

        val result = FridayStorageUsageInspector.scanDirectory(root)

        assertEquals(50L, result.bytes)
        assertFalse(result.truncated)
        root.deleteRecursively()
    }

    @Test
    fun directoryScanDoesNotFollowSymbolicLinks() {
        val root = Files.createTempDirectory("friday-storage-symlink").toFile()
        val outside = Files.createTempFile("friday-storage-outside", ".bin").toFile()
            .apply { writeBytes(ByteArray(40)) }
        Files.createSymbolicLink(File(root, "linked.bin").toPath(), outside.toPath())
        File(root, "inside.bin").writeBytes(ByteArray(10))

        val result = FridayStorageUsageInspector.scanDirectory(root)

        assertEquals(10L, result.bytes)
        assertFalse(result.truncated)
        root.deleteRecursively()
        outside.delete()
    }

    @Test
    fun missingDirectoryHasZeroUsage() {
        val root = Files.createTempDirectory("friday-storage-missing").toFile()
        val result = FridayStorageUsageInspector.scanDirectory(File(root, "not-created"))

        assertEquals(0L, result.bytes)
        assertFalse(result.truncated)
        root.deleteRecursively()
    }

    @Test
    fun boundedScanReportsTruncationInsteadOfPretendingToBeComplete() {
        val root = Files.createTempDirectory("friday-storage-bounded").toFile()
        repeat(4) { index -> File(root, "f$index").writeBytes(byteArrayOf(1)) }

        val result = FridayStorageUsageInspector.scanDirectory(root, maxEntries = 2)

        assertTrue(result.truncated)
        assertTrue(result.bytes <= 2L)
        root.deleteRecursively()
    }
}
