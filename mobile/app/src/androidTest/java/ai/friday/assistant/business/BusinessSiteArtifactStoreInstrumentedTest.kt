package ai.friday.assistant.business

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessSiteArtifactStoreInstrumentedTest {
    @Test
    fun versionOneLedgerMigratesAndStaticSiteFilesRoundTripAndExport() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testRoot = File(base.cacheDir, "business-site-artifact-test-" + System.nanoTime())
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = File(testRoot, "files").apply { mkdirs() }
            override fun getCacheDir(): File = File(testRoot, "cache").apply { mkdirs() }
            override fun getDatabasePath(name: String): File =
                File(testRoot, "databases/$name").apply { parentFile?.mkdirs() }
            override fun openOrCreateDatabase(
                name: String,
                mode: Int,
                factory: SQLiteDatabase.CursorFactory?
            ): SQLiteDatabase = SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory)
            override fun deleteDatabase(name: String): Boolean = getDatabasePath(name).delete()
        }

        val databaseFile = context.getDatabasePath("friday-business-ledger.db")
        val versionOne = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
        versionOne.execSQL(
            "CREATE TABLE leads (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', stage TEXT NOT NULL DEFAULT 'LEAD', notes TEXT NOT NULL DEFAULT '', next_follow_up_at INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)"
        )
        versionOne.execSQL(
            "CREATE TABLE sites (id INTEGER PRIMARY KEY AUTOINCREMENT, lead_id INTEGER NOT NULL REFERENCES leads(id) ON DELETE CASCADE, title TEXT NOT NULL, url TEXT NOT NULL, platform TEXT NOT NULL DEFAULT 'CUSTOM', status TEXT NOT NULL DEFAULT 'ACTIVE', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)"
        )
        // Version 1 already contained the business inbox. The fixture must model
        // that real legacy schema rather than accidentally omitting a table that
        // addInboxMedia/getInboxItem legitimately depend on after migration.
        versionOne.execSQL(
            "CREATE TABLE inbox_items (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, body TEXT NOT NULL DEFAULT '', media_path TEXT, mime_type TEXT, source_package TEXT, sha256 TEXT UNIQUE, possible_payment INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'NEEDS_REVIEW', lead_id INTEGER REFERENCES leads(id) ON DELETE SET NULL, created_at INTEGER NOT NULL)"
        )
        versionOne.execSQL("CREATE INDEX idx_business_inbox_created ON inbox_items(created_at DESC)")
        versionOne.execSQL("CREATE INDEX idx_business_inbox_lead ON inbox_items(lead_id)")
        versionOne.execSQL(
            "INSERT INTO inbox_items (id, kind, body, sha256, created_at) VALUES (7, 'TEXT', 'legacy inbox record', 'legacy-sha256', 1)"
        )
        versionOne.version = 1
        versionOne.close()

        val ledger = BusinessLedgerDatabase(context)
        val legacyInboxItem = ledger.getInboxItem(7)
        assertNotNull("Version-one inbox rows must survive all forward schema migrations", legacyInboxItem)
        assertEquals("TEXT", legacyInboxItem!!.kind)
        assertEquals("legacy inbox record", legacyInboxItem.body)
        assertEquals("legacy-sha256", legacyInboxItem.sha256)
        val leadId = ledger.createLead("Example Cafe")
        assertNull("New consent table must exist after the v1-to-v3 migration", ledger.getContactAuthorization(leadId))
        val siteId = ledger.createSite(leadId, "Example Cafe website", "https://example.test")
        val store = BusinessSiteArtifactStore(context)
        val html = "<!doctype html><html><head><title>Example Cafe</title><link rel=\"stylesheet\" href=\"styles.css\"></head><body><h1>Example Cafe</h1><a href=\"mailto:hello@example.test\">Contact</a></body></html>"
        val css = "body { font-family: sans-serif; margin: 2rem; }"

        try {
            val htmlRecord = store.writeTextFile(siteId, "index.html", "text/html", html)
            val cssRecord = store.writeTextFile(siteId, "styles.css", "text/css", css)

            assertTrue(htmlRecord.bytes > 0L)
            assertEquals(64, htmlRecord.sha256.length)
            assertEquals(css.toByteArray(Charsets.UTF_8).size.toLong(), cssRecord.bytes)
            assertTrue(store.hasPreview(siteId))
            assertEquals(html, store.readTextFile(siteId, "index.html"))
            assertEquals(2, store.listFiles(siteId).size)

            val mediaRoot = File(context.getFilesDir(), "business-media").apply { mkdirs() }
            val mediaFile = File(mediaRoot, "sample.png")
            val mediaBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
            mediaFile.writeBytes(mediaBytes)
            val mediaDigest = MessageDigest.getInstance("SHA-256").digest(mediaBytes)
                .joinToString("") { "%02x".format(it) }
            val inboxId = ledger.addInboxMedia(mediaFile.absolutePath, "image/png", mediaDigest)
            val attached = store.copyInboxMedia(siteId, inboxId, "assets/sample.png")
            assertEquals(mediaDigest, attached.sha256)
            assertEquals(mediaBytes.toList(), File(context.getFilesDir(), "business-sites/$siteId/assets/sample.png").readBytes().toList())
            mediaFile.writeBytes(ByteArray(mediaBytes.size) { 0x41 })
            assertTrue(runCatching {
                store.copyInboxMedia(siteId, inboxId, "assets/tampered.png")
            }.isFailure)

            val verifiedStream = store.openVerifiedStream(siteId, "index.html")
            assertNotNull(verifiedStream)
            val updatedHtml = html.replace("Welcome", "Updated")
            store.writeTextFile(siteId, "index.html", "text/html", updatedHtml)
            // The stream remains attached to the exact inode whose digest was checked.
            assertEquals(html, verifiedStream!!.bufferedReader().use { it.readText() })
            assertEquals(updatedHtml, store.readTextFile(siteId, "index.html"))

            // A same-length disk edit must not be served by the preview WebView.
            val htmlFile = File(context.getFilesDir(), "business-sites/$siteId/index.html")
            htmlFile.writeText("x".repeat(html.toByteArray(Charsets.UTF_8).size), Charsets.UTF_8)
            assertNull(store.openVerifiedStream(siteId, "index.html"))
            assertFalse(store.hasPreview(siteId))
            store.writeTextFile(siteId, "index.html", "text/html", html)
            assertTrue(store.hasPreview(siteId))

            val export = store.exportZip(siteId)
            assertTrue(export.file.isFile)
            assertTrue(export.bytes > 0L)
            assertEquals(64, export.sha256.length)
            ZipFile(export.file).use { zip ->
                assertNotNull(zip.getEntry("index.html"))
                assertNotNull(zip.getEntry("styles.css"))
                assertNotNull(zip.getEntry("assets/sample.png"))
            }

            assertTrue(store.deleteFile(siteId, "styles.css"))
            assertEquals(2, store.listFiles(siteId).size)
        } finally {
            store.close()
            ledger.close()
            File(context.getFilesDir(), "business-sites/$siteId").deleteRecursively()
            File(context.getFilesDir(), "business-site-exports/site-$siteId.zip").delete()
            File(context.getFilesDir(), "business-media").deleteRecursively()
            testRoot.deleteRecursively()
        }
    }
}
