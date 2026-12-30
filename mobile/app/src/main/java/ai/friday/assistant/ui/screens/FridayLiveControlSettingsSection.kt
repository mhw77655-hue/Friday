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
import ai.friday.assistant.livecontrol.FridayLiveControlRuntime
import ai.friday.assistant.runtime.FridayRuntimeController
import ai.friday.assistant.diagnostics.LiveCapabilityInventory
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun FridayLiveControlSettingsSection(context: Context) {
    val appContext = context.applicationContext
    var serverUrl by remember { mutableStateOf(FridayLiveControlRuntime.serverUrl(appContext)) }
    var pairingCode by remember { mutableStateOf("") }
    var enrolled by remember { mutableStateOf(FridayLiveControlRuntime.isEnrolled(appContext)) }
    var enabled by remember { mutableStateOf(FridayLiveControlRuntime.isEnabled(appContext)) }
    var engineeringEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isEngineeringControlEnabled(appContext)) }
    var remoteTabletEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isRemoteTabletControlEnabled(appContext)) }
    var voiceRemoteTabletEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isVoiceRemoteTabletControlEnabled(appContext)) }
    var sharedVaultReadEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isSharedVaultReadEnabled(appContext)) }
    var sharedVaultWriteEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isSharedVaultWriteEnabled(appContext)) }
    var antigravityVaultReadEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isAntigravityVaultReadEnabled(appContext)) }
    var antigravityVaultWriteEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isAntigravityVaultWriteEnabled(appContext)) }
    var geminiVaultReadEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isGeminiVaultReadEnabled(appContext)) }
    var geminiVaultWriteEnabled by remember { mutableStateOf(FridayLiveControlRuntime.isGeminiVaultWriteEnabled(appContext)) }
    var status by remember { mutableStateOf(FridayLiveControlRuntime.status(appContext)) }
    var message by remember { mutableStateOf("") }
    var liveInventory by remember { mutableStateOf(LiveCapabilityInventory.capture(sourceRevision = BuildConfig.SOURCE_REVISION)) }
    val modelImport by OfflineModelLibrary.shared(appContext).state.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refresh() {
        serverUrl = FridayLiveControlRuntime.serverUrl(appContext)
        enrolled = FridayLiveControlRuntime.isEnrolled(appContext)
        enabled = FridayLiveControlRuntime.isEnabled(appContext)
        engineeringEnabled = FridayLiveControlRuntime.isEngineeringControlEnabled(appContext)
        remoteTabletEnabled = FridayLiveControlRuntime.isRemoteTabletControlEnabled(appContext)
        voiceRemoteTabletEnabled = FridayLiveControlRuntime.isVoiceRemoteTabletControlEnabled(appContext)
        sharedVaultReadEnabled = FridayLiveControlRuntime.isSharedVaultReadEnabled(appContext)
        sharedVaultWriteEnabled = FridayLiveControlRuntime.isSharedVaultWriteEnabled(appContext)
        antigravityVaultReadEnabled = FridayLiveControlRuntime.isAntigravityVaultReadEnabled(appContext)
        antigravityVaultWriteEnabled = FridayLiveControlRuntime.isAntigravityVaultWriteEnabled(appContext)
        geminiVaultReadEnabled = FridayLiveControlRuntime.isGeminiVaultReadEnabled(appContext)
        geminiVaultWriteEnabled = FridayLiveControlRuntime.isGeminiVaultWriteEnabled(appContext)
        status = FridayLiveControlRuntime.status(appContext)
        if (enabled) FridayLiveControlRuntime.start(appContext)
    }

    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(enabled) {
        while (enabled) {
            status = FridayLiveControlRuntime.status(appContext)
            if (!FridayLiveControlRuntime.isEnabled(appContext)) refresh()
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
        Text("LIVE CONTROL", style = FridayType.Technical, color = FridayColors.CoreIdle)
        Text(
            "Friday runs the approved operations on this phone. This HTTPS relay only carries authenticated requests from remote ChatGPT, Claude and Antigravity clients to Friday; it does not execute the device actions itself. Friday keeps one outbound, device-authenticated connection so the phone remains reachable behind normal home Wi-Fi and mobile-network firewalls. It is OFF until you turn it on, and pairing alone never connects. While it is on, Friday shows a visible foreground notification so the connection survives when you switch apps. Turning it off closes the connection immediately.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "The saved relay URL may still contain the legacy Railway hostname. Its current availability is not verified. This URL is remote MCP ingress, not Friday's on-device runtime; replacing it requires another publicly reachable HTTPS endpoint. The GitHub task relay is asynchronous and public-only, not a substitute for private live MCP or tablet control.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        Text(
            "The base Live Control connection never sends conversation content, prompts, transcripts, audio, the phone's own screen, notifications, contacts, location, personal files, private memories or credentials. Tab A7 screen data is separate: it is shared only after pairing, a separate ChatGPT/Claude/voice grant and owner approval for each app; sensitive fields remain blocked. No shell or arbitrary file access is exposed. Android force-stop, battery restrictions, revocation or a blocked foreground-service start can interrupt the connection.",
            style = FridayType.Label,
            color = FridayColors.TextPrimary
        )
        if (!enrolled) {
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Friday Live Control relay HTTPS URL") },
                placeholder = { Text("https://your-friday-relay.example") },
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
                            FridayLiveControlRuntime.enroll(appContext, serverUrl, pairingCode)
                        }
                        message = result.fold(
                            onSuccess = {
                                pairingCode = ""
                                "Phone paired. Live Control remains OFF until you enable it."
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
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable Live Control", style = FridayType.Body)
                Text("Default OFF · owner-controlled · outbound-only · existing paired device identity", style = FridayType.Label)
            }
            Switch(
                checked = enabled,
                enabled = enrolled && !busy,
                onCheckedChange = { next ->
                    busy = true
                    scope.launch {
                        val allowed = FridayLiveControlRuntime.setEnabled(appContext, next)
                        if (allowed) {
                            val hosted = FridayRuntimeController.startForExternalConnection(appContext)
                            message = if (hosted) {
                                "Live Control enabled; the foreground service keeps it available."
                            } else {
                                FridayLiveControlRuntime.recordForegroundServiceBlocked(appContext)
                                "Live Control runs only while Friday is open. Background service start failed: " +
                                    FridayRuntimeController.lastStartFailure(appContext)
                            }
                        } else {
                            FridayRuntimeController.stopIfNoPersistentOwner(appContext)
                            message = "Live Control is off."
                        }
                        refresh()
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
                    "Separate standing owner grant for typed operations on Friday's own runtime and memory. No arbitrary shell, personal files, credentials, or unrelated Android apps.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = engineeringEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setEngineeringControlEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow ChatGPT to read the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Separate ChatGPT grant through Friday. Uses the vault folder selected in Claude Companion settings, but does not reuse Claude's consent. Reads bounded Markdown notes and excludes hidden paths; note contents are not secret-scanned, so keep credentials out of the shared vault.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = sharedVaultReadEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setSharedVaultReadEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow ChatGPT to write to the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Separate write consent. Requires vault read access and the standing engineering-control grant. Friday creates or updates Markdown notes only; it cannot delete notes or access arbitrary files.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = sharedVaultWriteEnabled,
                enabled = enrolled && enabled && engineeringEnabled && sharedVaultReadEnabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setSharedVaultWriteEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow Antigravity to read the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Independent Antigravity read grant through Friday. It does not inherit ChatGPT or Claude permissions. Reads bounded Markdown notes from the owner-selected vault folder.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = antigravityVaultReadEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setAntigravityVaultReadEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow Antigravity to write proposals to the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Separate write grant. Requires Antigravity read access and the standing engineering-control grant. Friday allows Markdown create/update only; no delete or arbitrary file access.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = antigravityVaultWriteEnabled,
                enabled = enrolled && enabled && engineeringEnabled && antigravityVaultReadEnabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setAntigravityVaultWriteEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Text(
            "Antigravity remote MCP endpoint: " + (if (serverUrl.isNotBlank()) serverUrl.trimEnd('/') + "/antigravity/mcp" else "Pair Live Control to reveal the endpoint.") + " Supabase OAuth is separate from ChatGPT and Claude tokens.",
            style = FridayType.Label
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow Gemini CLI to read the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Independent Gemini read grant through Friday. Gemini CLI supports remote Streamable HTTP MCP with OAuth discovery; the Google AI Studio browser UI is not this MCP client.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = geminiVaultReadEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setGeminiVaultReadEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow Gemini CLI to write proposals to the shared Obsidian vault", style = FridayType.Body)
                Text(
                    "Separate write grant. Requires Gemini read access and the standing engineering-control grant. Friday permits Markdown create/update only; no delete or arbitrary file access.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = geminiVaultWriteEnabled,
                enabled = enrolled && enabled && engineeringEnabled && geminiVaultReadEnabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setGeminiVaultWriteEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Text(
            "Gemini CLI remote MCP endpoint: " + (if (serverUrl.isNotBlank()) serverUrl.trimEnd('/') + "/gemini/mcp" else "Pair Live Control to reveal the endpoint.") + " Uses a separate Gemini OAuth grant.",
            style = FridayType.Label
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow ChatGPT to control Galaxy Tab A7", style = FridayType.Body)
                Text(
                    "Separate owner grant for ChatGPT's remote tablet status and typed actions. Claude has its own separate tablet grant in Claude Companion settings. Pairing, ADB host-key authentication and per-app approvals are still required. Turning Live Control off revokes this grant.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = remoteTabletEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setRemoteTabletControlEnabled(appContext, next)
                    refresh()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow Friday voice to control Galaxy Tab A7", style = FridayType.Body)
                Text(
                    "Lets spoken commands such as tablet status, open package, tap, type, scroll, swipe and back reach the paired tablet. Text entry and consequential taps still require spoken confirmation.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = voiceRemoteTabletEnabled,
                enabled = enrolled && enabled && !busy,
                onCheckedChange = { next ->
                    FridayLiveControlRuntime.setVoiceRemoteTabletControlEnabled(appContext, next)
                    refresh()
                }
            )
        }
        if (message.isNotBlank()) Text(message, style = FridayType.Label, color = FridayColors.TextPrimary)
        Text("Connection status: $status", style = FridayType.Technical, color = FridayColors.CoreIdle)
        if (!enrolled) {
            Text(
                "This phone has no active Friday Live Control relay pairing. Pair it with a one-time code from the Friday Live Control relay.",
                style = FridayType.Label,
                color = FridayColors.TextPrimary
            )
        }
        Button(
            onClick = {
                busy = true
                scope.launch {
                    runCatching { FridayLiveControlRuntime.revoke(appContext) }
                    FridayRuntimeController.stopIfNoPersistentOwner(appContext)
                    refresh()
                    busy = false
                }
            },
            enabled = enrolled && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Revoke Live Control pairing") }
    }
}
