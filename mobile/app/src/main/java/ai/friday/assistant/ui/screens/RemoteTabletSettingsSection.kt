package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ai.friday.assistant.remoteadb.RemoteAdbEndpointStore
import ai.friday.assistant.remoteadb.RemoteAdbRuntime
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Local owner-only pairing and reconnect controls for the approved Galaxy Tab A7. */
@Composable
internal fun RemoteTabletSettingsSection(context: Context) {
    val appContext = context.applicationContext
    val manager = remember(appContext) { RemoteAdbRuntime.get(appContext) }
    val endpointStore = remember(appContext) { RemoteAdbEndpointStore(appContext) }
    val savedEndpoint = remember(endpointStore) { endpointStore.read() }
    val scope = rememberCoroutineScope()
    var host by remember(endpointStore) { mutableStateOf(savedEndpoint?.host.orEmpty()) }
    var pairingPort by remember { mutableStateOf("") }
    var connectPort by remember(endpointStore) { mutableStateOf(savedEndpoint?.connectPort?.toString().orEmpty()) }
    var pairingCode by remember { mutableStateOf("") }
    var ownerApproved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var certificatePinned by remember { mutableStateOf(false) }
    var displaySize by remember { mutableStateOf("") }
    var approvedPackages by remember { mutableStateOf(manager.approvedPackages().sorted()) }
    var installedPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var inventoryLoaded by remember { mutableStateOf(false) }
    var currentPackage by remember { mutableStateOf("") }
    var packageToApprove by remember { mutableStateOf("") }
    var scopeOwnerApproved by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Not connected. Pair the tablet once, then reconnect with its saved certificate pin.") }
    var showRevokeConfirmation by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        val status = withContext(Dispatchers.IO) { manager.status() }
        connected = status.connected
        certificatePinned = status.certificatePinned
        approvedPackages = manager.approvedPackages().sorted()
        if (!status.connected) {
            installedPackages = emptyList()
            inventoryLoaded = false
        }
        displaySize = if (status.screenWidth != null && status.screenHeight != null) {
            "${status.screenWidth} × ${status.screenHeight}"
        } else {
            ""
        }
    }

    LaunchedEffect(manager) {
        refreshStatus()
        if (certificatePinned && !connected) {
            statusText = "Tablet paired · disconnected. Reconnect using the saved TLS certificate pin."
        } else if (connected) {
            statusText = "Tablet connected with its pinned TLS certificate."
        }
    }

    val port = connectPort.toIntOrNull()
    val pairPort = pairingPort.toIntOrNull()
    val canConnect = !busy && ownerApproved && host.isNotBlank() && port != null &&
        port in 1024..65535 && port != 5555
    val canPair = canConnect && pairPort != null && pairPort in 1024..65535 &&
        pairPort != 5555 && pairPort != port && pairingCode.matches(Regex("^\\d{6}$"))
    val matchingInstalledPackages = installedPackages.filter { it.contains(packageToApprove, ignoreCase = true) }
    val visibleInstalledPackages = matchingInstalledPackages.take(20)

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Control your Galaxy Tab A7 from Friday through Android Wireless Debugging. Pairing and certificate enrollment happen only here, after your physical approval.")
        Text("On the tablet, open Developer options → Wireless debugging → Pair device with pairing code. Enter the tablet's private IP, the temporary pairing port and six-digit code. Then enter the main Wireless debugging port below.")
        OutlinedTextField(
            value = host,
            onValueChange = { host = it.trim().take(253) },
            label = { Text("Tablet private IP address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = pairingPort,
                onValueChange = { value -> if (value.length <= 5 && value.all(Char::isDigit)) pairingPort = value },
                label = { Text("Pairing port") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = connectPort,
                onValueChange = { value -> if (value.length <= 5 && value.all(Char::isDigit)) connectPort = value },
                label = { Text("Wireless debugging port") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = pairingCode,
            onValueChange = { value -> if (value.length <= 6 && value.all(Char::isDigit)) pairingCode = value },
            label = { Text("Temporary six-digit pairing code") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ownerApproved, onCheckedChange = { ownerApproved = it }, enabled = !busy)
            Text("I am physically present and approve pairing or reconnecting this tablet.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        statusText = "Pairing and validating the tablet's TLS certificate…"
                        try {
                            manager.pairAndConnect(
                                host = host.trim(),
                                pairingPort = pairPort!!,
                                connectPort = port!!,
                                pairingCode = pairingCode,
                                ownerApproved = true
                            )
                            endpointStore.save(host.trim(), port!!)
                            refreshStatus()
                            statusText = "Paired and connected. Future sessions can reconnect without the temporary pairing code."
                        } catch (error: Exception) {
                            refreshStatus()
                            statusText = "Pairing failed: ${error.message?.take(140) ?: error.javaClass.simpleName}"
                        } finally {
                            pairingCode = ""
                            busy = false
                        }
                    }
                },
                enabled = canPair,
                modifier = Modifier.weight(1f)
            ) { Text(if (busy) "Working…" else "Pair tablet") }
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        statusText = "Checking the saved TLS certificate pin and reconnecting…"
                        try {
                            manager.connectPinned(host.trim(), port!!, ownerApproved = true)
                            endpointStore.save(host.trim(), port!!)
                            refreshStatus()
                            statusText = "Reconnected using the saved TLS certificate pin."
                        } catch (error: Exception) {
                            refreshStatus()
                            statusText = "Reconnect failed: ${error.message?.take(140) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = canConnect && certificatePinned && !connected,
                modifier = Modifier.weight(1f)
            ) { Text("Reconnect") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            manager.disconnect()
                            refreshStatus()
                            statusText = "Disconnected. The saved certificate pin is retained."
                        } catch (error: Exception) {
                            statusText = "Disconnect failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = connected && !busy
            ) { Text("Disconnect") }
            TextButton(
                onClick = { showRevokeConfirmation = true },
                enabled = certificatePinned && !busy
            ) { Text("Revoke saved certificate pin") }
        }
        Text(statusText)
        if (connected && displaySize.isNotBlank()) Text("Connected display: $displaySize")

        Text("Approved foreground apps: ${approvedPackages.joinToString().ifBlank { "none" }}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            installedPackages = manager.listInstalledPackages()
                            inventoryLoaded = true
                            statusText = "Found ${installedPackages.size} third-party apps. Select one below; approval remains a separate owner action."
                        } catch (error: Exception) {
                            inventoryLoaded = false
                            statusText = "Tablet app inventory failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = connected && !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("List installed tablet apps") }
        }
        if (inventoryLoaded && installedPackages.isEmpty()) {
            Text("No third-party apps were returned by the tablet package manager.")
        }
        if (installedPackages.isNotEmpty()) {
            Text("Select a package to review and approve (showing at most 20 matching results):")
            if (matchingInstalledPackages.isEmpty()) {
                Text("No package names match the current filter.")
            }
            visibleInstalledPackages.forEach { packageName ->
                TextButton(
                    onClick = {
                        packageToApprove = packageName
                        currentPackage = packageName
                    },
                    enabled = !busy
                ) { Text(packageName) }
            }
            if (matchingInstalledPackages.size > 20) {
                Text("Showing 20 of ${matchingInstalledPackages.size} matches. Narrow the package filter below.")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            currentPackage = manager.inspectCurrentPackage()
                            statusText = "Inspected foreground app: $currentPackage"
                        } catch (error: Exception) {
                            statusText = "App inspection failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = connected && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("Inspect current app") }
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            manager.approvePackage(currentPackage, ownerApproved = scopeOwnerApproved)
                            approvedPackages = manager.approvedPackages().sorted()
                            statusText = "Owner-approved app scope added: $currentPackage"
                        } catch (error: Exception) {
                            statusText = "App approval failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = connected && scopeOwnerApproved && currentPackage.isNotBlank() &&
                    currentPackage !in approvedPackages && !busy,
                modifier = Modifier.weight(1f)
            ) { Text("Approve inspected app") }
        }
        OutlinedTextField(
            value = packageToApprove,
            onValueChange = { packageToApprove = it.trim().take(255) },
            label = { Text("Filter or enter an app package name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    busy = true
                    try {
                        manager.approvePackage(packageToApprove.trim(), ownerApproved = scopeOwnerApproved)
                        approvedPackages = manager.approvedPackages().sorted()
                        statusText = "Owner-approved app scope added: ${packageToApprove.trim()}"
                        packageToApprove = ""
                    } catch (error: Exception) {
                        statusText = "App approval failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = connected && scopeOwnerApproved && packageToApprove.isNotBlank() &&
                packageToApprove.trim() !in approvedPackages && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Approve package name") }
        if (currentPackage.isNotBlank()) Text("Inspected package: $currentPackage")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = scopeOwnerApproved,
                onCheckedChange = { scopeOwnerApproved = it },
                enabled = !busy
            )
            Text("I approve Friday's connected AI and local voice clients controlling this app and sharing its non-sensitive UI with Friday.")
        }
        approvedPackages.forEach { packageName ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(packageName, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                manager.revokePackage(packageName, ownerApproved = scopeOwnerApproved)
                                approvedPackages = manager.approvedPackages().sorted()
                                if (currentPackage == packageName) currentPackage = ""
                                statusText = "App scope revoked: $packageName"
                            } catch (error: Exception) {
                                statusText = "App-scope revocation failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = scopeOwnerApproved && !busy
                ) { Text("Revoke") }
            }
        }
        if (showRevokeConfirmation) {
            AlertDialog(
                onDismissRequest = { showRevokeConfirmation = false },
                title = { Text("Revoke tablet certificate pin?") },
                text = { Text("Friday will disconnect first and reject future connections until you pair the tablet again. This does not change the tablet's Wireless Debugging settings.") },
                confirmButton = {
                    Button(onClick = {
                        showRevokeConfirmation = false
                        scope.launch {
                            busy = true
                            try {
                                manager.revokeCertificatePin(ownerApproved = true)
                                refreshStatus()
                                statusText = "Certificate pin revoked. Pair again before any new connection."
                            } catch (error: Exception) {
                                statusText = "Pin revocation failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text("Revoke pin") }
                },
                dismissButton = {
                    TextButton(onClick = { showRevokeConfirmation = false }) { Text("Cancel") }
                }
            )
        }
    }
}
