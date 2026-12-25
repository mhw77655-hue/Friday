package ai.friday.assistant.model.storage

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.FridayApplication
import ai.friday.assistant.operations.ManagedOperationPhase
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineModelLibraryInstrumentedTest {

    @Test
    fun modelScreenAndInspectorResolveTheSameProcessWideImporter() {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val screenImporter = OfflineModelLibrary.shared(context)
        val inspectorImporter = OfflineModelLibrary.shared(context)
        org.junit.Assert.assertSame(screenImporter, inspectorImporter)
    }

    @Test
    fun localGgufImportVerifiesDigestAndStoresPrivatelyWithoutNetworkUrl() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val source = File(context.cacheDir, "friday-local-import-test.gguf")
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4)
        source.writeBytes(bytes)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val asset = OfflineModelAsset(
            id = "local-import-test",
            displayName = "Local import test",
            repository = "local-test",
            revision = "test",
            filename = "local-import-test.gguf",
            license = "test",
            description = "Instrumentation fixture",
            expectedMinimumBytes = bytes.size.toLong(),
            resident = true,
            sha256 = digest
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        try {
            val installed = withTimeout(15_000) { library.importFromUri(Uri.fromFile(source), asset) }
            assertTrue(installed.isFile)
            assertEquals(File(context.filesDir, "models/local-import-test.gguf").canonicalFile, installed.canonicalFile)
            assertTrue(library.isInstalled(asset))
            assertTrue(library.isVerifiedInstalled(asset))
            assertEquals(bytes.size.toLong(), installed.length())
            assertEquals(OfflineModelInstallPhase.COMPLETE, library.state.value.phase)
            assertEquals(ManagedOperationPhase.SUCCEEDED, library.operationState.value.phase)
            assertEquals(installed.length(), library.state.value.importedBytes)
            assertEquals(installed.length(), library.state.value.expectedBytes)

            // Reopening an already-installed model must not reacquire the vault mutex.
            val reused = withTimeout(5_000) { library.importFromUri(Uri.fromFile(source), asset) }
            assertEquals(installed.canonicalFile, reused.canonicalFile)
            assertTrue(library.isInstalled(asset))

            try {
                library.importFromUri(Uri.parse("https://example.invalid/model.gguf"), asset)
                throw AssertionError("Network URLs must be rejected by the local model library.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("local document"))
            }
        } finally {
            library.remove(asset)
            source.delete()
        }
        assertFalse(library.isInstalled(asset))
    }

    @Test
    fun nativeArtifactPathStaysPrivateAndUnverifiedFilesAreNeverAccepted() {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val asset = OfflineModelAsset(
            id = "native-artifact-path-test",
            displayName = "Native artifact path test",
            repository = "local-test",
            revision = "test",
            filename = "native-artifact-path-test.gguf",
            license = "test",
            description = "Native artifact path guard fixture",
            expectedMinimumBytes = 8L,
            resident = true,
            sha256 = "1".repeat(64),
            expectedBytes = 8L,
            nativeArtifactSha256 = "2".repeat(64),
            nativeArtifactBytes = 16L
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        val native = library.nativeArtifactFile(asset)
        val privateRoot = File(context.filesDir, "models").canonicalFile
        assertTrue(native.canonicalPath.startsWith(privateRoot.path + File.separator))
        assertFalse(library.isVerifiedNativeArtifact(asset))
        native.parentFile?.mkdirs()
        native.writeBytes(ByteArray(16))
        try {
            assertFalse("A matching file length without a verified GGUF source/marker is not proof.",
                library.isVerifiedNativeArtifact(asset))
        } finally {
            assertTrue(library.remove(asset))
        }
        assertFalse(native.exists())
        assertFalse(File(context.filesDir, "models/" + asset.filename + ".asmbin.verified").exists())
    }

    @Test
    fun unsafeCatalogFilenameCannotEscapePrivateModelVault() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val outside = File(context.filesDir, "friday-path-guard-preserve.txt")
        outside.writeText("keep-this-file")
        val asset = OfflineModelAsset(
            id = "unsafe-path-test",
            displayName = "Unsafe path fixture",
            repository = "local-test",
            revision = "test",
            filename = "../friday-path-guard-preserve.txt",
            license = "test",
            description = "Path traversal regression fixture",
            expectedMinimumBytes = 4L,
            resident = true,
            sha256 = "0".repeat(64)
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        try {
            try {
                library.importFromUri(Uri.fromFile(outside), asset)
                throw AssertionError("A model filename must not escape the private vault.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("filename"))
            }
            assertEquals("keep-this-file", outside.readText())
            assertFalse(File(context.filesDir, outside.name + ".importing").exists())

            try {
                library.downloadPinnedAsset(asset, ownerConfirmed = true)
                throw AssertionError("A download filename must not escape the private vault.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("filename"))
            }
            assertEquals("keep-this-file", outside.readText())
            assertFalse(File(context.filesDir, outside.name + ".downloading").exists())

            try {
                library.remove(asset)
                throw AssertionError("Removal must not follow an unsafe model filename.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("filename"))
            }
            assertEquals("keep-this-file", outside.readText())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun startupReconciliationFindsPromotedModelWithoutRepeatingImport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 7, 6, 5, 4)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val asset = OfflineModelAsset(
            id = "startup-vault-recovery",
            displayName = "Startup vault recovery fixture",
            repository = "local-test",
            revision = "test",
            filename = "startup-vault-recovery.gguf",
            license = "test",
            description = "Startup reconciliation fixture",
            expectedMinimumBytes = bytes.size.toLong(),
            resident = false,
            sha256 = digest
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        val target = library.installedFile(asset)
        target.parentFile?.mkdirs()
        target.writeBytes(bytes) // The previous process completed the large copy but died before registration.
        try {
            assertFalse(library.isInstalled(asset))
            val discovered = library.reconcileInstalledModels(listOf(asset))
            assertTrue("Startup reconciliation must discover the already-copied model", asset in discovered)
            assertTrue(library.isInstalled(asset))
            assertEquals(OfflineModelInstallPhase.COMPLETE, library.state.value.phase)
            assertEquals(target.absolutePath, library.state.value.installedPath)
        } finally {
            library.remove(asset)
        }
    }

    @Test
    fun recoversPromotedModelWhenVerifiedMarkerWasNotCommitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val source = File(context.cacheDir, "friday-recovery-source.gguf")
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 4, 3, 2, 1)
        source.writeBytes(bytes)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val asset = OfflineModelAsset(
            id = "local-import-recovery",
            displayName = "Promoted-file recovery fixture",
            repository = "local-test",
            revision = "test",
            filename = "local-import-recovery.gguf",
            license = "test",
            description = "Recovery fixture",
            expectedMinimumBytes = bytes.size.toLong(),
            resident = false,
            sha256 = digest
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        val target = library.installedFile(asset)
        target.parentFile?.mkdirs()
        target.writeBytes(bytes) // Simulate process death after model promotion, before marker commit.
        try {
            assertFalse(library.isInstalled(asset))
            val recovered = library.importFromUri(Uri.fromFile(source), asset)
            assertEquals(target.canonicalFile, recovered.canonicalFile)
            assertTrue("Recovered file must be discoverable as installed", library.isInstalled(asset))
            assertEquals(OfflineModelInstallPhase.COMPLETE, library.state.value.phase)
            assertEquals(ManagedOperationPhase.SUCCEEDED, library.operationState.value.phase)
            assertEquals(bytes.size.toLong(), recovered.length())
        } finally {
            library.remove(asset)
            source.delete()
        }
    }

    @Test
    fun checksumMismatchFailsVisiblyAndNeverPromotesThePartialFile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val source = File(context.cacheDir, "friday-invalid-digest.gguf")
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 9, 8, 7, 6)
        source.writeBytes(bytes)
        val asset = OfflineModelAsset(
            id = "local-import-bad-digest",
            displayName = "Bad digest fixture",
            repository = "local-test",
            revision = "test",
            filename = "local-import-bad-digest.gguf",
            license = "test",
            description = "Checksum mismatch fixture",
            expectedMinimumBytes = bytes.size.toLong(),
            resident = false,
            sha256 = "0".repeat(64)
        )
        val library = OfflineModelLibrary(context).apply { pinnedAssets = listOf(asset) }
        try {
            try {
                library.importFromUri(Uri.fromFile(source), asset)
                throw AssertionError("A checksum mismatch must fail.")
            } catch (expected: IllegalStateException) {
                assertNotNull(expected.message)
            }
            assertEquals(OfflineModelInstallPhase.FAILED, library.state.value.phase)
            assertEquals(ManagedOperationPhase.FAILED, library.operationState.value.phase)
            assertNotNull(library.state.value.error)
            // The source was copied before digest verification failed. Keep that
            // evidence in the terminal state instead of resetting it to zero.
            assertEquals(bytes.size.toLong(), library.state.value.importedBytes)
            assertEquals(bytes.size.toLong(), library.state.value.expectedBytes)
            assertEquals("SHA256_MISMATCH", library.state.value.errorCode)
            assertEquals("VERIFYING", library.state.value.failurePhase)
            assertFalse(library.installedFile(asset).exists())
            assertFalse(File(context.filesDir, "models/${asset.filename}.importing").exists())
        } finally {
            library.remove(asset)
            source.delete()
        }
    }



    @Test
    fun ownerConfirmedPinnedDownloadVerifiesAndAtomicallyPromotes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4)
        val asset = downloadTestAsset("download-success", "download-success.gguf", bytes)
        val library = configuredDownloadLibrary(context, asset, bytes)
        try {
            val installed = withTimeout(15_000) {
                library.downloadPinnedAsset(asset, ownerConfirmed = true)
            }
            assertTrue(installed.isFile)
            assertEquals(bytes.toList(), installed.readBytes().toList())
            assertTrue(library.isInstalled(asset))
            assertEquals(OfflineModelInstallPhase.COMPLETE, library.state.value.phase)
            assertEquals(ManagedOperationPhase.SUCCEEDED, library.operationState.value.phase)
            assertFalse(File(context.filesDir, "models/${asset.filename}.downloading").exists())
        } finally {
            library.remove(asset)
        }
    }

    @Test
    fun pinnedDownloadRequiresExplicitOwnerConfirmationAndUnmeteredNetwork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4)
        val asset = downloadTestAsset("download-consent", "download-consent.gguf", bytes)
        val called = java.util.concurrent.atomic.AtomicBoolean(false)
        val library = configuredDownloadLibrary(context, asset, bytes) {
            called.set(true)
            bytes.size.toLong()
        }
        try {
            try {
                library.downloadPinnedAsset(asset, ownerConfirmed = false)
                throw AssertionError("A download must require explicit owner confirmation.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("owner confirmation"))
            }
            assertFalse(called.get())

            val networkLibrary = configuredDownloadLibrary(context, asset, bytes) {
                called.set(true)
            }
            networkLibrary.downloadNetworkPolicy = ModelDownloadNetworkPolicy { null }
            try {
                networkLibrary.downloadPinnedAsset(asset, ownerConfirmed = true)
                throw AssertionError("Metered or unvalidated networks must be refused.")
            } catch (expected: IllegalStateException) {
                assertTrue(expected.message.orEmpty().contains("unmetered Wi-Fi"))
            }
            assertFalse(called.get())
            assertFalse(networkLibrary.installedFile(asset).exists())
            networkLibrary.remove(asset)
        } finally {
            library.remove(asset)
        }
        // JUnit 4 requires @Test methods to have a void return type.
        Unit
    }

    @Test
    fun checksumMismatchDuringPinnedDownloadNeverPromotesThePartialFile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 9, 8, 7, 6)
        val asset = downloadTestAsset("download-bad-sha", "download-bad-sha.gguf", bytes)
            .copy(sha256 = "0".repeat(64))
        val library = configuredDownloadLibrary(context, asset, bytes)
        try {
            try {
                library.downloadPinnedAsset(asset, ownerConfirmed = true)
                throw AssertionError("A pinned checksum mismatch must fail.")
            } catch (_: Exception) {
                // Expected: the downloaded bytes do not match the catalog digest.
            }
            assertEquals(OfflineModelInstallPhase.FAILED, library.state.value.phase)
            assertEquals("SHA256_MISMATCH", library.state.value.errorCode)
            assertFalse(library.installedFile(asset).exists())
            assertFalse(File(context.filesDir, "models/${asset.filename}.downloading").exists())
        } finally {
            library.remove(asset)
        }
    }

    @Test
    fun interruptedPinnedDownloadDiscardsPartialAndPreservesExistingTarget() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4)
        val asset = downloadTestAsset("download-interrupted", "download-interrupted.gguf", bytes)
        val library = configuredDownloadLibrary(context, asset, bytes, interruptAfterBytes = 4)
        val target = library.installedFile(asset)
        target.parentFile?.mkdirs()
        val previous = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 7, 7, 7, 7)
        target.writeBytes(previous)
        try {
            try {
                library.downloadPinnedAsset(asset, ownerConfirmed = true)
                throw AssertionError("The simulated interrupted download must cancel.")
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Expected cancellation from the fake transport.
            }
            assertEquals(OfflineModelInstallPhase.CANCELLED, library.state.value.phase)
            assertEquals(previous.toList(), target.readBytes().toList())
            assertFalse(File(context.filesDir, "models/${asset.filename}.downloading").exists())
        } finally {
            library.remove(asset)
        }
    }

    @Test
    fun runtimeIncompatiblePinnedGgufIsRejectedBeforePromotion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val bytes = unsupportedLlamaGguf()
        val asset = downloadTestAsset("download-unsupported", "download-unsupported.gguf", bytes)
        val library = configuredDownloadLibrary(context, asset, bytes).apply {
            runtimeCompatibilityAssetIds = setOf(asset.id)
        }
        try {
            try {
                library.downloadPinnedAsset(asset, ownerConfirmed = true)
                throw AssertionError("A GGUF unsupported by the packaged AArch64 worker must not be installed.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("AArch64 worker"))
            }
            assertEquals(OfflineModelInstallPhase.FAILED, library.state.value.phase)
            assertEquals("UNSUPPORTED_RUNTIME_MODEL", library.state.value.errorCode)
            assertFalse(library.installedFile(asset).exists())
            assertFalse(File(context.filesDir, "models/${asset.filename}.downloading").exists())
        } finally {
            library.remove(asset)
        }
    }

    private object TestDownloadNetwork : ModelDownloadNetwork {
        override fun openConnection(url: java.net.URL): java.net.URLConnection {
            throw UnsupportedOperationException("The fake transfer does not open network connections.")
        }
    }

    private fun configuredDownloadLibrary(
        context: FridayApplication,
        asset: OfflineModelAsset,
        payload: ByteArray,
        interruptAfterBytes: Int? = null,
        beforeReturn: (() -> Unit)? = null
    ): OfflineModelLibrary {
        val library = OfflineModelLibrary(context)
        library.pinnedAssets = listOf(asset)
        library.runtimeCompatibilityAssetIds = emptySet()
        library.downloadNetworkPolicy = ModelDownloadNetworkPolicy { TestDownloadNetwork }
        library.pinnedDownloader = object : PinnedModelDownloader {
            override suspend fun download(
                asset: OfflineModelAsset,
                destination: File,
                expectedBytes: Long,
                network: ModelDownloadNetwork,
                onProgress: (Long) -> Unit
            ): Long {
                destination.parentFile?.mkdirs()
                java.io.FileOutputStream(destination, false).use { output ->
                    val count = interruptAfterBytes ?: payload.size
                    output.write(payload, 0, count)
                    onProgress(count.toLong())
                    output.fd.sync()
                }
                beforeReturn?.invoke()
                if (interruptAfterBytes != null) {
                    throw kotlinx.coroutines.CancellationException("Simulated transfer interruption.")
                }
                return payload.size.toLong()
            }
        }
        return library
    }

    private fun downloadTestAsset(id: String, filename: String, bytes: ByteArray): OfflineModelAsset {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        return OfflineModelAsset(
            id = id,
            displayName = "Pinned download test",
            repository = "test/model",
            revision = "a".repeat(40),
            filename = filename,
            license = "test",
            description = "Pinned download instrumentation fixture",
            expectedMinimumBytes = bytes.size.toLong(),
            expectedBytes = bytes.size.toLong(),
            resident = false,
            sha256 = digest
        )
    }

    private fun unsupportedLlamaGguf(): ByteArray {
        val bytes = java.nio.ByteBuffer.allocate(176).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        bytes.put(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        bytes.putInt(3)
        bytes.putLong(1L)
        bytes.putLong(2L)
        putGgufString(bytes, "general.architecture")
        bytes.putInt(8)
        putGgufString(bytes, "llama")
        putGgufString(bytes, "general.name")
        bytes.putInt(8)
        putGgufString(bytes, "Unsupported fixture")
        putGgufString(bytes, "weight")
        bytes.putInt(1)
        bytes.putLong(4L)
        bytes.putInt(0)
        bytes.putLong(0L)
        while (bytes.position() < 160) bytes.put(0)
        repeat(4) { bytes.putFloat(1f) }
        return bytes.array()
    }

    private fun putGgufString(buffer: java.nio.ByteBuffer, value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        buffer.putLong(encoded.size.toLong())
        buffer.put(encoded)
    }

    @Test
    fun asynchronousImportTraceSpanCanBeClosedSafely() {
        val name = "Friday.ModelImport.TraceTest"
        val cookie = ModelImportTrace.begin(name)
        ModelImportTrace.end(name, cookie)
    }

    @Test
    fun terminal_import_states_never_keep_the_loading_indicator_active() {
        assertTrue(OfflineModelInstallState(phase = OfflineModelInstallPhase.OPENING_SOURCE).isActive)
        assertTrue(OfflineModelInstallState(phase = OfflineModelInstallPhase.COPYING).isActive)
        assertTrue(OfflineModelInstallState(phase = OfflineModelInstallPhase.VERIFYING).isActive)
        assertTrue(OfflineModelInstallState(phase = OfflineModelInstallPhase.PROMOTING).isActive)
        assertFalse(OfflineModelInstallState(phase = OfflineModelInstallPhase.COMPLETE).isActive)
        assertFalse(OfflineModelInstallState(phase = OfflineModelInstallPhase.FAILED).isActive)
        assertFalse(OfflineModelInstallState(phase = OfflineModelInstallPhase.CANCELLED).isActive)
        assertFalse(OfflineModelInstallState().isActive)
    }

}
