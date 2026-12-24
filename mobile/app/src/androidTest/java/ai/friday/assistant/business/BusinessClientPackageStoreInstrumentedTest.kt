package ai.friday.assistant.business

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(AndroidJUnit4::class)
class BusinessClientPackageStoreInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.deleteDatabase("friday-business-ledger.db")
        context.filesDir.resolve("business-client-packages").deleteRecursively()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
        context.filesDir.resolve("business-client-packages").deleteRecursively()
    }

    @Test
    fun packagePersistsVersionedAssetsAndExportsVerifiedArchive() {
        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()

        val projectId = BusinessClientPackageStore.create(context, leadId, "Client website")
        val first = BusinessClientPackageStore.writeAsset(
            context, projectId, "index.html", "text/html",
            "<!doctype html><html><head><title>Client</title></head><body><h1>Welcome</h1></body></html>"
        )
        assertEquals(1, first.getInt("version"))
        assertFalse(first.getBoolean("executed"))

        val second = BusinessClientPackageStore.writeAsset(
            context, projectId, "index.html", "text/html",
            "<!doctype html><html><head><title>Client</title></head><body><h1>Updated</h1></body></html>"
        )
        assertEquals(2, second.getInt("version"))

        BusinessClientPackageStore.writeAsset(
            context, projectId, "styles/site.css", "text/css", "body { color: #222; }"
        )

        val listed = BusinessClientPackageStore.list(context, projectId)
        assertEquals(2, listed.getInt("asset_count"))
        assertFalse(listed.getBoolean("preview_available"))
        assertFalse(listed.getBoolean("published"))

        val read = BusinessClientPackageStore.readAsset(context, projectId, "index.html")
        assertEquals(2, read.getInt("version"))
        assertTrue(read.getString("content").contains("Updated"))
        assertFalse(read.getBoolean("executed"))

        // A fresh process-facing call re-reads the on-disk manifest and verifies
        // both the recorded byte length and SHA-256 before exporting.
        val archive = BusinessClientPackageStore.export(context, projectId)
        assertTrue(archive.isNotEmpty())
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
            }
        }
        assertTrue(entries.containsKey("friday-client-project.json"))
        assertTrue(entries.getValue("site/index.html").contains("Updated"))
        assertTrue(entries.containsKey("site/styles/site.css"))
        val manifest = JSONObject(entries.getValue("friday-client-project.json"))
        assertFalse(manifest.getBoolean("published"))
        assertFalse(manifest.getBoolean("preview_available"))
    }

    @Test
    fun packageRejectsTraversalExecutableAssetsAndActiveHtml() {
        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()
        val projectId = BusinessClientPackageStore.create(context, leadId, "Safe project")

        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(context, projectId, "../escape.html", "text/html", "<p>x</p>")
        }.isFailure)
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(context, projectId, "app.js", "text/javascript", "alert(1)")
        }.isFailure)
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(
                context, projectId, "index.html", "text/html",
                "<html><body><script>alert(1)</script></body></html>"
            )
        }.isFailure)
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(
                context, projectId, "index.html", "text/html",
                "<html><body><img src='https://tracker.invalid/pixel'></body></html>"
            )
        }.isFailure)
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(
                context, projectId, "site.css", "text/css", "@import url(https://tracker.invalid/a.css);"
            )
        }.isFailure)
    }

    @Test
    fun packageHistoryCannotGrowBeyondThePerProjectStorageBudget() {
        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()
        val projectId = BusinessClientPackageStore.create(context, leadId, "History budget")
        val version = "x".repeat(BusinessClientPackageStore.MAX_ASSET_BYTES)
        repeat(BusinessClientPackageStore.MAX_PROJECT_BYTES / BusinessClientPackageStore.MAX_ASSET_BYTES) {
            BusinessClientPackageStore.writeAsset(context, projectId, "history.txt", "text/plain", version)
        }
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(context, projectId, "history.txt", "text/plain", version)
        }.isFailure)
    }

    @Test
    fun packageRejectsProtocolRelativeAndDataHtmlResources() {
        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()
        val projectId = BusinessClientPackageStore.create(context, leadId, "No remote resources")
        val unsafe = listOf(
            "<html><body><img src='//tracker.invalid/pixel'></body></html>",
            "<html><body><a href='data:text/html,unsafe'>open</a></body></html>"
        )
        unsafe.forEachIndexed { index, html ->
            assertTrue(runCatching {
                BusinessClientPackageStore.writeAsset(context, projectId, "unsafe-$index.html", "text/html", html)
            }.isFailure)
        }
    }

    @Test
    fun packageBoundsAssetMetadataAndVersionFileCounts() {
        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()
        val projectId = BusinessClientPackageStore.create(context, leadId, "Bounded metadata")
        repeat(BusinessClientPackageStore.MAX_ASSETS_PER_PROJECT) { index ->
            BusinessClientPackageStore.writeAsset(context, projectId, "asset-$index.txt", "text/plain", "x")
        }
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(context, projectId, "overflow.txt", "text/plain", "x")
        }.isFailure)
    }

    @Test
    fun packageRejectsUnknownLeadAndEnforcesAssetSizeLimit() {
        assertTrue(runCatching {
            BusinessClientPackageStore.create(context, 999_999, "Orphan")
        }.isFailure)

        val db = BusinessLedgerDatabase(context)
        val leadId = db.createLead("Client fixture")
        db.close()
        val projectId = BusinessClientPackageStore.create(context, leadId, "Bounded project")
        assertTrue(runCatching {
            BusinessClientPackageStore.writeAsset(
                context, projectId, "large.txt", "text/plain", "x".repeat(BusinessClientPackageStore.MAX_ASSET_BYTES + 1)
            )
        }.isFailure)
    }
}
