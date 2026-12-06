package ai.friday.assistant.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import ai.friday.assistant.diagnostics.FridayInspectionRelayRuntime
import ai.friday.assistant.tunnel.FridayTunnelCredentialStore
import ai.friday.assistant.tunnel.FridayTunnelRuntime
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Owner controls for the single replacement Live Control connection.
 * No OpenAI Platform tunnel credentials or second transport are required.
 */
@Composable
internal fun FridayDirectTunnelSettingsSection(context: Context) {
    val app = context.applicationContext
    val store = remember(app) { FridayTunnelCredentialStore(app) }
    val scope = rememberCoroutineScope()
    var enrolled by remember(app) { mutableStateOf(FridayInspectionRelayRuntime.isEnrolled(app)) }
    var enabled by remember(app) { mutableStateOf(store.isEnabled()) }
    var engineeringControlEnabled by remember(app) { mutableStateOf(store.isEngineeringControlEnabled()) }
    var status by remember(app) { mutableStateOf(FridayInspectionRelayRuntime.status(app)) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        enrolled = FridayInspectionRelayRuntime.isEnrolled(app)
    }

    LaunchedEffect(enabled, enrolled) {
        if (enabled && enrolled) FridayTunnelRuntime.start(app)
        while (enabled && enrolled) {
            status = FridayInspectionRelayRuntime.status(app)
            delay(1_000L)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "LIVE CONTROL",
            style = FridayType.Technical,
            color = FridayColors.CoreIdle
        )
        Text(
            "Friday uses one outbound, device-authenticated connection to the Live Control service. The retired direct OpenAI tunnel and its duplicate task/command queues are no longer started. ChatGPT can inspect Friday and invoke the typed operations declared by the installed build. Sensitive operations still require the separate owner-granted engineering-control switch. This does not expose arbitrary shell commands, unrestricted files, credentials, or unrelated Android apps.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable Live Control", style = FridayType.Body)
                Text(
                    "Owner-controlled · outbound-only · existing enrolled device identity",
                    style = FridayType.Label,
                    color = FridayColors.TextPrimary
                )
            }
            Switch(
                enabled = !busy && enrolled,
                checked = enabled,
                onCheckedChange = { next ->
                    busy = true
                    scope.launch {
                        val allowed = store.setEnabled(next)
                        enabled = allowed
                        engineeringControlEnabled = store.isEngineeringControlEnabled()
                        if (allowed) {
                            status = "Connecting to Live Control"
                            FridayTunnelRuntime.start(app)
                            val hosted = ai.friday.assistant.runtime.FridayRuntimeController
                                .startForExternalConnection(app)
                            if (!hosted) {
                                status = ai.friday.assistant.runtime.FridayRuntimeController
                                    .lastStartFailure(app).ifBlank { "Background connection service unavailable" }
                            }
                        } else {
                            FridayTunnelRuntime.stop()
                            ai.friday.assistant.runtime.FridayRuntimeController
                                .stopIfNoPersistentOwner(app)
                            status = "Live Control disabled"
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
                    "Standing owner grant for typed operations on Friday's own runtime and memory. No arbitrary shell, personal files, credentials, or unrelated Android apps.",
                    style = FridayType.Label,
                    color = FridayColors.TextPrimary
                )
            }
            Switch(
                enabled = !busy && enabled && enrolled,
                checked = engineeringControlEnabled,
                onCheckedChange = { next ->
                    busy = true
                    scope.launch {
                        engineeringControlEnabled = store.setEngineeringControlEnabled(next)
                        busy = false
                    }
                }
            )
        }
        Text(
            "Connection: $status",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        if (!enrolled) {
            Text(
                "This phone has no active Live Control enrollment. Pairing must be completed before the channel can connect.",
                style = FridayType.Label,
                color = FridayColors.TextPrimary
            )
        }
    }
}
