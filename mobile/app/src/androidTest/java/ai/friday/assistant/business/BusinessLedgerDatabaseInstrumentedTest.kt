package ai.friday.assistant.business

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class BusinessLedgerDatabaseInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-media").deleteRecursively()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("friday-business-ledger.db")
        File(context.filesDir, "business-media").deleteRecursively()
    }

    @Test
    fun leadSiteInboxQueuePaymentAndFollowupPersistAcrossDatabaseRestart() {
        val database = BusinessLedgerDatabase(context)
        val leadId = database.createLead(
            name = "Test customer",
            phone = "+201001234567",
            email = "customer@example.test",
            notes = "Asked for a simple website"
        )
        val siteId = database.createSite(
            leadId, "Customer site", "https://example.test", "CUSTOM"
        )
        val textId = database.addInboxText("Please update the home page")
        val mediaRoot = File(context.filesDir, "business-media").apply { mkdirs() }
        val mediaFile = File(mediaRoot, "test.jpg").apply { writeBytes("photo-bytes".toByteArray()) }
        val digest = MessageDigest.getInstance("SHA-256").digest(mediaFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        val imageId = database.addInboxMedia(
            mediaFile.absolutePath, "image/jpeg", digest, "New product photo"
        )
        assertEquals(textId, database.addInboxText("Please update the home page"))
        assertTrue(database.attachInboxToLead(textId, leadId))
        assertTrue(database.attachInboxToLead(imageId, leadId))

        val siteDraftId = database.createSiteContentDraft(siteId, imageId, "New product photo")
        assertTrue(
            database.recordContactAuthorization(
                leadId,
                setOf("WHATSAPP"),
                "test://prior-consent/evidence-1",
                System.currentTimeMillis() - 60_000,
                "test://direct-marketing-permit/evidence-1",
                ownerConfirmed = true
            )
        )
        val messageId = database.createMessageDraft(
            leadId, "WHATSAPP", "+201001234567", "Hello, the first website draft is ready."
        )
        assertTrue(database.markMessageOpened(messageId))

        val paymentId = database.createPayment(
            leadId = leadId,
            amountMinor = 25_000,
            currency = "EGP",
            provider = "Vodafone Cash",
            reference = "REF-123"
        )
        assertEquals("PENDING", database.listPayments().first().status)
        assertTrue(database.confirmPaymentReceived(paymentId))

        val followUpId = database.scheduleFollowUp(
            leadId, System.currentTimeMillis() - 1_000, "Check the proposal"
        )
        assertEquals(1, database.dueFollowUps().size)
        assertTrue(database.completeFollowUp(followUpId))
        assertTrue(database.listFollowUps().isEmpty())
        assertNull(database.getLead(leadId)?.nextFollowUpAt)
        database.close()

        val restarted = BusinessLedgerDatabase(context)
        assertEquals(1, restarted.listLeads().size)
        assertEquals("Test customer", restarted.getLead(leadId)?.name)
        assertEquals(1, restarted.listSites().size)
        assertEquals(2, restarted.listInbox().size)
        assertEquals("OPENED_IN_EXTERNAL_APP", restarted.listMessageDrafts().first().status)
        assertTrue(restarted.listMessageDrafts().first().contactAllowed)
        val authorization = restarted.getContactAuthorization(leadId)!!
        assertTrue(authorization.ownerConfirmed)
        assertEquals(setOf("WHATSAPP"), authorization.channels)
        assertTrue(restarted.canContactLead(leadId, "WHATSAPP"))
        assertFalse(restarted.canContactLead(leadId, "SMS"))
        assertEquals("CONFIRMED_BY_OWNER", restarted.listPayments().first().status)
        assertEquals(1, restarted.listSiteContentDrafts().count { it.id == siteDraftId })
        val storedMediaPath = restarted.listInbox().first { it.id == imageId }.mediaPath!!
        assertTrue(restarted.deleteInboxItem(imageId))
        assertTrue(restarted.listSiteContentDrafts().isEmpty())
        assertFalse(File(storedMediaPath).exists())
        restarted.close()
    }

    @Test
    fun localDraftsAreAllowedButExternalContactIsBlockedUntilOwnerRecordsConsent() {
        val database = BusinessLedgerDatabase(context)
        val leadId = database.createLead("Consent-gated customer", phone = "+201001234567")
        assertFalse(database.canContactLead(leadId, "WHATSAPP"))

        // Writing an internal draft is not contact. It remains blocked from opening
        // WhatsApp until the owner records prior consent and applicable permit evidence.
        val draftId = database.createMessageDraft(
            leadId, "WHATSAPP", "+201001234567", "Private local draft"
        )
        assertFalse(database.listMessageDrafts().single().contactAllowed)
        assertFalse(database.markMessageOpened(draftId))
        assertEquals("DRAFT", database.listMessageDrafts().single().status)

        assertTrue(runCatching {
            database.recordContactAuthorization(
                leadId, setOf("WHATSAPP"), "test://future-consent",
                System.currentTimeMillis() + 60_000, "test://permit", ownerConfirmed = true
            )
        }.isFailure)
        assertTrue(runCatching {
            database.recordContactAuthorization(
                leadId, setOf("WHATSAPP"), "test://consent",
                System.currentTimeMillis() - 60_000, "test://permit", ownerConfirmed = false
            )
        }.isFailure)

        assertTrue(
            database.recordContactAuthorization(
                leadId,
                setOf("WHATSAPP"),
                "test://prior-consent/evidence-2",
                System.currentTimeMillis() - 60_000,
                "test://direct-marketing-permit/evidence-2",
                ownerConfirmed = true
            )
        )
        assertTrue(database.canContactLead(leadId, "WHATSAPP"))
        assertFalse(database.canContactLead(leadId, "SMS"))
        assertTrue(database.listMessageDrafts().single().contactAllowed)
        assertTrue(database.markMessageOpened(draftId))
        assertTrue(database.revertMessageOpened(draftId))
        assertEquals("DRAFT", database.listMessageDrafts().single().status)

        database.updateLead(leadId, "Consent-gated customer", "+201009999999", "", "LEAD", "")
        assertFalse("Changing the lead number invalidates the old consent binding", database.canContactLead(leadId, "WHATSAPP"))
        assertFalse("An old draft cannot be opened against a new number", database.markMessageOpened(draftId))
        assertTrue(database.revokeContactAuthorization(leadId))
        assertFalse(database.canContactLead(leadId, "WHATSAPP"))
        assertFalse(database.markMessageOpened(draftId))
        assertFalse(database.listMessageDrafts().single().contactAllowed)
        database.close()
    }

    @Test
    fun explicitlySharedTextIsSavedToInboxAndDeduplicated() = kotlinx.coroutines.runBlocking {
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, "Client asks for a new landing page.")
        val repository = BusinessShareIntakeRepository(context)
        val first = repository.importSharedIntent(intent)
        val second = BusinessShareIntakeRepository(context).importSharedIntent(intent)
        assertEquals(1, first.textCount)
        assertEquals(1, second.textCount)
        assertEquals(first.inboxIds.single(), second.inboxIds.single())
        val database = BusinessLedgerDatabase(context)
        assertEquals(1, database.listInbox().size)
        database.close()
    }

    @Test
    fun explicitlySharedNonImageFilesRemainInertAndAreTaggedAsFiles() {
        val database = BusinessLedgerDatabase(context)
        val mediaRoot = File(context.filesDir, "business-media").apply { mkdirs() }
        val mediaFile = File(mediaRoot, "proposal.pdf").apply {
            writeBytes("%PDF-1.4 inert test bytes".toByteArray())
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(mediaFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        val id = database.addInboxMedia(mediaFile.absolutePath, "application/pdf", digest, "Shared proposal")
        val item = database.getInboxItem(id)!!
        assertEquals("FILE", item.kind)
        assertEquals("application/pdf", item.mimeType)
        assertEquals(digest, item.sha256)
        assertEquals(mediaFile.absolutePath, item.mediaPath)
        database.close()
    }

    @Test
    fun paymentNotificationIsOnlyUnverifiedInboxEvidenceUntilOwnerConfirms() {
        val database = BusinessLedgerDatabase(context)
        database.addNotificationInbox(
            "com.example.wallet",
            "Vodafone Cash",
            "EGP 100 received. Transaction REF-778"
        )
        val alert = database.listInbox().single()
        assertTrue(alert.possiblePayment)
        assertEquals("NEEDS_REVIEW", alert.status)
        assertTrue(database.listPayments().isEmpty())
        database.close()
    }

    @Test
    fun repeatedNotificationUpdatesDeduplicateButSeparateEventsRemainDistinct() {
        val database = BusinessLedgerDatabase(context)
        val first = database.addNotificationInbox(
            "com.example.wallet", "Wallet", "EGP 100 received", eventKey = "notification-a"
        )
        val duplicate = database.addNotificationInbox(
            "com.example.wallet", "Wallet", "EGP 100 received", eventKey = "notification-a"
        )
        val second = database.addNotificationInbox(
            "com.example.wallet", "Wallet", "EGP 100 received", eventKey = "notification-b"
        )
        assertEquals(first, duplicate)
        assertTrue(first != second)
        assertEquals(2, database.listInbox().size)
        assertTrue(database.listPayments().isEmpty())
        database.close()
    }

    @Test
    fun notificationCaptureIsDisabledUntilBothGlobalAndPackageConsentAreSet() {
        val preferences = context.getSharedPreferences("friday_business_notification_capture", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val store = BusinessNotificationCaptureStore(context)
        assertFalse(store.isEnabled())
        store.recordObservedPackage("com.whatsapp")
        assertTrue("com.whatsapp" in store.observedPackages())
        assertFalse(store.isPackageAllowed("com.whatsapp"))
        store.setPackageAllowed("com.whatsapp", true)
        assertTrue(store.isPackageAllowed("com.whatsapp"))
        assertFalse(store.isEnabled())
        store.setEnabled(true)
        assertTrue(store.isEnabled())
        assertTrue(store.isPackageAllowed("com.whatsapp"))
        preferences.edit().clear().commit()
    }

    @Test
    fun invalidSiteUrlsAndUnsafePaymentAmountsAreRejected() {
        val database = BusinessLedgerDatabase(context)
        val leadId = database.createLead("Safe customer")
        assertTrue(runCatching { database.createSite(leadId, "Bad site", "javascript:alert(1)") }.isFailure)
        assertTrue(runCatching { database.createSite(leadId, "Credential URL", "https://user:pass@example.test") }.isFailure)
        assertTrue(runCatching { database.createPayment(leadId, -1) }.isFailure)
        assertTrue(runCatching {
            database.updateLead(leadId, "Safe customer", "", "", "ADMIN", "")
        }.isFailure)
        database.close()
    }
    @Test
    fun versionTwoLedgerMigratesContactAuthorizationWithoutLosingLeads() {
        context.deleteDatabase("friday-business-ledger.db")
        context.openOrCreateDatabase("friday-business-ledger.db", Context.MODE_PRIVATE, null).use { legacy ->
            legacy.execSQL(
                "CREATE TABLE leads (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', stage TEXT NOT NULL DEFAULT 'LEAD', notes TEXT NOT NULL DEFAULT '', next_follow_up_at INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)"
            )
            legacy.execSQL(
                "INSERT INTO leads (id, name, phone, email, stage, notes, created_at, updated_at) VALUES (7, 'Existing v2 lead', '+201001234567', '', 'LEAD', '', 1, 1)"
            )
            legacy.version = 2
        }

        val database = BusinessLedgerDatabase(context)
        try {
            assertEquals("Existing v2 lead", database.getLead(7)?.name)
            assertTrue(
                database.recordContactAuthorization(
                    7,
                    setOf("WHATSAPP"),
                    "test://prior-consent",
                    System.currentTimeMillis() - 60_000,
                    "test://permit-or-exemption",
                    ownerConfirmed = true
                )
            )
            assertTrue(database.canContactLead(7, "WHATSAPP"))
        } finally {
            database.close()
            context.deleteDatabase("friday-business-ledger.db")
        }
    }


}
