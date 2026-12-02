package ai.friday.assistant.model.storage

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.FridayApplication
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineModelLibraryInstrumentedTest {

    @Test
    fun `local GGUF import verifies digest and stores privately without a network URL`() = runBlocking {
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
            val installed = library.importFromUri(Uri.fromFile(source), asset)
            assertTrue(installed.isFile)
            assertEquals(File(context.filesDir, "models/local-import-test.gguf").canonicalFile, installed.canonicalFile)
            assertTrue(library.isInstalled(asset))
            assertTrue(library.isVerifiedInstalled(asset))
            assertEquals(bytes.size.toLong(), installed.length())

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
}
