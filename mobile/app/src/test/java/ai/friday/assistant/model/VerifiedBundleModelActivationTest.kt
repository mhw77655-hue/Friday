package ai.friday.assistant.model

import ai.friday.assistant.model.storage.ModelBundleFile
import ai.friday.assistant.model.storage.ModelBundleManifest
import ai.friday.assistant.model.storage.ModelBundleManifestValidator
import ai.friday.assistant.model.storage.ModelBundleVault
import java.io.File
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedBundleModelActivationTest {
    private class SelectionStore(private val root: File) : ModelSelectionStore {
        val selections = mutableMapOf<ModelTier, ModelSelectionStore.Selection>()
        override fun importedModelVaultRoot(): File = root
        override fun readSelection(tier: ModelTier): ModelSelectionStore.Selection? = selections[tier]
        override fun writeSelection(tier: ModelTier, selection: ModelSelectionStore.Selection) {
            selections[tier] = selection
        }
    }

    @Test
    fun `verified primary model activates through the existing backend and persists selection`() = runBlocking {
        val temp = createTempDirectory("friday-bundle-activation").toFile()
        try {
            val source = File(temp, "source").apply { mkdirs() }
            val model = File(source, "weights/model.gguf").apply {
                parentFile!!.mkdirs()
                writeBytes("verified-model-weights".toByteArray())
            }
            val tokenizer = File(source, "tokenizer/tokenizer.json").apply {
                parentFile!!.mkdirs()
                writeText("{\"tokenizer\":\"fixture\"}")
            }
            val manifest = manifestFor(model, tokenizer)
            val digest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            val vaultRoot = File(temp, "private-imported-models")
            val vault = ModelBundleVault(vaultRoot, minimumFreeBytes = 0L)
            vault.importDirectory(source, manifest, digest)

            val backend = FakeModelBackend()
            val selectionStore = SelectionStore(vaultRoot)
            val manager = ModelManager(
                context = null,
                scope = CoroutineScope(Dispatchers.Default),
                backend = backend,
                modelSelectionStore = selectionStore,
                resourceGovernor = ResourceGovernor(),
                autoSweep = false
            )

            val handle = manager.loadVerifiedBundleModel(
                bundleVault = vault,
                bundleId = manifest.bundleId,
                trustedManifestSha256 = digest,
                primaryModelRole = "primary_model"
            )

            val expectedModel = File(vaultRoot, "bundles/${manifest.bundleId}/weights/model.gguf").canonicalFile
            assertTrue(backend.isLoaded(handle))
            assertEquals(expectedModel.absolutePath, backend.lastLoadConfig?.modelPath)
            assertEquals(
                ModelSelectionStore.Selection("imported:${manifest.bundleId}", expectedModel.absolutePath),
                selectionStore.readSelection(ModelTier.ON_DEMAND_REASONING)
            )
        } finally {
            temp.deleteRecursively()
        }
    }

    @Test
    fun `untrusted bundle digest is rejected before backend activation`() = runBlocking {
        val temp = createTempDirectory("friday-bundle-untrusted").toFile()
        try {
            val source = File(temp, "source").apply { mkdirs() }
            val model = File(source, "model.gguf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val tokenizer = File(source, "tokenizer.json").apply { writeText("{}") }
            val manifest = manifestFor(model, tokenizer)
            val digest = ModelBundleManifestValidator.sha256(
                ModelBundleManifestValidator.canonicalBytes(manifest)
            )
            val vault = ModelBundleVault(File(temp, "private-imported-models"), minimumFreeBytes = 0L)
            vault.importDirectory(source, manifest, digest)
            val backend = FakeModelBackend()
            val manager = ModelManager(
                context = null,
                scope = CoroutineScope(Dispatchers.Default),
                backend = backend,
                modelSelectionStore = SelectionStore(File(temp, "private-imported-models")),
                resourceGovernor = ResourceGovernor(),
                autoSweep = false
            )

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    manager.loadVerifiedBundleModel(
                        vault, manifest.bundleId, "0".repeat(64), "primary_model"
                    )
                }
            }
            assertEquals(0, backend.loadCount)
            assertNotNull(digest)
        } finally {
            temp.deleteRecursively()
        }
    }

    private fun manifestFor(model: File, tokenizer: File): ModelBundleManifest {
        fun sha(file: File): String = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        return ModelBundleManifest(
            formatVersion = 1,
            bundleId = "bundle-verified",
            architecture = "gguf",
            sourceRepository = "openai/friday-models",
            sourceRevision = "abcdef1234567",
            license = "Apache-2.0",
            files = listOf(
                ModelBundleFile(
                    path = model.toPath().let { model.parentFile.parentFile.toPath().relativize(it).toString().replace(File.separatorChar, '/') },
                    bytes = model.length(),
                    sha256 = sha(model),
                    role = "primary_model"
                ),
                ModelBundleFile(
                    path = tokenizer.toPath().let { tokenizer.parentFile.parentFile.toPath().relativize(it).toString().replace(File.separatorChar, '/') },
                    bytes = tokenizer.length(),
                    sha256 = sha(tokenizer),
                    role = "tokenizer"
                )
            )
        )
    }
}
