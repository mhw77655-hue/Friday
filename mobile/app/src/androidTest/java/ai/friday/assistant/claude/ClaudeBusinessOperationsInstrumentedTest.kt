package ai.friday.assistant.claude

import android.content.Context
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
        context.getSharedPreferences("claude_companion_permissions", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-sites").deleteRecursively()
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
        assertEquals("PENDING", snapshot.getJSONArray("payments").getJSONObject(0).getString("status"))
        assertEquals("owner_only", snapshot.getString("payment_confirmation"))
        assertEquals("owner_only", snapshot.getString("external_sending"))
    }

    @Test
    fun ClaudePreviewOperationReturnsDeterministicStaticSiteQualityReport() = kotlinx.coroutines.runBlocking {
        val grants = ClaudeCompanionStore(context)
        grants.setEnabled(true)
        grants.setBusinessReadEnabled(true)
        grants.setBusinessWriteEnabled(true)

        val lead = ClaudeCompanionOperations.execute(
            context, "claude.business.lead.create",
            JSONObject().put("name", "QA workshop")
        )
        val site = ClaudeCompanionOperations.execute(
            context, "claude.business.site.create",
            JSONObject().put("lead_id", lead.getLong("lead_id"))
                .put("title", "QA workshop").put("url", "https://qa.example.test")
        )
        val siteId = site.getLong("site_id")
        ClaudeCompanionOperations.execute(
            context, "claude.business.site_file.write",
            JSONObject().put("site_id", siteId).put("path", "index.html")
                .put("mime_type", "text/html")
                .put("content", """<!doctype html><html lang="ar" dir="rtl"><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="description" content="QA"><title>QA</title></head><body><h1>مرحبا</h1></body></html>""")
        )

        val preview = ClaudeCompanionOperations.execute(
            context, "claude.business.site.preview", JSONObject().put("site_id", siteId)
        )
        assertTrue(preview.getBoolean("preview_ready"))
        val report = preview.getJSONObject("quality_report")
        assertEquals("PASS", report.getString("status"))
        assertTrue(report.getBoolean("quality_passed"))
        assertFalse(report.getBoolean("published"))
        assertEquals(0, report.getInt("error_count"))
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
