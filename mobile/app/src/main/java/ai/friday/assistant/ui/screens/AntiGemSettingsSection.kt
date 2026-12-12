package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ai.friday.assistant.integration.antigem.AntiGemBridgeClient
import ai.friday.assistant.integration.antigem.AntiGemCredentialStore
import ai.friday.assistant.integration.antigem.AntiGemDiagnosticReport
import ai.friday.assistant.integration.antigem.AntiGemDiagnosticReportStore
import ai.friday.assistant.integration.antigem.AntiGemHandoff
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AntiGemSettingsSection(context: Context) {
    val appContext = context.applicationContext
    val credentials = remember(appContext) { AntiGemCredentialStore(appContext) }
    val diagnosticStore = remember(appContext) { AntiGemDiagnosticReportStore(appContext) }
    val scope = rememberCoroutineScope()
    var framedHeader by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var configured by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("AntiGem is not paired with Friday.") }
    var diagnosticReport by remember { mutableStateOf<AntiGemDiagnosticReport?>(null) }
    var sharedWithBuilder by remember { mutableStateOf(false) }

    LaunchedEffect(appContext) {
        configured = withContext(Dispatchers.IO) { credentials.isConfigured() }
        sharedWithBuilder = withContext(Dispatchers.IO) { diagnosticStore.isAvailableForBuilder() }
        status = if (configured) {
            "Pairing is saved in Android Keystore. Open AntiGem, then test the local bridge."
        } else {
            "Copy AntiGem's framed security header and save it here to enable authenticated status checks."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Friday connects only to AntiGem's local bridge on this phone. The pairing header is encrypted with Android Keystore. Report retrieval is on-demand and read-only. Only numeric resource metrics and fixed status fields are retained; logs, paths, process arguments, environment values and secrets are discarded.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "In AntiGem, open Settings → Server & Security and use Copy Header in Token Controls. Paste the complete x-ag……_9qx header below. The raw token is not required.",
            style = FridayType.Label,
            color = FridayColors.TextSecondary
        )
        OutlinedTextField(
            value = framedHeader,
            onValueChange = { framedHeader = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("AntiGem security header") },
            placeholder = { Text("x-ag••••••••••••_9qx") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )
        Button(
            onClick = {
                busy = true
                scope.launch {
                    status = runCatching {
                        withContext(Dispatchers.IO) { credentials.saveFramedHeader(framedHeader) }
                    }.fold(
                        onSuccess = {
                            configured = true
                            framedHeader = ""
                            "AntiGem pairing saved securely. Open AntiGem, then test the bridge."
                        },
                        onFailure = { it.message ?: "Could not save AntiGem pairing." }
                    )
                    busy = false
                }
            },
            enabled = !busy && AntiGemCredentialStore.isValidFramedHeader(framedHeader),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Saving…" else "Save AntiGem pairing") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    runCatching { AntiGemHandoff.open(appContext) }
                        .onFailure { status = it.message ?: "Could not open AntiGem." }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Open AntiGem") }
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        status = try {
                            val header = withContext(Dispatchers.IO) {
                                credentials.readFramedHeader()
                                    ?: error("Save AntiGem's security header first.")
                            }
                            val snapshot = withContext(Dispatchers.IO) {
                                AntiGemBridgeClient(framedHeader = header).verifyConnection()
                            }
                            "Connected · bridge ${snapshot.bridgeVersion} · uptime ${snapshot.uptimeSeconds}s · " +
                                "Antigravity hub ${if (snapshot.hubActive) "active" else snapshot.hubStatus}."
                        } catch (failure: Exception) {
                            failure.message ?: "AntiGem bridge check failed."
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = configured && !busy,
                modifier = Modifier.weight(1f)
            ) { Text(if (busy) "Checking…" else "Test bridge") }
        }

        Button(
            onClick = {
                busy = true
                scope.launch {
                    try {
                        val header = withContext(Dispatchers.IO) {
                            credentials.readFramedHeader() ?: error("Save AntiGem's security header first.")
                        }
                        val report = withContext(Dispatchers.IO) {
                            AntiGemBridgeClient(framedHeader = header).fetchDiagnosticReport()
                        }
                        diagnosticReport = report
                        status = "Redacted AntiGem report fetched locally. Nothing has been sent to Builder."
                    } catch (failure: Exception) {
                        status = failure.message ?: "Could not fetch AntiGem diagnostic report."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = configured && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Fetching report…" else "Fetch redacted diagnostic report") }

        diagnosticReport?.let { report ->
            Text(report.toDisplaySummary(), style = FridayType.Technical, color = FridayColors.TextPrimary)
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        status = withContext(Dispatchers.IO) {
                            runCatching { diagnosticStore.saveForBuilder(report) }
                                .fold(
                                    { "Sanitized report made available to Builder for AntiGem-related tasks only." },
                                    { it.message ?: "Could not share report with Builder." }
                                )
                        }
                        sharedWithBuilder = withContext(Dispatchers.IO) { diagnosticStore.isAvailableForBuilder() }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (sharedWithBuilder) "Update Builder's sanitized AntiGem report" else "Make sanitized report available to Builder") }
        }

        if (sharedWithBuilder) {
            TextButton(
                onClick = {
                    busy = true
                    scope.launch {
                        status = withContext(Dispatchers.IO) {
                            runCatching { diagnosticStore.clearBuilderEvidence() }
                                .fold({ "AntiGem diagnostic evidence removed from Builder context." }, { it.message ?: "Could not clear Builder evidence." })
                        }
                        sharedWithBuilder = false
                        busy = false
                    }
                },
                enabled = !busy
            ) { Text("Remove report from Builder context") }
        }

        OutlinedTextField(
            value = task,
            onValueChange = { task = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Engineering task for AntiGem") },
            placeholder = { Text("Describe the coding task Friday should hand to AntiGem…") },
            minLines = 3,
            maxLines = 6
        )
        Button(
            onClick = {
                runCatching { AntiGemHandoff.sendTask(appContext, task) }
                    .onSuccess { status = "Task handed to AntiGem. Review its plan and approvals in AntiGem before allowing changes." }
                    .onFailure { status = it.message ?: "Could not hand the task to AntiGem." }
            },
            enabled = task.isNotBlank() && task.length <= 12_000,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Send task to AntiGem") }

        if (configured) {
            TextButton(
                onClick = {
                    busy = true
                    scope.launch {
                        status = withContext(Dispatchers.IO) {
                            runCatching {
                                credentials.clear()
                                diagnosticStore.clearBuilderEvidence()
                            }.fold({ "AntiGem pairing and its saved Builder diagnostic evidence were cleared from Friday." }, { it.message ?: "Could not clear AntiGem pairing." })
                        }
                        configured = withContext(Dispatchers.IO) { credentials.isConfigured() }
                        sharedWithBuilder = withContext(Dispatchers.IO) { diagnosticStore.isAvailableForBuilder() }
                        diagnosticReport = null
                        busy = false
                    }
                },
                enabled = !busy
            ) { Text("Forget AntiGem pairing") }
        }
        Text(status, style = FridayType.Technical, color = FridayColors.TextPrimary)
    }
}
