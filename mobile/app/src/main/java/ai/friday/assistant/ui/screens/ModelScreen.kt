package ai.friday.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import ai.friday.assistant.model.storage.OfflineModelCatalog
import ai.friday.assistant.model.storage.OfflineModelLibrary as OfflineModelVault
import ai.friday.assistant.model.storage.UniversalGgufImporter
import ai.friday.assistant.model.storage.ResidentModelBootstrapWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.ModelProvider
import ai.friday.assistant.model.ModelTier
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.ProviderHealth
import ai.friday.assistant.model.config.ProviderConfig
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.launch
import java.io.File

private data class ModelTierAvailability(
    val resident: Boolean,
    val residentModelId: String?,
    val voice: Boolean,
    val voiceModelId: String?,
    val vision: Boolean,
    val visionModelId: String?,
    val reasoning: Boolean,
    val reasoningModelId: String?
) {
    val anyNeuralTierLoaded: Boolean
        get() = resident || voice || vision || reasoning
}

private fun readModelTierAvailability(manager: ModelManager) = ModelTierAvailability(
    resident = manager.isTierAvailable(ModelTier.RESIDENT),
    residentModelId = manager.loadedModelId(ModelTier.RESIDENT),
    voice = manager.isTierAvailable(ModelTier.VOICE),
    voiceModelId = manager.loadedModelId(ModelTier.VOICE),
    vision = manager.isTierAvailable(ModelTier.VISION),
    visionModelId = manager.loadedModelId(ModelTier.VISION),
    reasoning = manager.isTierAvailable(ModelTier.ON_DEMAND_REASONING),
    reasoningModelId = manager.loadedModelId(ModelTier.ON_DEMAND_REASONING)
)

/**
 * ModelScreen - UI for managing model providers.
 *
 * Every action flows through ModelManager — the screen never talks to an
 * adapter or runtime directly. Provider profiles come from ModelManager's
 * registered adapters; per-provider health comes from ModelManager's health
 * sweep; activating a provider calls ModelManager.setActiveProvider, which is
 * the same path the Environment Manager uses on environment switch.
 */
@Composable
fun ModelScreen(
    modelManager: ModelManager,
    onNavigate: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val activeProvider by modelManager.activeProvider.collectAsStateWithLifecycle()
    val availableProviders by modelManager.availableProviders.collectAsStateWithLifecycle()
    val providerHealth by modelManager.providerHealth.collectAsStateWithLifecycle()
    val providerHealths by modelManager.providerHealths.collectAsStateWithLifecycle()
    val isLoading by modelManager.isLoading.collectAsStateWithLifecycle()
    val lastNeuralModelId by modelManager.lastNeuralModelId.collectAsStateWithLifecycle()
    var tierAvailability by remember(modelManager) {
        mutableStateOf(readModelTierAvailability(modelManager))
    }
    val refreshTierAvailability = {
        tierAvailability = readModelTierAvailability(modelManager)
    }
    LaunchedEffect(activeProvider, isLoading, lastNeuralModelId) { refreshTierAvailability() }

    var selectedProvider by remember { mutableStateOf<ModelProvider?>(null) }
    var showConfigDialog by remember { mutableStateOf(false) }

    // The model catalogue is a substantial, variable-height section. Keep it
    // and the provider list in one LazyColumn so neither can consume the
    // viewport and leave the controls below it unreachable on a phone.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("model-manager-list")
            .background(FridayColors.SurfaceBase),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MODEL MANAGER",
                    style = FridayType.Label,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    modelManager.refreshHealth()
                    refreshTierAvailability()
                }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh health", tint = FridayColors.TextSecondary)
                }
            }
        }

        item { ModelRuntimeTruthCard(activeProvider, tierAvailability, lastNeuralModelId) }

        item {
            OfflineModelLibrary(
                modelManager = modelManager,
                onRuntimeChanged = refreshTierAvailability
            )
        }

        item {
            ActiveProviderCard(
                provider = activeProvider,
                health = providerHealth,
                isLoading = isLoading,
                onUnload = { scope.launch { modelManager.release(OrganRole.REASONING) } },
                onConfigure = {
                    selectedProvider = activeProvider
                    showConfigDialog = true
                }
            )
        }

        item {
            Text(
                text = "Available Providers",
                style = FridayType.Label,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        items(availableProviders, key = { it.providerType.name }) { provider ->
            ProviderCard(
                provider = provider,
                health = providerHealths[provider.providerType],
                isActive = activeProvider.providerType == provider.providerType,
                onActivate = { scope.launch { modelManager.setActiveProvider(provider.providerType) } },
                onConfigure = {
                    selectedProvider = provider
                    showConfigDialog = true
                }
            )
        }
    }

    if (showConfigDialog && selectedProvider != null) {
        ProviderConfigDialog(
            provider = selectedProvider!!,
            onSave = { modelId, endpoint, authToken ->
                scope.launch {
                    modelManager.configureProvider(
                        selectedProvider!!.providerType,
                        ProviderConfig(
                            modelId = modelId.ifBlank { null },
                            parameters = if (endpoint.isNotBlank()) mapOf("endpoint" to endpoint) else emptyMap(),
                            authToken = authToken.ifBlank { null }
                        )
                    )
                }
                showConfigDialog = false
                selectedProvider = null
            },
            onDismiss = {
                showConfigDialog = false
                selectedProvider = null
            }
        )
    }
}

@Composable
private fun ModelRuntimeTruthCard(
    activeProvider: ModelProvider,
    tiers: ModelTierAvailability,
    lastNeuralModelId: String?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = FridayColors.SurfacePanel),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("OFFLINE INFERENCE TRUTH", style = FridayType.Label)
            Text(
                if (tiers.resident) "Resident: LOADED · ${tiers.residentModelId ?: "identity unavailable"}"
                else "Resident: not loaded",
                style = FridayType.Technical
            )
            Text(
                if (tiers.reasoning) "Reasoning: LOADED · ${tiers.reasoningModelId ?: "identity unavailable"}"
                else "Reasoning: not loaded",
                style = FridayType.Technical
            )
            Text(
                if (tiers.voice) "Voice: LOADED · ${tiers.voiceModelId ?: "identity unavailable"}"
                else "Voice: not loaded",
                style = FridayType.Technical
            )
            Text(
                if (tiers.vision) "Vision: LOADED · ${tiers.visionModelId ?: "identity unavailable"}"
                else "Vision: not loaded",
                style = FridayType.Technical
            )
            Text(
                "Last neural model that generated a response: ${lastNeuralModelId ?: "none recorded"}",
                style = FridayType.Technical
            )
            Text("Legacy provider profile: ${activeProvider.providerType.name}", style = FridayType.Technical)
            Text(
                when {
                    !tiers.anyNeuralTierLoaded && activeProvider.providerType == ModelProviderType.HEURISTIC ->
                        "Heuristic fallback is active. No neural model is loaded."
                    !tiers.anyNeuralTierLoaded ->
                        "No neural model tier is loaded. Provider selection alone does not prove neural inference."
                    else ->
                        "Loaded neural model identities are shown above. The last neural identity is recorded only after a successful model-backed response; provider selection alone does not prove inference."
                },
                style = FridayType.Technical.copy(
                    fontSize = 11.sp,
                    color = if (tiers.anyNeuralTierLoaded) FridayColors.CoreSuccess else FridayColors.CoreWarning
                )
            )
        }
    }
}

/** Card showing the currently active provider */
@Composable
private fun ActiveProviderCard(
    provider: ModelProvider,
    health: ProviderHealth?,
    isLoading: Boolean,
    onUnload: () -> Unit,
    onConfigure: () -> Unit
) {
    val healthColor = when (health?.isHealthy) {
        true -> FridayColors.CoreSuccess
        false -> FridayColors.CoreWarning
        null -> FridayColors.CoreUnknown
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = FridayColors.SurfacePanel),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderDot(provider.providerType)
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        text = "Active: ${provider.providerType.name}",
                        style = FridayType.Body.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Model: ${provider.config?.modelId ?: health?.currentModel ?: "none configured"}",
                        style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HealthBadge(
                    label = "Health",
                    isHealthy = health?.isHealthy ?: false,
                    details = health?.error ?: health?.currentModel ?: "Unknown"
                )
                if (health?.latencyMs != null && health.latencyMs >= 0) {
                    HealthBadge(label = "Latency", isHealthy = true, details = "${health.latencyMs}ms")
                }

                Spacer(modifier = Modifier.weight(1f))

                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = healthColor)
                } else {
                    Button(onClick = onUnload) { Text("Start cooldown") }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = onConfigure) { Text("Configure") }
                }
            }
        }
    }
}

/** Individual provider card */
@Composable
private fun ProviderCard(
    provider: ModelProvider,
    health: ProviderHealth?,
    isActive: Boolean,
    onActivate: () -> Unit,
    onConfigure: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) FridayColors.CoreIdle.copy(alpha = 0.12f) else FridayColors.SurfacePanel
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderDot(provider.providerType)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(
                            text = provider.providerType.name,
                            style = FridayType.Body.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = provider.config?.modelId ?: health?.currentModel ?: "No model loaded",
                            style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
                        )
                    }
                }
                if (isActive) {
                    HealthIndicator(isHealthy = health?.isHealthy ?: false, size = 16.dp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                capabilitiesFor(provider.providerType).forEach { CapabilityChip(it) }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isActive) {
                    Button(onClick = onActivate, modifier = Modifier.weight(1f)) { Text("Activate") }
                }
                Button(onClick = onConfigure, modifier = Modifier.weight(1f)) { Text("Configure") }
            }
        }
    }
}

/** Colored status dot for a provider type */
@Composable
private fun ProviderDot(providerType: ModelProviderType) {
    val color = when (providerType) {
        ModelProviderType.LLAMA_CPP -> FridayColors.CoreThinking
        ModelProviderType.OLLAMA -> FridayColors.CoreAttention
        ModelProviderType.REMOTE_FRIDAY -> FridayColors.CoreIdle
        ModelProviderType.CLOUD -> FridayColors.CoreSuccess
        ModelProviderType.HEURISTIC -> FridayColors.CoreUnknown
        ModelProviderType.NONE -> FridayColors.CoreOffline
    }
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(color, CircleShape)
    )
}

/** Health indicator dot */
@Composable
private fun HealthIndicator(isHealthy: Boolean, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(modifier = Modifier.size(size)) {
        drawCircle(
            color = if (isHealthy) FridayColors.CoreSuccess else FridayColors.CoreWarning,
            radius = size.value / 2
        )
    }
}

/** Health badge with label and details */
@Composable
private fun HealthBadge(label: String, isHealthy: Boolean, details: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HealthIndicator(isHealthy, 8.dp)
        Column {
            Text(text = label, style = FridayType.Technical.copy(fontSize = 9.sp, color = FridayColors.TextSecondary))
            Text(text = details, style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextPrimary, fontWeight = FontWeight.Medium))
        }
    }
}

/** Capability chip */
@Composable
private fun CapabilityChip(text: String) {
    Box(
        modifier = Modifier
            .background(FridayColors.CoreIdle.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.CoreIdle))
    }
}

/** Static capability labels per provider type (avoids a network call per row). */
private fun capabilitiesFor(type: ModelProviderType): List<String> = when (type) {
    ModelProviderType.LLAMA_CPP -> listOf("Streaming", "Tools", "Local")
    ModelProviderType.OLLAMA -> listOf("Streaming", "Local")
    ModelProviderType.REMOTE_FRIDAY -> listOf("Streaming", "Tools", "Remote")
    ModelProviderType.CLOUD -> listOf("Remote", "Managed")
    ModelProviderType.HEURISTIC -> listOf("Offline", "Deterministic")
    ModelProviderType.NONE -> emptyList()
}

/** Dialog for configuring a provider */
@Composable
private fun ProviderConfigDialog(
    provider: ModelProvider,
    onSave: (modelId: String, endpoint: String, authToken: String) -> Unit,
    onDismiss: () -> Unit
) {
    var modelId by remember { mutableStateOf(provider.config?.modelId ?: "") }
    var endpoint by remember { mutableStateOf(provider.config?.parameters?.get("endpoint") ?: "") }
    var authToken by remember { mutableStateOf(provider.config?.authToken ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${provider.providerType.name}") },
        text = {
            Column(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                TextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                TextField(
                    value = authToken,
                    onValueChange = { authToken = it },
                    label = { Text("Auth Token (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(modelId, endpoint, authToken) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Factory function for nav graph injection */
fun getModelManager(): ModelManager? {
    return ai.friday.assistant.ui.EngineAccess.modelManager().value
}


/**
 * Friday imports pinned human-model weights from a user-selected local file.
 * It never downloads model weights or routes this workflow through the network.
 */
@Composable
private fun OfflineModelLibrary(
    modelManager: ModelManager,
    onRuntimeChanged: () -> Unit
) {
    val context = LocalContext.current
    val library = remember(context) { OfflineModelVault.shared(context) }
    val importState by library.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var importError by remember { mutableStateOf<String?>(null) }
    var bootstrapNotice by remember { mutableStateOf<String?>(null) }
    var vaultReconciling by remember { mutableStateOf(true) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var pendingDownloadAsset by remember {
        mutableStateOf<ai.friday.assistant.model.storage.OfflineModelAsset?>(null)
    }
    var showDownloadConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(library) {
        try {
            library.reconcileInstalledModels()
        } catch (error: Exception) {
            importError = "Friday could not reconcile its private model library: ${error.message ?: error.javaClass.simpleName}"
        } finally {
            vaultReconciling = false
        }
    }
    var pendingAsset by remember { mutableStateOf<ai.friday.assistant.model.storage.OfflineModelAsset?>(null) }
    var loadingModelId by remember { mutableStateOf<String?>(null) }
    var modelLoadMessages by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val universalImporter = remember(context) { UniversalGgufImporter(context) }
    var importedModels by remember { mutableStateOf(universalImporter.installed()) }
    var universalImportJob by remember { mutableStateOf<Job?>(null) }
    var importedLoadMessages by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val universalImportState by universalImporter.state.collectAsStateWithLifecycle()
    val universalImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (uri != null) {
            universalImportJob = scope.launch {
                try {
                    universalImporter.importFromUri(uri)
                    importedModels = universalImporter.installed()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (duplicate: ai.friday.assistant.model.storage.DuplicateModelAlreadyInstalledException) {
                    // The importer's DUPLICATE state carries a user-facing notice;
                    // this is a successful no-copy outcome, not an import failure.
                    importError = null
                } catch (failure: Exception) {
                    importError = failure.message ?: "Universal GGUF import failed."
                } finally {
                    universalImportJob = null
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        val asset = pendingAsset
        pendingAsset = null
        if (uri != null && asset != null) {
            importError = null
            bootstrapNotice = null
            importJob = scope.launch {
                try {
                    library.importFromUri(uri, asset)
                    if (asset.resident) {
                        runCatching { ResidentModelBootstrapWorker.enqueue(context) }
                            .onSuccess { bootstrapNotice = "Import and SHA-256 verification finished. Friday's resident-model load has been queued separately." }
                            .onFailure { bootstrapNotice = "The model was imported and verified, but automatic loading could not be queued: ${it.message ?: it.javaClass.simpleName}" }
                    } else {
                        bootstrapNotice = "Import and SHA-256 verification finished. This reasoning model is stored locally; the resident-model bootstrap does not load the reasoning tier."
                    }
                    onRuntimeChanged()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    importError = error.message ?: "Local model import failed."
                } finally {
                    importJob = null
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = FridayColors.SurfacePanel),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("LOCAL MODEL LIBRARY", style = FridayType.Label)
            Text(
                "Import a local GGUF, or explicitly approve a one-time Wi-Fi-only download of Friday's pinned resident model. Friday verifies exact size, SHA-256, GGUF structure and AArch64 worker compatibility before atomic installation. Normal inference remains offline; there are no automatic or first-use downloads.",
                style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
            )
            Button(
                enabled = importJob == null && universalImportJob == null && !universalImportState.phase.let { it in setOf("OPENING_SOURCE", "COPYING", "INSPECTING", "VERIFYING", "REGISTERING") },
                onClick = {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    }
                    universalImportLauncher.launch(intent)
                }
            ) { Text("Import any GGUF model") }
            if (universalImportState.phase !in setOf("IDLE", "COMPLETE", "DUPLICATE", "FAILED", "CANCELLED")) {
                Text(
                    "Universal import: ${universalImportState.phase} · ${universalImportState.copiedBytes / (1024L * 1024L)} MB",
                    style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { universalImportJob?.cancel() }) { Text("Cancel universal import") }
            }
            universalImportState.error?.let {
                Text(it, color = FridayColors.CoreWarning, style = FridayType.Technical)
            }
            importedModels.forEach { model ->
                val runtimeRejection = ai.friday.assistant.model.storage.Aarch64GgufRuntimeCapabilities
                    .rejectionReason(
                        architecture = model.architecture,
                        tensorTypes = model.quantizationTypes.toSet(),
                        q4kEmbeddingUnsupported = model.q4kEmbeddingUnsupported,
                        chatTemplateFnv1a64 = model.chatTemplateFnv1a64,
                        chatTemplateFormat = model.chatTemplateFormat
                    )
                Text(
                    "${model.displayName} · ${model.architecture} · ${model.bytes / (1024L * 1024L)} MB",
                    style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.CoreSuccess)
                )
                Text(
                    "${model.tensorCount} tensors · SHA-256 ${model.sha256.take(12)}…",
                    style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                )
                Text(
                    "Choose resident for everyday replies or reasoning for heavier on-demand work. The resident tier uses a smaller context and lower memory budget.",
                    style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                )
                Text(
                    when {
                        model.chatTemplateFnv1a64 != null ->
                            "Chat template FNV-1a 0x${model.chatTemplateFnv1a64} · ${model.chatTemplateBytes ?: 0L} bytes"
                        model.chatTemplateFormat != null ->
                            "Chat template metadata: ${model.chatTemplateFormat}"
                        else ->
                            "Chat template fingerprint will be checked against the private GGUF before activation"
                    },
                    style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                )
                runtimeRejection?.let { reason ->
                    Text(
                        "Stored but not executable by this installed worker: $reason",
                        color = FridayColors.CoreWarning,
                        style = FridayType.Technical.copy(fontSize = 10.sp)
                    )
                }
                fun activateImportedModel(role: OrganRole) {
                    val roleLabel = if (role == OrganRole.RESIDENT) "resident" else "reasoning"
                    importedLoadMessages = importedLoadMessages + (model.id to "VERIFYING ${role.name}")
                    scope.launch {
                        val result = runCatching {
                            val modelFile = File(context.filesDir, "models/imported/${model.fileName}")
                            val registered = universalImporter.verifyRegistered(model.id, modelFile)
                                ?: error("The model no longer matches its registered private-vault record. Re-import it before activation.")
                            val rejection = ai.friday.assistant.model.storage.Aarch64GgufRuntimeCapabilities
                                .rejectionReason(
                                    architecture = registered.architecture,
                                    tensorTypes = registered.quantizationTypes.toSet(),
                                    q4kEmbeddingUnsupported = registered.q4kEmbeddingUnsupported,
                                    chatTemplateFnv1a64 = registered.chatTemplateFnv1a64,
                                    chatTemplateFormat = registered.chatTemplateFormat
                                )
                            if (rejection != null) error(rejection)
                            importedLoadMessages = importedLoadMessages + (model.id to "LOADING ${role.name}")
                            modelManager.loadImportedModel(
                                importedId = model.id,
                                privateModelPath = modelFile.absolutePath,
                                role = role
                            )
                        }
                        importedLoadMessages = importedLoadMessages + (
                            model.id to result.fold(
                                { if (modelManager.isHandleAvailable(it)) "LOADED — selected for the next $roleLabel turn" else "LOAD FAILED — ${modelManager.unavailableReason(it) ?: "runtime did not become available"}" },
                                { "LOAD FAILED — ${it.message ?: it.javaClass.simpleName}" }
                            )
                        )
                        onRuntimeChanged()
                    }
                }
                val loading = importedLoadMessages[model.id]?.startsWith("VERIFYING ") == true ||
                    importedLoadMessages[model.id]?.startsWith("LOADING ") == true
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !loading && runtimeRejection == null,
                        onClick = { activateImportedModel(OrganRole.RESIDENT) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (importedLoadMessages[model.id] == "VERIFYING RESIDENT" ||
                                importedLoadMessages[model.id] == "LOADING RESIDENT"
                            ) "Loading…" else "Load as resident"
                        )
                    }
                    Button(
                        enabled = !loading && runtimeRejection == null,
                        onClick = { activateImportedModel(OrganRole.REASONING) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (importedLoadMessages[model.id] == "VERIFYING ON_DEMAND_REASONING" ||
                                importedLoadMessages[model.id] == "LOADING ON_DEMAND_REASONING"
                            ) "Loading…" else "Load for reasoning"
                        )
                    }
                }
                importedLoadMessages[model.id]?.let { message ->
                    Text(message, style = FridayType.Technical.copy(fontSize = 10.sp, color = if (message.startsWith("LOAD FAILED")) FridayColors.CoreWarning else FridayColors.TextSecondary))
                }
            }

            // Derive installed status from the authoritative vault on every
            // observable state change; do not cache a stale pre-reconciliation list.
            val installedAssets = OfflineModelCatalog.all.filter { asset -> library.isInstalled(asset) }
            if (installedAssets.isEmpty() && vaultReconciling) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    Text(
                        "Checking preconfigured runtime profiles and recovering any completed import…",
                        style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
                    )
                }
            } else if (installedAssets.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = FridayColors.SurfaceBase),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "NO BUNDLED MODEL PRESETS INSTALLED",
                            style = FridayType.Label,
                            color = FridayColors.CoreWarning
                        )
                        Text(
                            "No pinned resident model is installed yet. You can import a local GGUF or explicitly approve the one-time verified resident-model download below. The inference worker remains separate and will load only when resource admission is safe.",
                            style = FridayType.Technical
                        )
                        Text(
                            "Private storage available: ${library.availableStorageBytes() / (1024L * 1024L)} MB. The universal importer above performs structural GGUF inspection and local integrity verification.",
                            style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.TextSecondary)
                        )
                    }
                }
            } else {
                Text(
                    "${installedAssets.size} of ${OfflineModelCatalog.all.size} preconfigured Qwen runtime profiles installed and SHA-256 verified. These are compatibility profiles, not an exclusive import catalog.",
                    style = FridayType.Technical.copy(fontSize = 11.sp, color = FridayColors.CoreSuccess)
                )
            }

            OfflineModelCatalog.all.forEach { asset ->
                val installed = library.isInstalled(asset)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(asset.displayName, style = FridayType.Body.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "${asset.license} · ${if (asset.resident) "Resident model" else "On-demand reasoning"}",
                        style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                    )
                    Text(asset.description, style = FridayType.Technical.copy(fontSize = 11.sp))
                    Text(
                        asset.expectedBytes?.let { "Exact file size: ${(it + 999_999L) / 1_000_000L} MB" }
                            ?: "Minimum file size: ${asset.expectedMinimumBytes / (1024L * 1024L)} MiB",
                        style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                    )
                    if (installed) {
                        val loadRole = if (asset.resident) OrganRole.RESIDENT else OrganRole.REASONING
                        val loadModelId = if (asset.resident) "friday-resident:latest" else "friday-reasoning:latest"
                        val alreadyAvailable = modelManager.isTierAvailable(loadRole.tier)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = loadingModelId == null && !alreadyAvailable,
                                onClick = {
                                    loadingModelId = asset.id
                                    modelLoadMessages = modelLoadMessages + (asset.id to "Requesting Nano-admitted local model load…")
                                    scope.launch {
                                        try {
                                            val handle = modelManager.request(
                                                role = loadRole,
                                                task = "model-screen-load:${asset.id}",
                                                modelId = loadModelId
                                            )
                                            val available = modelManager.isHandleAvailable(handle)
                                            val unavailableReason = modelManager.unavailableReason(handle)
                                            modelLoadMessages = modelLoadMessages + (
                                                asset.id to if (available) {
                                                    "Loaded and independently confirmed available in Friday's local inference runtime."
                                                } else {
                                                    "Load deferred or rejected: ${unavailableReason ?: "the local worker did not confirm availability"}"
                                                }
                                            )
                                            onRuntimeChanged()
                                        } catch (failure: Exception) {
                                            modelLoadMessages = modelLoadMessages + (
                                                asset.id to "Model load failed: ${failure.message ?: failure.javaClass.simpleName}"
                                            )
                                        } finally {
                                            loadingModelId = null
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    when {
                                        alreadyAvailable -> "Loaded in memory"
                                        loadingModelId == asset.id -> "Loading model…"
                                        else -> "Load into memory"
                                    }
                                )
                            }
                            if (loadingModelId == asset.id) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            }
                        }
                        modelLoadMessages[asset.id]?.let {
                            Text(it, style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary))
                        }
                    }
                    val active = importState.modelId == asset.id && importState.isActive
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            installed -> Text("Installed", color = FridayColors.CoreSuccess, style = FridayType.Technical)
                            active -> {
                                val phaseLabel = when (importState.phase) {
                                    ai.friday.assistant.model.storage.OfflineModelInstallPhase.OPENING_SOURCE -> "Opening selected document"
                                    ai.friday.assistant.model.storage.OfflineModelInstallPhase.DOWNLOADING -> "Downloading pinned model"
                                    ai.friday.assistant.model.storage.OfflineModelInstallPhase.COPYING -> "Copying"
                                    ai.friday.assistant.model.storage.OfflineModelInstallPhase.VERIFYING -> "Verifying SHA-256"
                                    ai.friday.assistant.model.storage.OfflineModelInstallPhase.PROMOTING -> "Installing"
                                    else -> "Working"
                                }
                                Text(
                                    importState.fraction?.let { "$phaseLabel · ${(it * 100).toInt()}%" } ?: phaseLabel,
                                    style = FridayType.Technical
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { importJob?.cancel() }) { Text("Cancel transfer") }
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            }
                            else -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = importJob == null,
                                        onClick = {
                                            pendingAsset = asset
                                            // This workflow imports a private copy immediately; Android recommends
                                            // ACTION_GET_CONTENT for that use case. OPEN_DOCUMENT is
                                            // intended for retaining long-lived access to the source URI.
                                            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "*/*"
                                                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                                            }
                                            importLauncher.launch(intent)
                                        }
                                    ) { Text("Import from device") }
                                    if (asset.resident && asset.expectedBytes != null && asset.sha256 != null) {
                                        TextButton(
                                            enabled = importJob == null && !vaultReconciling,
                                            onClick = {
                                                pendingDownloadAsset = asset
                                                showDownloadConfirmation = true
                                            }
                                        ) {
                                            Text("Download (Wi-Fi) · ${(asset.expectedBytes + 999_999L) / 1_000_000L} MB")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (active) {
                        if (importState.fraction != null) {
                            LinearProgressIndicator(
                                progress = { importState.fraction ?: 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            when (importState.phase) {
                                ai.friday.assistant.model.storage.OfflineModelInstallPhase.OPENING_SOURCE ->
                                    "Opening the selected source; no model bytes have been transferred yet."
                                ai.friday.assistant.model.storage.OfflineModelInstallPhase.DOWNLOADING ->
                                    "${importState.importedBytes / (1024L * 1024L)} MB / ${importState.expectedBytes / (1024L * 1024L)} MB downloaded"
                                else ->
                                    "${importState.importedBytes / (1024L * 1024L)} MB" +
                                        if (importState.expectedBytes > 0) " / ${importState.expectedBytes / (1024L * 1024L)} MB copied/verified" else " copied/verified"
                            },
                            style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                        )
                    }
                }
            }
            universalImportState.notice?.let {
                Text(it, color = FridayColors.TextSecondary, style = FridayType.Technical)
            }
            importError?.takeIf { importState.error == null }?.let {
                Text(it, color = FridayColors.CoreWarning, style = FridayType.Technical)
            }
            if (importState.phase == ai.friday.assistant.model.storage.OfflineModelInstallPhase.FAILED ||
                importState.phase == ai.friday.assistant.model.storage.OfflineModelInstallPhase.CANCELLED
            ) {
                importState.error?.let {
                    Text(it, color = FridayColors.CoreWarning, style = FridayType.Technical)
                }
            }
            bootstrapNotice?.let {
                Text(it, color = FridayColors.TextSecondary, style = FridayType.Technical)
            }
        }
    }

    val downloadAsset = pendingDownloadAsset
    if (showDownloadConfirmation && downloadAsset != null) {
        val sizeMb = ((downloadAsset.expectedBytes ?: 0L) + 999_999L) / 1_000_000L
        AlertDialog(
            onDismissRequest = {
                showDownloadConfirmation = false
                pendingDownloadAsset = null
            },
            title = { Text("Download verified resident model?") },
            text = {
                Text(
                    "One-time setup download: ${downloadAsset.displayName} (${sizeMb} MB) from the pinned Hugging Face revision ${downloadAsset.revision.take(12)}…. Friday uses validated unmetered Wi-Fi only and binds the transfer to that Wi-Fi network, so a disconnect fails instead of falling back to mobile data. It verifies exact size, SHA-256, GGUF structure and packaged AArch64 compatibility before atomic installation. Keep Friday open; interrupted transfers are discarded and can be restarted. Normal inference remains offline. No background or first-use download occurs."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDownloadConfirmation = false
                    val selected = pendingDownloadAsset
                    pendingDownloadAsset = null
                    if (selected != null) {
                        importError = null
                        bootstrapNotice = null
                        importJob = scope.launch {
                            try {
                                library.downloadPinnedAsset(selected, ownerConfirmed = true)
                                ResidentModelBootstrapWorker.enqueue(context)
                                bootstrapNotice = "The model was downloaded, SHA-256 verified, GGUF/runtime checked and atomically installed. Safe resident-model loading has been queued; Nano may defer it until resources permit."
                                onRuntimeChanged()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                importError = failure.message ?: "Pinned model download failed."
                            } finally {
                                importJob = null
                            }
                        }
                    }
                }) { Text("Download and verify") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDownloadConfirmation = false
                    pendingDownloadAsset = null
                }) { Text("Cancel") }
            }
        )
    }
}
