package ai.friday.assistant.model.storage

import java.io.File
import kotlin.io.path.createTempDirectory
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelBundleVaultTest {
    @Test
    fun `directory import is copied verified promoted and survives vault restart`() = runBlocking {
        val temporary = createTempDirectory("friday-bundle-vault-").toFile()
        try {
            val source = File(temporary, "source").apply { mkdirs() }
            val modelJson = """{"format_version":1,"architecture":"fixture"}"""
            File(source, "model.json").writeText(modelJson)
            val weights = File(source, "weights/base.gguf").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4, 5))
            }
            val manifest = manifest(source, weights)
            val digest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            val vaultRoot = File(temporary, "private-vault")
            val vault = ModelBundleVault(vaultRoot, minimumFreeBytes = 0L)

            val registration = vault.importDirectory(source, manifest, digest)
            assertEquals(manifest.bundleId, registration.manifest.bundleId)
            assertEquals(1, vault.installed().size)
            assertNotNull(vault.verifyRegistered(manifest.bundleId, digest))

            val restarted = ModelBundleVault(vaultRoot, minimumFreeBytes = 0L)
            assertEquals(1, restarted.installed().size)
            assertNotNull(restarted.verifyRegistered(manifest.bundleId, digest))
        } finally {
            temporary.deleteRecursively()
        }
    }

    @Test
    fun `changed source digest is rejected without registering or promoting`() = runBlocking {
        val temporary = createTempDirectory("friday-bundle-reject-").toFile()
        try {
            val source = File(temporary, "source").apply { mkdirs() }
            File(source, "model.json").writeText("""{"format_version":1,"architecture":"fixture"}""")
            val weights = File(source, "weights/base.gguf").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val manifest = manifest(source, weights)
            val digest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            weights.writeBytes(byteArrayOf(9, 9, 9))

            val vaultRoot = File(temporary, "private-vault")
            val vault = ModelBundleVault(vaultRoot, minimumFreeBytes = 0L)
            val failure = runCatching { vault.importDirectory(source, manifest, digest) }
            assertTrue(failure.isFailure)
            assertTrue(vault.installed().isEmpty())
            assertTrue(!File(vaultRoot, "bundles/${manifest.bundleId}").exists())
        } finally {
            temporary.deleteRecursively()
        }
    }

    @Test
    fun `registered bundle cannot be verified with a different trust anchor`() = runBlocking {
        val temporary = createTempDirectory("friday-bundle-anchor-").toFile()
        try {
            val source = File(temporary, "source").apply { mkdirs() }
            File(source, "model.json").writeText("""{"format_version":1,"architecture":"fixture"}""")
            val weights = File(source, "weights/base.gguf").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(6, 7, 8))
            }
            val manifest = manifest(source, weights)
            val digest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            val vault = ModelBundleVault(File(temporary, "private-vault"), minimumFreeBytes = 0L)
            vault.importDirectory(source, manifest, digest)

            val failure = runCatching { vault.verifyRegistered(manifest.bundleId, "0".repeat(64)) }
            assertTrue(failure.isFailure)
        } finally {
            temporary.deleteRecursively()
        }
    }

    private fun manifest(source: File, weights: File): ModelBundleManifest {
        fun record(file: File, path: String, role: String): ModelBundleFile {
            val bytes = file.readBytes()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(bytes).joinToString("") { "%02x".format(it) }
            return ModelBundleFile(path, bytes.size.toLong(), digest, role)
        }
        return ModelBundleManifest(
            formatVersion = 1,
            bundleId = "fixture-bundle",
            architecture = "fixture",
            sourceRepository = "Friday/fixtures",
            sourceRevision = "1234567890abcdef1234567890abcdef12345678",
            license = "Apache-2.0",
            files = listOf(
                record(File(source, "model.json"), "model.json", "model"),
                record(weights, "weights/base.gguf", "weights")
            )
        )
    }
}
