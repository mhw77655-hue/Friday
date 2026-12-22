package ai.friday.assistant.claude

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.business.BusinessLedgerDatabase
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
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
    }

    @Test
    fun claudeCanCreateLeadCaptureEnquiryDraftMessageAndScheduleFollowupLocally() {
        val lead = ClaudeBusinessOperations.execute(
            context, "claude.business.leads.create",
            JSONObject().put("name", "Test customer").put("phone", "+201001234567")
                .put("notes", "Asked for a quote")
        )
        val leadId = lead.getLong("lead_id")
        assertTrue(lead.getBoolean("created"))
        assertFalse(lead.getBoolean("external_action_performed"))

        val inbox = ClaudeBusinessOperations.execute(
            context, "claude.business.inbox.add_text",
            JSONObject().put("text", "Customer asks for a quote").put("lead_id", leadId)
        )
        assertEquals("NEEDS_REVIEW", inbox.getString("status"))

        val message = ClaudeBusinessOperations.execute(
            context, "claude.business.messages.draft",
            JSONObject().put("lead_id", leadId).put("channel", "WHATSAPP")
                .put("recipient", "+201001234567").put("body", "Thanks for your enquiry.")
        )
        assertFalse(message.getBoolean("sent"))
        assertTrue(message.getBoolean("owner_must_review_and_send"))

        val followup = ClaudeBusinessOperations.execute(
            context, "claude.business.followups.schedule",
            JSONObject().put("lead_id", leadId)
                .put("due_at_epoch_ms", System.currentTimeMillis() + 60_000)
        )
        assertTrue(followup.getBoolean("scheduled"))
        assertFalse(followup.getBoolean("external_notification_guaranteed"))

        val database = BusinessLedgerDatabase(context)
        assertEquals("LEAD", database.getLead(leadId)?.stage)
        assertEquals(1, database.listInbox().size)
        assertEquals("DRAFT", database.listMessageDrafts().single().status)
        assertEquals(1, database.listFollowUps().size)
        database.close()
    }

    @Test
    fun dashboardIsBoundedAndNeverClaimsExternalActions() {
        val database = BusinessLedgerDatabase(context)
        repeat(4) { database.createLead("Customer $it") }
        database.close()

        val dashboard = ClaudeBusinessOperations.execute(
            context, "claude.business.dashboard", JSONObject().put("limit", 2)
        )
        assertEquals("on_device_sqlite", dashboard.getString("storage"))
        assertFalse(dashboard.getBoolean("external_actions_performed"))
        assertEquals(2, dashboard.getJSONArray("leads").length())
        assertEquals(2, dashboard.getJSONObject("counts").getInt("leads_returned"))
    }

    @Test
    fun dashboardReportsFullLedgerFunnelAndOwnerConfirmedMoneyWithoutCustomerIdentifiers() {
        val database = BusinessLedgerDatabase(context)
        val leadId = database.createLead("Metrics customer")
        database.addInboxText("Please send a quote")
        database.createMessageDraft(leadId, "WHATSAPP", "+201001234567", "Quote draft")
        val paymentId = database.createPayment(leadId, 12_500, "EGP", "Cash", "PRIVATE-REF")
        database.scheduleFollowUp(leadId, System.currentTimeMillis() - 1_000, "Call customer")
        assertTrue(database.confirmPaymentReceived(paymentId))

        val metrics = database.summaryMetrics()
        assertEquals(1, metrics.getInt("total_leads"))
        assertEquals(1, metrics.getJSONObject("leads_by_stage").getInt("LEAD"))
        assertEquals(1, metrics.getInt("inbox_needs_review"))
        assertEquals(1, metrics.getInt("draft_messages"))
        assertEquals(1, metrics.getInt("open_followups"))
        assertEquals(1, metrics.getInt("overdue_followups"))
        val payments = metrics.getJSONArray("payments_by_status_and_currency")
        assertEquals(1, payments.length())
        assertEquals("CONFIRMED_BY_OWNER", payments.getJSONObject(0).getString("status"))
        assertEquals(12_500L, payments.getJSONObject(0).getLong("amount_minor"))
        assertFalse(metrics.toString().contains("Metrics customer"))
        assertFalse(metrics.toString().contains("PRIVATE-REF"))
        database.close()

        val dashboard = ClaudeBusinessOperations.execute(
            context, "claude.business.dashboard", JSONObject()
        )
        assertEquals(1, dashboard.getJSONObject("metrics").getInt("total_leads"))
    }

    @Test
    fun malformedOrUnknownArgumentsAreRejected() {
        assertTrue(runCatching {
            ClaudeBusinessOperations.execute(
                context, "claude.business.leads.create",
                JSONObject().put("name", "x").put("shell", "not allowed")
            )
        }.isFailure)
        assertTrue(runCatching {
            ClaudeBusinessOperations.execute(
                context, "claude.business.messages.draft",
                JSONObject().put("channel", "WHATSAPP").put("recipient", "x").put("body", " ")
            )
        }.isFailure)
    }
}
