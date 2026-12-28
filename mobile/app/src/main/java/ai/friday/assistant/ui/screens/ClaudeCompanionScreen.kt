package ai.friday.assistant.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import ai.friday.assistant.claude.ClaudeCompanionStore
import ai.friday.assistant.claude.PendingGitHubMerge
import ai.friday.assistant.claude.ClaudeSkillLibrary
import ai.friday.assistant.claude.ClaudeSkillBundleLibrary
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import ai.friday.assistant.livecontrol.FridayEngineeringUiScopeStore
import ai.friday.assistant.livecontrol.FridayLiveControlRuntime
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FRIDAY_MCP_BASE_URL = "https://friday-inspection-production.up.railway.app"
private const val CHATGPT_MCP_ENDPOINT = "$FRIDAY_MCP_BASE_URL/mcp"
private const val CLAUDE_MCP_ENDPOINT = "$FRIDAY_MCP_BASE_URL/claude/mcp"
private const val GEMINI_MCP_ENDPOINT = "$FRIDAY_MCP_BASE_URL/gemini/mcp"
private const val ANTIGRAVITY_MCP_ENDPOINT = "$FRIDAY_MCP_BASE_URL/antigravity/mcp"

@Composable
fun ClaudeCompanionScreen() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val store = remember(context) { ClaudeCompanionStore(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(store.isEnabled()) }
    var readEnabled by remember { mutableStateOf(store.isObsidianReadEnabled()) }
    var writeEnabled by remember { mutableStateOf(store.isObsidianWriteEnabled()) }
    var importEnabled by remember { mutableStateOf(store.isSkillImportEnabled()) }
    var businessReadEnabled by remember { mutableStateOf(store.isBusinessReadEnabled()) }
    var businessWriteEnabled by remember { mutableStateOf(store.isBusinessWriteEnabled()) }
    var githubReadEnabled by remember { mutableStateOf(store.isGitHubReadEnabled()) }
    var githubWriteEnabled by remember { mutableStateOf(store.isGitHubWriteEnabled()) }
    var githubWorkflowWriteEnabled by remember { mutableStateOf(store.isGitHubWorkflowWriteEnabled()) }
    var pendingGitHubMerges by remember { mutableStateOf(store.pendingGitHubMerges()) }
    var mergeApprovalBusy by remember { mutableStateOf(false) }
    var memoryReadEnabled by remember { mutableStateOf(store.isFridayMemoryReadEnabled()) }
    var memoryWriteEnabled by remember { mutableStateOf(store.isFridayMemoryWriteEnabled()) }
    var fridayUiEnabled by remember { mutableStateOf(store.isFridayUiEnabled()) }
    val uiScopeStore = remember(context) { FridayEngineeringUiScopeStore(context) }
    var approvedUiPackages by remember { mutableStateOf(uiScopeStore.approvedPackages().sorted()) }
    var uiPackageInput by remember { mutableStateOf("") }
    var deviceInspectionEnabled by remember { mutableStateOf(store.isFridayDeviceInspectionEnabled()) }
    var remoteTabletEnabled by remember { mutableStateOf(store.isRemoteTabletEnabled()) }
    var modelControlEnabled by remember { mutableStateOf(store.isFridayModelControlEnabled()) }
    var builderEnabled by remember { mutableStateOf(store.isFridayBuilderEnabled()) }
    var vaultName by remember {
        mutableStateOf(store.vaultTreeUri()?.let { DocumentFile.fromTreeUri(context, it)?.name } ?: "Not selected")
    }
    var repositoryUrl by remember { mutableStateOf("") }
    var skillCount by remember {
        mutableStateOf(runCatching {
            ClaudeSkillLibrary(context).listInstalled().optInt("count") +
                ClaudeSkillBundleLibrary(context).listInstalled().optInt("count")
        }.getOrDefault(0))
    }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val liveControlReady = FridayLiveControlRuntime.isEnrolled(context) &&
        FridayLiveControlRuntime.isEnabled(context)
    val engineeringGrant = FridayLiveControlRuntime.isEngineeringControlEnabled(context)
    var githubCredentialConfigured by remember { mutableStateOf(GitHubCredentialStore(context).isConfigured()) }
    var approvedRepositories by remember { mutableStateOf(store.approvedGitHubRepositories().sorted()) }
    var repositoryToApprove by remember { mutableStateOf("") }
    var githubTokenInput by remember { mutableStateOf("") }
    var showGitHubTokenEntry by remember { mutableStateOf(!githubCredentialConfigured) }
    var githubCredentialBusy by remember { mutableStateOf(false) }
    var githubCredentialMessage by remember { mutableStateOf("") }
    var githubVerificationBusy by remember { mutableStateOf(false) }
    var githubVerificationMessage by remember { mutableStateOf("") }
    DisposableEffect(showGitHubTokenEntry) {
        val window = context.findActivity()?.window
        val alreadySecure = ((window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (showGitHubTokenEntry) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (showGitHubTokenEntry && !alreadySecure) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    fun saveGitHubCredential() {
        val token = githubTokenInput
        githubCredentialBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { GitHubCredentialStore(context).save(token) }
            }
            result.fold(
                onSuccess = {
                    githubTokenInput = ""
                    githubCredentialConfigured = true
                    showGitHubTokenEntry = false
                    githubCredentialMessage = "Saved encrypted on this phone. The token is never sent to any agent."
                },
                onFailure = { failure ->
                    githubCredentialMessage = failure.message?.take(160) ?: "Could not save the GitHub credential."
                }
            )
            githubCredentialBusy = false
        }
    }

    fun verifyGitHubAccess() {
        githubVerificationBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val token = GitHubCredentialStore(context).read()
                        ?: throw IllegalStateException("No GitHub credential is stored on this phone.")
                    val client = GitHubDevelopmentRepositoryClient(token)
                    val metadata = client.readRepositoryMetadata()
                    val pushAccess = metadata.optJSONObject("permissions")?.optBoolean("push", false) ?: false
                    val planCheck = runCatching { client.verifyDevelopmentAccess() }
                        .getOrElse { "canonical delivery plan read not verified" }
                    "Repository read verified. GitHub reports push permission: $pushAccess. This check does not verify Actions: write; patch dispatch requires it. Direct workflow-file edits also require Workflows: write. Delivery plan check: $planCheck"
                }
            }
            githubVerificationMessage = result.fold(
                onSuccess = { it },
                onFailure = { failure -> failure.message?.take(180) ?: "Repository access could not be verified." }
            )
            githubVerificationBusy = false
        }
    }

    fun importSkills(url: String) {
        repositoryUrl = url
        busy = true
        val singleFile = url.contains("/blob/")
        message = if (singleFile) "Importing the selected SKILL.md instruction file…" else
            "Inspecting the selected GitHub folder for complete, bounded skill bundles…"
        scope.launch {
            val result = runCatching {
                if (singleFile) ClaudeSkillLibrary(context).importFromGitHub(url)
                else ClaudeSkillBundleLibrary(context).importFromGitHub(url)
            }
            message = result.fold(
                onSuccess = {
                    skillCount = ClaudeSkillLibrary(context).listInstalled().optInt("count") +
                        ClaudeSkillBundleLibrary(context).listInstalled().optInt("count")
                    if (singleFile) {
                        "Imported " + it.optInt("installed_count") + " SKILL.md instruction file(s)."
                    } else {
                        "Imported " + it.optInt("installed_count") +
                            " complete skill bundle(s). Scripts and assets are stored as inert files; nothing was executed."
                    }
                },
                onFailure = { failure ->
                    failure.message?.take(180) ?: "The repository could not be imported."
                }
            )
            busy = false
        }
    }

    val vaultPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val grant = runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                .recoverCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            if (grant.isSuccess) {
                store.saveVaultTreeUri(uri)
                vaultName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Selected vault"
                message = "Vault selected. Read and write remain separately disabled until you grant them."
            } else {
                message = "Android did not grant persistent access to that folder."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Friday Agent Gateway", style = FridayType.Display, color = FridayColors.TextPrimary)
        Text(
            "One authenticated gateway for ChatGPT, Claude, Gemini CLI and Antigravity. Every agent reaches this Friday installation through its own OAuth identity; Obsidian stays behind Friday and uses the shared owner-controlled permissions below.",
            style = FridayType.Body,
            color = FridayColors.TextSecondary
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FRIDAY MCP ENDPOINTS", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text(
                    "Each provider has a separate OAuth resource and actor identity. All agent memory and Obsidian access is routed through Friday; the vault is never exposed directly.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                listOf(
                    "ChatGPT" to CHATGPT_MCP_ENDPOINT,
                    "Claude" to CLAUDE_MCP_ENDPOINT,
                    "Gemini CLI" to GEMINI_MCP_ENDPOINT,
                    "Antigravity" to ANTIGRAVITY_MCP_ENDPOINT
                ).forEach { (agentName, endpoint) ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(agentName, style = FridayType.Label, color = FridayColors.TextPrimary)
                            TextButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Friday $agentName MCP endpoint", endpoint))
                                message = "$agentName MCP endpoint copied."
                            }) { Text("Copy") }
                        }
                        Text(endpoint, style = FridayType.Technical, color = FridayColors.TextSecondary)
                    }
                }
                Text(
                    "Claude: create a custom connector on claude.ai web → Customize → Connectors → Add → Custom → Web. Choose OAuth → Automatic registration (DCR). DCR must be enabled in Friday's existing Supabase project under Authentication → OAuth Server; then enable the connector in Claude mobile from + → Connectors. Gemini support is for Gemini CLI; Antigravity uses its remote MCP connector.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                Text(
                    "Phone bridge: " + if (liveControlReady) "paired and enabled" else "not ready — enable Friday Live Control in Settings",
                    style = FridayType.Technical,
                    color = if (liveControlReady) FridayColors.CoreIdle else FridayColors.TextSecondary
                )
                Text(
                    "ChatGPT engineering grant: " + if (engineeringGrant) "enabled" else "off",
                    style = FridayType.Technical,
                    color = if (engineeringGrant) FridayColors.CoreIdle else FridayColors.TextSecondary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SHARED AGENT PERMISSIONS", style = FridayType.Technical, color = FridayColors.CoreIdle)
                PermissionSwitch(
                    title = "Enable Friday Agent Gateway",
                    detail = "Master switch for authenticated external agents: Claude, Gemini CLI and Antigravity. ChatGPT shares the Obsidian read/write grants through its own MCP identity. Off by default.",
                    checked = enabled,
                    onChange = {
                        store.setEnabled(it)
                        enabled = it
                    }
                )
                Text(
                    "These are shared owner grants for authenticated Friday agents. Each provider keeps a distinct OAuth actor identity, but Obsidian read/write access is controlled here once for the whole gateway. Disable the master switch to block external-agent companion operations.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FRIDAY OPERATIONS", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text(
                    "These grants let authenticated agents use Friday's existing typed control surface. Each capability remains independently disabled until you enable it; no agent connects directly to the Obsidian vault.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                PermissionSwitch(
                    title = "Allow agents to read Business Workspace",
                    detail = "Reads leads, contacts, sites, shared inbox evidence, drafts, follow-ups and payment records. Off by default.",
                    checked = businessReadEnabled,
                    onChange = { store.setBusinessReadEnabled(it); businessReadEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to create Business Workspace records",
                    detail = "Can add leads, website references, message drafts, follow-ups, pending payment records and site-content drafts. Cannot send messages, confirm payments or publish sites.",
                    checked = businessWriteEnabled,
                    onChange = { store.setBusinessWriteEnabled(it); businessWriteEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to read Friday memory",
                    detail = "Query and inspect bounded memory history. Off by default.",
                    checked = memoryReadEnabled,
                    onChange = { store.setFridayMemoryReadEnabled(it); memoryReadEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to add memory facts",
                    detail = "Adds facts only; no memory deletion or bulk rewrite.",
                    checked = memoryWriteEnabled,
                    onChange = { store.setFridayMemoryWriteEnabled(it); memoryWriteEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to inspect and operate Friday's UI",
                    detail = "Requires Android accessibility and an approved app below. Agents operate only on the isolated virtual display; unapproved apps remain blocked.",
                    checked = fridayUiEnabled,
                    enabled = !(showGitHubTokenEntry && githubTokenInput.isNotBlank()),
                    onChange = {
                        if (it && showGitHubTokenEntry && githubTokenInput.isNotBlank()) {
                            message = "Save the GitHub token and close the token field before enabling remote UI access."
                        } else {
                            store.setFridayUiEnabled(it)
                            fridayUiEnabled = it
                        }
                    }
                )
                Text("Approved apps for isolated UI control", style = FridayType.Label, color = FridayColors.TextPrimary)
                Text("Approve only apps you trust. Suggested packages: Chrome com.android.chrome; Files by Google com.google.android.apps.nbu.files. Approval does not grant access to passwords or bypass app security.", style = FridayType.Technical.copy(color = FridayColors.TextSecondary))
                approvedUiPackages.filter { it != context.packageName }.forEach { packageName ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(packageName, style = FridayType.Technical, color = FridayColors.TextSecondary)
                        TextButton(onClick = {
                            uiScopeStore.revoke(packageName)
                            approvedUiPackages = uiScopeStore.approvedPackages().sorted()
                        }) { Text("Revoke") }
                    }
                }
                OutlinedTextField(
                    value = uiPackageInput,
                    onValueChange = { uiPackageInput = it.trim() },
                    label = { Text("Installed app package name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        runCatching { uiScopeStore.approve(uiPackageInput.trim()) }
                            .onSuccess {
                                approvedUiPackages = uiScopeStore.approvedPackages().sorted()
                                uiPackageInput = ""
                                message = "App approved for isolated UI control."
                            }
                            .onFailure { message = it.message ?: "App approval failed." }
                    },
                    enabled = uiPackageInput.contains(".") && uiPackageInput.length <= 200,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Approve installed app") }
                PermissionSwitch(
                    title = "Allow agents to inspect device packages",
                    detail = "Read-only inventory; requires the existing supported device inspection path.",
                    checked = deviceInspectionEnabled,
                    onChange = { store.setFridayDeviceInspectionEnabled(it); deviceInspectionEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to control the paired Galaxy Tab A7",
                    detail = "Requires an owner-paired, TLS-pinned tablet connection. Agents can request bounded Chrome UI observations and typed action batches; pairing and certificate revocation remain owner-only.",
                    checked = remoteTabletEnabled,
                    onChange = { store.setRemoteTabletEnabled(it); remoteTabletEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to manage local models",
                    detail = "Switch providers, load/unload registered models and run health checks.",
                    checked = modelControlEnabled,
                    onChange = { store.setFridayModelControlEnabled(it); modelControlEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to start Friday Builder work",
                    detail = "Only starts an eligible configured worker. If Builder status reports no eligible worker, the kick remains blocked.",
                    checked = builderEnabled,
                    onChange = { store.setFridayBuilderEnabled(it); builderEnabled = it }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FRIDAY GITHUB REPOSITORY", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text(
                    "Stored GitHub credential: " + if (githubCredentialConfigured) "configured in Friday" else "not configured",
                    style = FridayType.Technical,
                    color = if (githubCredentialConfigured) FridayColors.CoreIdle else FridayColors.TextSecondary
                )
                Text(
                    "Create a fine-grained GitHub token and select Friday plus every private sites repository you approve below. Read: Metadata, Contents, Pull requests, Issues and Actions. Candidate commits need Contents write and Pull requests write. Workflow dispatch needs Actions write; editing .github/workflows also needs Workflows write. Keep the token limited to only the repositories Friday should operate on.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                Text("Approved repositories", style = FridayType.Label, color = FridayColors.TextPrimary)
                approvedRepositories.forEach { repository ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(repository, style = FridayType.Technical, color = FridayColors.TextSecondary)
                        if (repository != GitHubDevelopmentRepositoryClient.REPOSITORY) {
                            TextButton(onClick = {
                                store.revokeGitHubRepository(repository)
                                approvedRepositories = store.approvedGitHubRepositories().sorted()
                            }) { Text("Revoke") }
                        }
                    }
                }
                OutlinedTextField(
                    value = repositoryToApprove,
                    onValueChange = { repositoryToApprove = it.trim() },
                    label = { Text("Repository owner/name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        runCatching { store.approveGitHubRepository(repositoryToApprove.trim()) }
                            .onSuccess {
                                approvedRepositories = store.approvedGitHubRepositories().sorted()
                                repositoryToApprove = ""
                                githubVerificationMessage = "Repository approved locally. GitHub access is still checked when an agent uses it."
                            }
                            .onFailure { githubVerificationMessage = it.message ?: "Repository approval failed." }
                    },
                    enabled = repositoryToApprove.contains("/") && repositoryToApprove.length <= 202,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Approve repository for Friday agents") }
                TextButton(
                    onClick = { uriHandler.openUri("https://github.com/settings/personal-access-tokens/new") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Create a fine-grained token on GitHub") }
                if (githubCredentialConfigured) {
                    Button(
                        onClick = {
                            showGitHubTokenEntry = !showGitHubTokenEntry
                            if (!showGitHubTokenEntry) githubTokenInput = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (showGitHubTokenEntry) "Hide token entry" else "Replace GitHub token") }
                }
                if (showGitHubTokenEntry) {
                    if (fridayUiEnabled) {
                        Text(
                            "Turn off Friday UI access before entering or replacing a GitHub token. This prevents remote UI inspection while a secret is being typed.",
                            style = FridayType.Label,
                            color = FridayColors.TextSecondary
                        )
                    }
                    OutlinedTextField(
                        value = githubTokenInput,
                        onValueChange = { githubTokenInput = it },
                        label = { Text("Fine-grained GitHub token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
                        enabled = !fridayUiEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { saveGitHubCredential() },
                        enabled = githubTokenInput.isNotBlank() && !githubCredentialBusy && !fridayUiEnabled,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (githubCredentialBusy) "Saving securely…" else "Save token on this phone") }
                }
                if (githubCredentialMessage.isNotBlank()) {
                    Text(githubCredentialMessage, style = FridayType.Label, color = FridayColors.TextSecondary)
                }
                Text(
                    "The credential is encrypted with a non-exportable Android Keystore key. It is used by Friday on-device and is never returned through MCP.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                Button(
                    onClick = { verifyGitHubAccess() },
                    enabled = githubCredentialConfigured && !showGitHubTokenEntry && !githubVerificationBusy && !githubCredentialBusy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (githubVerificationBusy) "Checking repository access…" else "Verify Friday repository access") }
                if (githubVerificationMessage.isNotBlank()) {
                    Text(githubVerificationMessage, style = FridayType.Label, color = FridayColors.TextSecondary)
                }
                PermissionSwitch(
                    title = "Allow agents to read the Friday repository",
                    detail = "Browse source, plans, issues, pull requests, commits and GitHub Actions evidence. Token stays on the phone.",
                    checked = githubReadEnabled,
                    onChange = { store.setGitHubReadEnabled(it); githubReadEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to prepare candidate changes and PRs",
                    detail = "Requires GitHub read access too. Creates bounded candidate branches and pull requests; it cannot merge or publish releases.",
                    checked = githubWriteEnabled,
                    onChange = { store.setGitHubWriteEnabled(it); githubWriteEnabled = it }
                )
                PermissionSwitch(
                    title = "Allow agents to use GitHub workflow-level writes",
                    detail = "Separate high-impact grant. Enables bounded patch-workflow dispatch and separately gated workflow-file candidate edits. Patch dispatch needs Actions: write; direct workflow-file edits also need Workflows: write. Changes remain review-only PRs.",
                    checked = githubWorkflowWriteEnabled,
                    onChange = { store.setGitHubWorkflowWriteEnabled(it); githubWorkflowWriteEnabled = it }
                )
                Text(
                    "Friday's repository is always available. Additional owner/name repositories must be explicitly approved above and must also be accessible to the stored GitHub credential. Friday never returns the token to any agent. Candidate changes can target ordinary repository paths; secret and signing paths are blocked. Merges, releases, signing and destructive actions remain owner-controlled.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GITHUB MERGE APPROVALS", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text(
                    "Agents can prepare merge requests, but they cannot merge. A merge happens only after you tap Approve & merge here; Friday re-checks the PR head SHA and target branch before sending the merge.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                if (pendingGitHubMerges.isEmpty()) {
                    Text("No pending merge requests.", style = FridayType.Body, color = FridayColors.TextSecondary)
                } else {
                    pendingGitHubMerges.forEach { pending ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("PR #${pending.number} • ${pending.repository}", style = FridayType.Label)
                            Text(pending.title, style = FridayType.Body)
                            Text("Target: ${pending.baseBranch} • Expected head: ${pending.headSha.take(12)}…", style = FridayType.Technical, color = FridayColors.TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        mergeApprovalBusy = true
                                        scope.launch {
                                            val result = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    require(store.isGitHubRepositoryApproved(pending.repository)) {
                                                        "Repository approval was revoked."
                                                    }
                                                    val token = GitHubCredentialStore(context).read()
                                                        ?: throw IllegalStateException("GitHub credential is unavailable.")
                                                    val client = GitHubDevelopmentRepositoryClient(
                                                        token, repositoryFullName = pending.repository
                                                    )
                                                    val current = client.getPullRequestMergeContext(pending.number)
                                                    if (current.headSha != pending.headSha ||
                                                        current.baseBranch != pending.baseBranch ||
                                                        current.state != "open" || current.merged) {
                                                        store.removePendingGitHubMerge(pending.repository, pending.number)
                                                        throw IllegalStateException("PR changed after the request. Request a fresh approval from Friday request a fresh approval.")
                                                    }
                                                    require(current.mergeable != false) { "GitHub reports merge conflicts or a blocked merge." }
                                                    client.mergePullRequest(pending.number, pending.headSha)
                                                    store.removePendingGitHubMerge(pending.repository, pending.number)
                                                }
                                            }
                                            pendingGitHubMerges = store.pendingGitHubMerges()
                                            githubVerificationMessage = result.fold(
                                                onSuccess = { "Merged PR #${pending.number} with your approval." },
                                                onFailure = { it.message ?: "Merge failed; no success was assumed." }
                                            )
                                            mergeApprovalBusy = false
                                        }
                                    },
                                    enabled = !mergeApprovalBusy && githubCredentialConfigured,
                                ) { Text("Approve & merge") }
                                TextButton(
                                    onClick = {
                                        store.removePendingGitHubMerge(pending.repository, pending.number)
                                        pendingGitHubMerges = store.pendingGitHubMerges()
                                        githubVerificationMessage = "Merge request rejected."
                                    },
                                    enabled = !mergeApprovalBusy
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
                if (githubVerificationMessage.isNotBlank()) {
                    Text(githubVerificationMessage, style = FridayType.Label, color = FridayColors.TextSecondary)
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("OBSIDIAN VAULT", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text("Selected folder: " + vaultName, style = FridayType.Body, color = FridayColors.TextPrimary)
                Button(onClick = { vaultPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose Obsidian vault folder")
                }
                PermissionSwitch(
                    title = "Allow agents to read notes",
                    detail = "Search, list and read Markdown notes in the selected vault.",
                    checked = readEnabled,
                    onChange = {
                        store.setObsidianReadEnabled(it)
                        readEnabled = it
                    }
                )
                PermissionSwitch(
                    title = "Allow agents to create and edit notes",
                    detail = "Separate write grant. Agents cannot delete notes through this bridge.",
                    checked = writeEnabled,
                    onChange = {
                        store.setObsidianWriteEnabled(it)
                        writeEnabled = it
                    }
                )
                Text(
                    "Only Markdown notes inside this selected folder are exposed. Hidden folders such as .obsidian are excluded. A vault stored only in Obsidian's private app storage cannot be selected here; that requires a separate Obsidian-side integration.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SKILL LIBRARY", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text(skillCount.toString() + " installed skills and bundles stored privately inside Friday.", style = FridayType.Body)
                PermissionSwitch(
                    title = "Allow skill imports from GitHub",
                    detail = "Imports complete public skill folders, including bounded scripts, references and assets as inert files. Nothing is executed; SKILL.md links remain instruction-only imports.",
                    checked = importEnabled,
                    onChange = {
                        store.setSkillImportEnabled(it)
                        importEnabled = it
                    }
                )
                OutlinedTextField(
                    value = repositoryUrl,
                    onValueChange = { repositoryUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Public GitHub repository or skill-folder URL") },
                    placeholder = { Text("https://github.com/owner/repository") },
                    singleLine = true,
                    enabled = !busy
                )
                Button(
                    onClick = { importSkills(repositoryUrl) },
                    enabled = enabled && importEnabled && !busy && repositoryUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Importing…" else "Inspect and import skill bundle") }
                Button(
                    onClick = {
                        importSkills("https://github.com/mhw77655-hue/Friday/tree/main/skills/friday-engineering")
                    },
                    enabled = enabled && importEnabled && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Install Friday engineering skill") }
                Text(
                    "Complete bundles persist in Friday across conversations. Agents can list files, read individual files and export bundles in bounded pages through MCP. Imported scripts remain inert and are never run automatically. This does not install them into Anthropic's separate account-level Skills library.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
            }
        }

        if (message.isNotBlank()) {
            Text(message, style = FridayType.Label, color = FridayColors.TextPrimary)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionSwitch(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = FridayType.Body, color = FridayColors.TextPrimary)
            Text(detail, style = FridayType.Label, color = FridayColors.TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
