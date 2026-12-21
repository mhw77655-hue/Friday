package ai.friday.assistant.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import ai.friday.assistant.claude.ClaudeCompanionStore
import ai.friday.assistant.claude.ClaudeSkillLibrary
import ai.friday.assistant.livecontrol.FridayLiveControlRuntime
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.launch

private const val CLAUDE_MCP_ENDPOINT = "https://friday-inspection-production.up.railway.app/mcp"

@Composable
fun ClaudeCompanionScreen() {
    val context = LocalContext.current
    val store = remember(context) { ClaudeCompanionStore(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(store.isEnabled()) }
    var readEnabled by remember { mutableStateOf(store.isObsidianReadEnabled()) }
    var writeEnabled by remember { mutableStateOf(store.isObsidianWriteEnabled()) }
    var importEnabled by remember { mutableStateOf(store.isSkillImportEnabled()) }
    var vaultName by remember {
        mutableStateOf(store.vaultTreeUri()?.let { DocumentFile.fromTreeUri(context, it)?.name } ?: "Not selected")
    }
    var repositoryUrl by remember { mutableStateOf("") }
    var skillCount by remember {
        mutableStateOf(runCatching { ClaudeSkillLibrary(context).listInstalled().optInt("count") }.getOrDefault(0))
    }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val liveControlReady = FridayLiveControlRuntime.isEnrolled(context) &&
        FridayLiveControlRuntime.isEnabled(context)
    val engineeringGrant = FridayLiveControlRuntime.isEngineeringControlEnabled(context)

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
        Text("Claude Companion", style = FridayType.Display, color = FridayColors.TextPrimary)
        Text(
            "A permission-controlled bridge from Claude to this Friday installation. It reuses Friday's existing authenticated Live Control MCP service; it does not create another tunnel.",
            style = FridayType.Body,
            color = FridayColors.TextSecondary
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MCP CONNECTION", style = FridayType.Technical, color = FridayColors.CoreIdle)
                Text("Use this existing endpoint in Claude's custom connector settings:", style = FridayType.Label)
                Text(CLAUDE_MCP_ENDPOINT, style = FridayType.Technical, color = FridayColors.TextPrimary)
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Friday MCP endpoint", CLAUDE_MCP_ENDPOINT))
                        message = "MCP endpoint copied."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copy MCP endpoint") }
                Text(
                    "The endpoint requires the existing Friday owner OAuth sign-in. Claude connector OAuth compatibility must be verified when you add it; a URL by itself is not proof of a working connection.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
                Text(
                    "Phone bridge: " + if (liveControlReady) "paired and enabled" else "not ready — enable Friday Live Control in Settings",
                    style = FridayType.Technical,
                    color = if (liveControlReady) FridayColors.CoreIdle else FridayColors.TextSecondary
                )
                Text(
                    "Existing engineering grant: " + if (engineeringGrant) "enabled" else "off",
                    style = FridayType.Technical,
                    color = if (engineeringGrant) FridayColors.CoreIdle else FridayColors.TextSecondary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CLAUDE ACCESS", style = FridayType.Technical, color = FridayColors.CoreIdle)
                PermissionSwitch(
                    title = "Enable Claude Companion",
                    detail = "Master switch for all Claude companion tools. Off by default.",
                    checked = enabled,
                    onChange = {
                        store.setEnabled(it)
                        enabled = it
                    }
                )
                Text(
                    "This is a separate grant. It does not inherit the existing ChatGPT engineering permission. Disable it at any time to block every Claude companion operation.",
                    style = FridayType.Label,
                    color = FridayColors.TextSecondary
                )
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
                    title = "Allow Claude to read notes",
                    detail = "Search, list and read Markdown notes in the selected vault.",
                    checked = readEnabled,
                    onChange = {
                        store.setObsidianReadEnabled(it)
                        readEnabled = it
                    }
                )
                PermissionSwitch(
                    title = "Allow Claude to create and edit notes",
                    detail = "Separate write grant. Claude cannot delete notes through this bridge.",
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
                Text(skillCount.toString() + " installed skills stored privately inside Friday.", style = FridayType.Body)
                PermissionSwitch(
                    title = "Allow skill imports from GitHub",
                    detail = "Imports public repositories' SKILL.md files only. No shell, scripts, binaries or MCP servers are executed.",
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
                    label = { Text("Public GitHub repository URL") },
                    placeholder = { Text("https://github.com/owner/repository") },
                    singleLine = true,
                    enabled = !busy
                )
                Button(
                    onClick = {
                        busy = true
                        message = "Inspecting public repository for compatible SKILL.md files…"
                        scope.launch {
                            val result = runCatching {
                                ClaudeSkillLibrary(context).importFromGitHub(repositoryUrl)
                            }
                            message = result.fold(
                                onSuccess = {
                                    skillCount = ClaudeSkillLibrary(context).listInstalled().optInt("count")
                                    "Imported " + it.optInt("installed_count") + " skill file(s). Review their instructions before use."
                                },
                                onFailure = { failure ->
                                    failure.message?.take(180) ?: "The repository could not be imported."
                                }
                            )
                            busy = false
                        }
                    },
                    enabled = enabled && importEnabled && !busy && repositoryUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Importing…" else "Inspect and import skills") }
                Text(
                    "Installed skills remain in Friday across conversations and are exposed to Claude through MCP list/read operations. This does not install them into Anthropic's separate account-level Skills library.",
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
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
