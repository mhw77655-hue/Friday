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
