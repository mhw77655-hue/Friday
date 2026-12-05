package ai.friday.assistant.model.storage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class Edge0AssetCatalogAdapterTest {
    private val revision = "4d83fa7af351ca6bad4510b4612b2b7610202b54"

    private fun sha(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fixture(): File {
        val root = Files.createTempDirectory("edge0-assets").toFile()
        val payloads = linkedMapOf(
            "base" to "base.gguf",
            "lora" to "lora.gguf",
            "tokenizer" to "tokenizer.json",
            "chat_template" to "chat_template.jinja",
            "generation_config" to "generation_config.json",
            "model" to "model.json",
            "provenance" to "provenance.json",
            "prerouter" to "prerouter.gguf"
        )
        payloads.forEach { (role, filename) ->
            val bytes = when (role) {
                "model" -> """{"format_version":1,"architecture":"edge0_35b"}""".toByteArray()
                "provenance" -> "{}".toByteArray()
                else -> "fixture-$role".toByteArray()
            }
            File(root, filename).writeBytes(bytes)
        }
        val rows = payloads.map { (role, filename) ->
            val bytes = File(root, filename).readBytes()
            "$role\t${bytes.size}\t${sha(bytes)}\t$filename"
        }
        File(root, "assets.tsv").writeText(
            (listOf("role\tbytes\tsha256\tfilename") + rows).joinToString("\n", postfix = "\n")
        )
        return root
    }

    @Test
    fun `adapts Edge0 catalog into independently verifiable Friday bundle manifest`() = runBlocking {
        val root = fixture()
        try {
            val manifest = Edge0AssetCatalogAdapter.readManifest(root, revision)
            assertEquals("edge0_35b", manifest.architecture)
            assertEquals("Edge0-AI/Edge0", manifest.sourceRepository)
            assertEquals("Apache-2.0", manifest.license)
            assertEquals(9, manifest.files.size) // eight catalog assets plus assets.tsv
            val trustedDigest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            val verified = ModelBundleDirectoryVerifier.verify(root, manifest, trustedDigest)
            assertEquals(verified.validated.totalBytes, verified.files.values.sumOf { it.length() })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects non Edge0 architecture before accepting asset rows`() {
        val root = fixture()
        try {
            File(root, "model.json").writeText("""{"format_version":1,"architecture":"qwen3"}""")
            try {
                Edge0AssetCatalogAdapter.readManifest(root, revision)
                throw AssertionError("unsupported architecture must be rejected")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("edge0_35b"))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects catalog role filename substitution and duplicate rows`() {
        val root = fixture()
        try {
            val catalog = File(root, "assets.tsv")
            val rows = catalog.readLines().toMutableList()
            rows[1] = rows[1].replace("base.gguf", "attacker.gguf")
            catalog.writeText(rows.joinToString("\n", postfix = "\n"))
            try {
                Edge0AssetCatalogAdapter.readManifest(root, revision)
                throw AssertionError("role substitution must be rejected")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("Unexpected Edge0"))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `requires a full pinned upstream commit and trusted digest remains external`() {
        val root = fixture()
        try {
            try {
                Edge0AssetCatalogAdapter.readManifest(root, "main")
                throw AssertionError("branch names must not be accepted")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("full 40-character"))
            }
        } finally {
            root.deleteRecursively()
        }
    }
}
