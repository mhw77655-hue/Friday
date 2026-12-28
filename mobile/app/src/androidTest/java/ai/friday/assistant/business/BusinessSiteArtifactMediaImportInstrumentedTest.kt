package ai.friday.assistant.business

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.security.MessageDigest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BusinessSiteArtifactMediaImportInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-media").deleteRecursively()
        File(context.filesDir, "business-sites").deleteRecursively()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-media").deleteRecursively()
        File(context.filesDir, "business-sites").deleteRecursively()
    }

    @Test
    fun copyInboxMediaUsesCanonicalBusinessMediaRoot() {
        val database = BusinessLedgerDatabase(context)
        val leadId = database.createLead("Media import fixture")
        val siteId = database.createSite(leadId, "Fixture site", "https://example.test", "CUSTOM")
        val mediaRoot = File(context.filesDir, "business-media").apply { mkdirs() }
        val source = File(mediaRoot, "fixture.jpg").apply { writeBytes("photo-bytes".toByteArray()) }
        val digest = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
            .joinToString("") { "%02x".format(it) }
        val inboxId = database.addInboxMedia(
            source.absolutePath, "image/jpeg", digest, "Fixture product image"
        )
        assertTrue(database.attachInboxToLead(inboxId, leadId))

        val store = BusinessSiteArtifactStore(context)
        store.copyInboxMedia(siteId, inboxId, "images/fixture.jpg")
        val copied = store.openFile(siteId, "images/fixture.jpg")
        assertTrue(copied?.isFile == true)
        assertEquals("photo-bytes", copied!!.readText())

        store.close()
        database.close()
    }
}
