package ai.friday.assistant.model.storage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ModelBundleDirectoryVerifierTest {
    private fun createBundle(root: File): ModelBundleManifest {
        val model = File(root, "model.json").apply {
            parentFile?.mkdirs()
            writeText("""{"architecture":"edge0_35b"}""")
        }
        val weights = File(root, "weights/00001.gguf").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(4096) { (it % 251).toByte() })
        }
        fun digest(file: File) = ModelBundleManifestValidator.sha256(file.readBytes())
        return ModelBundleManifest(
            formatVersion = 1,
            bundleId = "edge0-35b",
            architecture = "edge0_35b",
            sourceRepository = "Edge0-AI/Edge0",
            sourceRevision = "4d83fa7af351ca6bad4510b4612b2b7610202b54",
            license = "Apache-2.0",
            files = listOf(
                ModelBundleFile("model.json", model.length(), digest(model), "metadata"),
                ModelBundleFile("weights/00001.gguf", weights.length(), digest(weights), "weights")
            )
        )
    }

    private fun trusted(manifest: ModelBundleManifest) =
        ModelBundleManifestValidator.sha256(ModelBundleManifestValidator.canonicalBytes(manifest))

    @Test
    fun `verifies exact directory and streams every file digest`() = runBlocking {
        val root = Files.createTempDirectory("friday-bundle-valid").toFile()
        try {
            val manifest = createBundle(root)
            var progress = 0L
            val result = ModelBundleDirectoryVerifier.verify(root, manifest, trusted(manifest)) { done, _ ->
                progress = done
            }
            assertEquals(2, result.files.size)
            assertEquals(manifest.files.sumOf { it.bytes }, progress)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects modified bytes after manifest validation`() = runBlocking {
        val root = Files.createTempDirectory("friday-bundle-corrupt").toFile()
        try {
            val manifest = createBundle(root)
            val target = File(root, "weights/00001.gguf")
            java.io.RandomAccessFile(target, "rw").use { file ->
                file.seek(0L)
                file.writeByte((file.readByte().toInt() xor 0x7F) and 0xFF)
            }
            assertRejected {
                runBlocking { ModelBundleDirectoryVerifier.verify(root, manifest, trusted(manifest)) }
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects unexpected directory files`() = runBlocking {
        val root = Files.createTempDirectory("friday-bundle-extra").toFile()
        try {
            val manifest = createBundle(root)
            File(root, "unexpected.bin").writeText("extra")
            assertRejected {
                runBlocking { ModelBundleDirectoryVerifier.verify(root, manifest, trusted(manifest)) }
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects hard links even when both paths appear in the manifest`() = runBlocking {
        val root = Files.createTempDirectory("friday-bundle-hardlink").toFile()
        try {
            val manifest = createBundle(root)
            val original = File(root, "weights/00001.gguf")
            val alias = File(root, "weights/00002.gguf")
            Files.createLink(alias.toPath(), original.toPath())
            val originalRecord = manifest.files.first { it.path == "weights/00001.gguf" }
            val withAlias = manifest.copy(
                files = manifest.files + originalRecord.copy(path = "weights/00002.gguf")
            )
            assertRejected {
                runBlocking {
                    ModelBundleDirectoryVerifier.verify(root, withAlias, trusted(withAlias))
                }
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects symbolic links without following them`() = runBlocking {
        val root = Files.createTempDirectory("friday-bundle-link").toFile()
        try {
            val manifest = createBundle(root)
            val outside = Files.createTempFile("friday-outside", ".bin")
            val link = root.toPath().resolve("weights/outside-link")
            try {
                Files.createSymbolicLink(link, outside)
                assertRejected {
                    runBlocking { ModelBundleDirectoryVerifier.verify(root, manifest, trusted(manifest)) }
                }
            } finally {
                Files.deleteIfExists(link)
                Files.deleteIfExists(outside)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected bundle directory verification to reject the input.")
        } catch (_: IllegalArgumentException) {
            assertTrue(true)
        }
    }
}
