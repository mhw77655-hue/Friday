package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelBundleManifestValidatorTest {
    private fun manifest() = ModelBundleManifest(
        formatVersion = 1,
        bundleId = "edge0-35b",
        architecture = "edge0_35b",
        sourceRepository = "Edge0-AI/Edge0",
        sourceRevision = "4d83fa7af351ca6bad4510b4612b2b7610202b54",
        license = "Apache-2.0",
        files = listOf(
            ModelBundleFile("model.json", 10, "a".repeat(64), "metadata"),
            ModelBundleFile("weights/00001.gguf", 20, "b".repeat(64), "weights"),
            ModelBundleFile("weights/00002.gguf", 30, "c".repeat(64), "weights")
        )
    )

    private fun trustedDigest(value: ModelBundleManifest = manifest()) =
        ModelBundleManifestValidator.sha256(ModelBundleManifestValidator.canonicalBytes(value))

    private fun entries() = listOf(
        BundleArchiveEntry("model.json", BundleArchiveEntryType.REGULAR_FILE),
        BundleArchiveEntry("weights", BundleArchiveEntryType.DIRECTORY),
        BundleArchiveEntry("weights/00001.gguf", BundleArchiveEntryType.REGULAR_FILE),
        BundleArchiveEntry("weights/00002.gguf", BundleArchiveEntryType.REGULAR_FILE)
    )

    @Test
    fun `accepts exact file set and independently pinned manifest`() {
        val validated = ModelBundleManifestValidator.validate(manifest(), entries(), trustedDigest())
        assertEquals(60L, validated.totalBytes)
        assertEquals(3, validated.filesByPath.size)
        assertEquals(trustedDigest(), validated.canonicalManifestSha256)
    }

    @Test
    fun `canonical digest is independent of manifest file order`() {
        val original = manifest()
        val reversed = original.copy(files = original.files.reversed())
        assertEquals(trustedDigest(original), trustedDigest(reversed))
    }

    @Test
    fun `rejects an archive self declared manifest without a trusted anchor`() {
        assertRejected {
            ModelBundleManifestValidator.validate(manifest(), entries(), "")
        }
    }

    @Test
    fun `rejects manifest digest mismatch`() {
        assertRejected {
            ModelBundleManifestValidator.validate(manifest(), entries(), "0".repeat(64))
        }
    }

    @Test
    fun `rejects traversal and absolute paths`() {
        listOf("../escape", "weights/../../escape", "/absolute", "C:/absolute", "weights\\escape")
            .forEach { unsafe ->
                val bad = manifest().copy(files = manifest().files + ModelBundleFile(unsafe, 1, "d".repeat(64), "weights"))
                assertRejected { ModelBundleManifestValidator.validate(bad, entries(), trustedDigest(bad)) }
            }
    }

    @Test
    fun `rejects duplicate and case folded paths`() {
        val duplicate = manifest().copy(files = manifest().files + manifest().files.first().copy(path = "MODEL.JSON"))
        assertRejected {
            ModelBundleManifestValidator.validate(duplicate, entries(), trustedDigest(duplicate))
        }
    }

    @Test
    fun `rejects links and special archive entries`() {
        listOf(BundleArchiveEntryType.SYMLINK, BundleArchiveEntryType.HARDLINK, BundleArchiveEntryType.SPECIAL)
            .forEach { type ->
                val badEntries = entries() + BundleArchiveEntry("weights/link", type)
                assertRejected {
                    ModelBundleManifestValidator.validate(manifest(), badEntries, trustedDigest())
                }
            }
    }

    @Test
    fun `rejects missing or unexpected files`() {
        val missing = entries().filterNot { it.path == "weights/00002.gguf" }
        assertRejected { ModelBundleManifestValidator.validate(manifest(), missing, trustedDigest()) }
        val extra = entries() + BundleArchiveEntry("surprise.bin", BundleArchiveEntryType.REGULAR_FILE)
        assertRejected { ModelBundleManifestValidator.validate(manifest(), extra, trustedDigest()) }
    }

    @Test
    fun `rejects non positive sizes and malformed digests`() {
        val badSize = manifest().copy(files = manifest().files.mapIndexed { i, file ->
            if (i == 0) file.copy(bytes = 0) else file
        })
        assertRejected { ModelBundleManifestValidator.validate(badSize, entries(), trustedDigest(badSize)) }
        val badHash = manifest().copy(files = manifest().files.mapIndexed { i, file ->
            if (i == 0) file.copy(sha256 = "not-a-hash") else file
        })
        assertRejected { ModelBundleManifestValidator.validate(badHash, entries(), trustedDigest(badHash)) }
    }

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected bundle validation to reject the input.")
        } catch (_: IllegalArgumentException) {
            assertTrue(true)
        } catch (_: ArithmeticException) {
            assertFalse("overflow must not be accepted", true)
        }
    }
}
