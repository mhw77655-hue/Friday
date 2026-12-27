package ai.friday.assistant.business

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class BusinessLead(
    val id: Long,
    val name: String,
    val phone: String,
    val email: String,
    val stage: String,
    val notes: String,
    val nextFollowUpAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class BusinessSite(
    val id: Long,
    val leadId: Long,
    val title: String,
    val url: String,
    val platform: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class BusinessSiteArtifact(
    val id: Long,
    val siteId: Long,
    val relativePath: String,
    val mimeType: String,
    val sha256: String,
    val bytes: Long,
    val updatedAt: Long
)

data class BusinessInboxItem(
    val id: Long,
    val kind: String,
    val body: String,
    val mediaPath: String?,
    val mimeType: String?,
    val sourcePackage: String?,
    val sha256: String?,
    val possiblePayment: Boolean,
    val status: String,
    val leadId: Long?,
    val createdAt: Long
)

data class BusinessContactAuthorization(
    val leadId: Long,
    val channels: Set<String>,
    val recipientByChannel: Map<String, String>,
    val consentEvidenceReference: String,
    val consentAtEpochMs: Long,
    val permitEvidenceReference: String,
    val permitConfirmedAtEpochMs: Long,
    val ownerConfirmed: Boolean,
    val updatedAtEpochMs: Long
)

data class BusinessMessageDraft(
    val id: Long,
    val leadId: Long?,
    val channel: String,
    val recipient: String,
    val body: String,
    val status: String,
    val createdAt: Long,
    val openedAt: Long?,
    val contactAllowed: Boolean = false
)

data class BusinessPayment(
    val id: Long,
    val leadId: Long?,
    val amountMinor: Long,
    val currency: String,
    val provider: String,
    val reference: String,
    val status: String,
    val sourceInboxId: Long?,
    val notes: String,
    val createdAt: Long,
    val receivedAt: Long?
)

data class BusinessFollowUp(
    val id: Long,
    val leadId: Long,
    val leadName: String,
    val dueAt: Long,
    val note: String,
    val status: String,
    val createdAt: Long
)

data class BusinessSiteContentDraft(
    val id: Long,
    val siteId: Long,
    val inboxItemId: Long,
    val caption: String,
    val status: String,
    val createdAt: Long
)

/**
 * Local-only CRM ledger. No account, vendor SDK, server or network access.
 * SQLite foreign keys and transactions keep leads, sites, messages, payments
 * and share-intake records consistent. Notification-derived data is always
 * stored as unverified inbox evidence; it never confirms a payment by itself.
 */
class BusinessLedgerDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, SCHEMA_VERSION) {
    private val appContext = context.applicationContext

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        SCHEMA.forEach { statement -> db.execSQL(statement) }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.beginTransaction()
        try {
            if (oldVersion < 1) {
                SCHEMA.filterNot {
                    it == SITE_ARTIFACTS_SCHEMA || it == CONTACT_AUTHORIZATION_SCHEMA
                }.forEach { statement -> db.execSQL(statement) }
            }
            if (oldVersion < 2) db.execSQL(SITE_ARTIFACTS_SCHEMA)
            if (oldVersion < 3) db.execSQL(CONTACT_AUTHORIZATION_SCHEMA)
            else if (oldVersion < 4) {
                // Existing v3 authorizations were not bound to an exact address.
                // Empty recipient bindings deliberately fail closed until the owner
                // re-confirms the current number/email.
                db.execSQL("ALTER TABLE contact_authorizations ADD COLUMN recipients_json TEXT NOT NULL DEFAULT '{}' ")
            }
            // Future schema changes must add forward-only ALTER TABLE migrations.
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun createLead(
        name: String,
        phone: String = "",
        email: String = "",
        notes: String = "",
        nextFollowUpAt: Long? = null
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 160) { "business_lead_name_invalid" }
        require(phone.length <= 64 && email.length <= 254 && notes.length <= 8_000) {
            "business_lead_field_too_large"
        }
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("name", cleanName)
            put("phone", phone.trim())
            put("email", email.trim())
            put("stage", "LEAD")
            put("notes", notes.trim())
            if (nextFollowUpAt != null) put("next_follow_up_at", nextFollowUpAt) else putNull("next_follow_up_at")
            put("created_at", now)
            put("updated_at", now)
        }
        return writableDatabase.insertOrThrow("leads", null, values)
    }

    @Synchronized
    fun updateLead(leadId: Long, name: String, phone: String, email: String, stage: String, notes: String): Boolean {
        require(leadId > 0 && name.isNotBlank() && name.length <= 160)
        require(phone.length <= 64 && email.length <= 254 && notes.length <= 8_000)
        require(stage in LEAD_STAGES) { "business_lead_stage_invalid" }
        val values = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
            put("email", email.trim())
            put("stage", stage)
            put("notes", notes.trim())
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update("leads", values, "id = ?", arrayOf(leadId.toString())) == 1
    }

    fun listLeads(): List<BusinessLead> = readableDatabase.rawQuery(
        "SELECT id,name,phone,email,stage,notes,next_follow_up_at,created_at,updated_at FROM leads ORDER BY updated_at DESC",
        null
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toLead()) } }

    fun getLead(leadId: Long): BusinessLead? = readableDatabase.rawQuery(
        "SELECT id,name,phone,email,stage,notes,next_follow_up_at,created_at,updated_at FROM leads WHERE id = ?",
        arrayOf(leadId.toString())
    ).use { if (it.moveToFirst()) it.toLead() else null }

    @Synchronized
    fun createSite(leadId: Long, title: String, url: String, platform: String = "CUSTOM"): Long {
        require(getLead(leadId) != null) { "business_lead_not_found" }
        require(title.isNotBlank() && title.length <= 120) { "business_site_title_invalid" }
        val parsed = android.net.Uri.parse(url.trim())
        require(parsed.scheme in setOf("https", "http") && !parsed.host.isNullOrBlank() &&
            parsed.userInfo.isNullOrBlank() && url.length <= 2_048) { "business_site_url_invalid" }
        require(platform in SITE_PLATFORMS) { "business_site_platform_invalid" }
        val now = System.currentTimeMillis()
        return writableDatabase.insertOrThrow("sites", null, ContentValues().apply {
            put("lead_id", leadId)
            put("title", title.trim())
            put("url", url.trim())
            put("platform", platform)
            put("status", "ACTIVE")
            put("created_at", now)
            put("updated_at", now)
        })
    }

    fun listSites(): List<BusinessSite> = readableDatabase.rawQuery(
        "SELECT id,lead_id,title,url,platform,status,created_at,updated_at FROM sites ORDER BY updated_at DESC",
        null
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toSite()) } }

    fun getSite(siteId: Long): BusinessSite? = readableDatabase.rawQuery(
        "SELECT id,lead_id,title,url,platform,status,created_at,updated_at FROM sites WHERE id = ?",
        arrayOf(siteId.toString())
    ).use { if (it.moveToFirst()) it.toSite() else null }

    @Synchronized
    fun upsertSiteArtifact(
        siteId: Long,
        relativePath: String,
        mimeType: String,
        digest: String,
        bytes: Long
    ): Long {
        require(getSite(siteId) != null) { "business_site_not_found" }
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        require(mimeType == BusinessSiteArtifactPathPolicy.mimeTypeFor(relativePath)) {
            "business_site_artifact_mime_invalid"
        }
        require(digest.matches(Regex("^[a-f0-9]{64}$")) &&
            bytes in 1..BusinessSiteArtifactPathPolicy.MAX_FILE_BYTES) {
            "business_site_artifact_metadata_invalid"
        }
        val values = ContentValues().apply {
            put("mime_type", mimeType)
            put("sha256", digest)
            put("bytes", bytes)
            put("updated_at", System.currentTimeMillis())
        }
        val updated = writableDatabase.update(
            "site_artifacts", values, "site_id = ? AND relative_path = ?",
            arrayOf(siteId.toString(), relativePath)
        )
        if (updated == 1) {
            return getSiteArtifact(siteId, relativePath)?.id
                ?: throw IllegalStateException("business_site_artifact_update_lost")
        }
        return writableDatabase.insertOrThrow("site_artifacts", null, ContentValues(values).apply {
            put("site_id", siteId)
            put("relative_path", relativePath)
        })
    }

    fun listSiteArtifacts(siteId: Long): List<BusinessSiteArtifact> = readableDatabase.rawQuery(
        "SELECT id,site_id,relative_path,mime_type,sha256,bytes,updated_at FROM site_artifacts WHERE site_id = ? ORDER BY relative_path",
        arrayOf(siteId.toString())
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toSiteArtifact()) } }

    fun getSiteArtifact(siteId: Long, relativePath: String): BusinessSiteArtifact? {
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        return readableDatabase.rawQuery(
            "SELECT id,site_id,relative_path,mime_type,sha256,bytes,updated_at FROM site_artifacts WHERE site_id = ? AND relative_path = ?",
            arrayOf(siteId.toString(), relativePath)
        ).use { if (it.moveToFirst()) it.toSiteArtifact() else null }
    }

    @Synchronized
    fun deleteSiteArtifact(siteId: Long, relativePath: String): Boolean {
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        return writableDatabase.delete(
            "site_artifacts", "site_id = ? AND relative_path = ?",
            arrayOf(siteId.toString(), relativePath)
        ) == 1
    }

    @Synchronized
    fun addInboxText(text: String, sourcePackage: String? = null): Long {
        val body = text.trim()
        require(body.isNotEmpty() && body.toByteArray(Charsets.UTF_8).size <= MAX_INBOX_TEXT_BYTES) {
            "business_inbox_text_invalid_or_too_large"
        }
        return insertInbox(
            kind = "TEXT", body = body, mediaPath = null, mimeType = "text/plain",
            sourcePackage = sourcePackage, sha256 = sha256(body.toByteArray(Charsets.UTF_8)),
            possiblePayment = looksLikePayment(body)
        )
    }

    @Synchronized
    fun addInboxMedia(
        mediaPath: String,
        mimeType: String,
        digest: String,
        caption: String = "",
        sourcePackage: String? = null
    ): Long {
        require(mediaPath.isNotBlank() && mediaPath.length <= 2_048)
        require(mimeType in ALLOWED_SHARE_MIME_TYPES)
        require(digest.matches(Regex("^[a-f0-9]{64}$")))
        val mediaRoot = File(appContext.filesDir, "business-media").canonicalFile
        val mediaFile = File(mediaPath).canonicalFile
        require(mediaFile.parentFile == mediaRoot && mediaFile.isFile &&
            mediaFile.length() in 1..MAX_IMAGE_BYTES) { "business_media_path_invalid" }
        require(sha256(mediaFile) == digest) { "business_media_digest_mismatch" }
        return insertInbox(
            kind = if (mimeType.startsWith("image/")) "IMAGE" else "FILE", body = caption.take(MAX_CAPTION_CHARS), mediaPath = mediaPath,
            mimeType = mimeType, sourcePackage = sourcePackage, sha256 = digest,
            possiblePayment = false
        )
    }

    @Synchronized
    fun addNotificationInbox(
        sourcePackage: String,
        title: String,
        text: String,
        eventKey: String = ""
    ): Long {
        require(sourcePackage.isNotBlank() && sourcePackage.length <= 200)
        val body = listOf(title.trim(), text.trim()).filter { it.isNotBlank() }.joinToString("\n")
        require(body.isNotBlank() && body.toByteArray(Charsets.UTF_8).size <= MAX_NOTIFICATION_BYTES)
        val digest = sha256("$sourcePackage\n$eventKey\n$body".toByteArray(Charsets.UTF_8))
        return insertInbox(
            kind = "NOTIFICATION", body = body, mediaPath = null, mimeType = null,
            sourcePackage = sourcePackage, sha256 = digest, possiblePayment = looksLikePayment(body)
        )
    }

    private fun insertInbox(
        kind: String,
        body: String,
        mediaPath: String?,
        mimeType: String?,
        sourcePackage: String?,
        sha256: String,
        possiblePayment: Boolean
    ): Long {
        val existingId = readableDatabase.rawQuery(
            "SELECT id FROM inbox_items WHERE sha256 = ?", arrayOf(sha256)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
        if (existingId != null) return existingId
        val currentCount = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM inbox_items", null
        ).use { cursor -> cursor.moveToFirst(); cursor.getInt(0) }
        require(currentCount < MAX_INBOX_ITEMS) { "business_inbox_capacity_reached" }
        val values = ContentValues().apply {
            put("kind", kind)
            put("body", body)
            if (mediaPath != null) put("media_path", mediaPath) else putNull("media_path")
            if (mimeType != null) put("mime_type", mimeType) else putNull("mime_type")
            if (sourcePackage != null) put("source_package", sourcePackage) else putNull("source_package")
            put("sha256", sha256)
            put("possible_payment", if (possiblePayment) 1 else 0)
            put("status", "NEEDS_REVIEW")
            put("created_at", System.currentTimeMillis())
        }
        val id = writableDatabase.insertWithOnConflict(
            "inbox_items", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (id >= 0) return id
        return readableDatabase.rawQuery(
            "SELECT id FROM inbox_items WHERE sha256 = ?", arrayOf(sha256)
        ).use { cursor ->
            require(cursor.moveToFirst()) { "business_inbox_dedup_lookup_failed" }
            cursor.getLong(0)
        }
    }

    fun findInboxBySha(digest: String): BusinessInboxItem? {
        require(digest.matches(Regex("^[a-f0-9]{64}$")))
        return readableDatabase.rawQuery(
            "SELECT id,kind,body,media_path,mime_type,source_package,sha256,possible_payment,status,lead_id,created_at " +
                "FROM inbox_items WHERE sha256 = ?",
            arrayOf(digest)
        ).use { if (it.moveToFirst()) it.toInboxItem() else null }
    }

    fun listInbox(limit: Int = 100): List<BusinessInboxItem> {
        require(limit in 1..200)
        return readableDatabase.rawQuery(
            "SELECT id,kind,body,media_path,mime_type,source_package,sha256,possible_payment,status,lead_id,created_at " +
                "FROM inbox_items ORDER BY created_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toInboxItem()) } }
    }

    fun getInboxItem(inboxId: Long): BusinessInboxItem? = readableDatabase.rawQuery(
        "SELECT id,kind,body,media_path,mime_type,source_package,sha256,possible_payment,status,lead_id,created_at " +
            "FROM inbox_items WHERE id = ?",
        arrayOf(inboxId.toString())
    ).use { if (it.moveToFirst()) it.toInboxItem() else null }

    @Synchronized
    fun deleteInboxItem(inboxId: Long): Boolean {
        require(inboxId > 0)
        val item = readableDatabase.rawQuery(
            "SELECT id,kind,body,media_path,mime_type,source_package,sha256,possible_payment,status,lead_id,created_at " +
                "FROM inbox_items WHERE id = ?",
            arrayOf(inboxId.toString())
        ).use { if (it.moveToFirst()) it.toInboxItem() else null } ?: return false
        val db = writableDatabase
        db.beginTransaction()
        try {
            val deleted = db.delete("inbox_items", "id = ?", arrayOf(inboxId.toString())) == 1
            if (!deleted) return false
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        item.mediaPath?.let { path ->
            runCatching {
                val mediaRoot = File(appContext.filesDir, "business-media").canonicalFile
                val file = File(path).canonicalFile
                if (file.parentFile == mediaRoot && file.isFile) file.delete()
            }
        }
        return true
    }

    @Synchronized
    fun attachInboxToLead(inboxId: Long, leadId: Long): Boolean {
        require(getLead(leadId) != null) { "business_lead_not_found" }
        return writableDatabase.update(
            "inbox_items",
            ContentValues().apply { put("lead_id", leadId); put("status", "REVIEWED") },
            "id = ?", arrayOf(inboxId.toString())
        ) == 1
    }

    @Synchronized
    fun recordContactAuthorization(
        leadId: Long,
        channels: Set<String>,
        consentEvidenceReference: String,
        consentAtEpochMs: Long,
        permitEvidenceReference: String,
        ownerConfirmed: Boolean
    ): Boolean {
        val lead = getLead(leadId) ?: throw IllegalArgumentException("business_lead_not_found")
        require(channels.isNotEmpty() && channels.all { it in MESSAGE_CHANNELS }) {
            "business_contact_channels_invalid"
        }
        val recipients = channels.associateWith { channel ->
            val raw = if (channel == "EMAIL") lead.email else lead.phone
            normalizeContactRecipient(channel, raw)
                ?: throw IllegalArgumentException("business_contact_recipient_missing_or_invalid:$channel")
        }
        val consentRef = consentEvidenceReference.trim()
        val permitRef = permitEvidenceReference.trim()
        require(consentRef.isNotEmpty() && consentRef.length <= 512) { "business_consent_evidence_required" }
        require(permitRef.isNotEmpty() && permitRef.length <= 512) { "business_permit_evidence_required" }
        val now = System.currentTimeMillis()
        require(consentAtEpochMs > 0 && consentAtEpochMs < now) { "business_consent_must_precede_contact" }
        require(ownerConfirmed) { "business_contact_owner_confirmation_required" }
        val channelsJson = org.json.JSONArray(channels.sorted()).toString()
        val recipientsJson = org.json.JSONObject(recipients).toString()
        writableDatabase.insertWithOnConflict(
            "contact_authorizations",
            null,
            ContentValues().apply {
                put("lead_id", leadId)
                put("channels", channelsJson)
                put("recipients_json", recipientsJson)
                put("consent_evidence_reference", consentRef)
                put("consent_at", consentAtEpochMs)
                put("permit_evidence_reference", permitRef)
                put("permit_confirmed_at", now)
                put("owner_confirmed", 1)
                put("updated_at", now)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
        return true
    }

    @Synchronized
    fun revokeContactAuthorization(leadId: Long): Boolean =
        writableDatabase.delete("contact_authorizations", "lead_id = ?", arrayOf(leadId.toString())) == 1

    fun getContactAuthorization(leadId: Long): BusinessContactAuthorization? =
        readableDatabase.rawQuery(
            "SELECT channels,recipients_json,consent_evidence_reference,consent_at,permit_evidence_reference,permit_confirmed_at,owner_confirmed,updated_at " +
                "FROM contact_authorizations WHERE lead_id = ?",
            arrayOf(leadId.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val channels = runCatching {
                val array = org.json.JSONArray(cursor.getString(0))
                (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.toSet()
            }.getOrDefault(emptySet())
            val recipients = runCatching {
                val json = org.json.JSONObject(cursor.getString(1))
                channels.mapNotNull { channel ->
                    json.optString(channel).takeIf(String::isNotBlank)?.let { channel to it }
                }.toMap()
            }.getOrDefault(emptyMap())
            BusinessContactAuthorization(
                leadId = leadId,
                channels = channels,
                recipientByChannel = recipients,
                consentEvidenceReference = cursor.getString(2),
                consentAtEpochMs = cursor.getLong(3),
                permitEvidenceReference = cursor.getString(4),
                permitConfirmedAtEpochMs = cursor.getLong(5),
                ownerConfirmed = cursor.getInt(6) == 1,
                updatedAtEpochMs = cursor.getLong(7)
            )
        }

    fun canContactLead(leadId: Long, channel: String, recipient: String? = null): Boolean {
        if (channel !in MESSAGE_CHANNELS) return false
        val lead = getLead(leadId) ?: return false
        val authorization = getContactAuthorization(leadId) ?: return false
        val currentRecipient = normalizeContactRecipient(
            channel,
            if (channel == "EMAIL") lead.email else lead.phone
        ) ?: return false
        val requestedRecipient = normalizeContactRecipient(channel, recipient ?: currentRecipient) ?: return false
        val authorizedRecipient = authorization.recipientByChannel[channel] ?: return false
        val now = System.currentTimeMillis()
        return authorization.ownerConfirmed &&
            channel in authorization.channels &&
            authorizedRecipient == currentRecipient &&
            requestedRecipient == currentRecipient &&
            authorization.consentEvidenceReference.isNotBlank() &&
            authorization.consentAtEpochMs > 0 && authorization.consentAtEpochMs < now &&
            authorization.permitEvidenceReference.isNotBlank() &&
            authorization.permitConfirmedAtEpochMs in 1..now
    }

    fun canContactLead(leadId: Long, channel: String): Boolean {
        if (channel !in MESSAGE_CHANNELS) return false
        val authorization = getContactAuthorization(leadId) ?: return false
        val now = System.currentTimeMillis()
        return authorization.ownerConfirmed &&
            channel in authorization.channels &&
            authorization.consentEvidenceReference.isNotBlank() &&
            authorization.consentAtEpochMs > 0 && authorization.consentAtEpochMs < now &&
            authorization.permitEvidenceReference.isNotBlank() &&
            authorization.permitConfirmedAtEpochMs in 1..now
    }

    @Synchronized
    fun createMessageDraft(leadId: Long?, channel: String, recipient: String, body: String): Long {
        require(channel in MESSAGE_CHANNELS && recipient.isNotBlank() && recipient.length <= 254)
        require(body.isNotBlank() && body.toByteArray(Charsets.UTF_8).size <= MAX_MESSAGE_BYTES)
        val authorizedLeadId = requireNotNull(leadId) { "business_message_lead_required" }
        require(getLead(authorizedLeadId) != null) { "business_lead_not_found" }
        // Creating a local draft is not outbound contact. Consent and permit
        // evidence are rechecked atomically before opening the external channel.
        return writableDatabase.insertOrThrow("message_queue", null, ContentValues().apply {
            put("lead_id", authorizedLeadId)
            put("channel", channel)
            put("recipient", recipient.trim())
            put("body", body.trim())
            put("status", "DRAFT")
            put("created_at", System.currentTimeMillis())
        })
    }

    fun listMessageDrafts(limit: Int = 100): List<BusinessMessageDraft> {
        require(limit in 1..200)
        val drafts = readableDatabase.rawQuery(
            "SELECT id,lead_id,channel,recipient,body,status,created_at,opened_at FROM message_queue " +
                "ORDER BY created_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toMessageDraft()) } }
        return drafts.map { draft ->
            draft.copy(contactAllowed = draft.leadId?.let { canContactLead(it, draft.channel, draft.recipient) } == true)
        }
    }

    @Synchronized
    fun markMessageOpened(draftId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val draft = db.rawQuery(
                "SELECT lead_id,channel,recipient FROM message_queue WHERE id = ? AND status = 'DRAFT'",
                arrayOf(draftId.toString())
            ).use { cursor ->
                if (!cursor.moveToFirst() || cursor.isNull(0)) null
                else Triple(cursor.getLong(0), cursor.getString(1), cursor.getString(2))
            } ?: return false
            if (!canContactLead(draft.first, draft.second, draft.third)) return false
            val updated = db.update(
                "message_queue",
                ContentValues().apply {
                    put("status", "OPENED_IN_EXTERNAL_APP")
                    put("opened_at", System.currentTimeMillis())
                },
                "id = ? AND status = 'DRAFT'", arrayOf(draftId.toString())
            )
            if (updated == 1) db.setTransactionSuccessful()
            return updated == 1
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun revertMessageOpened(draftId: Long): Boolean = writableDatabase.update(
        "message_queue",
        ContentValues().apply {
            put("status", "DRAFT")
            putNull("opened_at")
        },
        "id = ? AND status = 'OPENED_IN_EXTERNAL_APP' AND confirmed_sent_at IS NULL",
        arrayOf(draftId.toString())
    ) == 1

    @Synchronized
    fun createPayment(
        leadId: Long?,
        amountMinor: Long,
        currency: String = "EGP",
        provider: String = "",
        reference: String = "",
        sourceInboxId: Long? = null,
        notes: String = ""
    ): Long {
        require(amountMinor > 0 && amountMinor <= MAX_PAYMENT_MINOR)
        require(currency.matches(Regex("^[A-Z]{3}$")))
        require(provider.length <= 100 && reference.length <= 160 && notes.length <= 2_000)
        if (leadId != null) require(getLead(leadId) != null) { "business_lead_not_found" }
        val now = System.currentTimeMillis()
        return writableDatabase.insertOrThrow("payments", null, ContentValues().apply {
            if (leadId != null) put("lead_id", leadId) else putNull("lead_id")
            put("amount_minor", amountMinor)
            put("currency", currency)
            put("provider", provider.trim())
            put("reference", reference.trim())
            put("status", "PENDING")
            if (sourceInboxId != null) put("source_inbox_id", sourceInboxId) else putNull("source_inbox_id")
            put("notes", notes.trim())
            put("created_at", now)
        })
    }

    @Synchronized
    fun confirmPaymentReceived(paymentId: Long): Boolean = writableDatabase.update(
        "payments",
        ContentValues().apply { put("status", "CONFIRMED_BY_OWNER"); put("received_at", System.currentTimeMillis()) },
        "id = ? AND status = 'PENDING'", arrayOf(paymentId.toString())
    ) == 1

    fun listPayments(limit: Int = 100): List<BusinessPayment> {
        require(limit in 1..200)
        return readableDatabase.rawQuery(
            "SELECT id,lead_id,amount_minor,currency,provider,reference,status,source_inbox_id,notes,created_at,received_at " +
                "FROM payments ORDER BY created_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toPayment()) } }
    }

    @Synchronized
    fun scheduleFollowUp(leadId: Long, dueAt: Long, note: String = ""): Long {
        require(getLead(leadId) != null && dueAt > 0 && note.length <= 1_000)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insertOrThrow("followups", null, ContentValues().apply {
                put("lead_id", leadId)
                put("due_at", dueAt)
                put("note", note.trim())
                put("status", "OPEN")
                put("created_at", now)
            })
            db.update(
                "leads", ContentValues().apply { put("next_follow_up_at", dueAt); put("updated_at", now) },
                "id = ?", arrayOf(leadId.toString())
            )
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun listFollowUps(limit: Int = 100): List<BusinessFollowUp> {
        require(limit in 1..200)
        return readableDatabase.rawQuery(
            "SELECT f.id,f.lead_id,l.name,f.due_at,f.note,f.status,f.created_at " +
                "FROM followups f INNER JOIN leads l ON l.id=f.lead_id " +
                "WHERE f.status='OPEN' ORDER BY f.due_at ASC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toFollowUp()) } }
    }

    fun dueFollowUps(now: Long = System.currentTimeMillis()): List<BusinessFollowUp> =
        readableDatabase.rawQuery(
            "SELECT f.id,f.lead_id,l.name,f.due_at,f.note,f.status,f.created_at " +
                "FROM followups f INNER JOIN leads l ON l.id=f.lead_id " +
                "WHERE f.status='OPEN' AND f.due_at <= ? ORDER BY f.due_at ASC LIMIT 50",
            arrayOf(now.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toFollowUp()) } }

    @Synchronized
    fun completeFollowUp(followUpId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val leadId = db.rawQuery(
                "SELECT lead_id FROM followups WHERE id = ? AND status = 'OPEN'",
                arrayOf(followUpId.toString())
            ).use { if (it.moveToFirst()) it.getLong(0) else null } ?: return false
            val changed = db.update(
                "followups", ContentValues().apply {
                    put("status", "COMPLETED"); put("completed_at", System.currentTimeMillis())
                }, "id = ?", arrayOf(followUpId.toString())
            ) == 1
            if (changed) {
                val next = db.rawQuery(
                    "SELECT MIN(due_at) FROM followups WHERE lead_id = ? AND status='OPEN'",
                    arrayOf(leadId.toString())
                ).use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
                val values = ContentValues().apply {
                    if (next != null) put("next_follow_up_at", next) else putNull("next_follow_up_at")
                    put("updated_at", System.currentTimeMillis())
                }
                db.update("leads", values, "id = ?", arrayOf(leadId.toString()))
            }
            db.setTransactionSuccessful()
            return changed
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun createSiteContentDraft(siteId: Long, inboxItemId: Long, caption: String = ""): Long {
        require(caption.length <= MAX_CAPTION_CHARS)
        val db = writableDatabase
        val exists = db.rawQuery(
            "SELECT COUNT(*) FROM sites s JOIN inbox_items i ON i.id=? WHERE s.id=? AND i.kind='IMAGE' AND (i.lead_id IS NULL OR i.lead_id=s.lead_id)",
            arrayOf(inboxItemId.toString(), siteId.toString())
        ).use { it.moveToFirst(); it.getInt(0) > 0 }
        require(exists) { "business_site_or_image_not_found" }
        return db.insertOrThrow("site_content_drafts", null, ContentValues().apply {
            put("site_id", siteId)
            put("inbox_item_id", inboxItemId)
            put("caption", caption.trim())
            put("status", "NEEDS_OWNER_PUBLISH")
            put("created_at", System.currentTimeMillis())
        })
    }

    fun listSiteContentDrafts(): List<BusinessSiteContentDraft> = readableDatabase.rawQuery(
        "SELECT id,site_id,inbox_item_id,caption,status,created_at FROM site_content_drafts ORDER BY created_at DESC",
        null
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toSiteContentDraft()) } }

    private fun Cursor.toLead() = BusinessLead(
        getLong(0), getString(1), getString(2), getString(3), getString(4), getString(5),
        if (isNull(6)) null else getLong(6), getLong(7), getLong(8)
    )
    private fun Cursor.toSite() = BusinessSite(
        getLong(0), getLong(1), getString(2), getString(3), getString(4), getString(5), getLong(6), getLong(7)
    )

    private fun Cursor.toSiteArtifact() = BusinessSiteArtifact(
        getLong(0), getLong(1), getString(2), getString(3), getString(4), getLong(5), getLong(6)
    )
    private fun Cursor.toInboxItem() = BusinessInboxItem(
        getLong(0), getString(1), getString(2), getStringOrNull(3), getStringOrNull(4),
        getStringOrNull(5), getStringOrNull(6), getInt(7) == 1, getString(8),
        if (isNull(9)) null else getLong(9), getLong(10)
    )
    private fun Cursor.toMessageDraft() = BusinessMessageDraft(
        getLong(0), if (isNull(1)) null else getLong(1), getString(2), getString(3),
        getString(4), getString(5), getLong(6), if (isNull(7)) null else getLong(7)
    )
    private fun Cursor.toPayment() = BusinessPayment(
        getLong(0), if (isNull(1)) null else getLong(1), getLong(2), getString(3), getString(4),
        getString(5), getString(6), if (isNull(7)) null else getLong(7), getString(8), getLong(9),
        if (isNull(10)) null else getLong(10)
    )
    private fun Cursor.toFollowUp() = BusinessFollowUp(
        getLong(0), getLong(1), getString(2), getLong(3), getString(4), getString(5), getLong(6)
    )
    private fun Cursor.toSiteContentDraft() = BusinessSiteContentDraft(
        getLong(0), getLong(1), getLong(2), getString(3), getString(4), getLong(5)
    )
    private fun Cursor.getStringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)

    companion object {
        private const val SITE_ARTIFACTS_SCHEMA =
            "CREATE TABLE site_artifacts (id INTEGER PRIMARY KEY AUTOINCREMENT, site_id INTEGER NOT NULL REFERENCES sites(id) ON DELETE CASCADE, relative_path TEXT NOT NULL, mime_type TEXT NOT NULL, sha256 TEXT NOT NULL, bytes INTEGER NOT NULL CHECK(bytes > 0), updated_at INTEGER NOT NULL, UNIQUE(site_id, relative_path))"
        private const val CONTACT_AUTHORIZATION_SCHEMA =
            "CREATE TABLE contact_authorizations (lead_id INTEGER PRIMARY KEY REFERENCES leads(id) ON DELETE CASCADE, channels TEXT NOT NULL, recipients_json TEXT NOT NULL DEFAULT '{}', consent_evidence_reference TEXT NOT NULL, consent_at INTEGER NOT NULL, permit_evidence_reference TEXT NOT NULL, permit_confirmed_at INTEGER NOT NULL, owner_confirmed INTEGER NOT NULL CHECK(owner_confirmed IN (0,1)), updated_at INTEGER NOT NULL)"
        private const val DATABASE_NAME = "friday-business-ledger.db"
        private const val SCHEMA_VERSION = 4
        const val MAX_INBOX_TEXT_BYTES = 32 * 1024
        const val MAX_NOTIFICATION_BYTES = 8 * 1024
        const val MAX_MESSAGE_BYTES = 8 * 1024
        private const val MAX_INBOX_ITEMS = 5_000
        const val MAX_CAPTION_CHARS = 1_000
        private const val MAX_PAYMENT_MINOR = 9_000_000_000_000L
        private val LEAD_STAGES = setOf("LEAD", "CONTACTED", "PROPOSAL", "CUSTOMER", "PAUSED", "CLOSED")
        private val SITE_PLATFORMS = setOf("CUSTOM", "WIX", "WORDPRESS", "GITHUB_PAGES", "OTHER")
        private val MESSAGE_CHANNELS = setOf("WHATSAPP", "SMS", "EMAIL")
        private fun normalizeContactRecipient(channel: String, value: String): String? {
            val clean = value.trim()
            return when (channel) {
                "WHATSAPP", "SMS" -> {
                    val digits = clean.filter(Char::isDigit).let { if (it.startsWith("00")) it.drop(2) else it }
                    digits.takeIf { it.length in 8..15 }
                }
                "EMAIL" -> clean.lowercase(java.util.Locale.ROOT)
                    .takeIf { it.length <= 254 && it.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) }
                else -> null
            }
        }
        private val ALLOWED_SHARE_MIME_TYPES = setOf(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif",
            "image/heic", "image/heif", "image/avif",
            "text/plain", "text/markdown", "text/css", "text/html", "application/json",
            "application/pdf", "application/zip", "application/octet-stream"
        )
        private const val MAX_IMAGE_BYTES = 25L * 1024 * 1024
        private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
        private fun looksLikePayment(text: String): Boolean =
            PAYMENT_HINT.containsMatchIn(text)
        private val PAYMENT_HINT = Regex(
            "(?i)(EGP|LE|جنيه|vodafone\\s*cash|فودافون\\s*كاش|received|received payment|تم استلام|تحويل|transaction)"
        )
        private val SCHEMA = listOf(
            "CREATE TABLE leads (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', stage TEXT NOT NULL DEFAULT 'LEAD', notes TEXT NOT NULL DEFAULT '', next_follow_up_at INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
            "CREATE INDEX idx_leads_stage ON leads(stage)",
            "CREATE TABLE sites (id INTEGER PRIMARY KEY AUTOINCREMENT, lead_id INTEGER NOT NULL REFERENCES leads(id) ON DELETE CASCADE, title TEXT NOT NULL, url TEXT NOT NULL, platform TEXT NOT NULL DEFAULT 'CUSTOM', status TEXT NOT NULL DEFAULT 'ACTIVE', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
            "CREATE INDEX idx_sites_lead ON sites(lead_id)",
            "CREATE TABLE inbox_items (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, body TEXT NOT NULL DEFAULT '', media_path TEXT, mime_type TEXT, source_package TEXT, sha256 TEXT UNIQUE, possible_payment INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'NEEDS_REVIEW', lead_id INTEGER REFERENCES leads(id) ON DELETE SET NULL, created_at INTEGER NOT NULL)",
            "CREATE INDEX idx_business_inbox_created ON inbox_items(created_at DESC)",
            "CREATE INDEX idx_business_inbox_lead ON inbox_items(lead_id)",
            "CREATE TABLE message_queue (id INTEGER PRIMARY KEY AUTOINCREMENT, lead_id INTEGER REFERENCES leads(id) ON DELETE SET NULL, channel TEXT NOT NULL, recipient TEXT NOT NULL, body TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'DRAFT', created_at INTEGER NOT NULL, opened_at INTEGER, confirmed_sent_at INTEGER)",
            "CREATE INDEX idx_business_message_status ON message_queue(status, created_at)",
            "CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, lead_id INTEGER REFERENCES leads(id) ON DELETE SET NULL, amount_minor INTEGER NOT NULL CHECK(amount_minor > 0), currency TEXT NOT NULL DEFAULT 'EGP', provider TEXT NOT NULL DEFAULT '', reference TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'PENDING', source_inbox_id INTEGER REFERENCES inbox_items(id) ON DELETE SET NULL, notes TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL, received_at INTEGER)",
            "CREATE INDEX idx_business_payment_status ON payments(status, created_at)",
            "CREATE TABLE followups (id INTEGER PRIMARY KEY AUTOINCREMENT, lead_id INTEGER NOT NULL REFERENCES leads(id) ON DELETE CASCADE, due_at INTEGER NOT NULL, note TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'OPEN', created_at INTEGER NOT NULL, completed_at INTEGER)",
            "CREATE INDEX idx_business_followup_due ON followups(status, due_at)",
            "CREATE TABLE site_content_drafts (id INTEGER PRIMARY KEY AUTOINCREMENT, site_id INTEGER NOT NULL REFERENCES sites(id) ON DELETE CASCADE, inbox_item_id INTEGER NOT NULL REFERENCES inbox_items(id) ON DELETE CASCADE, caption TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'NEEDS_OWNER_PUBLISH', created_at INTEGER NOT NULL, published_at INTEGER)"
,
            SITE_ARTIFACTS_SCHEMA,
            CONTACT_AUTHORIZATION_SCHEMA
        )
    }
}
