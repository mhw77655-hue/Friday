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
    fun staticSiteAuditPassesMobileReadyLocalPackage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("QA fixture")
        val siteId = ledger.createSite(leadId, "QA fixture", "https://qa.example.test")
        val store = BusinessSiteArtifactStore(context)
        try {
            val html = """
                <!doctype html>
                <html lang="ar" dir="rtl">
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <meta name="description" content="Verified local business site">
                  <title>QA fixture</title>
                  <link rel="stylesheet" href="styles/main.css">
                </head>
                <body><h1>مرحبا</h1></body>
                </html>
            """.trimIndent()
            store.writeTextFile(siteId, "index.html", "text/html", html)
            store.writeTextFile(siteId, "styles/main.css", "text/css", "body { background-image: url(../assets/logo.svg); }")
            store.writeTextFile(siteId, "assets/logo.svg", "image/svg+xml", "<svg></svg>")

            val report = store.auditStaticSite(siteId)
            assertEquals("PASS", report.getString("status"))
            assertTrue(report.getBoolean("quality_passed"))
            assertTrue(report.getBoolean("preview_ready"))
            assertFalse(report.getBoolean("published"))
            assertEquals(2, report.getInt("checked_text_files"))
            assertEquals(3, report.getInt("file_count"))
            assertEquals(0, report.getInt("error_count"))
            assertEquals(0, report.getInt("warning_count"))
            assertTrue("A passing package can be exported", store.exportZip(siteId).file.isFile)
        } finally {
            store.close()
            ledger.close()
            context.deleteDatabase("friday-business-ledger.db")
            File(context.filesDir, "business-sites/$siteId").deleteRecursively()
            File(context.filesDir, "business-site-exports/site-$siteId.zip").delete()
        }
    }

    @Test
    fun staticSiteAuditFindsBrokenLocalResourcesAndMissingImageAlt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("QA fixture")
        val siteId = ledger.createSite(leadId, "Broken QA fixture", "https://qa.example.test")
        val store = BusinessSiteArtifactStore(context)
        try {
            val html = """
                <!doctype html>
                <html lang="ar" dir="rtl">
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <meta name="description" content="Broken local asset fixture">
                  <title>Broken fixture</title>
                </head>
                <body><h1>مرحبا</h1><a href="services.html">الخدمات</a><img src="assets/missing.webp" srcset="assets/missing@2x.webp 2x"></body>
                </html>
            """.trimIndent()
            store.writeTextFile(siteId, "index.html", "text/html", html)

            val report = store.auditStaticSite(siteId)
            assertEquals("FAIL", report.getString("status"))
            assertFalse(report.getBoolean("preview_ready"))
            val codes = (0 until report.getJSONArray("issues").length()).map {
                report.getJSONArray("issues").getJSONObject(it).getString("code")
            }
            assertTrue("Missing local image must be reported", codes.contains("resource_missing"))
            assertTrue("Broken local navigation and srcset resources must be reported", codes.count { it == "resource_missing" } >= 3)
            assertTrue("Missing image alt text must be reported", codes.contains("image_alt_missing"))
            assertTrue("A package with QA errors must not be exported", runCatching { store.exportZip(siteId) }.isFailure)
        } finally {
            store.close()
            ledger.close()
            context.deleteDatabase("friday-business-ledger.db")
            File(context.filesDir, "business-sites/$siteId").deleteRecursively()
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
        assertNotNull("Version-one inbox rows must survive the version-two migration", legacyInboxItem)
        assertEquals("TEXT", legacyInboxItem!!.kind)
        assertEquals("legacy inbox record", legacyInboxItem.body)
        assertEquals("legacy-sha256", legacyInboxItem.sha256)
        val leadId = ledger.createLead("Example Cafe")
        val siteId = ledger.createSite(leadId, "Example Cafe website", "https://example.test")
        val store = BusinessSiteArtifactStore(context)
        val html = "<!doctype html><html lang=\"en\" dir=\"ltr\"><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><meta name=\"description\" content=\"Example Cafe\"><title>Example Cafe</title><link rel=\"stylesheet\" href=\"styles.css\"></head><body><h1>Example Cafe</h1><a href=\"mailto:hello@example.test\">Contact</a></body></html>"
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
            val tamperedReport = store.auditStaticSite(siteId)
            assertEquals("FAIL", tamperedReport.getString("status"))
            assertTrue((0 until tamperedReport.getJSONArray("issues").length()).any {
                tamperedReport.getJSONArray("issues").getJSONObject(it).getString("code") == "index_html_unverified"
            })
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
    @Test
    fun staticSiteAuditChecksEveryHtmlPageAndInlineCssResources() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("Multi-page QA fixture")
        val siteId = ledger.createSite(leadId, "Multi-page QA fixture", "https://qa.example.test")
        val store = BusinessSiteArtifactStore(context)
        try {
            store.writeTextFile(
                siteId,
                "index.html",
                "text/html",
                """<!doctype html><html lang="en" dir="ltr"><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="description" content="Home"><title>Home</title></head><body><h1>Home</h1></body></html>"""
            )
            store.writeTextFile(
                siteId,
                "pages/services.html",
                "text/html",
                """<!doctype html><html lang="en" dir="ltr"><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="description" content="Services"><title>Services</title><style>.hero { background-image: url(https://cdn.example.test/hero.png); }</style></head><body><h1>Services</h1><div style="background-image:url(//cdn.example.test/inline.png)"></div><img src="../assets/missing.webp" alt=""></body></html>"""
            )

            val report = store.auditStaticSite(siteId)
            assertEquals("FAIL", report.getString("status"))
            val codes = (0 until report.getJSONArray("issues").length()).map {
                report.getJSONArray("issues").getJSONObject(it).getString("code")
            }
            assertTrue("External resources in style blocks and attributes must be rejected", codes.count { it == "resource_not_local" } >= 2)
            assertTrue("Nested pages must be checked for missing local resources", codes.contains("resource_missing"))
            assertEquals(2, report.getInt("checked_text_files"))
        } finally {
            store.close()
            ledger.close()
            context.deleteDatabase("friday-business-ledger.db")
            File(context.filesDir, "business-sites/$siteId").deleteRecursively()
        }
    }

    @Test
    fun staticSiteAuditRejectsTamperedUnreferencedPackageAssets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        val ledger = BusinessLedgerDatabase(context)
        val leadId = ledger.createLead("Tamper QA fixture")
        val siteId = ledger.createSite(leadId, "Tamper QA fixture", "https://qa.example.test")
        val store = BusinessSiteArtifactStore(context)
        try {
            store.writeTextFile(
                siteId,
                "index.html",
                "text/html",
                """<!doctype html><html lang="en" dir="ltr"><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="description" content="Integrity"><title>Integrity</title></head><body><h1>Integrity</h1></body></html>"""
            )
            store.writeTextFile(siteId, "assets/unused.svg", "image/svg+xml", "<svg></svg>")
            File(context.filesDir, "business-sites/$siteId/assets/unused.svg").writeText("<xvg></xvg>")

            val report = store.auditStaticSite(siteId)
            assertEquals("FAIL", report.getString("status"))
            assertTrue((0 until report.getJSONArray("issues").length()).any {
                report.getJSONArray("issues").getJSONObject(it).getString("code") == "artifact_unverified"
            })
        } finally {
            store.close()
            ledger.close()
            context.deleteDatabase("friday-business-ledger.db")
            File(context.filesDir, "business-sites/$siteId").deleteRecursively()
        }
    }


}
