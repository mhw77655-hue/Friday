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
        val library = OfflineModelLibrary(context)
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
        val library = OfflineModelLibrary(context)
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
        val library = OfflineModelLibrary(context)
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
        val library = OfflineModelLibrary(context)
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
