package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.friday.assistant.tunnel.FridayOpenAITunnelAssociation
import ai.friday.assistant.tunnel.FridayTunnelCredentialStore
import ai.friday.assistant.tunnel.FridayTunnelRuntime
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
internal fun FridayDirectTunnelSettingsSection(context: Context) {
    val app = context.applicationContext
    val store = remember(app) { FridayTunnelCredentialStore(app) }
    val scope = rememberCoroutineScope()
    var tunnelId by remember { mutableStateOf("") }
    var organizationId by remember { mutableStateOf(store.read()?.organizationId.orEmpty()) }
    var workspaceId by remember { mutableStateOf(store.workspaceId()) }
    var associated by remember { mutableStateOf(store.workspaceId().isNotBlank()) }
    var adminApiKey by remember { mutableStateOf("") }
    var associationStatus by remember { mutableStateOf("") }
    var runtimeKey by remember { mutableStateOf("") }
    var configured by remember { mutableStateOf(store.isConfigured()) }
    var legacyCredentials by remember { mutableStateOf(store.read()?.organizationId?.isBlank() == true) }
    var enabled by remember { mutableStateOf(store.isEnabled()) }
    var engineeringControlEnabled by remember { mutableStateOf(store.isEngineeringControlEnabled()) }
    var status by remember { mutableStateOf(FridayTunnelRuntime.status(app)) }
    var lastError by remember { mutableStateOf(FridayTunnelRuntime.lastError(app)) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(enabled, configured) {
        while (enabled && configured) {
            status = FridayTunnelRuntime.status(app)
            lastError = ai.friday.assistant.runtime.FridayRuntimeController
                .lastStartFailure(app).ifBlank { FridayTunnelRuntime.lastError(app) }
            delay(1_000L)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "This is Friday's direct Android-hosted ChatGPT connection. Friday runs its own private MCP server and opens an outbound OpenAI Secure MCP Tunnel. ChatGPT can inspect Friday's operational and engineering inventory, and—only when you separately enable the engineering-control switch—run a closed set of typed operations against Friday's own memory and runtime. The separate proposal inbox remains review-only. No shell, arbitrary files, credentials, unrelated Android apps or unrestricted device control are exposed. Railway and Supabase are not in this transport path.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "The tunnel requires its OpenAI Platform tunnel ID, the owning OpenAI Platform organization ID, and a restricted runtime API key with Tunnels Read + Use permission. Enter all three values here in Friday; the organization ID is sent as OpenAI-Organization context by the embedded SDK; do not put them in cloud-service variables, source code, chat, or GitHub. The tunnel must be associated with both the personal Platform organization and the personal ChatGPT workspace where you install the custom MCP app. Friday encrypts the key with Android Keystore. It is never stored in plaintext, included in the APK, logged, or sent to GitHub. For this Android-hosted MCP server, choose No authentication in the ChatGPT custom MCP setup: this server does not publish OAuth authorization metadata. Access is bounded by the tunnel/workspace association, the owner-controlled switch in Friday, and the allowlisted tools. Do not associate it with a shared workspace unless you intend its members to be able to invoke those tools. The tunnel remains OFF until you explicitly enable it. Enabling it starts a microphone-free, user-visible foreground service with an ongoing notification so the connection can remain available while you use other apps. Turning it off releases that service when no other owner-enabled connection needs it. Android force-stop, OEM restrictions and foreground-service policy remain authoritative.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        if (!configured) {
            if (!legacyCredentials) {
                OutlinedTextField(
                    value = tunnelId,
                    onValueChange = { tunnelId = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("OpenAI Platform tunnel ID") },
                    singleLine = true
                )
            }
            OutlinedTextField(
                value = organizationId,
                onValueChange = { organizationId = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("OpenAI Platform organization ID (org-…)") },
                singleLine = true
            )
            if (!legacyCredentials) {
                OutlinedTextField(
                    value = runtimeKey,
                    onValueChange = { runtimeKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("OpenAI runtime API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                if (legacyCredentials) store.updateOrganizationId(organizationId)
                                else store.save(tunnelId, runtimeKey, organizationId)
                            }
                        }
                        status = result.fold(
                            onSuccess = {
                                runtimeKey = ""
                                configured = true
                                legacyCredentials = false
                                associated = false
                                lastError = ""
                                "configured_disabled"
                            },
                            onFailure = { failure ->
                                failure.message ?: "Could not save tunnel credentials."
                            }
                        )
                        busy = false
                    }
                },
                enabled = !busy && organizationId.isNotBlank() && (legacyCredentials || (tunnelId.isNotBlank() && runtimeKey.isNotBlank())),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Saving securely…" else if (legacyCredentials) "Add organization context securely" else "Save encrypted tunnel credentials") }
        } else {
            Text("OpenAI tunnel credentials are configured and encrypted on this device.", style = FridayType.Label)
            Text(
                "Friday first checks the tunnel using your saved runtime key. If the personal organization and workspace are already associated, no admin key is needed. Only if OpenAI confirms an association is missing will Friday use the one-time Admin API key to make that change. The admin key is never saved.",
                style = FridayType.Label,
                color = FridayColors.TextPrimary
            )
            OutlinedTextField(
                value = workspaceId,
                onValueChange = { workspaceId = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Personal ChatGPT workspace ID") },
                singleLine = true
            )
            OutlinedTextField(
                value = adminApiKey,
                onValueChange = { adminApiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("One-time OpenAI Admin API key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true
            )
            Button(
                onClick = {
                    busy = true
                    associationStatus = "Associating tunnel with OpenAI organization and ChatGPT workspace…"
                    val requestedWorkspaceId = workspaceId.trim()
                    val oneTimeAdminKey = adminApiKey
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val credentials = store.read()
                                    ?: error("Encrypted OpenAI tunnel credentials are unavailable.")
                                val association = FridayOpenAITunnelAssociation.ensureAssociated(
                                    credentials.tunnelId,
                                    credentials.organizationId,
                                    requestedWorkspaceId,
                                    credentials.apiKey,
                                    oneTimeAdminKey
                                )
                                store.setWorkspaceId(
                                    requestedWorkspaceId.ifBlank { association.workspaceIds.singleOrNull().orEmpty() }
                                )
                                association
                            }
                        }
                        associationStatus = result.fold(
                            onSuccess = { "Verified: personal Platform organization and ChatGPT workspace are associated." },
                            onFailure = { failure -> failure.message ?: "OpenAI tunnel association failed." }
                        )
                        associated = result.isSuccess
                        if (result.isSuccess) adminApiKey = ""
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Checking and connecting…" else "Connect Friday to ChatGPT") }
            if (associationStatus.isNotBlank()) {
                Text(associationStatus, style = FridayType.Technical, color = FridayColors.TextPrimary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable direct ChatGPT inspection", style = FridayType.Body)
                    Text("Owner-controlled · outbound-only · diagnostics + approval-gated proposals", style = FridayType.Label)
                }
                Switch(
                    enabled = !busy && associated,
                    checked = enabled,
                    onCheckedChange = { next ->
                        busy = true
                        scope.launch {
                            val allowed = withContext(Dispatchers.IO) { store.setEnabled(next) }
                            enabled = allowed
                            engineeringControlEnabled = store.isEngineeringControlEnabled()
                            if (enabled) {
                                status = "starting"
                                lastError = ""
                                FridayTunnelRuntime.start(app)
                                val hosted = ai.friday.assistant.runtime.FridayRuntimeController
                                    .startForExternalConnection(app)
                                if (!hosted) {
                                    lastError = ai.friday.assistant.runtime.FridayRuntimeController
                                        .lastStartFailure(app)
                                }
                            } else {
                                FridayTunnelRuntime.stop()
                                ai.friday.assistant.runtime.FridayRuntimeController
                                    .stopIfNoPersistentOwner(app)
                                status = "disabled"
                            }
                            busy = false
                        }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow ChatGPT engineering control", style = FridayType.Body)
                    Text(
                        "Owner-granted standing scope for typed operations on Friday's own runtime and memory. No arbitrary shell, personal files, credentials or unrelated Android apps. Destructive actions remain separately gated.",
                        style = FridayType.Label,
                        color = FridayColors.TextPrimary
                    )
                }
                Switch(
                    enabled = !busy && enabled && associated,
                    checked = engineeringControlEnabled,
                    onCheckedChange = { next ->
                        busy = true
                        scope.launch {
                            val allowed = withContext(Dispatchers.IO) {
                                store.setEngineeringControlEnabled(next)
                            }
                            engineeringControlEnabled = allowed
                            busy = false
                        }
                    }
                )
            }
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) { FridayTunnelRuntime.clearCredentials(app) }
                        }
                        result.onSuccess {
                            configured = false
                            legacyCredentials = false
                            enabled = false
                            engineeringControlEnabled = false
                            adminApiKey = ""
                            associationStatus = ""
                            associated = false
                            tunnelId = ""
                            runtimeKey = ""
                            organizationId = ""
                            status = "credentials_removed"
                            ai.friday.assistant.runtime.FridayRuntimeController
                                .stopIfNoPersistentOwner(app)
                        }.onFailure { failure ->
                            status = failure.message ?: "Tunnel shutdown did not complete; credentials were retained."
                        }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Remove direct tunnel credentials") }
        }
        Text("Direct tunnel status: $status", style = FridayType.Technical, color = FridayColors.CoreIdle)
        if (lastError.isNotBlank()) {
            Text("Connection diagnostic: $lastError", style = FridayType.Technical, color = FridayColors.TextPrimary)
        }
        Text(
            "Access prerequisite: Friday now sends the owning personal Platform organization ID in the OpenAI-Organization header; the runtime key needs Tunnels Read + Use, and the same tunnel must be associated with this personal ChatGPT workspace. For Friday's Android-hosted MCP server, ChatGPT authentication is No authentication; OAuth discovery is not supported by this server.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
    }
}
