package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.business.BusinessLedgerDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Claude's business tools operate only on Friday's on-device SQLite ledger.
 * Mutations create drafts/records; they never send messages, confirm payments,
 * publish site content, place orders, or make financial commitments.
 */
internal object ClaudeBusinessOperations {
    fun execute(context: Context, operation: String, args: JSONObject): JSONObject {
        val db = BusinessLedgerDatabase(context.applicationContext)
        return try {
            when (operation) {
            "claude.business.dashboard" -> {
                requireOnlyKeys(args, setOf("limit"))
                val limit = optionalInt(args, "limit", 10, 1, 20)
                val leads = db.listLeads(limit)
                val inbox = db.listInbox(limit)
                val drafts = db.listMessageDrafts(limit)
                val payments = db.listPayments(limit)
                val sites = db.listSites(limit)
                val followUps = db.listFollowUps(limit)
                val contentDrafts = db.listSiteContentDrafts(limit)
                JSONObject()
                    .put("storage", "on_device_sqlite")
                    .put("external_actions_performed", false)
                    .put("metrics", db.summaryMetrics())
                    .put("counts", JSONObject()
                        .put("leads_returned", leads.size)
                        .put("inbox_returned", inbox.size)
                        .put("message_drafts_returned", drafts.size)
                        .put("payments_returned", payments.size)
                        .put("sites_returned", sites.size)
                        .put("open_followups_returned", followUps.size)
                        .put("site_content_drafts_returned", contentDrafts.size))
                    .put("leads", JSONArray().apply { leads.forEach { lead ->
                        put(JSONObject().put("id", lead.id).put("name", lead.name)
                            .put("phone", lead.phone).put("email", lead.email)
                            .put("stage", lead.stage).put("notes", lead.notes.take(400))
                            .put("next_follow_up_at_epoch_ms", lead.nextFollowUpAt ?: JSONObject.NULL)
                            .put("updated_at_epoch_ms", lead.updatedAt))
                    } })
                    .put("inbox", JSONArray().apply { inbox.forEach { item ->
                        put(JSONObject().put("id", item.id).put("kind", item.kind)
                            .put("body", item.body.take(400)).put("status", item.status)
                            .put("possible_payment", item.possiblePayment)
                            .put("lead_id", item.leadId ?: JSONObject.NULL)
                            .put("created_at_epoch_ms", item.createdAt))
                    } })
                    .put("message_drafts", JSONArray().apply { drafts.forEach { draft ->
                        put(JSONObject().put("id", draft.id).put("lead_id", draft.leadId ?: JSONObject.NULL)
                            .put("channel", draft.channel).put("recipient", draft.recipient)
                            .put("body", draft.body.take(400)).put("status", draft.status)
                            .put("created_at_epoch_ms", draft.createdAt))
                    } })
                    .put("payments", JSONArray().apply { payments.forEach { payment ->
                        put(JSONObject().put("id", payment.id).put("lead_id", payment.leadId ?: JSONObject.NULL)
                            .put("amount_minor", payment.amountMinor).put("currency", payment.currency)
                            .put("provider", payment.provider).put("status", payment.status)
                            .put("reference_present", payment.reference.isNotBlank())
                            .put("created_at_epoch_ms", payment.createdAt)
                            .put("received_at_epoch_ms", payment.receivedAt ?: JSONObject.NULL))
                    } })
                    .put("sites", JSONArray().apply { sites.forEach { site ->
                        put(JSONObject().put("id", site.id).put("lead_id", site.leadId)
                            .put("title", site.title).put("url", site.url)
                            .put("platform", site.platform).put("status", site.status))
                    } })
                    .put("followups", JSONArray().apply { followUps.forEach { followUp ->
                        put(JSONObject().put("id", followUp.id).put("lead_id", followUp.leadId)
                            .put("lead_name", followUp.leadName).put("due_at_epoch_ms", followUp.dueAt)
                            .put("note", followUp.note.take(300)).put("status", followUp.status))
                    } })
                    .put("site_content_drafts", JSONArray().apply { contentDrafts.forEach { draft ->
                        put(JSONObject().put("id", draft.id).put("site_id", draft.siteId)
                            .put("inbox_item_id", draft.inboxItemId).put("caption", draft.caption.take(400))
                            .put("status", draft.status))
                    } })
            }
            "claude.business.leads.create" -> {
                requireOnlyKeys(args, setOf("name", "phone", "email", "notes"))
                val id = db.createLead(
                    requiredString(args, "name", 160),
                    optionalString(args, "phone", 64) ?: "",
                    optionalString(args, "email", 254) ?: "",
                    optionalString(args, "notes", 8_000) ?: ""
                )
                JSONObject().put("created", true).put("lead_id", id)
                    .put("stage", "LEAD").put("external_action_performed", false)
            }
            "claude.business.leads.update" -> {
                requireOnlyKeys(args, setOf("lead_id", "name", "phone", "email", "stage", "notes"))
                val id = requiredLong(args, "lead_id")
                val existing = db.getLead(id) ?: throw IllegalArgumentException("business_lead_not_found")
                val updated = db.updateLead(
                    id, requiredString(args, "name", 160),
                    optionalString(args, "phone", 64) ?: existing.phone,
                    optionalString(args, "email", 254) ?: existing.email,
                    requiredString(args, "stage", 16),
                    optionalString(args, "notes", 8_000) ?: existing.notes
                )
                JSONObject().put("updated", updated).put("lead_id", id)
            }
            "claude.business.inbox.add_text" -> {
                requireOnlyKeys(args, setOf("text", "lead_id"))
                val leadId = optionalLong(args, "lead_id")
                if (leadId != null) require(db.getLead(leadId) != null) { "business_lead_not_found" }
                val id = db.addInboxText(requiredString(args, "text", BusinessLedgerDatabase.MAX_INBOX_TEXT_BYTES), "claude_companion")
                if (leadId != null) db.attachInboxToLead(id, leadId)
                val saved = db.getInboxItem(id) ?: throw IllegalStateException("business_inbox_item_missing_after_write")
                JSONObject().put("created", true).put("inbox_item_id", id)
                    .put("status", saved.status).put("possible_payment", saved.possiblePayment)
                    .put("lead_id", saved.leadId ?: JSONObject.NULL)
            }
            "claude.business.messages.draft" -> {
                requireOnlyKeys(args, setOf("lead_id", "channel", "recipient", "body"))
                val leadId = optionalLong(args, "lead_id")
                val id = db.createMessageDraft(
                    leadId,
                    requiredString(args, "channel", 16),
                    requiredString(args, "recipient", 254),
                    requiredString(args, "body", BusinessLedgerDatabase.MAX_MESSAGE_BYTES)
                )
                JSONObject().put("created", true).put("draft_id", id).put("status", "DRAFT")
                    .put("sent", false).put("owner_must_review_and_send", true)
            }
            "claude.business.followups.schedule" -> {
                requireOnlyKeys(args, setOf("lead_id", "due_at_epoch_ms", "note"))
                val id = db.scheduleFollowUp(
                    requiredLong(args, "lead_id"),
                    requiredLong(args, "due_at_epoch_ms"),
                    optionalString(args, "note", 1_000) ?: ""
                )
                JSONObject().put("scheduled", true).put("followup_id", id)
                    .put("external_notification_guaranteed", false)
            }
            "claude.business.sites.content_draft" -> {
                requireOnlyKeys(args, setOf("site_id", "inbox_item_id", "caption"))
                val id = db.createSiteContentDraft(
                    requiredLong(args, "site_id"),
                    requiredLong(args, "inbox_item_id"),
                    optionalString(args, "caption", 2_000) ?: ""
                )
                JSONObject().put("created", true).put("content_draft_id", id)
                    .put("status", "NEEDS_OWNER_PUBLISH").put("published", false)
            }
            "claude.business.projects.list" -> {
                requireOnlyKeys(args, setOf("limit"))
                BusinessClientPackageStore.listProjects(
                    context, optionalInt(args, "limit", 10, 1, 20)
                )
            }
            "claude.business.projects.create" -> {
                requireOnlyKeys(args, setOf("lead_id", "title"))
                val id = BusinessClientPackageStore.create(
                    context, requiredLong(args, "lead_id"), requiredString(args, "title", 120)
                )
                JSONObject().put("created", true).put("project_id", id)
                    .put("preview_available", false).put("published", false)
            }
            "claude.business.projects.assets.write" -> {
                requireOnlyKeys(args, setOf("project_id", "path", "mime_type", "content"))
                BusinessClientPackageStore.writeAsset(
                    context,
                    requiredString(args, "project_id", 36),
                    requiredString(args, "path", 500),
                    requiredString(args, "mime_type", 64),
                    requiredRawString(args, "content", 32 * 1024)
                )
            }
            "claude.business.projects.assets.read" -> {
                requireOnlyKeys(args, setOf("project_id", "path"))
                val result = BusinessClientPackageStore.readAsset(
                    context,
                    requiredString(args, "project_id", 36),
                    requiredString(args, "path", 500)
                )
                require(result.getString("content").toByteArray(Charsets.UTF_8).size <= 24 * 1024) {
                    "business_asset_exceeds_mcp_read_limit"
                }
                result
            }
            "claude.business.projects.export" -> {
                requireOnlyKeys(args, setOf("project_id"))
                BusinessClientPackageStore.exportToFile(
                    context, requiredString(args, "project_id", 36)
                )
            }
            else -> throw IllegalArgumentException("claude_business_operation_not_supported")
            }
        } finally {
            db.close()
        }
    }

    private fun requireOnlyKeys(args: JSONObject, allowed: Set<String>) {
        require(args.keys().asSequence().all { it in allowed }) { "command_argument_keys_invalid" }
    }

    private fun requiredString(args: JSONObject, key: String, maximum: Int): String =
        (args.opt(key) as? String)?.trim()?.also {
            require(it.isNotEmpty() && it.toByteArray(Charsets.UTF_8).size <= maximum) {
                "command_argument_invalid"
            }
        } ?: throw IllegalArgumentException("command_argument_invalid")

    private fun requiredRawString(args: JSONObject, key: String, maximum: Int): String =
        (args.opt(key) as? String)?.also {
            require(it.isNotEmpty() && it.toByteArray(Charsets.UTF_8).size <= maximum) {
                "command_argument_invalid"
            }
        } ?: throw IllegalArgumentException("command_argument_invalid")

    private fun optionalString(args: JSONObject, key: String, maximum: Int): String? {
        if (!args.has(key) || args.isNull(key)) return null
        return (args.opt(key) as? String)?.trim()?.also {
            require(it.toByteArray(Charsets.UTF_8).size <= maximum) { "command_argument_invalid" }
        } ?: throw IllegalArgumentException("command_argument_invalid")
    }

    private fun requiredLong(args: JSONObject, key: String): Long {
        val value = args.opt(key)
        require(value is Number && value.toLong() > 0 && value.toDouble() == value.toLong().toDouble()) {
            "command_argument_invalid"
        }
        return value.toLong()
    }

    private fun optionalLong(args: JSONObject, key: String): Long? =
        if (!args.has(key) || args.isNull(key)) null else requiredLong(args, key)

    private fun optionalInt(args: JSONObject, key: String, default: Int, minimum: Int, maximum: Int): Int {
        if (!args.has(key)) return default
        val value = args.opt(key)
        require(value is Number && value.toLong().toDouble() == value.toDouble() &&
            value.toInt() in minimum..maximum) { "command_argument_invalid" }
        return value.toInt()
    }
}
