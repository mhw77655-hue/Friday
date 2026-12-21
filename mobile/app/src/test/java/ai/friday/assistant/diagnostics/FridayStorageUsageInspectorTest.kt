package ai.friday.assistant.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FridayStorageUsageInspectorTest {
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
