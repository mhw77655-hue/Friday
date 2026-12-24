package ai.friday.assistant.ui.screens

import ai.friday.assistant.business.BusinessFollowUpScheduler
import ai.friday.assistant.business.BusinessLedgerDatabase
import ai.friday.assistant.business.BusinessLead
import ai.friday.assistant.business.BusinessNotificationCaptureStore
import ai.friday.assistant.business.BusinessInboxItem
import ai.friday.assistant.business.BusinessMessageDraft
import ai.friday.assistant.business.BusinessPayment
import ai.friday.assistant.business.BusinessSite
import ai.friday.assistant.business.BusinessFollowUp
import ai.friday.assistant.business.BusinessClientPackageStore
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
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
import java.math.BigDecimal
import java.io.File
import org.json.JSONObject
import java.util.Locale

private val BusinessHeading = FridayType.Display.copy(fontSize = 20.sp, lineHeight = 26.sp)

private const val DEFAULT_CLIENT_HTML = "<!doctype html>\n<html lang=\"en\">\n<head><meta charset=\"utf-8\"><title>Client website</title></head>\n<body><main><h1>Welcome</h1><p>Your website draft starts here.</p></main></body>\n</html>"

private val BUSINESS_TABS = listOf("Leads", "Inbox", "Queue", "Payments", "Sites", "Websites", "Follow-ups", "Capture", "Workshop")

@Composable
fun BusinessWorkspaceScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember(context) { BusinessLedgerDatabase(context) }
    val captureStore = remember(context) { BusinessNotificationCaptureStore(context) }
    var tab by remember { mutableStateOf("Leads") }
    var leads by remember { mutableStateOf(emptyList<BusinessLead>()) }
    var inbox by remember { mutableStateOf(emptyList<BusinessInboxItem>()) }
    var drafts by remember { mutableStateOf(emptyList<BusinessMessageDraft>()) }
    var payments by remember { mutableStateOf(emptyList<BusinessPayment>()) }
    var sites by remember { mutableStateOf(emptyList<BusinessSite>()) }
    var followUps by remember { mutableStateOf(emptyList<BusinessFollowUp>()) }
    var contentDrafts by remember { mutableStateOf(emptyList<ai.friday.assistant.business.BusinessSiteContentDraft>()) }
    var clientProjects by remember { mutableStateOf(emptyList<JSONObject>()) }
    var observedPackages by remember { mutableStateOf(captureStore.observedPackages()) }
    var allowedPackages by remember { mutableStateOf(captureStore.allowedPackages()) }
    var captureEnabled by remember { mutableStateOf(captureStore.isEnabled()) }

    var leadName by remember { mutableStateOf("") }
    var leadPhone by remember { mutableStateOf("") }
    var leadEmail by remember { mutableStateOf("") }
    var leadNotes by remember { mutableStateOf("") }

    var draftLead by remember { mutableStateOf<BusinessLead?>(null) }
    var draftBody by remember { mutableStateOf("") }
    var paymentLeadId by remember { mutableStateOf<Long?>(null) }
    var paymentInboxId by remember { mutableStateOf<Long?>(null) }
    var paymentAmount by remember { mutableStateOf("") }
    var paymentProvider by remember { mutableStateOf("Vodafone Cash") }
    var paymentReference by remember { mutableStateOf("") }
    var siteLeadId by remember { mutableStateOf<Long?>(null) }
    var siteTitle by remember { mutableStateOf("") }
    var siteUrl by remember { mutableStateOf("") }
    var sitePlatform by remember { mutableStateOf("CUSTOM") }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    var projectAssetPath by remember { mutableStateOf("index.html") }
    var projectAssetMime by remember { mutableStateOf("text/html") }
    var projectAssetContent by remember { mutableStateOf(DEFAULT_CLIENT_HTML) }

    suspend fun refresh() {
        val snapshot = withContext(Dispatchers.IO) {
            Snapshot(
                leads = database.listLeads(),
                inbox = database.listInbox(),
                drafts = database.listMessageDrafts(),
                payments = database.listPayments(),
                sites = database.listSites(),
                followUps = database.listFollowUps(),
                contentDrafts = database.listSiteContentDrafts(),
                clientProjects = run {
                    val projects = BusinessClientPackageStore.listProjects(context, 20).getJSONArray("projects")
                    (0 until projects.length()).map { projects.getJSONObject(it) }
                }
            )
        }
        leads = snapshot.leads
        inbox = snapshot.inbox
        drafts = snapshot.drafts
        payments = snapshot.payments
        sites = snapshot.sites
        followUps = snapshot.followUps
        contentDrafts = snapshot.contentDrafts
        clientProjects = snapshot.clientProjects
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
    DisposableEffect(database) {
        onDispose { database.close() }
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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    runTask {
                                        withContext(Dispatchers.IO) {
                                            database.scheduleFollowUp(lead.id, System.currentTimeMillis() + 24 * 60 * 60 * 1000L, "Follow up with ${lead.name}")
                                        }
                                    }
                                }) { Text("Remind tomorrow") }
                                TextButton(onClick = {
                                    if (lead.phone.isBlank()) {
                                        Toast.makeText(context, "Add a phone number first.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        draftLead = lead
                                        draftBody = ""
                                    }
                                }) { Text("Draft WhatsApp") }
                                TextButton(onClick = { siteLeadId = lead.id; siteTitle = ""; siteUrl = "" }) { Text("Add site") }
                            }
                        }
                    }
                }
            }

            "Inbox" -> {
                Text("Business Inbox", style = BusinessHeading)
                TextButton(onClick = { scope.launch { refresh() } }) { Text("Refresh inbox") }
                Text("Only content you explicitly share to “Friday Business Inbox” or notification sources you allow appears here.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (inbox.isEmpty()) EmptyBusinessState("Nothing shared yet. Use Android Share → Friday Business Inbox.")
                inbox.forEach { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${item.kind} • ${item.status}", style = FridayType.Label)
                            if (item.body.isNotBlank()) Text(item.body, style = FridayType.Body)
                            if (item.mediaPath != null) Text("Private image attachment • ${item.mimeType}", style = FridayType.Technical)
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
                Text("Friday prepares the message. You review it in WhatsApp and press Send yourself. Opening WhatsApp is not proof of delivery.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                if (drafts.isEmpty()) EmptyBusinessState("No messages drafted yet. Create one from a lead.")
                drafts.forEach { draft ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${draft.channel} • ${draft.status}", style = FridayType.Label)
                            Text("To: ${draft.recipient}", style = FridayType.Technical)
                            Text(draft.body, style = FridayType.Body)
                            if (draft.status == "DRAFT") {
                                Button(onClick = {
                                    val digits = draft.recipient.filter { it.isDigit() }
                                    if (digits.length < 8) {
                                        Toast.makeText(context, "Use a full international phone number.", Toast.LENGTH_LONG).show()
                                    } else {
                                        val link = Uri.parse("https://wa.me/$digits?text=${Uri.encode(draft.body)}")
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, link))
                                            runTask { withContext(Dispatchers.IO) { database.markMessageOpened(draft.id) } }
                                        }.onFailure {
                                            Toast.makeText(context, "WhatsApp link could not be opened.", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Open WhatsApp to review and send") }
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
                            TextButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url))) }
                                    .onFailure { Toast.makeText(context, "Could not open website.", Toast.LENGTH_SHORT).show() }
                            }) { Text("Open website") }
                        }
                    }
                }
                Text("Prepared site updates", style = BusinessHeading)
                if (contentDrafts.isEmpty()) EmptyBusinessState("Share an image, link it to a customer, then prepare a draft from Inbox.")
                contentDrafts.forEach { draft ->
                    Text("Site #${draft.siteId} • image #${draft.inboxItemId} • ${draft.status}", style = FridayType.Technical)
                    Text(draft.caption, style = FridayType.Body)
                }
            }

            "Websites" -> {
                Text("Client website packages", style = BusinessHeading)
                Text(
                    "Create static client-site packages from existing leads. HTML/CSS/text assets are stored privately on this phone; scripts and remote resources are rejected. This workspace does not preview or publish websites.",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
                Text("Create a website project", style = BusinessHeading)
                if (leads.isEmpty()) {
                    EmptyBusinessState("Add a client lead first.")
                } else {
                    leads.forEach { lead ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(lead.name, style = FridayType.Body)
                                Text("Lead #${lead.id}", style = FridayType.Technical)
                            }
                            TextButton(onClick = {
                                runTask {
                                    withContext(Dispatchers.IO) {
                                        BusinessClientPackageStore.create(context, lead.id, "${lead.name} website")
                                    }
                                }
                            }) { Text("Create project") }
                        }
                    }
                }
                HorizontalDivider()
                Text("Saved projects", style = BusinessHeading)
                if (clientProjects.isEmpty()) EmptyBusinessState("No client website packages yet.")
                clientProjects.forEach { project ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(project.optString("title"), style = BusinessHeading)
                            Text(
                                "Lead #${project.optLong("lead_id")} • ${project.optInt("asset_count")} assets • ${project.optInt("current_asset_bytes")} bytes",
                                style = FridayType.Technical
                            )
                            Text("Preview: unavailable • Published: no", style = FridayType.Label)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val projectId = project.optString("project_id")
                                    runTask {
                                        val existingContent = withContext(Dispatchers.IO) {
                                            try {
                                                BusinessClientPackageStore.readAsset(context, projectId, "index.html")
                                                    .getString("content")
                                            } catch (failure: Throwable) {
                                                if (failure.message == "business_asset_not_found") DEFAULT_CLIENT_HTML
                                                else throw failure
                                            }
                                        }
                                        editingProjectId = projectId
                                        projectAssetPath = "index.html"
                                        projectAssetMime = "text/html"
                                        projectAssetContent = existingContent
                                    }
                                }) { Text("Edit homepage") }
                                TextButton(onClick = {
                                    val projectId = project.optString("project_id")
                                    runTask {
                                        val exported = withContext(Dispatchers.IO) {
                                            BusinessClientPackageStore.exportToFile(context, projectId)
                                        }
                                        val file = File(
                                            context.filesDir,
                                            "business-client-packages/exports/${exported.getString("export_id")}.zip"
                                        )
                                        require(file.isFile) { "business_export_file_missing" }
                                        val uri = FileProvider.getUriForFile(
                                            context, "${context.packageName}.fileprovider", file
                                        )
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share client website package"))
                                    }
                                }) { Text("Export / share ZIP") }
                            }
                        }
                    }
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

    if (editingProjectId != null) {
        AlertDialog(
            onDismissRequest = { editingProjectId = null },
            title = { Text("Edit static website asset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(projectAssetPath, { projectAssetPath = it }, label = { Text("Relative path") }, singleLine = true)
                    OutlinedTextField(projectAssetMime, { projectAssetMime = it }, label = { Text("MIME type") }, singleLine = true)
                    OutlinedTextField(
                        projectAssetContent, { projectAssetContent = it },
                        label = { Text("HTML / CSS / text content") },
                        minLines = 8, modifier = Modifier.fillMaxWidth()
                    )
                    Text("No scripts, event handlers, remote URLs or CSS imports. The content is stored, not executed.", style = FridayType.Technical)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val projectId = editingProjectId ?: return@TextButton
                    runTask {
                        withContext(Dispatchers.IO) {
                            BusinessClientPackageStore.writeAsset(
                                context, projectId, projectAssetPath, projectAssetMime, projectAssetContent
                            )
                        }
                        editingProjectId = null
                    }
                }, enabled = projectAssetPath.isNotBlank() && projectAssetMime.isNotBlank() && projectAssetContent.isNotEmpty()) {
                    Text("Save asset")
                }
            },
            dismissButton = { TextButton(onClick = { editingProjectId = null }) { Text("Cancel") } }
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
    val inbox: List<BusinessInboxItem>,
    val drafts: List<BusinessMessageDraft>,
    val payments: List<BusinessPayment>,
    val sites: List<BusinessSite>,
    val followUps: List<BusinessFollowUp>,
    val contentDrafts: List<ai.friday.assistant.business.BusinessSiteContentDraft>,
    val clientProjects: List<JSONObject>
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
