package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.business.BusinessLedgerDatabase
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

@RunWith(AndroidJUnit4::class)
class ClaudeBusinessOperationsInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.deleteDatabase("friday-business-ledger.db")
        context.getSharedPreferences("claude_companion_permissions", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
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

        assertTrue(runCatching {
            ClaudeCompanionOperations.execute(
                context, "claude.business.message.create_draft",
                JSONObject().put("lead_id", leadId).put("channel", "WHATSAPP")
                    .put("recipient", "+201001234567").put("body", "Blocked until owner records consent.")
            )
        }.isFailure)
        val ledger = BusinessLedgerDatabase(context)
        assertTrue(
            ledger.recordContactAuthorization(
                leadId,
                setOf("WHATSAPP"),
                "test://prior-consent/claude-fixture",
                System.currentTimeMillis() - 60_000,
                "test://direct-marketing-permit/claude-fixture",
                ownerConfirmed = true
            )
        )
        val draft = ClaudeCompanionOperations.execute(
            context, "claude.business.message.create_draft",
            JSONObject().put("lead_id", leadId).put("channel", "WHATSAPP")
                .put("recipient", "+201001234567").put("body", "Owner-reviewed draft only.")
        )
        assertEquals("DRAFT", draft.getString("status"))
        ledger.close()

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
        assertEquals(
            "WHATSAPP",
            snapshot.getJSONArray("leads").getJSONObject(0)
                .getJSONArray("contact_authorized_channels").getString(0)
        )
        assertTrue(snapshot.getJSONArray("message_drafts").getJSONObject(0).getBoolean("contact_allowed"))
        assertEquals("PENDING", snapshot.getJSONArray("payments").getJSONObject(0).getString("status"))
        assertEquals("owner_only", snapshot.getString("payment_confirmation"))
        assertEquals("owner_only", snapshot.getString("external_sending"))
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
