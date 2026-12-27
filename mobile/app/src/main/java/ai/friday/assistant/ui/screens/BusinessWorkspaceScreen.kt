package ai.friday.assistant.ui.screens

import android.content.Context
import ai.friday.assistant.business.BusinessFollowUpScheduler
import ai.friday.assistant.business.BusinessSiteArtifactStore
import ai.friday.assistant.business.BusinessSitePreviewActivity
import ai.friday.assistant.business.BusinessLedgerDatabase
import ai.friday.assistant.business.BusinessLead
import ai.friday.assistant.business.BusinessNotificationCaptureStore
import ai.friday.assistant.business.BusinessInboxItem
import ai.friday.assistant.business.BusinessMessageDraft
import ai.friday.assistant.business.BusinessPayment
import ai.friday.assistant.business.BusinessSite
import ai.friday.assistant.business.BusinessFollowUp
import ai.friday.assistant.business.BusinessContactAuthorization
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.text.ParsePosition
import java.util.Locale
import org.json.JSONObject

private val BusinessHeading = FridayType.Display.copy(fontSize = 20.sp, lineHeight = 26.sp)

private val BUSINESS_TABS = listOf("Leads", "Inbox", "Queue", "Payments", "Sites", "Follow-ups", "Capture", "Workshop")

@Composable
fun BusinessWorkspaceScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember(context) { BusinessLedgerDatabase(context) }
    val artifactStore = remember(context) { BusinessSiteArtifactStore(context) }
    val captureStore = remember(context) { BusinessNotificationCaptureStore(context) }
    var pendingExportFile by remember { mutableStateOf<File?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val file = pendingExportFile
        if (uri != null && file != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        file.inputStream().use { input -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Could not open the selected export destination.")
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Website ZIP exported.", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, it.message ?: "Website export failed.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        pendingExportFile = null
    }
    var tab by remember { mutableStateOf("Leads") }
    var leads by remember { mutableStateOf(emptyList<BusinessLead>()) }
    var contactAuthorizations by remember { mutableStateOf(emptyMap<Long, BusinessContactAuthorization>()) }
    var inbox by remember { mutableStateOf(emptyList<BusinessInboxItem>()) }
    var drafts by remember { mutableStateOf(emptyList<BusinessMessageDraft>()) }
    var payments by remember { mutableStateOf(emptyList<BusinessPayment>()) }
    var sites by remember { mutableStateOf(emptyList<BusinessSite>()) }
    var siteQualityReports by remember { mutableStateOf(emptyMap<Long, JSONObject>()) }
    var followUps by remember { mutableStateOf(emptyList<BusinessFollowUp>()) }
    var contentDrafts by remember { mutableStateOf(emptyList<ai.friday.assistant.business.BusinessSiteContentDraft>()) }
    var observedPackages by remember { mutableStateOf(captureStore.observedPackages()) }
    var allowedPackages by remember { mutableStateOf(captureStore.allowedPackages()) }
    var captureEnabled by remember { mutableStateOf(captureStore.isEnabled()) }

    var leadName by remember { mutableStateOf("") }
    var leadPhone by remember { mutableStateOf("") }
    var leadEmail by remember { mutableStateOf("") }
    var leadNotes by remember { mutableStateOf("") }

    var draftLead by remember { mutableStateOf<BusinessLead?>(null) }
    var draftBody by remember { mutableStateOf("") }
    var consentLead by remember { mutableStateOf<BusinessLead?>(null) }
    var consentEvidenceReference by remember { mutableStateOf("") }
    var permitEvidenceReference by remember { mutableStateOf("") }
    var consentDateTime by remember { mutableStateOf("") }
    var consentChannels by remember { mutableStateOf(setOf("WHATSAPP")) }
    var consentOwnerConfirmed by remember { mutableStateOf(false) }
    var paymentLeadId by remember { mutableStateOf<Long?>(null) }
    var paymentInboxId by remember { mutableStateOf<Long?>(null) }
    var paymentAmount by remember { mutableStateOf("") }
    var paymentProvider by remember { mutableStateOf("Vodafone Cash") }
    var paymentReference by remember { mutableStateOf("") }
    var siteLeadId by remember { mutableStateOf<Long?>(null) }
    var siteTitle by remember { mutableStateOf("") }
    var siteUrl by remember { mutableStateOf("") }
    var sitePlatform by remember { mutableStateOf("CUSTOM") }

    suspend fun refresh() {
        val snapshot = withContext(Dispatchers.IO) {
            val currentLeads = database.listLeads()
            Snapshot(
                leads = currentLeads,
                contactAuthorizations = currentLeads.mapNotNull { lead ->
                    database.getContactAuthorization(lead.id)?.let { lead.id to it }
                }.toMap(),
                inbox = database.listInbox(),
                drafts = database.listMessageDrafts(),
                payments = database.listPayments(),
                sites = database.listSites(),
                followUps = database.listFollowUps(),
                contentDrafts = database.listSiteContentDrafts()
            )
        }
        leads = snapshot.leads
        contactAuthorizations = snapshot.contactAuthorizations
        inbox = snapshot.inbox
        drafts = snapshot.drafts
        payments = snapshot.payments
        sites = snapshot.sites
        followUps = snapshot.followUps
        contentDrafts = snapshot.contentDrafts
        observedPackages = captureStore.observedPackages()
        allowedPackages = captureStore.allowedPackages()
        captureEnabled = captureStore.isEnabled()
    }

    fun runTask(block: suspend () -> Unit) {
        scope.launch {
            runCatching { block(); refresh() }.onFailure {
                Toast.makeText(context, it.message ?: "Business operation failed.", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(database) {
        BusinessFollowUpScheduler.schedule(context)
        refresh()
    }
    DisposableEffect(database, artifactStore) {
        onDispose {
            database.close()
            artifactStore.close()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Business Workspace", style = FridayType.Display)
        Text(
            "Local-first CRM. Leads, payments, shared content and drafts stay on this phone.",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryPill("Leads", leads.size)
            SummaryPill("Inbox", inbox.count { it.status == "NEEDS_REVIEW" })
            SummaryPill("Due", followUps.count { it.dueAt <= System.currentTimeMillis() })
            SummaryPill("Drafts", drafts.count { it.status == "DRAFT" })
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BUSINESS_TABS.forEach { item ->
                TextButton(onClick = { tab = item }) {
                    Text(item, color = if (tab == item) FridayColors.CoreIdle else FridayColors.TextSecondary)
                }
            }
        }
        HorizontalDivider(color = FridayColors.TextSecondary.copy(alpha = 0.25f))

        when (tab) {
            "Leads" -> {
                Text("Add a lead", style = BusinessHeading)
                OutlinedTextField(leadName, { leadName = it }, label = { Text("Customer / business name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(leadPhone, { leadPhone = it }, label = { Text("Phone (international format for WhatsApp)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(leadEmail, { leadEmail = it }, label = { Text("Email (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(leadNotes, { leadNotes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(
                    onClick = {
                        val name = leadName
                        runTask {
                            withContext(Dispatchers.IO) { database.createLead(name, leadPhone, leadEmail, leadNotes) }
                            leadName = ""; leadPhone = ""; leadEmail = ""; leadNotes = ""
                        }
                    },
                    enabled = leadName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save lead on this phone") }
                HorizontalDivider()
                Text("Pipeline", style = BusinessHeading)
                if (leads.isEmpty()) EmptyBusinessState("No leads yet. Add your first customer above.")
                leads.forEach { lead ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(lead.name, style = BusinessHeading)
                            Text(listOf(lead.phone, lead.email).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No contact details" }, style = FridayType.Technical)
                            Text("Stage: ${lead.stage}", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                            if (lead.notes.isNotBlank()) Text(lead.notes, style = FridayType.Body)
                            val authorization = contactAuthorizations[lead.id]
                            val whatsAppAuthorized = authorization?.let {
                                it.ownerConfirmed && "WHATSAPP" in it.channels &&
                                    it.consentAtEpochMs > 0 && it.consentAtEpochMs < System.currentTimeMillis() &&
                                    it.permitEvidenceReference.isNotBlank() &&
                                    it.permitConfirmedAtEpochMs in 1..System.currentTimeMillis()
                            } == true
                            Text(
                                if (whatsAppAuthorized) "WhatsApp contact: owner-recorded consent and permit evidence"
                                else "Outbound contact blocked until prior consent and applicable permit evidence are recorded.",
                                style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    runTask {
                                        withContext(Dispatchers.IO) {
                                            database.scheduleFollowUp(lead.id, System.currentTimeMillis() + 24 * 60 * 60 * 1000L, "Follow up with ${lead.name}")
                                        }
                                    }
                                }) { Text("Remind tomorrow") }
                                TextButton(
                                    // Drafting is private/local. Consent is enforced again
                                    // when the owner chooses to open the external channel.
                                    enabled = lead.phone.isNotBlank(),
                                    onClick = {
                                        if (lead.phone.isBlank()) {
                                            Toast.makeText(context, "Add a phone number first.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            draftLead = lead
                                            draftBody = ""
                                        }
                                    }
                                ) { Text("Draft WhatsApp") }
                                TextButton(onClick = {
                                    consentLead = lead
                                    consentEvidenceReference = ""
                                    permitEvidenceReference = ""
                                    consentDateTime = ""
                                    consentChannels = setOf("WHATSAPP")
                                    consentOwnerConfirmed = false
                                }) { Text("Record consent evidence") }
                                if (authorization != null) {
                                    TextButton(onClick = {
                                        runTask { withContext(Dispatchers.IO) { database.revokeContactAuthorization(lead.id) } }
                                    }) { Text("Revoke") }
                                }
                                TextButton(onClick = { siteLeadId = lead.id; siteTitle = ""; siteUrl = "" }) { Text("Add site") }
                            }
                        }
                    }
                }
            }

            "Inbox" -> {
                Text("Business Inbox", style = BusinessHeading)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { scope.launch { refresh() } }) { Text("Refresh inbox") }
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = clipboard.primaryClip
                        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (text.isBlank()) {
                            Toast.makeText(context, "Clipboard has no text to import.", Toast.LENGTH_SHORT).show()
                        } else {
                            runTask {
                                withContext(Dispatchers.IO) { database.addInboxText(text, "clipboard") }
                                Toast.makeText(context, "Clipboard text saved to Business Inbox.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Text("Import clipboard") }
                }
                Text("Share files or photos from Android, or copy text from another app and tap Import clipboard. Nothing reads the clipboard in the background.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (inbox.isEmpty()) EmptyBusinessState("Nothing shared yet. Use Android Share → Friday Business Inbox.")
                inbox.forEach { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ID ${item.id} • ${item.kind} • ${item.status}", style = FridayType.Technical)
                            if (item.body.isNotBlank()) Text(item.body, style = FridayType.Body)
                            if (item.mediaPath != null) Text("Private file attachment • ${item.mimeType}", style = FridayType.Technical)
                            item.sourcePackage?.let { Text("Source app: $it", style = FridayType.Technical.copy(color = FridayColors.TextSecondary)) }
                            if (item.possiblePayment) {
                                Text("Possible payment alert — not verified", style = FridayType.Label.copy(color = FridayColors.CoreIdle))
                                TextButton(onClick = {
                                    paymentLeadId = item.leadId
                                    paymentInboxId = item.id
                                    paymentAmount = ""
                                    paymentReference = ""
                                }) { Text("Record pending payment") }
                            }
                            if (item.leadId == null && leads.isNotEmpty()) {
                                Text("Attach to customer:", style = FridayType.Technical)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    leads.take(8).forEach { lead ->
                                        TextButton(onClick = {
                                            runTask { withContext(Dispatchers.IO) { database.attachInboxToLead(item.id, lead.id) } }
                                        }) { Text(lead.name.take(14)) }
                                    }
                                }
                            } else {
                                item.leadId?.let { id -> Text("Linked to: ${leads.firstOrNull { it.id == id }?.name ?: "customer"}", style = FridayType.Technical) }
                            }
                            TextButton(onClick = {
                                runTask { withContext(Dispatchers.IO) { database.deleteInboxItem(item.id) } }
                            }) { Text("Delete this inbox item") }
                            if (item.kind == "IMAGE" && sites.isNotEmpty()) {
                                Text("Create a site-content draft (publishing stays manual):", style = FridayType.Technical)
                                sites.filter { item.leadId == null || it.leadId == item.leadId }.forEach { site ->
                                    TextButton(onClick = {
                                        runTask {
                                            withContext(Dispatchers.IO) {
                                                database.createSiteContentDraft(site.id, item.id, item.body)
                                            }
                                        }
                                    }) { Text("Prepare for ${site.title}") }
                                }
                            }
                        }
                    }
                }
            }

            "Queue" -> {
                Text("Owner-approved send queue", style = BusinessHeading)
                Text("Every outbound message is blocked until prior explicit consent and applicable permit/licence evidence are owner-recorded for that channel. After that, review in WhatsApp and press Send yourself. Opening WhatsApp is not proof of delivery.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (drafts.isEmpty()) EmptyBusinessState("No messages drafted yet. Create one from a lead.")
                drafts.forEach { draft ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${draft.channel} • ${draft.status}", style = FridayType.Label)
                            Text("To: ${draft.recipient}", style = FridayType.Technical)
                            Text(draft.body, style = FridayType.Body)
                            if (draft.status == "DRAFT" && draft.contactAllowed) {
                                Button(onClick = {
                                    val digits = draft.recipient.filter { it.isDigit() }
                                    if (digits.length < 8) {
                                        Toast.makeText(context, "Use a full international phone number.", Toast.LENGTH_LONG).show()
                                    } else {
                                        val link = Uri.parse("https://wa.me/$digits?text=${Uri.encode(draft.body)}")
                                        runTask {
                                            val marked = withContext(Dispatchers.IO) { database.markMessageOpened(draft.id) }
                                            if (!marked) {
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "Outbound contact authorization is missing or was revoked.", Toast.LENGTH_LONG).show()
                                                }
                                            } else {
                                                val launchError = withContext(Dispatchers.Main) {
                                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, link)) }.exceptionOrNull()
                                                }
                                                if (launchError != null) {
                                                    withContext(Dispatchers.IO) { database.revertMessageOpened(draft.id) }
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(context, "WhatsApp link could not be opened.", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Open WhatsApp to review and send") }
                            } else if (draft.status == "DRAFT") {
                                Text("Blocked: record prior consent and applicable permit/licence evidence for this channel.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                            }
                        }
                    }
                }
            }

            "Payments" -> {
                Text("Payments ledger", style = BusinessHeading)
                Text("All alerts start as pending evidence. Only your explicit confirmation marks money received.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (payments.isEmpty()) EmptyBusinessState("No payment records yet. Record a pending payment from a reviewed inbox item.")
                payments.forEach { payment ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${formatMoney(payment.amountMinor)} ${payment.currency}", style = BusinessHeading)
                            Text("${payment.provider} • ${payment.reference}", style = FridayType.Technical)
                            Text("Status: ${payment.status}", style = FridayType.Label)
                            if (payment.status == "PENDING") {
                                TextButton(onClick = {
                                    runTask { withContext(Dispatchers.IO) { database.confirmPaymentReceived(payment.id) } }
                                }) { Text("I confirm this payment was received") }
                            }
                        }
                    }
                }
            }

            "Sites" -> {
                Text("Websites and content drafts", style = BusinessHeading)
                if (sites.isEmpty()) EmptyBusinessState("Add a website to a customer from the Leads tab.")
                sites.forEach { site ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(site.title, style = BusinessHeading)
                            Text(site.url, style = FridayType.Technical)
                            Text("${site.platform} • ${site.status}", style = FridayType.Label)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url))) }
                                        .onFailure { Toast.makeText(context, "Could not open website.", Toast.LENGTH_SHORT).show() }
                                }) { Text("Open website") }
                                TextButton(onClick = {
                                    context.startActivity(
                                        Intent(context, BusinessSitePreviewActivity::class.java)
                                            .putExtra(BusinessSitePreviewActivity.EXTRA_SITE_ID, site.id)
                                    )
                                }) { Text("Preview draft") }
                                TextButton(onClick = {
                                    runTask {
                                        val report = withContext(Dispatchers.IO) {
                                            artifactStore.auditStaticSite(site.id)
                                        }
                                        siteQualityReports = siteQualityReports + (site.id to report)
                                    }
                                }) { Text("Run QA") }
                                TextButton(onClick = {
                                    runTask {
                                        val export = withContext(Dispatchers.IO) { artifactStore.exportZip(site.id) }
                                        pendingExportFile = export.file
                                        exportLauncher.launch(export.fileName)
                                    }
                                }) { Text("Export ZIP") }
                            }
                            siteQualityReports[site.id]?.let { report ->
                                Text(
                                    "QA ${report.optString("status")} · ${report.optInt("error_count")} errors · ${report.optInt("warning_count")} warnings",
                                    style = FridayType.Label.copy(
                                        color = if (report.optString("status") == "PASS") FridayColors.CoreSuccess else FridayColors.CoreCritical
                                    )
                                )
                                val issues = report.optJSONArray("issues")
                                if (issues != null) {
                                    for (index in 0 until minOf(issues.length(), 8)) {
                                        val issue = issues.optJSONObject(index) ?: continue
                                        Text(
                                            "${issue.optString("severity")} · ${issue.optString("code")}: ${issue.optString("message")}",
                                            style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text("Run QA before export. ZIP export is blocked until the local package passes deterministic checks. Local preview disables JavaScript and remote subresources; export is a source package, not a published website.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                Text("Prepared site updates", style = BusinessHeading)
                if (contentDrafts.isEmpty()) EmptyBusinessState("Share an image, link it to a customer, then prepare a draft from Inbox.")
                contentDrafts.forEach { draft ->
                    Text("Site #${draft.siteId} • image #${draft.inboxItemId} • ${draft.status}", style = FridayType.Technical)
                    Text(draft.caption, style = FridayType.Body)
                }
            }

            "Follow-ups" -> {
                Text("Follow-up reminders", style = BusinessHeading)
                Text("Friday checks these locally every 12 hours with WorkManager. Timing is approximate and depends on Android battery policy.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (followUps.isEmpty()) EmptyBusinessState("No follow-ups scheduled. Use “Remind tomorrow” on a lead.")
                followUps.forEach { follow ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(follow.leadName, style = BusinessHeading)
                            Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(follow.dueAt)), style = FridayType.Technical)
                            Text(follow.note, style = FridayType.Body)
                            TextButton(onClick = {
                                runTask { withContext(Dispatchers.IO) { database.completeFollowUp(follow.id) } }
                            }) { Text("Mark follow-up complete") }
                        }
                    }
                }
            }

            "Capture" -> {
                Text("Notification capture", style = BusinessHeading)
                Text("Disabled by default. Friday records message text only from packages you explicitly allow. This can include personal notification content, so allow only business accounts.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Capture allowed app notifications", modifier = Modifier.weight(1f), style = FridayType.Body)
                    Switch(checked = captureEnabled, onCheckedChange = {
                        captureStore.setEnabled(it)
                        captureEnabled = it
                    })
                }
                Text("Observed notification apps", style = BusinessHeading)
                TextButton(onClick = { scope.launch { refresh() } }) { Text("Refresh observed apps") }
                if (observedPackages.isEmpty()) EmptyBusinessState("No notification sources observed yet. Enable Notification Access in Android Settings.")
                observedPackages.sorted().forEach { packageName ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(packageName, style = FridayType.Technical)
                            Text(if (packageName in allowedPackages) "Allowed" else "Not allowed", style = FridayType.Label)
                        }
                        Checkbox(
                            checked = packageName in allowedPackages,
                            onCheckedChange = { checked ->
                                captureStore.setPackageAllowed(packageName, checked)
                                allowedPackages = captureStore.allowedPackages()
                            }
                        )
                    }
                }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                }) { Text("Open Android Notification Access settings") }
            }

            "Workshop" -> {
                Text("Hands and Linux workshop", style = BusinessHeading)
                Text("Friday can open apps and prepare actions, but this build does not auto-click, publish or send anything in third-party apps. Every external send remains a manual approval.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                Button(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { Toast.makeText(context, "Accessibility settings unavailable.", Toast.LENGTH_SHORT).show() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Review Friday phone-control permission") }
                Button(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://business.facebook.com/"))) }
                        .onFailure { Toast.makeText(context, "Could not open Meta Business Suite.", Toast.LENGTH_SHORT).show() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Open Meta Business Suite") }
                Button(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://business.google.com/"))) }
                        .onFailure { Toast.makeText(context, "Could not open Google Business Profile.", Toast.LENGTH_SHORT).show() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Open Google Business Profile") }
                val termuxIntent = remember { context.packageManager.getLaunchIntentForPackage("com.termux") }
                Text("Linux workshop (optional Termux)", style = BusinessHeading)
                Text(
                    if (termuxIntent != null) "Termux is installed. Friday will open it; shell commands are not executed automatically."
                    else "Termux is not installed. No Windows emulation or paid Linux service is required.",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
                Button(
                    enabled = termuxIntent != null,
                    onClick = { termuxIntent?.let { context.startActivity(it) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Open Termux") }
            }
        }
    }

    if (consentLead != null) {
        AlertDialog(
            onDismissRequest = { consentLead = null },
            title = { Text("Record outbound contact evidence") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Friday cannot independently validate legal sufficiency. Enter the evidence references and confirm only if prior explicit consent and any applicable permit/licence or documented exemption have already been verified.",
                        style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                    )
                    OutlinedTextField(
                        consentDateTime,
                        { consentDateTime = it },
                        label = { Text("Consent date/time (YYYY-MM-DD HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        consentEvidenceReference,
                        { consentEvidenceReference = it },
                        label = { Text("Prior explicit consent evidence reference") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        permitEvidenceReference,
                        { permitEvidenceReference = it },
                        label = { Text("Applicable permit/licence or exemption reference") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Channels explicitly covered by consent", style = FridayType.Label)
                    listOf("WHATSAPP", "SMS", "EMAIL").forEach { channel ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = channel in consentChannels,
                                onCheckedChange = { checked ->
                                    consentChannels = if (checked) consentChannels + channel else consentChannels - channel
                                }
                            )
                            Text(channel, style = FridayType.Technical)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = consentOwnerConfirmed,
                            onCheckedChange = { consentOwnerConfirmed = it }
                        )
                        Text(
                            "I confirm the consent predates contact and the applicable permit/licence or exemption evidence is valid.",
                            style = FridayType.Technical
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = consentDateTime.isNotBlank() &&
                        consentEvidenceReference.isNotBlank() &&
                        permitEvidenceReference.isNotBlank() &&
                        consentChannels.isNotEmpty() &&
                        consentOwnerConfirmed,
                    onClick = {
                        val consentAt = runCatching {
                            val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                                isLenient = false
                            }
                            val value = consentDateTime.trim()
                            val position = ParsePosition(0)
                            val parsed = parser.parse(value, position)
                            parsed?.takeIf { position.index == value.length }?.time
                        }.getOrNull()
                        if (consentAt == null || consentAt >= System.currentTimeMillis()) {
                            Toast.makeText(context, "Enter a valid consent date/time in the past.", Toast.LENGTH_LONG).show()
                        } else {
                            val leadId = consentLead?.id ?: return@TextButton
                            runTask {
                                withContext(Dispatchers.IO) {
                                    database.recordContactAuthorization(
                                        leadId,
                                        consentChannels,
                                        consentEvidenceReference,
                                        consentAt,
                                        permitEvidenceReference,
                                        consentOwnerConfirmed
                                    )
                                }
                                consentLead = null
                            }
                        }
                    }
                ) { Text("Save owner-confirmed evidence") }
            },
            dismissButton = { TextButton(onClick = { consentLead = null }) { Text("Cancel") } }
        )
    }

    if (draftLead != null) {
        AlertDialog(
            onDismissRequest = { draftLead = null },
            title = { Text("WhatsApp draft for ${draftLead?.name.orEmpty()}") },
            text = {
                OutlinedTextField(
                    value = draftBody,
                    onValueChange = { draftBody = it },
                    label = { Text("Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val lead = draftLead ?: return@TextButton
                    runTask {
                        withContext(Dispatchers.IO) {
                            database.createMessageDraft(lead.id, "WHATSAPP", lead.phone, draftBody)
                        }
                        draftLead = null
                        tab = "Queue"
                    }
                }, enabled = draftBody.isNotBlank()) { Text("Save draft") }
            },
            dismissButton = { TextButton(onClick = { draftLead = null }) { Text("Cancel") } }
        )
    }

    if (paymentInboxId != null || paymentLeadId != null) {
        AlertDialog(
            onDismissRequest = { paymentInboxId = null; paymentLeadId = null },
            title = { Text("Record pending payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(paymentAmount, { paymentAmount = it }, label = { Text("Amount in EGP") }, singleLine = true)
                    OutlinedTextField(paymentProvider, { paymentProvider = it }, label = { Text("Provider") }, singleLine = true)
                    OutlinedTextField(paymentReference, { paymentReference = it }, label = { Text("Reference (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minor = runCatching {
                        BigDecimal(paymentAmount.trim()).movePointRight(2).longValueExact()
                    }.getOrNull()
                    if (minor == null || minor <= 0) {
                        Toast.makeText(context, "Enter a valid positive amount.", Toast.LENGTH_SHORT).show()
                    } else {
                        val leadId = paymentLeadId
                        val inboxId = paymentInboxId
                        runTask {
                            withContext(Dispatchers.IO) {
                                database.createPayment(
                                    leadId, minor, "EGP", paymentProvider, paymentReference,
                                    inboxId, "Created from owner-reviewed inbox evidence."
                                )
                            }
                            paymentInboxId = null
                            paymentLeadId = null
                            tab = "Payments"
                        }
                    }
                }) { Text("Save as pending") }
            },
            dismissButton = { TextButton(onClick = { paymentInboxId = null; paymentLeadId = null }) { Text("Cancel") } }
        )
    }

    if (siteLeadId != null) {
        AlertDialog(
            onDismissRequest = { siteLeadId = null },
            title = { Text("Add website") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(siteTitle, { siteTitle = it }, label = { Text("Site name") }, singleLine = true)
                    OutlinedTextField(siteUrl, { siteUrl = it }, label = { Text("https:// website URL") }, singleLine = true)
                    OutlinedTextField(sitePlatform, { sitePlatform = it.uppercase(Locale.ROOT) }, label = { Text("Platform: CUSTOM / WIX / WORDPRESS / GITHUB_PAGES / OTHER") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val leadId = siteLeadId ?: return@TextButton
                    runTask {
                        withContext(Dispatchers.IO) { database.createSite(leadId, siteTitle, siteUrl, sitePlatform) }
                        siteLeadId = null
                        tab = "Sites"
                    }
                }, enabled = siteTitle.isNotBlank() && siteUrl.isNotBlank()) { Text("Save website") }
            },
            dismissButton = { TextButton(onClick = { siteLeadId = null }) { Text("Cancel") } }
        )
    }
}

private data class Snapshot(
    val leads: List<BusinessLead>,
    val contactAuthorizations: Map<Long, BusinessContactAuthorization>,
    val inbox: List<BusinessInboxItem>,
    val drafts: List<BusinessMessageDraft>,
    val payments: List<BusinessPayment>,
    val sites: List<BusinessSite>,
    val followUps: List<BusinessFollowUp>,
    val contentDrafts: List<ai.friday.assistant.business.BusinessSiteContentDraft>
)

@Composable
private fun SummaryPill(label: String, count: Int) {
    Card {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(count.toString(), style = BusinessHeading)
            Text(label, style = FridayType.Technical)
        }
    }
}

@Composable
private fun EmptyBusinessState(message: String) {
    Text(message, style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
}

private fun formatMoney(amountMinor: Long): String =
    BigDecimal.valueOf(amountMinor, 2).setScale(2).toPlainString()
