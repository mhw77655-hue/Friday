package ai.friday.assistant.business

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessSiteArtifactStoreInstrumentedTest {
    @Test
    fun sameLengthTamperingInvalidatesPreviewIntegrity() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testRoot = File(base.cacheDir, "business-site-integrity-test-" + System.nanoTime())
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

        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("Integrity fixture")
        val siteId = ledger.createSite(leadId, "Integrity fixture", "https://integrity.example.test")
        val store = BusinessSiteArtifactStore(context)
        val html = "<!doctype html><html><head><title>Integrity</title></head><body><h1>Original</h1></body></html>"
        try {
            store.writeTextFile(siteId, "index.html", "text/html", html)
            assertTrue(store.hasPreview(siteId))

            val htmlFile = File(context.filesDir, "business-sites/$siteId/index.html")
            val originalSize = html.toByteArray(Charsets.UTF_8).size
            htmlFile.writeText("x".repeat(originalSize), Charsets.UTF_8)

            assertFalse(
                "same-size modified content must fail the stored SHA-256 integrity check",
                store.hasPreview(siteId)
            )
        } finally {
            store.close()
            ledger.close()
            testRoot.deleteRecursively()
        }
    }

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
        versionOne.version = 1
        versionOne.close()

        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("Example Cafe")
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

            val export = store.exportZip(siteId)
            assertTrue(export.file.isFile)
            assertTrue(export.bytes > 0L)
            assertEquals(64, export.sha256.length)
            ZipFile(export.file).use { zip ->
                assertNotNull(zip.getEntry("index.html"))
                assertNotNull(zip.getEntry("styles.css"))
            }

            assertTrue(store.deleteFile(siteId, "styles.css"))
            assertEquals(1, store.listFiles(siteId).size)
        } finally {
            File(context.getFilesDir(), "business-sites/$siteId").deleteRecursively()
            File(context.getFilesDir(), "business-site-exports/site-$siteId.zip").delete()
            testRoot.deleteRecursively()
        }
    }
}
