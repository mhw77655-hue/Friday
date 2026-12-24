package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

class ModelImportStoragePolicyTest {
    private fun record(id: String, sha: String, bytes: Long) = ImportedGguf(
        id = id,
        fileName = "$id.gguf",
        architecture = "qwen3",
        displayName = id,
        sha256 = sha,
        bytes = bytes,
        tensorCount = 1L,
        quantizationTypes = listOf(12L)
    )

    @Test
    fun duplicateCandidatesRequireExactDigestAndByteLength() {
        val digest = "a".repeat(64)
        val records = listOf(
            record("same", digest, 100L),
            record("different-digest", "b".repeat(64), 100L),
            record("different-size", digest, 101L)
        )

        assertEquals(
            listOf("same"),
            ModelImportStoragePolicy.matchingImportedCandidates(records, digest, 100L).map { it.id }
        )
    }

    @Test
    fun pinnedCatalogDedupRequiresExactExpectedSizeAndFullSha256() {
        val asset = OfflineModelCatalog.resident
        val digest = requireNotNull(asset.sha256)
        val bytes = requireNotNull(asset.expectedBytes)

        assertTrue(ModelImportStoragePolicy.matchesPinnedAsset(asset, digest, bytes))
        assertTrue(!ModelImportStoragePolicy.matchesPinnedAsset(asset, digest, bytes + 1L))
        assertTrue(!ModelImportStoragePolicy.matchesPinnedAsset(asset, "b".repeat(64), bytes))
        assertTrue(!ModelImportStoragePolicy.matchesPinnedAsset(asset, "invalid", bytes))
    }

    @Test
    fun invalidDigestAndNonPositiveSizeNeverMatch() {
        val records = listOf(record("model", "a".repeat(64), 100L))
        assertTrue(ModelImportStoragePolicy.matchingImportedCandidates(records, "not-a-digest", 100L).isEmpty())
        assertTrue(ModelImportStoragePolicy.matchingImportedCandidates(records, "a".repeat(64), 0L).isEmpty())
    }

    @Test
    fun removesOnlyOldUuidPartialFilesAndReportsReclaimedBytes() {
        val root = Files.createTempDirectory("friday-stale-imports").toFile()
        val stale = File(root, "${UUID.randomUUID()}.partial").apply {
            writeBytes(ByteArray(32))
            setLastModified(1_000L)
        }
        val recent = File(root, "${UUID.randomUUID()}.partial").apply {
            writeBytes(ByteArray(16))
            setLastModified(90_000L)
        }
        val unknown = File(root, "keep.partial").apply {
            writeBytes(ByteArray(8))
            setLastModified(1_000L)
        }

        val reclaimed = ModelImportStoragePolicy.cleanupStalePartials(
            root,
            nowEpochMs = 100_000L,
            retentionMs = 50_000L
        )

        assertEquals(32L, reclaimed)
        assertTrue(!stale.exists())
        assertTrue(recent.exists())
        assertTrue(unknown.exists())
        root.deleteRecursively()
    }

    @Test
    fun doesNotFollowSymlinkPartial() {
        val root = Files.createTempDirectory("friday-stale-import-symlink").toFile()
        val outside = Files.createTempFile("friday-outside", ".partial").toFile().apply {
            writeBytes(ByteArray(12))
            setLastModified(1_000L)
        }
        val link = File(root, "${UUID.randomUUID()}.partial")
        Files.createSymbolicLink(link.toPath(), outside.toPath())

        val reclaimed = ModelImportStoragePolicy.cleanupStalePartials(
            root,
            nowEpochMs = 100_000L,
            retentionMs = 50_000L
        )

        assertEquals(0L, reclaimed)
        assertTrue(link.exists())
        assertEquals(12L, outside.length())
        root.deleteRecursively()
        outside.delete()
    }
}
