package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ai.friday.assistant.remoteadb.RemoteAndroidDeviceClient
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RemoteAndroidDeviceSettingsSection(context: Context) {
    val client = remember(context) { RemoteAndroidDeviceClient(context) }
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Connect Friday to a separate Android device using Wireless Debugging TLS.") }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }

    DisposableEffect(client) {
        onDispose { client.close() }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("REMOTE ANDROID DEVICE", style = FridayType.Label)
        Text("The tablet does not need Friday installed. Both devices must be on the same trusted Wi-Fi network and Wireless Debugging must remain enabled.")
        OutlinedTextField(value = host, onValueChange = { host = it },
            label = { Text("Tablet local IP address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pairingPort, onValueChange = { pairingPort = it.filter(Char::isDigit).take(5) },
            label = { Text("Temporary pairing port") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pairingCode, onValueChange = { pairingCode = it.filter(Char::isDigit).take(6) },
            label = { Text("Six-digit pairing code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            busy = true
            status = "Pairing securely with the tablet…"
            scope.launch {
                val result = runCatching {
                    val fingerprint = client.pair(host, pairingPort.toInt(), pairingCode)
                    "Pairing succeeded. ADB host identity fingerprint: " + fingerprint
                }
                status = result.fold({ it }, { "Pairing failed: " + (it.message ?: it.javaClass.simpleName) })
                pairingCode = ""
                busy = false
            }
        }, enabled = !busy && pairingPort.toIntOrNull() != null && pairingCode.length == 6,
            modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Pairing…" else "Pair tablet") }

        OutlinedTextField(value = connectPort, onValueChange = { connectPort = it.filter(Char::isDigit).take(5) },
            label = { Text("Wireless Debugging connect port") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            busy = true
            status = "Establishing TLS ADB connection and verifying tablet identity…"
            scope.launch {
                val result = runCatching { client.connect(host, connectPort.toInt()) }
                status = result.fold(
                    {
                        connected = true
                        "Connected; tablet reports: " + it.model + " · Android " + it.androidRelease +
                            " (API " + it.sdk + ") · " + it.width + "×" + it.height + " · " + it.densityDpi + " dpi."
                    },
                    {
                        connected = false
                        "Connection failed: " + (it.message ?: it.javaClass.simpleName)
                    }
                )
                busy = false
            }
        }, enabled = !busy && connectPort.toIntOrNull() != null,
            modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Connecting…" else "Connect and inspect tablet") }

        OutlinedTextField(value = packageName, onValueChange = { packageName = it.take(255) },
            label = { Text("App package to open (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            busy = true
            scope.launch {
                val result = runCatching { client.launchApp(packageName) }
                status = result.fold(
                    { if (it) "Requested app is foreground on the tablet." else "Launch sent; foreground ownership was not verified." },
                    { "App launch failed: " + (it.message ?: it.javaClass.simpleName) }
                )
                busy = false
            }
        }, enabled = connected && !busy && packageName.isNotBlank(),
            modifier = Modifier.fillMaxWidth()) { Text("Open app on tablet") }

        Button(onClick = {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) { client.disconnect() }
                connected = false
                status = "Disconnected. Pairing authorization remains until revoked in Android Wireless Debugging."
                busy = false
            }
        }, enabled = connected && !busy, modifier = Modifier.fillMaxWidth()) { Text("Disconnect tablet") }

        Text(status, style = FridayType.Technical)
        Text(
            "Security limit: the current ADB library does not pin the tablet's server certificate. Use only a trusted private Wi-Fi network; do not use public Wi-Fi or send passwords/sensitive data. Certificate pinning is required before unattended use.",
            style = FridayType.Technical
        )
        Text(
            "On the tablet open Developer options → Wireless debugging → Pair device with pairing code. Enter its IP, temporary pairing port and six-digit code here. Then return to the Wireless debugging main screen and enter its separate connect port. Friday stores its ADB private key encrypted with Android Keystore. No arbitrary shell command is exposed to Claude.",
            style = FridayType.Technical
        )
    }
}
