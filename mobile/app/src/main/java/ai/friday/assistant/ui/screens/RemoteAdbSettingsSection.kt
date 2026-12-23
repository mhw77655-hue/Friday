package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import ai.friday.assistant.remoteadb.RemoteAdbRuntime
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun RemoteAdbSettingsSection(context: Context) {
    val appContext = context.applicationContext
    val manager = remember(appContext) { RemoteAdbRuntime.get(appContext) }
    val preferences = remember(appContext) {
        appContext.getSharedPreferences("friday_remote_adb_connection", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf(preferences.getString("host", "").orEmpty()) }
    var pairingPort by remember { mutableStateOf(preferences.getInt("pairing_port", 0).takeIf { it > 0 }?.toString().orEmpty()) }
    var connectPort by remember { mutableStateOf(preferences.getInt("connect_port", 0).takeIf { it > 0 }?.toString().orEmpty()) }
    var pairingCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(manager.status()) }
    var confirmForgetPin by remember { mutableStateOf(false) }

    LaunchedEffect(manager) {
        while (true) {
            connected = manager.status()
            delay(1_000)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("GALAXY TAB A7 · REMOTE HANDS", style = FridayType.Technical, color = FridayColors.CoreIdle)
        Text(
            "Friday connects from this phone to the tablet using Android Wireless debugging. Friday is not installed on the tablet. Both devices must be on the same local Wi-Fi network. Enable Developer options and Wireless debugging on the tablet, then use its Pair device with pairing code screen. The pairing code is used once and is never saved.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "The first pairing pins the tablet's TLS certificate only after Android's PAKE pairing succeeds. Reconnects reject a different certificate. This control is local-LAN only and exposes typed UI actions, not a shell.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        OutlinedTextField(
            value = host,
            onValueChange = { host = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Tablet IP address or local hostname") },
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = pairingPort,
                onValueChange = { pairingPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.weight(1f),
                label = { Text("Pairing port") },
                singleLine = true
            )
            OutlinedTextField(
                value = connectPort,
                onValueChange = { connectPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.weight(1f),
                label = { Text("ADB connect port") },
                singleLine = true
            )
        }
        OutlinedTextField(
            value = pairingCode,
            onValueChange = { pairingCode = it.filter(Char::isDigit).take(6) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("6-digit pairing code") },
            singleLine = true
        )
        Button(
            onClick = {
                busy = true
                message = "Pairing and verifying the tablet certificate…"
                scope.launch {
                    val result = runCatching {
                        manager.pairAndConnect(
                            host = host.trim(),
                            pairingPort = pairingPort.toInt(),
                            connectPort = connectPort.toInt(),
                            pairingCode = pairingCode,
                            ownerApproved = true
                        )
                    }
                    pairingCode = ""
                    result.onSuccess {
                        preferences.edit()
                            .putString("host", host.trim())
                            .putInt("pairing_port", pairingPort.toInt())
                            .putInt("connect_port", connectPort.toInt())
                            .apply()
                        message = "Connected. Screen: ${it.screenWidth} × ${it.screenHeight}. The tablet certificate is pinned."
                    }.onFailure {
                        message = it.message ?: "Tablet pairing failed."
                    }
                    connected = manager.status()
                    busy = false
                }
            },
            enabled = !busy && host.isNotBlank() &&
                pairingPort.toIntOrNull()?.let { it in 1024..65535 } == true &&
                connectPort.toIntOrNull()?.let { it in 1024..65535 } == true &&
                pairingPort.toIntOrNull() != connectPort.toIntOrNull() &&
                pairingCode.length == 6,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Pairing…" else "Pair and connect tablet") }

        Text(
            if (connected.connected) {
                "Connection: connected · ${connected.screenWidth} × ${connected.screenHeight}"
            } else {
                "Connection: disconnected"
            },
            style = FridayType.Technical,
            color = if (connected.connected) FridayColors.CoreIdle else FridayColors.TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = {
                    busy = true
                    scope.launch {
                        runCatching { manager.disconnect() }
                        connected = manager.status()
                        message = "Tablet disconnected."
                        busy = false
                    }
                },
                enabled = connected.connected && !busy
            ) { Text("Disconnect") }
            TextButton(
                onClick = { confirmForgetPin = true },
                enabled = !busy
            ) { Text("Forget pinned certificate") }
        }
        if (message.isNotBlank()) {
            Text(message, style = FridayType.Label, color = FridayColors.TextPrimary)
        }
    }

    if (confirmForgetPin) {
        AlertDialog(
            onDismissRequest = { confirmForgetPin = false },
            title = { Text("Forget tablet certificate?") },
            text = {
                Text("This removes the saved certificate pin. Friday will refuse to reconnect until you pair the tablet again and approve a new certificate.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmForgetPin = false
                    busy = true
                    scope.launch {
                        runCatching {
                            manager.disconnect()
                            manager.revokeCertificatePin(ownerApproved = true)
                        }.onSuccess { message = "Pinned certificate forgotten. Pair again before reconnecting." }
                            .onFailure { message = it.message ?: "Could not forget the certificate." }
                        connected = manager.status()
                        busy = false
                    }
                }) { Text("Forget certificate") }
            },
            dismissButton = {
                TextButton(onClick = { confirmForgetPin = false }) { Text("Cancel") }
            }
        )
    }
}
