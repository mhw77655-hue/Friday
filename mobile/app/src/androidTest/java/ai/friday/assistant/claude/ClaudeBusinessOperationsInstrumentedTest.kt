package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.business.BusinessLedgerDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClaudeBusinessOperationsInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        File(context.filesDir, "business-site-exports").deleteRecursively()
        context.getSharedPreferences("claude_companion_permissions", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
        File(context.filesDir, "business-site-exports").deleteRecursively()
        context.getSharedPreferences("claude_companion_permissions", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun businessReadAndWriteRequireTheirSeparateOwnerGrants() = kotlinx.coroutines.runBlocking {
        val store = ClaudeCompanionStore(context)
        store.setEnabled(true)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(context, "claude.business.snapshot", JSONObject())
        }.isFailure)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.lead.create", JSONObject().put("name", "Denied lead")
            )
        }.isFailure)
        assertFalse(store.allows(
            "claude.business.site.create_draft",
            JSONObject().put("lead_id", 1).put("title", "Denied draft")
        ))

        store.setBusinessReadEnabled(true)
        val empty = ClaudeCompanionOperations.execute(context, "claude.business.snapshot", JSONObject())
        assertEquals("friday-business-snapshot-v1", empty.getString("schema"))
        assertEquals(0, empty.getJSONArray("leads").length())

        store.setBusinessWriteEnabled(true)
        val created = ClaudeCompanionOperations.execute(
            context,
            "claude.business.lead.create",
            JSONObject().put("name", "Example workshop")
                .put("phone", "+201001234567")
                .put("email", "owner@example.test")
                .put("notes", "Asked for an Arabic website")
        )
        val leadId = created.getLong("lead_id")
        assertTrue(created.getBoolean("created"))

        val site = ClaudeCompanionOperations.execute(
            context, "claude.business.site.create",
            JSONObject().put("lead_id", leadId).put("title", "Preview")
                .put("url", "https://example.test").put("platform", "CUSTOM")
        )
        assertTrue(site.getBoolean("created"))

        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.message.create_draft",
                JSONObject().put("lead_id", leadId).put("channel", "WHATSAPP")
                    .put("recipient", "+201001234567").put("body", "Blocked without prior consent.")
            )
        }.isFailure)
        val ledger = BusinessLedgerDatabase(context)
        assertTrue(ledger.recordContactAuthorization(
            leadId, setOf("WHATSAPP"), "test://prior-consent/claude-fixture",
            System.currentTimeMillis() - 60_000, "test://permit-or-exemption/claude-fixture",
            "Friday Demo Studio", "Cairo, Egypt; contact: owner@example.test",
            "Direct marketing offer for a demo website", "Reply STOP to opt out",
            ownerConfirmed = true
        ))
        val draft = ClaudeCompanionOperations.execute(
            context, "claude.business.message.create_draft",
            JSONObject().put("lead_id", leadId).put("channel", "WHATSAPP")
                .put("recipient", "+201001234567").put("body", "Owner-reviewed draft only.")
        )
        assertEquals("DRAFT", draft.getString("status"))

        val payment = ClaudeCompanionOperations.execute(
            context, "claude.business.payment.record_pending",
            JSONObject().put("lead_id", leadId).put("amount_minor", 25000)
                .put("currency", "EGP").put("provider", "Vodafone Cash")
                .put("reference", "REF-TEST")
        )
        assertEquals("PENDING", payment.getString("status"))

        val snapshot = ClaudeCompanionOperations.execute(context, "claude.business.snapshot", JSONObject())
        assertEquals(1, snapshot.getJSONArray("leads").length())
        assertEquals(1, snapshot.getJSONArray("sites").length())
        assertEquals(1, snapshot.getJSONArray("message_drafts").length())
        assertTrue(snapshot.getJSONArray("leads").getJSONObject(0)
            .getJSONArray("contact_authorized_channels").toString().contains("WHATSAPP"))
        assertTrue(snapshot.getJSONArray("message_drafts").getJSONObject(0).getBoolean("contact_allowed"))
        val consentLead = snapshot.getJSONArray("leads").getJSONObject(0)
        assertEquals("Friday Demo Studio", consentLead.getString("contact_sender_identity"))
        assertTrue(consentLead.getString("contact_marketing_purpose").contains("direct marketing", ignoreCase = true))
        val consentDraftBody = snapshot.getJSONArray("message_drafts").getJSONObject(0).getString("body")
        assertTrue(consentDraftBody.contains("Friday Demo Studio"))
        assertTrue(consentDraftBody.contains("Reply STOP to opt out"))
        assertEquals("PENDING", snapshot.getJSONArray("payments").getJSONObject(0).getString("status"))
        assertEquals("owner_only", snapshot.getString("payment_confirmation"))
        assertEquals("owner_only", snapshot.getString("external_sending"))
    }

    @Test
    fun claudeCanWriteReadPreviewAndExportStaticSiteFilesThroughFriday() = kotlinx.coroutines.runBlocking {
        val grants = ClaudeCompanionStore(context)
        grants.setEnabled(true)
        grants.setBusinessReadEnabled(true)
        grants.setBusinessWriteEnabled(true)
        assertTrue(grants.allows(
            "claude.business.site.create_draft",
            JSONObject().put("lead_id", 1).put("title", "Allowed draft")
        ))

        val database = ai.friday.assistant.business.BusinessLedgerDatabase(context)
        val leadId = database.createLead("Example workshop")
        database.close()
        val draftSite = ClaudeCompanionOperations.execute(
            context,
            "claude.business.site.create_draft",
            JSONObject().put("lead_id", leadId).put("title", "Example workshop site")
        )
        val siteId = draftSite.getLong("site_id")
        assertEquals("DRAFT", draftSite.getString("status"))
        assertTrue(draftSite.isNull("public_url"))

        val html = """<!doctype html><html lang="ar" dir="rtl"><head><title>ورشة المثال</title></head><body><h1>ورشة المثال</h1><p>معلومات مؤكدة فقط.</p></body></html>"""
        val written = ClaudeCompanionOperations.execute(
            context,
            "claude.business.site_file.write",
            JSONObject().put("site_id", siteId).put("path", "index.html")
                .put("mime_type", "text/html").put("content", html)
        )
        assertTrue(written.getBoolean("written"))
        assertEquals(64, written.getString("sha256").length)

        val listing = ClaudeCompanionOperations.execute(
            context, "claude.business.site_file.list", JSONObject().put("site_id", siteId)
        )
        assertEquals(1, listing.getInt("count"))

        val read = ClaudeCompanionOperations.execute(
            context,
            "claude.business.site_file.read",
            JSONObject().put("site_id", siteId).put("path", "index.html")
        )
        assertEquals(html, read.getString("content"))
        assertEquals(written.getString("sha256"), read.getString("sha256"))

        val preview = ClaudeCompanionOperations.execute(
            context, "claude.business.site.preview", JSONObject().put("site_id", siteId)
        )
        assertTrue(preview.getBoolean("preview_ready"))
        assertEquals("Friday Business Workspace > Sites > Preview draft", preview.getString("preview_location"))

        val export = ClaudeCompanionOperations.execute(
            context, "claude.business.site.export", JSONObject().put("site_id", siteId)
        )
        assertTrue(export.getBoolean("export_ready"))
        assertTrue(export.getLong("bytes") > 0L)
        assertEquals(64, export.getString("sha256").length)

        val deleted = ClaudeCompanionOperations.execute(
            context,
            "claude.business.site_file.delete",
            JSONObject().put("site_id", siteId).put("path", "index.html")
        )
        assertTrue(deleted.getBoolean("deleted"))
    }

    @Test
    fun claudeCannotWriteActiveOrExecutableWebsiteContent() = kotlinx.coroutines.runBlocking {
        val grants = ClaudeCompanionStore(context)
        grants.setEnabled(true)
        grants.setBusinessWriteEnabled(true)
        val database = ai.friday.assistant.business.BusinessLedgerDatabase(context)
        val leadId = database.createLead("Example workshop")
        database.close()
        val siteId = ClaudeCompanionOperations.execute(
            context,
            "claude.business.site.create_draft",
            JSONObject().put("lead_id", leadId).put("title", "Example workshop site")
        ).getLong("site_id")

        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context,
                "claude.business.site_file.write",
                JSONObject().put("site_id", siteId).put("path", "script.js")
                    .put("mime_type", "application/javascript").put("content", "alert(1)")
            )
        }.isFailure)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context,
                "claude.business.site_file.write",
                JSONObject().put("site_id", siteId).put("path", "index.html")
                    .put("mime_type", "text/html").put("content", "<script>alert(1)</script>")
            )
        }.isFailure)
    }

    @Test
    fun unsupportedExternalActionsAndPaymentConfirmationAreNotExposed() = kotlinx.coroutines.runBlocking {
        val store = ClaudeCompanionStore(context)
        store.setEnabled(true)
        store.setBusinessWriteEnabled(true)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.payment.confirm",
                JSONObject().put("payment_id", 1)
            )
        }.isFailure)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.message.send",
                JSONObject().put("draft_id", 1)
            )
        }.isFailure)
        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.site.publish",
                JSONObject().put("site_id", 1)
            )
        }.isFailure)
    }
}
