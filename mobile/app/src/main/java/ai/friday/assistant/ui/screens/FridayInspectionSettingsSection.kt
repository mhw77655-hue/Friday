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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.model.storage.OfflineModelLibrary
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.diagnostics.FridayInspectionRelayRuntime
import ai.friday.assistant.diagnostics.LiveCapabilityInventory
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun FridayInspectionSettingsSection(context: Context) {
    val appContext = context.applicationContext
    var serverUrl by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var enrolled by remember { mutableStateOf(FridayInspectionRelayRuntime.isEnrolled(appContext)) }
    var enabled by remember { mutableStateOf(FridayInspectionRelayRuntime.isEnabled(appContext)) }
    var taskIntakeEnabled by remember { mutableStateOf(FridayInspectionRelayRuntime.isTaskIntakeEnabled(appContext)) }
    var status by remember { mutableStateOf(FridayInspectionRelayRuntime.status(appContext)) }
    var liveInventory by remember { mutableStateOf(LiveCapabilityInventory.capture(sourceRevision = BuildConfig.SOURCE_REVISION)) }
    val modelImport by OfflineModelLibrary.shared(appContext).state.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refresh() {
        enrolled = FridayInspectionRelayRuntime.isEnrolled(appContext)
        enabled = FridayInspectionRelayRuntime.isEnabled(appContext)
        taskIntakeEnabled = FridayInspectionRelayRuntime.isTaskIntakeEnabled(appContext)
        status = FridayInspectionRelayRuntime.status(appContext)
        if (enabled) FridayInspectionRelayRuntime.start(appContext)
    }

    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(enabled) {
        while (enabled) {
            val startFailure = ai.friday.assistant.runtime.FridayRuntimeController
                .lastStartFailure(appContext)
            status = if (startFailure.isNotBlank()) {
                "Background inspection service unavailable: $startFailure"
            } else {
                FridayInspectionRelayRuntime.status(appContext)
            }
            if (!FridayInspectionRelayRuntime.isEnabled(appContext)) {
                enabled = false
                taskIntakeEnabled = false
            }
            delay(1_000L)
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LIVE TRUTH INVENTORY", style = FridayType.Technical, color = FridayColors.CoreIdle)
        Text(
            "Engine: ${liveInventory.engineState} · Registry: ${if (liveInventory.registryPresent) "present" else "not observed"} · ${liveInventory.records.size} records",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "This is runtime object and registry evidence, not proof that user workflows succeed. Unknown provenance stays unknown; untested capabilities are never marked verified.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "MODEL IMPORT · " + modelImport.phase.name + " · " +
                (modelImport.importedBytes.coerceAtLeast(0L) / (1024L * 1024L)) + " MB" +
                (if (modelImport.expectedBytes > 0L) " / " + (modelImport.expectedBytes / (1024L * 1024L)) + " MB" else "") +
                (if (modelImport.error != null) " · error recorded" else ""),
            style = FridayType.Technical,
            color = if (modelImport.isActive) FridayColors.CoreIdle else if (modelImport.error != null) FridayColors.CoreWarning else FridayColors.TextSecondary
        )
        Button(
            onClick = { liveInventory = LiveCapabilityInventory.capture(sourceRevision = BuildConfig.SOURCE_REVISION) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Refresh live capability inventory") }
        liveInventory.records.take(30).forEach { record ->
            Text(
                "${record.id} · ${record.implementation.name} · ${record.wiring.name} · ${record.runtime.name} · ${record.provenance.name} · ${record.verification.name}",
                style = FridayType.Technical,
                color = FridayColors.TextPrimary
            )
        }
        if (liveInventory.records.size > 30) {
            Text("${liveInventory.records.size - 30} additional records are available in the structured inspection snapshot.", style = FridayType.Label)
        }
        Text(
            "External inspection is OFF by default. Pairing alone does not start a connection. When you explicitly enable it, Friday starts a microphone-free, user-visible foreground connection service and shows an ongoing notification, so the encrypted outbound session and its renewable 15-minute lease can remain active while you use other apps. Turning this switch off closes the session and releases the foreground service when no other owner-enabled connection needs it. Android force-stop, OEM restrictions, revocation or a failed foreground-service start can still interrupt it; an expired lease requires a fresh owner action.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "Never shared by this channel: conversations, prompts, transcripts, audio, screen contents, notifications, contacts, location, personal files, private memories, credentials, or other apps' contents. Friday's local memory, identity, reasoning and self-diagnostics continue independently when external inspection is OFF. Turning it off closes the session immediately; Revoke additionally deletes this phone's pairing key.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Private inspection server HTTPS URL") },
            placeholder = { Text("https://your-friday-service.up.railway.app") },
            singleLine = true
        )
        OutlinedTextField(
            value = pairingCode,
            onValueChange = { pairingCode = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("One-time pairing code") },
            singleLine = true
        )
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val result = runCatching {
                        FridayInspectionRelayRuntime.enroll(appContext, serverUrl, pairingCode)
                    }
                    status = result.fold(
                        onSuccess = {
                            pairingCode = ""
                            "Phone paired. External inspection remains OFF until you explicitly enable it."
                        },
                        onFailure = { it.message ?: "Could not pair this phone." }
                    )
                    refresh()
                    busy = false
                }
            },
            enabled = !busy && serverUrl.isNotBlank() && pairingCode.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Pairing…" else "Pair this phone") }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow external inspection session", style = FridayType.Body)
                Text("Default OFF · explicit opt-in · renews only while Friday is active", style = FridayType.Label)
            }
            Switch(
                checked = enabled,
                enabled = enrolled && !busy,
                onCheckedChange = { next ->
                    if (next) {
                        FridayInspectionRelayRuntime.enable(appContext)
                        val hosted = ai.friday.assistant.runtime.FridayRuntimeController
                            .startForExternalConnection(appContext)
                        status = if (hosted) {
                            "External inspection enabled; foreground service is keeping the live session available."
                        } else {
                            "Inspection is enabled only while Friday is foregrounded. Background service start failed: " +
                                ai.friday.assistant.runtime.FridayRuntimeController.lastStartFailure(appContext)
                        }
                        refresh()
                    } else {
                        busy = true
                        scope.launch {
                            FridayInspectionRelayRuntime.disable(appContext)
                            ai.friday.assistant.runtime.FridayRuntimeController
                                .stopIfNoPersistentOwner(appContext)
                            refresh()
                            busy = false
                        }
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
                Text("Allow ChatGPT task proposals", style = FridayType.Body)
                Text(
                    "Default OFF · proposals only · every task enters WAITING_APPROVAL · never executes automatically",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = taskIntakeEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayInspectionRelayRuntime.setTaskIntakeEnabled(appContext, next)
                    taskIntakeEnabled = FridayInspectionRelayRuntime.isTaskIntakeEnabled(appContext)
                    status = if (taskIntakeEnabled) {
                        "ChatGPT task proposals enabled; owner review remains required"
                    } else {
                        "ChatGPT task proposals paused"
                    }
                }
            )
        }
        Text(
            "This separate permission lets ChatGPT send bounded public engineering proposals into Friday's local Task Inbox. It does not share conversations or private memory. Friday validates each proposal, binds it to this app build, stores it durably, and waits for your review. It cannot execute an action or approve itself.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text("Connection status: $status", style = FridayType.Technical, color = FridayColors.CoreIdle)
        Button(
            onClick = {
                busy = true
                scope.launch {
                    runCatching { FridayInspectionRelayRuntime.revoke(appContext) }
                    ai.friday.assistant.runtime.FridayRuntimeController
                        .stopIfNoPersistentOwner(appContext)
                    refresh()
                    busy = false
                }
            },
            enabled = enrolled && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Revoke phone inspection access") }
    }
}
