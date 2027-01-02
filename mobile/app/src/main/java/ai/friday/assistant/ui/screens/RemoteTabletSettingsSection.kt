package ai.friday.assistant.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ai.friday.assistant.remoteadb.AdbQrPairingPayload
import ai.friday.assistant.remoteadb.RemoteAdbEndpointStore
import ai.friday.assistant.remoteadb.RemoteAdbRuntime
import ai.friday.assistant.remoteadb.RemoteTabletOmniRouteClient
import ai.friday.assistant.remoteadb.RemoteTabletOmniRouteCredentialStore
import ai.friday.assistant.remoteadb.RemoteTabletOmniRouteForward
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Local owner-only pairing and reconnect controls for the approved Galaxy Tab A7. */
@Composable
internal fun RemoteTabletSettingsSection(context: Context) {
    val appContext = context.applicationContext
    val manager = remember(appContext) { RemoteAdbRuntime.get(appContext) }
    val endpointStore = remember(appContext) { RemoteAdbEndpointStore(appContext) }
    val savedEndpoint = remember(endpointStore) { endpointStore.read() }
    val tabletOmniRouteCredentials = remember(appContext) { RemoteTabletOmniRouteCredentialStore(appContext) }
    val tabletOmniRouteClient = remember { RemoteTabletOmniRouteClient() }
    val scope = rememberCoroutineScope()
    var host by remember(endpointStore) { mutableStateOf(savedEndpoint?.host.orEmpty()) }
    var pairingPort by remember { mutableStateOf("") }
    var connectPort by remember(endpointStore) { mutableStateOf(savedEndpoint?.connectPort?.toString().orEmpty()) }
    var pairingCode by remember { mutableStateOf("") }
    var qrPayload by remember { mutableStateOf<AdbQrPairingPayload?>(null) }
    var ownerApproved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var hostIdentityPaired by remember { mutableStateOf(false) }
    var displaySize by remember { mutableStateOf("") }
    var approvedPackages by remember { mutableStateOf(manager.approvedPackages().sorted()) }
    var installedPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var inventoryLoaded by remember { mutableStateOf(false) }
    var currentPackage by remember { mutableStateOf("") }
    var packageToApprove by remember { mutableStateOf("") }
    var scopeOwnerApproved by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Not connected. Pair once to enroll Friday's persistent ADB host key on the tablet.") }
    var tabletOmniRoutePort by remember { mutableStateOf("20128") }
    var tabletOmniRouteApiKey by remember { mutableStateOf("") }
    var tabletOmniRouteKeyStored by remember { mutableStateOf(false) }
    var tabletOmniRouteOwnerApproved by remember { mutableStateOf(false) }
    var tabletOmniRouteBusy by remember { mutableStateOf(false) }
    var tabletOmniRouteStatus by remember { mutableStateOf("Tablet OmniRoute is not connected.") }
    var tabletOmniRouteModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var tabletOmniRouteForward by remember { mutableStateOf<RemoteTabletOmniRouteForward?>(null) }
    var showRevokeConfirmation by remember { mutableStateOf(false) }

    fun closeTabletOmniRouteForward(reason: String) {
        runCatching { tabletOmniRouteForward?.close() }
        tabletOmniRouteForward = null
        tabletOmniRouteModels = emptyList()
        tabletOmniRouteStatus = reason
    }

    suspend fun refreshStatus() {
        val status = withContext(Dispatchers.IO) { manager.status() }
        connected = status.connected
        hostIdentityPaired = status.hostIdentityPaired
        approvedPackages = manager.approvedPackages().sorted()
        if (!status.connected) {
            installedPackages = emptyList()
            inventoryLoaded = false
            closeTabletOmniRouteForward("Tablet OmniRoute forward closed because the ADB session disconnected.")
        }
        displaySize = if (status.screenWidth != null && status.screenHeight != null) {
            "${status.screenWidth} × ${status.screenHeight}"
        } else {
            ""
        }
    }

    LaunchedEffect(manager) {
        tabletOmniRouteKeyStored = tabletOmniRouteCredentials.isConfigured()
        refreshStatus()
        if (hostIdentityPaired && !connected) {
            statusText = "Tablet paired · disconnected. Friday will authenticate using its enrolled ADB host key."
        } else if (connected && hostIdentityPaired) {
            statusText = "Tablet connected. The tablet accepted Friday's enrolled ADB host key."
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
        Text("Control your Galaxy Tab A7 from Friday through Android Wireless Debugging. Pairing and ADB host-key enrollment happen only here, after your physical approval.")
        Text("Security model: owner-approved PAKE enrolls Friday's persistent Keystore-backed ADB client key on the tablet. During the ADB TLS handshake, adbd authenticates Friday's client certificate. AOSP ADB hosts accept the server certificate without verifying it, so Friday cannot cryptographically authenticate the tablet by server certificate. Friday restricts the socket to the PAKE-discovered private address and current wireless-debugging port. Pair only on a trusted LAN.")
        Text("QR pairing: Friday displays a temporary QR code. On the Galaxy Tab A7 open Developer options → Wireless debugging → Pair device with QR code and scan it. Keep both devices on the same Wi-Fi. Manual six-digit pairing remains available below.")
        Button(onClick = { ownerApproved = false; qrPayload = AdbQrPairingPayload.create() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Pair with QR code") }
        qrPayload?.let { payload ->
            LaunchedEffect(payload) {
                delay((payload.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L))
                if (qrPayload == payload) {
                    qrPayload = null
                    ownerApproved = false
                    statusText = "QR pairing code expired. Generate a new QR code to try again."
                }
            }
            AlertDialog(
                onDismissRequest = { qrPayload = null; ownerApproved = false },
                title = { Text("Scan with Galaxy Tab A7") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("On the tablet choose Wireless debugging → Pair device with QR code. Keep both devices on the same Wi-Fi. This QR secret expires after two minutes.")
                        Image(bitmap = qrBitmap(payload.wifiQrText).asImageBitmap(), contentDescription = "Temporary ADB pairing QR code", modifier = Modifier.fillMaxWidth())
                        Checkbox(checked = ownerApproved, onCheckedChange = { ownerApproved = it })
                        Text("I am physically present and approve pairing this tablet.")
                    }
                },
                confirmButton = {
                    Button(enabled = ownerApproved && !busy, onClick = {
                        scope.launch {
                            busy = true
                            statusText = "Discovering the tablet QR pairing service…"
                            try {
                                check(payload.expiresAtEpochMs - System.currentTimeMillis() > 60_000L) {
                                    "QR code is too close to expiry. Generate a fresh code and scan it again."
                                }
                                val endpoint = discoverAdbQrPairingService(appContext, payload.serviceName)
                                val connectEndpoint = discoverAdbQrConnectService(appContext, endpoint.first)
                                closeTabletOmniRouteForward("Tablet OmniRoute forward closed before QR pairing.")
                                manager.pairAndConnectQr(endpoint.first, endpoint.second, connectEndpoint.second, payload.secret, true)
                                connectPort = connectEndpoint.second.toString()
                                host = endpoint.first
                                endpointStore.save(endpoint.first, connectEndpoint.second)
                                qrPayload = null
                                refreshStatus()
                                statusText = "QR pairing succeeded; Friday's ADB host key was accepted by adbd during the TLS handshake."
                            } catch (error: Exception) {
                                statusText = "QR pairing failed: ${error.message?.take(140) ?: error.javaClass.simpleName}"
                            } finally {
                                busy = false
                                ownerApproved = false
                            }
                        }
                    }) { Text(if (busy) "Waiting…" else "Discover and pair") }
                },
                dismissButton = { TextButton(onClick = { qrPayload = null; ownerApproved = false }) { Text("Cancel") } }
            )
        }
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
                        statusText = "Pairing through PAKE, then authenticating Friday's persistent ADB host key…"
                        try {
                            closeTabletOmniRouteForward("Tablet OmniRoute forward closed before manual pairing.")
                            manager.pairAndConnect(
                                host = host.trim(),
                                pairingPort = pairPort!!,
                                connectPort = port!!,
                                pairingCode = pairingCode,
                                ownerApproved = true
                            )
                            endpointStore.save(host.trim(), port!!)
                            refreshStatus()
                            statusText = "Paired and connected. Friday enrolled its persistent host key; adbd authenticated it during TLS."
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
                        statusText = "Checking Friday's saved ADB host identity and ADB transport…"
                        try {
                            closeTabletOmniRouteForward("Tablet OmniRoute forward closed before reconnecting ADB.")
                            manager.connectPaired(host.trim(), port!!, ownerApproved = true)
                            endpointStore.save(host.trim(), port!!)
                            refreshStatus()
                            statusText = "Reconnected. The tablet accepted Friday's enrolled host key."
                        } catch (error: Exception) {
                            refreshStatus()
                            statusText = "Reconnect failed: ${error.message?.take(140) ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = canConnect && hostIdentityPaired && !connected,
                modifier = Modifier.weight(1f)
            ) { Text("Reconnect") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            closeTabletOmniRouteForward("Tablet OmniRoute forward disconnected with the ADB session.")
                            manager.disconnect()
                            refreshStatus()
                            statusText = "Disconnected. Friday's enrolled ADB host identity is retained."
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
                enabled = hostIdentityPaired && !busy
            ) { Text("Forget saved ADB pairing") }
        }
        Text(statusText)
        if (connected && displaySize.isNotBlank()) Text("Connected display: $displaySize")

        Text("Tablet's separate OmniRoute instance")
        Text("This connects to the OmniRoute server running on the tablet itself. It does not use the phone's embedded OmniRoute URL, API key, provider configuration or data.")
        OutlinedTextField(
            value = tabletOmniRoutePort,
            onValueChange = { value ->
                if (value.length <= 5 && value.all(Char::isDigit)) tabletOmniRoutePort = value
            },
            label = { Text("Tablet OmniRoute service port (default candidate 20128)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = !tabletOmniRouteBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = tabletOmniRouteApiKey,
            onValueChange = { tabletOmniRouteApiKey = it.take(512) },
            label = { Text("Tablet-only OmniRoute API key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            enabled = !tabletOmniRouteBusy,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = tabletOmniRouteOwnerApproved,
                onCheckedChange = { tabletOmniRouteOwnerApproved = it },
                enabled = connected && hostIdentityPaired && !tabletOmniRouteBusy
            )
            Text("I am physically present and approve forwarding to the tablet's own OmniRoute service.")
        }
        val tabletOmniRoutePortValue = tabletOmniRoutePort.toIntOrNull()
        val tabletOmniRouteKeyValid = tabletOmniRouteApiKey.trim().length in 20..512 &&
            !tabletOmniRouteApiKey.contains('\n') && !tabletOmniRouteApiKey.contains('\r')
        val tabletOmniRouteHasKey = tabletOmniRouteKeyValid || (tabletOmniRouteApiKey.isBlank() && tabletOmniRouteKeyStored)
        Button(
            onClick = {
                scope.launch {
                    tabletOmniRouteBusy = true
                    var newForward: RemoteTabletOmniRouteForward? = null
                    try {
                        tabletOmniRouteForward?.close()
                        tabletOmniRouteForward = null
                        val targetPort = requireNotNull(tabletOmniRoutePortValue)
                        val apiKey = if (tabletOmniRouteApiKey.isBlank()) {
                            tabletOmniRouteCredentials.readApiKey()
                                ?: error("Enter the tablet's own OmniRoute API key.")
                        } else {
                            tabletOmniRouteApiKey.trim()
                        }
                        newForward = manager.openTabletOmniRouteForward(
                            ownerApproved = true,
                            targetPort = targetPort
                        )
                        val models = tabletOmniRouteClient.listModels(
                            requireNotNull(newForward),
                            apiKey
                        )
                        if (tabletOmniRouteApiKey.isNotBlank()) {
                            tabletOmniRouteCredentials.save(apiKey)
                        }
                        tabletOmniRouteKeyStored = true
                        tabletOmniRouteForward = newForward
                        tabletOmniRouteModels = models
                        tabletOmniRouteStatus = if (models.isEmpty()) {
                            "Tablet API key accepted, but the tablet server returned no available models. Configure a provider on the tablet."
                        } else {
                            "Tablet OmniRoute API key accepted. ${models.size} model(s) available; no generation request was sent."
                        }
                        tabletOmniRouteApiKey = ""
                    } catch (error: Exception) {
                        newForward?.close()
                        tabletOmniRouteForward = null
                        tabletOmniRouteModels = emptyList()
                        tabletOmniRouteStatus = "Tablet OmniRoute connection failed: ${error.message?.take(140) ?: error.javaClass.simpleName}"
                    } finally {
                        tabletOmniRouteBusy = false
                        tabletOmniRouteOwnerApproved = false
                    }
                }
            },
            enabled = connected && hostIdentityPaired && tabletOmniRouteOwnerApproved &&
                !tabletOmniRouteBusy && tabletOmniRoutePortValue != null &&
                tabletOmniRoutePortValue in 1024..65535 && tabletOmniRouteHasKey,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (tabletOmniRouteBusy) "Connecting…" else "Connect & verify tablet API key") }
        if (tabletOmniRouteForward != null) {
            Text("Temporary phone-local endpoint: ${tabletOmniRouteForward?.baseUrl}")
            TextButton(onClick = {
                tabletOmniRouteForward?.close()
                tabletOmniRouteForward = null
                tabletOmniRouteModels = emptyList()
                tabletOmniRouteStatus = "Tablet OmniRoute disconnected. Its encrypted tablet key is retained."
            }, enabled = !tabletOmniRouteBusy) { Text("Disconnect tablet OmniRoute") }
        }
        if (tabletOmniRouteModels.isNotEmpty()) {
            Text("Tablet models: ${tabletOmniRouteModels.joinToString().take(600)}")
        }
        Text(tabletOmniRouteStatus)
        TextButton(
            onClick = {
                tabletOmniRouteCredentials.clear()
                tabletOmniRouteApiKey = ""
                tabletOmniRouteKeyStored = false
                tabletOmniRouteStatus = "Tablet OmniRoute API key forgotten."
            },
            enabled = !tabletOmniRouteBusy
        ) { Text("Forget tablet OmniRoute API key") }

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
                title = { Text("Forget tablet pairing?") },
                text = { Text("Friday will disconnect, erase any legacy transport pin, and forget its saved host identity. A fresh owner-approved PAKE pairing is required. This does not change the tablet's Wireless Debugging settings.") },
                confirmButton = {
                    Button(onClick = {
                        showRevokeConfirmation = false
                        scope.launch {
                            busy = true
                            try {
                                closeTabletOmniRouteForward("Tablet OmniRoute forward closed before revoking ADB pairing.")
                                manager.forgetPairedHostIdentity(ownerApproved = true)
                                refreshStatus()
                                statusText = "Saved ADB host identity forgotten. Pair again before reconnecting."
                            } catch (error: Exception) {
                                statusText = "Pairing reset failed: ${error.message?.take(120) ?: error.javaClass.simpleName}"
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text("Forget pairing") }
                },
                dismissButton = {
                    TextButton(onClick = { showRevokeConfirmation = false }) { Text("Cancel") }
                }
            )
        }
    }
}

private fun qrBitmap(contents: String): Bitmap {
    val matrix = QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, 640, 640)
    return Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888).also { bitmap ->
        for (y in 0 until 640) for (x in 0 until 640) bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
}

private suspend fun discoverAdbQrPairingService(context: Context, expectedInstance: String): Pair<String, Int> =
    discoverAdbService(context, "_adb-tls-pairing._tcp.", expectedInstance, null)

private suspend fun discoverAdbQrConnectService(context: Context, expectedHost: String): Pair<String, Int> =
    discoverAdbService(context, "_adb-tls-connect._tcp.", null, expectedHost)

private suspend fun discoverAdbService(
    context: Context,
    serviceType: String,
    expectedInstance: String?,
    expectedHost: String?
): Pair<String, Int> = withTimeout(60_000L) {
    val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    val multicastLock = wifi.createMulticastLock("FridayAdbQrServiceDiscovery").apply {
        setReferenceCounted(false)
    }
    suspendCancellableCoroutine { continuation ->
        lateinit var listener: NsdManager.DiscoveryListener
        var resolving = false
        fun releaseMulticastLock() {
            if (multicastLock.isHeld) runCatching { multicastLock.release() }
        }
        val resolver = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                resolving = false
            }
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                resolving = false
                val address = serviceInfo.host?.hostAddress
                val port = serviceInfo.port
                val hostMatches = expectedHost == null || address == expectedHost
                if (!address.isNullOrBlank() && port in 1024..65535 && hostMatches && continuation.isActive) {
                    runCatching { nsd.stopServiceDiscovery(listener) }
                    releaseMulticastLock()
                    continuation.resume(address to port)
                }
            }
        }
        listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (resolving || serviceInfo.serviceType.trimEnd('.') != serviceType.trimEnd('.')) return
                if (expectedInstance != null && serviceInfo.serviceName != expectedInstance) return
                resolving = true
                nsd.resolveService(serviceInfo, resolver)
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
                releaseMulticastLock()
                if (continuation.isActive) continuation.resumeWithException(IllegalStateException("adb_mdns_discovery_start_failed_$errorCode"))
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        try {
            // Android 12 and Android 13 devices without T extension 7 require
            // an app-held multicast lock for foreground mDNS reception.
            multicastLock.acquire()
            nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (failure: Exception) {
            releaseMulticastLock()
            if (continuation.isActive) continuation.resumeWithException(failure)
        }
        continuation.invokeOnCancellation {
            runCatching { nsd.stopServiceDiscovery(listener) }
            releaseMulticastLock()
        }
    }
}

