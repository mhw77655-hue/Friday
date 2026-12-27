package ai.friday.assistant.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ai.friday.assistant.ui.EngineAccess
import ai.friday.assistant.council.CouncilEvent
import ai.friday.assistant.council.CouncilEventKind
import ai.friday.assistant.council.CouncilProvider
import ai.friday.assistant.council.ConsumerCouncilRelay
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CouncilRelayScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val relay = remember(context) { ConsumerCouncilRelay(context.filesDir) }
    var provider by remember { mutableStateOf(CouncilProvider.CHATGPT) }
    var task by remember { mutableStateOf("") }
    var response by remember { mutableStateOf("") }
    var includeLatestResponse by remember { mutableStateOf(false) }
    var events by remember { mutableStateOf<List<CouncilEvent>>(emptyList()) }
    var activeHandoffId by remember { mutableStateOf("") }
    var activeHandoffProvider by remember { mutableStateOf<CouncilProvider?>(null) }
    var latestResponse by remember { mutableStateOf("") }
    var latestResponseProvider by remember { mutableStateOf<CouncilProvider?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun applyTimeline(snapshot: List<CouncilEvent>) {
        events = snapshot
        val closed = snapshot.filter {
            it.kind == CouncilEventKind.EXTERNAL_RESPONSE || it.kind == CouncilEventKind.HANDOFF_ABANDONED
        }.map { it.handoffId }.toSet()
        val pending = snapshot.lastOrNull {
            it.kind == CouncilEventKind.HANDOFF_PREPARED && it.handoffId !in closed
        }
        activeHandoffId = pending?.handoffId.orEmpty()
        activeHandoffProvider = pending?.provider
        val returned = snapshot.lastOrNull { it.kind == CouncilEventKind.EXTERNAL_RESPONSE }
        latestResponse = returned?.content.orEmpty()
        latestResponseProvider = returned?.provider
    }

    LaunchedEffect(relay) {
        val snapshot = withContext(Dispatchers.IO) { relay.timeline() }
        applyTimeline(snapshot)
    }

    val selectedPriorResponse = if (includeLatestResponse) latestResponse else ""
    val selectedPriorProvider = if (includeLatestResponse) latestResponseProvider else null
    val preview = remember(provider, task, selectedPriorResponse, selectedPriorProvider) {
        runCatching {
            if (task.isBlank()) "" else ConsumerCouncilRelay.buildCouncilPrompt(
                provider, task, selectedPriorResponse, selectedPriorProvider
            )
        }.getOrDefault("")
    }

    fun prepareAndOpenProvider() {
        if (busy || task.isBlank()) return
        busy = true
        status = "Preparing a local, owner-approved handoff…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    relay.prepareHandoff(
                        provider = provider,
                        task = task,
                        priorResponse = selectedPriorResponse.takeIf { it.isNotBlank() },
                        priorProvider = selectedPriorProvider
                    )
                }
            }
            result.fold(
                onSuccess = { handoff ->
                    applyTimeline(withContext(Dispatchers.IO) { relay.timeline() })
                    runCatching {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Friday council prompt", handoff.prompt))
                    }.onFailure {
                        status = "Handoff saved, but the prompt could not be copied: ${it.message ?: "clipboard unavailable"}"
                    }
                    if (status.startsWith("Handoff saved")) {
                        // Keep the copy failure visible; opening the provider remains a separate explicit action.
                    } else {
                        status = "Prompt copied. Opening ${handoff.provider.displayName}; you must review and press Send there."
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(handoff.provider.destinationUrl))
                            )
                        }.onFailure {
                            status = "Prompt copied. Open ${handoff.provider.displayName} manually: ${it.message ?: "provider launch unavailable"}"
                        }
                    }
                },
                onFailure = { failure ->
                    status = failure.message ?: "Could not prepare the council handoff."
                }
            )
            busy = false
        }
    }

    fun saveResponse() {
        val handoffId = activeHandoffId
        val targetProvider = activeHandoffProvider
        if (busy || handoffId.isBlank() || targetProvider == null || response.isBlank()) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { relay.recordResponse(handoffId, targetProvider, response) }
            }
            result.fold(
                onSuccess = {
                    applyTimeline(withContext(Dispatchers.IO) { relay.timeline() })
                    response = ""
                    status = "Response saved locally as a manually returned ${targetProvider.displayName} turn."
                },
                onFailure = { failure ->
                    status = failure.message ?: "Could not save the provider response."
                }
            )
            busy = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AI Council", style = FridayType.Display, color = FridayColors.TextPrimary)
        Text(
            "A shared local timeline for ChatGPT, Claude and Gemini consumer chats. Friday prepares a prompt; you send it in the provider app and manually return the answer.",
            style = FridayType.Body,
            color = FridayColors.TextSecondary
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PROVIDER", style = FridayType.Label, color = FridayColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CouncilProvider.entries.forEach { option ->
                        TextButton(onClick = { provider = option }) {
                            Text(
                                if (provider == option) "• ${option.displayName}" else option.displayName,
                                color = if (provider == option) FridayColors.CoreIdle else FridayColors.TextSecondary
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = task,
                    onValueChange = { task = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Question or task for this provider") },
                    minLines = 3,
                    maxLines = 6
                )
                if (latestResponse.isNotBlank() && latestResponseProvider != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(
                            checked = includeLatestResponse,
                            onCheckedChange = { includeLatestResponse = it }
                        )
                        Text(
                            "Include latest returned ${latestResponseProvider!!.displayName} answer in this prompt",
                            style = FridayType.Technical,
                            color = FridayColors.TextSecondary,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
                Text(
                    "Only this task is copied unless you explicitly select the prior answer above. Friday attaches no other local context; review every included item for secrets or sensitive information before opening the provider.",
                    style = FridayType.Technical,
                    color = FridayColors.TextSecondary
                )
                if (preview.isNotBlank()) {
                    Text("EXACT PROMPT PREVIEW", style = FridayType.Label, color = FridayColors.TextSecondary)
                    Text(preview, style = FridayType.Technical, color = FridayColors.TextPrimary)
                }
                Button(
                    onClick = ::prepareAndOpenProvider,
                    enabled = !busy && task.isNotBlank() && activeHandoffId.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Preparing…" else "Copy prompt and open ${provider.displayName}")
                }
                if (activeHandoffId.isNotBlank()) {
                    Text(
                        "Finish or abandon the pending handoff before starting another provider round.",
                        style = FridayType.Technical,
                        color = FridayColors.CoreIdle
                    )
                }
                Text(
                    "No auto-send and no access to the provider's private session. Review the copied prompt and press Send yourself.",
                    style = FridayType.Technical,
                    color = FridayColors.TextSecondary
                )
            }
        }

        if (activeHandoffId.isNotBlank() && activeHandoffProvider != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RETURN A PROVIDER ANSWER", style = FridayType.Label, color = FridayColors.TextSecondary)
                    Text("Waiting for ${activeHandoffProvider!!.displayName}", style = FridayType.Body)
                    OutlinedTextField(
                        value = response,
                        onValueChange = { response = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Paste the answer here") },
                        minLines = 4,
                        maxLines = 12
                    )
                    Button(
                        onClick = ::saveResponse,
                        enabled = !busy && response.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save answer to Friday's council timeline") }
                    TextButton(
                        onClick = {
                            val id = activeHandoffId
                            val target = activeHandoffProvider
                            if (id.isNotBlank() && target != null && !busy) {
                                busy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { relay.abandonHandoff(id, target) }
                                    }
                                    result.fold(
                                        onSuccess = {
                                            applyTimeline(withContext(Dispatchers.IO) { relay.timeline() })
                                            status = "Pending handoff abandoned locally; no provider action was sent."
                                        },
                                        onFailure = { status = it.message ?: "Could not close the handoff." }
                                    )
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy
                    ) { Text("Abandon pending handoff") }
                }
            }
        }

        if (latestResponse.isNotBlank() && latestResponseProvider != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LATEST RETURNED ANSWER · ${latestResponseProvider!!.displayName}", style = FridayType.Label)
                    Text(latestResponse.take(2_000), style = FridayType.Technical, color = FridayColors.TextPrimary)
                    Button(
                        onClick = {
                            val coordinator = EngineAccess.bodyCoordinator().getOrNull()
                            if (coordinator == null) {
                                status = "Friday is not ready yet. The answer remains saved in the local council timeline."
                            } else {
                                coordinator.submitText(
                                    "Manually returned ${latestResponseProvider!!.displayName} council response:\n\n$latestResponse"
                                )
                                status = "The returned answer was submitted to Friday's conversation pipeline."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Send returned answer to Friday") }
                }
            }
        }

        if (status.isNotBlank()) {
            Text(status, style = FridayType.Technical, color = FridayColors.CoreIdle)
        }

        Text("LOCAL COUNCIL TIMELINE", style = FridayType.Label, color = FridayColors.TextSecondary)
        if (events.isEmpty()) {
            Text("No provider handoffs yet.", style = FridayType.Body, color = FridayColors.TextSecondary)
        } else {
            events.asReversed().take(12).forEach { event ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${event.provider.displayName} · " + when (event.kind) {
                                CouncilEventKind.HANDOFF_PREPARED -> "HANDOFF PREPARED"
                                CouncilEventKind.EXTERNAL_RESPONSE -> "ANSWER RETURNED"
                                CouncilEventKind.HANDOFF_ABANDONED -> "HANDOFF ABANDONED"
                            },
                            style = FridayType.Label,
                            color = FridayColors.TextSecondary
                        )
                        Text(event.content.take(420), style = FridayType.Technical, color = FridayColors.TextPrimary)
                        Text(event.provenance.replace('_', ' '), style = FridayType.Technical, color = FridayColors.TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
