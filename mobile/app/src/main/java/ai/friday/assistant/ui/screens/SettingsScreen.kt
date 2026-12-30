package ai.friday.assistant.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import org.json.JSONObject
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanSeat
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanAuth
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore
import ai.friday.assistant.cloud.AnthropicApiKeyStore
import ai.friday.assistant.cloud.AnthropicMessagesProvider
import ai.friday.assistant.cloud.CloudResult
import ai.friday.assistant.cloud.OmniRouteCloudProvider
import ai.friday.assistant.cloud.OmniRouteManagementClient
import ai.friday.assistant.ui.components.OmniRouteEmbeddedBrowser
import ai.friday.assistant.cloud.OmniRouteManagementLoginResult
import ai.friday.assistant.cloud.OmniRouteCredentialStore
import ai.friday.assistant.update.FridayPackageInstaller
import ai.friday.assistant.runtime.OmniRouteRuntimeService
import ai.friday.assistant.update.FridayShizukuPackageInstaller
import ai.friday.assistant.update.FridayUpdateClient
import ai.friday.assistant.update.FridayUpdateNotifications
import ai.friday.assistant.update.FridayUpdateStateStore
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.ReaInvestigationCoordinator
import ai.friday.assistant.github.reporting.FridayGitHubReportClient
import ai.friday.assistant.ui.EngineAccess
import ai.friday.assistant.SpeechBridge
import ai.friday.assistant.voice.VoiceInputSettings
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import ai.friday.assistant.reverseengineering.InstalledApplicationCatalog
import ai.friday.assistant.reverseengineering.InstalledApplicationTarget
import ai.friday.assistant.reverseengineering.InstalledApkAnalyzer
import ai.friday.assistant.reverseengineering.ApplicationKnowledgeStore
import ai.friday.assistant.trace.TurnTraceCapturePreference

private const val PREFS_NAME = "friday_settings"
private const val KEY_RECALL_LIMIT = "recall_limit"

private data class RuntimeSnapshot(
    val enabled: Boolean,
    val serviceRunning: Boolean,
    val microphoneActive: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val startFailure: String
)

private data class SettingsSnapshot(
    val chatGptConnected: Boolean,
    val chatGptSignedIn: Boolean,
    val chatGptBackgroundConsent: Boolean,
    val chatGptAccountLabel: String,
    val updateStatus: String,
    val stagedUpdate: FridayUpdateClient.Result.Staged?,
    val actionTraceCount: Int,
    val phoneControlConnected: Boolean
)

/**
 * Local runtime controls, capability status and owner-exported diagnostics.
 * Repository development is an optional, owner-authorized bridge that can
 * publish isolated candidate PRs; it cannot merge or release. Local continuity
 * remains independent of GitHub.
 */
@Composable
fun SettingsScreen(
    githubCredentialStoreOverride: GitHubCredentialStore? = null,
    onGitHubCredentialSaved: suspend (Context, Boolean) -> Unit = ::scheduleAfterGitHubCredentialSaved,
    onGitHubReadAccessCheck: suspend (String) -> String = { token ->
        ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient(token)
            .verifyDevelopmentAccess()
    }
) {
    val context = LocalContext.current
    val bodyCoordinator = EngineAccess.bodyCoordinator().value
    val speechStatus by SpeechBridge.status.collectAsState()
    val speechTranscript by SpeechBridge.lastResult.collectAsState()
    val partialSpeechTranscript by SpeechBridge.partialTranscript.collectAsState()
    val speechInputLevel by SpeechBridge.inputLevel.collectAsState()
    val listenTimeline by SpeechBridge.listenTimeline.collectAsState()
    var advancedLocalVoice by remember(context) { mutableStateOf(VoiceInputSettings.isAdvancedLocalEnabled(context)) }

    val scope = rememberCoroutineScope()
    val chatGptAuth = remember(context) { ChatGPTPlanAuth(context) }
    val chatGptConsentStore = remember(context) { ChatGPTPlanBackgroundConsentStore(context) }
    var chatGptConnected by remember { mutableStateOf(false) }
    var chatGptSignedIn by remember { mutableStateOf(false) }
    var chatGptBackgroundConsent by remember { mutableStateOf(false) }
    var chatGptConsentSaving by remember { mutableStateOf(false) }
    var chatGptAccountLabel by remember { mutableStateOf("") }
    var chatGptStatus by remember { mutableStateOf("Checking OpenAI external reasoning resource…") }
    var chatGptBusy by remember { mutableStateOf(false) }
    var chatGptTestBusy by remember { mutableStateOf(false) }
    val omniRouteStore = remember(context) { OmniRouteCredentialStore(context) }
    val omniRouteManager = remember(context) { OmniRouteManagementClient() }
    var omniRouteMfaCode by remember { mutableStateOf("") }
    var omniRouteMfaRequired by remember { mutableStateOf(false) }
    var omniRouteDashboardCookies by remember { mutableStateOf(emptyList<String>()) }
    var omniRouteProviderSetupOpen by remember { mutableStateOf(false) }
    var omniRouteWebViewContainer by remember { mutableStateOf<OmniRouteEmbeddedBrowser?>(null) }
    var omniRouteConnected by remember { mutableStateOf(omniRouteStore.isConfigured()) }
    var omniRouteBusy by remember { mutableStateOf(false) }
    var omniRouteTesting by remember { mutableStateOf(false) }
    var omniRouteStatus by remember { mutableStateOf(if (omniRouteStore.isConfigured()) "Friday's inference key is encrypted locally. Sign in to manage subscription providers." else "Builder is waiting for Friday’s embedded OmniRoute runtime.") }
    var omniRouteExpanded by remember { mutableStateOf(true) }

    DisposableEffect(omniRouteManager) {
        onDispose {
            omniRouteManager.clearSession()
            CookieManager.getInstance().removeAllCookies {
                CookieManager.getInstance().flush()
            }
        }
    }

    DisposableEffect(omniRouteWebViewContainer) {
        val browser = omniRouteWebViewContainer
        onDispose { browser?.dispose() }
    }

    suspend fun finishOmniRouteSignIn() {
        if (!omniRouteConnected) {
            val provisioned = withContext(Dispatchers.IO) {
                omniRouteManager.createBuilderInferenceKey()
            }
            if (provisioned.isFailure) {
                omniRouteStatus = provisioned.exceptionOrNull()?.message ?: "Friday's inference key could not be created."
                omniRouteManager.clearSession()
                return
            }
            val generated = provisioned.getOrThrow()
            val saved = withContext(Dispatchers.IO) {
                runCatching { omniRouteStore.save(OmniRouteCredentialStore.DEFAULT_BASE_URL, generated.secret, generated.id) }
            }
            if (saved.isFailure) {
                withContext(Dispatchers.IO) {
                    omniRouteManager.revokeBuilderInferenceKey(generated.id)
                    omniRouteManager.clearSession()
                }
                omniRouteStatus = saved.exceptionOrNull()?.message ?: "Friday's inference key could not be stored securely."
                return
            }
            omniRouteConnected = true
            withContext(Dispatchers.IO) {
                runCatching {
                    ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.wakeAfterResourceChange(context)
                }
            }
        }
        val cookies = withContext(Dispatchers.IO) { omniRouteManager.webViewCookies() }
        if (cookies.none { it.startsWith("auth_token=") }) {
            omniRouteStatus = "OmniRoute signed in, but its dashboard session could not be transferred into Friday's secure setup view."
            omniRouteManager.clearSession()
            return
        }
        omniRouteDashboardCookies = cookies
        omniRouteProviderSetupOpen = true
        omniRouteStatus = "Friday is signed in to OmniRoute. Connect an eligible subscription provider in the embedded setup below, then test the subscription route."
    }
    val anthropicKeyStore = remember(context) { AnthropicApiKeyStore(context) }
    val anthropicPrefs = remember(context) { context.getSharedPreferences("friday_anthropic_secure", Context.MODE_PRIVATE) }
    var anthropicKey by remember { mutableStateOf("") }
    var anthropicConfigured by remember { mutableStateOf(anthropicKeyStore.readApiKey() != null) }
    var anthropicModel by remember { mutableStateOf(anthropicPrefs.getString("model_id", "claude-sonnet-5")?.takeUnless { it == "claude-opus-5-5" } ?: "claude-sonnet-5") }
    var anthropicStatus by remember { mutableStateOf("Claude API is not connected.") }
    var anthropicBusy by remember { mutableStateOf(false) }
    var anthropicTesting by remember { mutableStateOf(false) }
    var anthropicExpanded by remember { mutableStateOf(true) }
    var updatesExpanded by remember { mutableStateOf(false) }
    var liveControlExpanded by remember { mutableStateOf(false) }
    var remoteAdbExpanded by remember { mutableStateOf(false) }
    var chatGptExpanded by remember { mutableStateOf(true) }
    var personalExpanded by remember { mutableStateOf(false) }
    var deviceExpanded by remember { mutableStateOf(false) }
    var runtimeExpanded by remember { mutableStateOf(false) }
    var developmentExpanded by remember { mutableStateOf(false) }
    val updateStateStore = remember { FridayUpdateStateStore(context) }
    var updateStatus by remember { mutableStateOf("Checking update status…") }
    var stagedUpdate by remember { mutableStateOf<FridayUpdateClient.Result.Staged?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf<Float?>(null) }
    var updateProgressLabel by remember { mutableStateOf("") }
    val updateInstallPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updateStatus = if (context.packageManager.canRequestPackageInstalls()) {
            "Android now allows Friday to request installs. Tap Install verified update."
        } else {
            "Android did not grant this install source. Friday remains unchanged."
        }
    }
    val shizukuAvailable by ai.friday.assistant.ShizukuBridge.isAvailable.collectAsState()
    val shizukuGranted by ai.friday.assistant.ShizukuBridge.isGranted.collectAsState()
    val shizukuStatus by ai.friday.assistant.ScreenBridge.status.collectAsState()
    var shizukuSnapshot by remember { mutableStateOf("") }
    var shizukuDiagnosticsRunning by remember { mutableStateOf(false) }
    var shizukuBindingRunning by remember { mutableStateOf(false) }
    var shizukuRequestRunning by remember { mutableStateOf(false) }
    var shizukuAcceptanceReport by remember { mutableStateOf("") }
    var shizukuAcceptanceRunning by remember { mutableStateOf(false) }
    var objectiveExecutionStatus by remember { mutableStateOf("Friday is loading the canonical objectives ledger…") }

    // Bumped on ON_RESUME so runtime status and local diagnostic counts
    // refresh when the owner returns to Settings from Android system panels.
    var resumeSignal by remember { mutableIntStateOf(0) }
    var actionTraceCount by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var phoneControlConnected by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // Secure-store and filesystem refresh happens asynchronously below.
                resumeSignal++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumeSignal) {
        val settingsSnapshot = withContext(Dispatchers.IO) {
            SettingsSnapshot(
                chatGptConnected = chatGptAuth.isConnected(),
                chatGptSignedIn = chatGptAuth.isSignedIn(),
                chatGptBackgroundConsent = chatGptConsentStore.isEnabled(),
                chatGptAccountLabel = chatGptAuth.accountLabel(),
                updateStatus = updateStateStore.lastStatus(),
                stagedUpdate = updateStateStore.loadStaged(),
                // Settings must never wait on the journal's disk executor just to paint a count.
                actionTraceCount = ai.friday.assistant.diagnostics.PhoneActionDiagnostics.eventCount(),
                phoneControlConnected = ai.friday.assistant.voice.FridayAccessibilityService.isEnabled()
            )
        }
        // Do not let a slow first-load snapshot overwrite a newer result from
        // an explicit Save/Remove action performed while that snapshot ran.

        chatGptConnected = settingsSnapshot.chatGptConnected
        chatGptSignedIn = settingsSnapshot.chatGptSignedIn
        chatGptBackgroundConsent = settingsSnapshot.chatGptBackgroundConsent
        chatGptAccountLabel = settingsSnapshot.chatGptAccountLabel
        chatGptStatus = when {
            settingsSnapshot.chatGptConnected -> "OpenAI external reasoning is authorized."
            settingsSnapshot.chatGptSignedIn -> "Signed in to ChatGPT, but external reasoning access is not enabled."
            else -> "OpenAI external reasoning is not connected."
        }
        updateStatus = settingsSnapshot.updateStatus
        stagedUpdate = settingsSnapshot.stagedUpdate
        actionTraceCount = settingsSnapshot.actionTraceCount
        phoneControlConnected = settingsSnapshot.phoneControlConnected
        objectiveExecutionStatus = withContext(Dispatchers.IO) {
            val modelFile = File(context.filesDir, "friday-development/model-bootstrap.json")
            val modelSummary = if (modelFile.isFile) runCatching {
                val model = JSONObject(modelFile.readText(Charsets.UTF_8))
                "Resident model: " + model.optString("state", "UNKNOWN") +
                    " · " + model.optString("reason", "No detail recorded")
            }.getOrDefault("Resident model: status file is unreadable.")
            else "Resident model: waiting for host study and safe unmetered bootstrap."

            val ledgerFile = File(context.filesDir, "friday-development/plan/execution-ledger.json")
            val planSummary = if (!ledgerFile.isFile) {
                "The canonical plan or local execution ledger has not been imported yet. Friday will retry bootstrap."
            } else runCatching {
                val ledger = JSONObject(ledgerFile.readText(Charsets.UTF_8))
                val objectives = ledger.optJSONArray("objectives") ?: org.json.JSONArray()
                val phases = ledger.optJSONArray("phases") ?: org.json.JSONArray()
                val tasks = ledger.optJSONArray("tasks") ?: org.json.JSONArray()
                val acceptedObjectives = (0 until objectives.length()).count {
                    objectives.optJSONObject(it)?.optString("status") == "ACCEPTED"
                }
                val acceptedPhases = (0 until phases.length()).count {
                    phases.optJSONObject(it)?.optString("status") == "ACCEPTED"
                }
                val queued = (0 until tasks.length()).count {
                    tasks.optJSONObject(it)?.optString("status") == "QUEUED"
                }
                val stale = (0 until tasks.length()).count {
                    tasks.optJSONObject(it)?.optString("status") == "STALE_PLAN_CHANGED"
                }
                val decomposed = (0 until tasks.length()).count {
                    tasks.optJSONObject(it)?.optString("status") == "DECOMPOSED"
                }
                val childTasks = (0 until tasks.length()).count {
                    tasks.optJSONObject(it)?.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP"
                }
                "Plan ledger verified · Objectives $acceptedObjectives/${objectives.length()} accepted · " +
                    "Objective 1 phases $acceptedPhases/${phases.length()} accepted · " +
                    "$queued work packets queued · $decomposed parent packets decomposed into $childTasks child tasks · " +
                    "$stale stale packets awaiting reassessment. Decomposed/queued means planned, not executed; " +
                    "Friday does not mark work complete without evidence."
            }.getOrElse {
                "The local objectives ledger could not be verified. Friday preserves it and will not reset its task history."
            }
            planSummary + "\n" + modelSummary
        }
    }

    var shizukuDozeStatus by remember { mutableStateOf("Not checked.") }
    var keepFridayAlive by remember(context) { mutableStateOf(ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(context)) }
    var runtimeServiceRunning by remember { mutableStateOf(false) }
    var runtimeMicrophoneActive by remember { mutableStateOf(false) }
    var batteryOptimizationIgnored by remember { mutableStateOf(false) }
    var runtimeStartFailure by remember { mutableStateOf("") }
    // A slow lifecycle snapshot or an older service poll must not overwrite a
    // newer owner toggle. This revision is local to this Settings composition.
    var runtimeStateRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(resumeSignal) {
        val revisionAtStart = runtimeStateRevision
        val snapshot = withContext(Dispatchers.IO) {
            RuntimeSnapshot(
                enabled = ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(context),
                serviceRunning = ai.friday.assistant.runtime.FridayRuntimeController.isServiceRunning(context),
                microphoneActive = ai.friday.assistant.runtime.FridayRuntimeController.isMicrophoneServiceActive(context),
                batteryOptimizationIgnored = ai.friday.assistant.runtime.FridayRuntimeController.batteryOptimizationIgnored(context),
                startFailure = ai.friday.assistant.runtime.FridayRuntimeController.lastStartFailure(context)
            )
        }
        if (revisionAtStart == runtimeStateRevision) {
            keepFridayAlive = snapshot.enabled
            runtimeServiceRunning = snapshot.serviceRunning
            runtimeMicrophoneActive = snapshot.microphoneActive
            batteryOptimizationIgnored = snapshot.batteryOptimizationIgnored
            runtimeStartFailure = snapshot.startFailure
        }
    }

    fun refreshRuntimeStatus(expectedRunning: Boolean) {
        val revisionAtStart = runtimeStateRevision
        scope.launch {
            repeat(20) {
                if (revisionAtStart != runtimeStateRevision) return@launch
                val snapshot = withContext(Dispatchers.IO) {
                    ai.friday.assistant.runtime.FridayRuntimeController.isServiceRunning(context) to
                        ai.friday.assistant.runtime.FridayRuntimeController.isMicrophoneServiceActive(context)
                }
                if (revisionAtStart != runtimeStateRevision) return@launch
                runtimeServiceRunning = snapshot.first
                runtimeMicrophoneActive = snapshot.second
                runtimeStartFailure = withContext(Dispatchers.IO) {
                    ai.friday.assistant.runtime.FridayRuntimeController.lastStartFailure(context)
                }
                if (snapshot.first == expectedRunning) return@launch
                delay(250L)
            }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        runtimeStateRevision++
        if (granted) {
            keepFridayAlive = true
            ai.friday.assistant.runtime.FridayRuntimeController.enable(context)
            refreshRuntimeStatus(expectedRunning = true)
        } else {
            keepFridayAlive = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Settings", style = FridayType.Display, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Text(
            "Glass interface · true AMOLED black · connections, device access and development",
            style = FridayType.Label,
            modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)
        )
        SettingsGroup("Friday updates", "Verified releases and safe installation", updatesExpanded, { updatesExpanded = !updatesExpanded }) {
        SectionLabel("FRIDAY UPDATES")
        Text(
            text = "Check the official Friday release channel. Friday verifies package identity, version, APK digest and signing certificate before Android receives an update. Android may still require your approval.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = {
                scope.launch {
                    updateBusy = true
                    updateProgress = null
                    updateProgressLabel = "Checking the official Friday release channel…"
                    updateStatus = updateProgressLabel
                    updateStateStore.recordProgress("checking")
                    stagedUpdate = null
                    try {
                    val result = withContext(Dispatchers.IO) {
                        FridayUpdateClient(context).checkAndStage { downloadedBytes, totalBytes ->
                            withContext(Dispatchers.Main.immediate) {
                                updateStateStore.recordProgress("downloading", downloadedBytes, totalBytes)
                                updateProgress = totalBytes.takeIf { it > 0L }?.let {
                                    (downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
                                }
                                updateProgressLabel = if (totalBytes > 0L) {
                                    "Downloading Friday · ${downloadedBytes / (1024L * 1024L)} / ${totalBytes / (1024L * 1024L)} MB"
                                } else {
                                    "Downloading Friday · ${downloadedBytes / (1024L * 1024L)} MB"
                                }
                                updateStatus = updateProgressLabel
                            }
                        }
                    }
                    when (result) {
                        is FridayUpdateClient.Result.UpToDate -> {
                            val cleared = withContext(Dispatchers.IO) {
                                updateStateStore.clearStagedUnlessRecoveryRequired()
                            }
                            if (cleared) {
                                updateStateStore.recordProgress("current")
                                stagedUpdate = null
                                updateStatus = "Friday is up to date (version code ${result.installedVersionCode})."
                            } else {
                                val pending = withContext(Dispatchers.IO) {
                                    updateStateStore.hasPendingHealthCheck()
                                }
                                val failed = withContext(Dispatchers.IO) {
                                    updateStateStore.hasFailedRecoveryEvidence()
                                }
                                val previous = withContext(Dispatchers.IO) {
                                    updateStateStore.lastStatus()
                                }
                                stagedUpdate = withContext(Dispatchers.IO) {
                                    updateStateStore.loadStaged()
                                }
                                updateStateStore.recordProgress(
                                    when {
                                        pending -> "awaiting_health"
                                        updateStateStore.hasRetryableStagedCandidate() -> "staged"
                                        failed -> "failed"
                                        else -> "staged"
                                    }
                                )
                                updateStatus = when {
                                    pending ->
                                        "Update verification is still pending. Friday retained the staged candidate and will not clear it until the install outcome is known. $previous"
                                    updateStateStore.hasRetryableStagedCandidate() ->
                                        "The update was not installed; the verified APK remains staged for retry. $previous"
                                    failed ->
                                        "RECOVERY REQUIRED: failed-release evidence is retained. Friday is waiting for a higher-version signed repair; the failed APK is not offered for reinstall."
                                    else ->
                                        "Friday could not safely clear the staged update. The existing verified candidate was retained. $previous"
                                }
                            }
                            updateStateStore.recordStatus(updateStatus)
                        }
                        is FridayUpdateClient.Result.Staged -> {
                            updateStateStore.recordProgress("staged")
                            val retained = withContext(Dispatchers.IO) {
                                updateStateStore.saveStagedUnlessRecoveryRequired(result)
                            }
                            if (retained) {
                                stagedUpdate = result
                                val recoveryCandidate = withContext(Dispatchers.IO) {
                                    updateStateStore.hasFailedRecoveryEvidence()
                                }
                                updateStatus = if (recoveryCandidate) {
                                    "Verified recovery candidate Friday ${result.release.versionName} is staged. Failed-release evidence will be retained until this update passes its post-install health check."
                                } else {
                                    "Verified Friday ${result.release.versionName} is staged and ready for Android installation."
                                }
                            } else {
                                val recovery = withContext(Dispatchers.IO) { updateStateStore.loadStaged() }
                                if (recovery?.apk?.canonicalPath != result.apk.canonicalPath) {
                                    result.apk.delete()
                                }
                                val pending = withContext(Dispatchers.IO) {
                                    updateStateStore.hasPendingHealthCheck()
                                }
                                val failed = withContext(Dispatchers.IO) {
                                    updateStateStore.hasFailedRecoveryEvidence()
                                }
                                stagedUpdate = recovery
                                updateStateStore.recordProgress(
                                    when {
                                        pending -> "awaiting_health"
                                        failed -> "failed"
                                        else -> "staged"
                                    }
                                )
                                updateStatus = when {
                                    pending ->
                                        "A previous update install is still being verified. The new download was discarded; the existing staged candidate and marker are preserved."
                                    failed ->
                                        "RECOVERY REQUIRED: failed-release evidence is retained; this candidate is not a higher-version signed repair and was discarded."
                                    else ->
                                        "The candidate could not be staged safely; the existing verified update state was preserved."
                                }
                            }
                            updateStateStore.recordStatus(updateStatus)
                        }
                        is FridayUpdateClient.Result.Rejected -> {
                            updateStateStore.recordProgress("failed")
                            updateStatus = "Update not installed: ${result.reason}"
                            updateStateStore.recordStatus(updateStatus)
                        }
                    }
                    } catch (failure: Exception) {
                        updateStateStore.recordProgress("failed")
                        updateStatus = "Update check failed: " + (failure.message?.take(180) ?: failure.javaClass.simpleName)
                        updateStateStore.recordStatus(updateStatus)
                    }
                    finally {
                        updateBusy = false
                        updateProgress = null
                        updateProgressLabel = ""
                    }
                }
            },
            enabled = !updateBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (updateBusy) "Checking / downloading…" else "Check for Friday updates") }
        if (updateBusy) {
            if (updateProgress == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(
                    progress = updateProgress ?: 0f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = updateProgressLabel,
                style = FridayType.Technical,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        if (stagedUpdate != null) {
            Button(
                onClick = {
                    val staged = stagedUpdate
                    if (staged != null) scope.launch {
                        updateBusy = true
                        updateProgress = null
                        updateProgressLabel = "Verifying update and preparing installer…"
                        updateStatus = updateProgressLabel
                        try {
                            val useShizuku = shizukuAvailable && shizukuGranted
                            if (useShizuku) {
                                if (!updateStateStore.recordPendingHealthCheck(staged.release)) {
                                    val pending = updateStateStore.hasPendingHealthCheck()
                                    updateStateStore.recordProgress(if (pending) "awaiting_health" else "staged")
                                    updateStatus = if (pending) {
                                        "Installation blocked: a previous install outcome is still unresolved. Friday must verify that attempt before another installer can start."
                                    } else {
                                        "Installation aborted: Friday could not durably save the post-install verification marker. No install was attempted; the verified APK remains staged."
                                    }
                                    updateStateStore.recordStatus(updateStatus)
                                    return@launch
                                }
                                when (val privileged = FridayShizukuPackageInstaller(context).install(staged) { phase, transferred, total ->
                                    withContext(Dispatchers.Main.immediate) {
                                        updateStateStore.recordProgress(phase, transferred, total)
                                updateProgress = if (phase == "transferring" && total > 0L) {
                                            (transferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                        } else null
                                        updateProgressLabel = if (phase == "transferring") {
                                            "Transferring verified APK · ${transferred / (1024L * 1024L)} / ${total / (1024L * 1024L)} MB"
                                        } else {
                                            "Android PackageManager is installing Friday. This can take several minutes; keep Friday open."
                                        }
                                        updateStatus = updateProgressLabel
                                    }
                                }) {
                                    is FridayShizukuPackageInstaller.Result.Installed -> {
                                        updateStateStore.recordProgress("awaiting_health")
                                        updateStatus = "Background update installed through Shizuku UID ${privileged.uid}. Friday will verify version, source revision and signer after restart."
                                        updateStateStore.recordStatus(updateStatus)
                                        FridayUpdateNotifications.showProgress(context, "Verifying Friday update", updateStatus)
                                    }
                                    is FridayShizukuPackageInstaller.Result.Rejected -> {
                                        updateStateStore.recordProgress("staged")
                                        updateStateStore.clearPendingHealthCheck(retryableStaged = true)
                                        updateStatus = "Privileged update rejected: ${privileged.reason}"
                                        updateStateStore.recordStatus(updateStatus)
                                        FridayUpdateNotifications.showReady(context, staged.release.versionName)
                                    }
                                    is FridayShizukuPackageInstaller.Result.Ambiguous -> {
                                        updateStateStore.recordProgress("awaiting_health")
                                        updateStatus = "Shizuku lost its reply after sending the install request. Friday will verify the actual installed version, source revision and signer on its next launch. Do not start another installer until that check completes."
                                        updateStateStore.recordStatus(updateStatus)
                                        FridayUpdateNotifications.showProgress(context, "Verifying Friday update", updateStatus)
                                    }
                                    is FridayShizukuPackageInstaller.Result.Unavailable -> {
                                        if (!updateStateStore.clearPendingHealthCheck(retryableStaged = true)) {
                                            updateStateStore.recordProgress("awaiting_health")
                                            updateStatus = "Shizuku became unavailable before commit, but Friday could not clear the pending marker. Native fallback is blocked until verification completes."
                                            updateStateStore.recordStatus(updateStatus)
                                            return@launch
                                        }
                                        updateStatus = "Shizuku installer unavailable before commit; using Android's native installer. ${privileged.reason}"
                                        updateStateStore.recordStatus(updateStatus)
                                        when (val native = FridayPackageInstaller(context).install(staged)) {
                                            is FridayPackageInstaller.Result.Submitted -> {
                                                updateStateStore.recordProgress("installing")
                                                updateStatus = "Update submitted to Android PackageInstaller (request ID ${native.sessionId}). Android may request confirmation."
                                                updateStateStore.recordStatus(updateStatus)
                                            }
                                            is FridayPackageInstaller.Result.Ambiguous -> {
                                                updateStateStore.recordProgress("awaiting_health")
                                                updateStatus = "Android PackageInstaller lost its reply after commit. Friday will verify the installed package on its next launch; do not start another installer. ${native.reason}"
                                                updateStateStore.recordStatus(updateStatus)
                                                FridayUpdateNotifications.showProgress(context, "Verifying Friday update", updateStatus)
                                            }
                                            is FridayPackageInstaller.Result.Blocked -> {
                                                updateStateStore.recordProgress(if (native.verificationPending) "awaiting_health" else "staged")
                                                if (!native.verificationPending) updateStateStore.clearPendingHealthCheck(retryableStaged = true)
                                                updateStatus = native.reason
                                                updateStateStore.recordStatus(updateStatus)
                                                if (native.verificationPending) {
                                                    FridayUpdateNotifications.showProgress(context, "Friday update verification pending", updateStatus)
                                                } else {
                                                    FridayUpdateNotifications.showReady(context, staged.release.versionName)
                                                }
                                            }
                                            is FridayPackageInstaller.Result.PermissionRequired -> {
                                                if (!updateStateStore.clearPendingHealthCheck(retryableStaged = true)) {
                                                    updateStateStore.recordProgress("awaiting_health")
                                                    updateStatus = "Install permission is needed, but Friday could not preserve the retryable candidate state."
                                                    updateStateStore.recordStatus(updateStatus)
                                                    return@launch
                                                }
                                                updateStateStore.recordProgress("awaiting_approval")
                                                updateStatus = "Android requires Friday's install-source permission before the fallback can continue."
                                                FridayUpdateNotifications.showWaitingForApproval(context)
                                                updateInstallPermissionLauncher.launch(native.settingsIntent)
                                            }
                                            is FridayPackageInstaller.Result.Rejected -> {
                                                updateStateStore.clearPendingHealthCheck(retryableStaged = true)
                                                updateStateStore.recordProgress("staged")
                                                updateStatus = "Native installation was not started: ${native.reason}"
                                                updateStateStore.recordStatus(updateStatus)
                                                FridayUpdateNotifications.showReady(context, staged.release.versionName)
                                            }
                                        }
                                    }
                                }
                            } else {
                                when (val native = FridayPackageInstaller(context).install(staged)) {
                                    is FridayPackageInstaller.Result.Submitted -> {
                                        updateStateStore.recordProgress("installing")
                                        updateStatus = "Update submitted to Android PackageInstaller (session ${native.sessionId}). Android may request confirmation."
                                        updateStateStore.recordStatus(updateStatus)
                                    }
                                    is FridayPackageInstaller.Result.Ambiguous -> {
                                        updateStateStore.recordProgress("awaiting_health")
                                        updateStatus = "Android PackageInstaller lost its reply after commit. Friday will verify the installed package on its next launch; do not start another installer. ${native.reason}"
                                        updateStateStore.recordStatus(updateStatus)
                                    }
                                    is FridayPackageInstaller.Result.Blocked -> {
                                        updateStateStore.recordProgress(if (native.verificationPending) "awaiting_health" else "staged")
                                        if (!native.verificationPending) updateStateStore.clearPendingHealthCheck(retryableStaged = true)
                                        updateStatus = native.reason
                                        updateStateStore.recordStatus(updateStatus)
                                    }
                                    is FridayPackageInstaller.Result.PermissionRequired -> {
                                        if (!updateStateStore.clearPendingHealthCheck(retryableStaged = true)) {
                                            updateStateStore.recordProgress("awaiting_health")
                                            updateStatus = "Install permission is needed, but Friday could not preserve the retryable candidate state."
                                            updateStateStore.recordStatus(updateStatus)
                                            return@launch
                                        }
                                        updateStateStore.recordProgress("awaiting_approval")
                                        updateStatus = "Android requires Friday's install-source permission before the fallback can continue."
                                        updateInstallPermissionLauncher.launch(native.settingsIntent)
                                    }
                                    is FridayPackageInstaller.Result.Rejected -> {
                                        updateStateStore.clearPendingHealthCheck(retryableStaged = true)
                                        updateStateStore.recordProgress("staged")
                                        updateStatus = "Native installation was not started: ${native.reason}"
                                        updateStateStore.recordStatus(updateStatus)
                                    }
                                }
                            }
                        } catch (failure: Exception) {
                            updateStateStore.recordProgress("awaiting_health")
                            // Preserve the pending marker: the package may have installed before
                            // the Binder reply failed, and the next launch must verify it.
                            updateStatus = "Update installation failed: " +
                                (failure.message?.take(180) ?: failure.javaClass.simpleName)
                            updateStateStore.recordStatus(updateStatus)
                        } finally {
                            updateBusy = false
                            updateProgress = null
                            updateProgressLabel = ""
                        }
                    }
                },
                enabled = !updateBusy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (updateBusy) "Installing…" else if (shizukuAvailable && shizukuGranted) "Install verified update in background" else "Install verified update") }
        }
        Text(text = updateStatus, style = FridayType.Technical, modifier = Modifier.padding(bottom = 16.dp))

        }
        SettingsGroup(
            "Live Control",
            "One outbound, owner-controlled connection for external inspection and typed engineering commands",
            liveControlExpanded,
            { liveControlExpanded = !liveControlExpanded }
        ) {
            FridayLiveControlSettingsSection(context)
        }
        SettingsGroup(
            "Remote tablet control",
            "Galaxy Tab A7 · owner pairing · ADB host-key authenticated TLS · typed Claude actions",
            remoteAdbExpanded,
            { remoteAdbExpanded = !remoteAdbExpanded }
        ) {
            RemoteTabletSettingsSection(context)
        }
        SettingsGroup("OpenAI external reasoning", when {
            chatGptConnected -> "Resource enabled · " + chatGptAccountLabel
            chatGptSignedIn -> "Signed in · external reasoning not enabled · " + chatGptAccountLabel
            else -> "Not connected · sign-in alone does not enable external reasoning"
        }, chatGptExpanded, { chatGptExpanded = !chatGptExpanded }) {
        SectionLabel("EXTERNAL REASONING — OPENAI CHATGPT PLAN")
        Text(
            text = "Connect your ChatGPT account as an optional external reasoning resource for bounded research and analysis tasks. This resource is not Friday’s everyday voice or cognition runtime: ordinary Presence, memory and continuity remain local and network-independent. When an authorized research task selects this provider, only the supplied task prompt and selected context are sent to OpenAI’s Responses API with store=false. Friday retains her identity, local continuity, memory authority and action permissions. Plan limits never trigger a silent paid-provider fallback. Restart Friday after connecting to refresh external-reasoning availability. When both the direct plan-use permission and separate background consent are enabled, Friday Builder may use this plan for bounded cloud engineering on verified public repositories. The existing OmniRoute subscription resource is used only if the ChatGPT plan explicitly reports quota exhaustion.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = {
                val activity = context.findActivity()
                if (activity == null) {
                    chatGptStatus = "Friday could not obtain the foreground activity needed to open the secure sign-in flow."
                } else {
                    chatGptBusy = true
                    chatGptStatus = "Waiting for OpenAI authorization in the system browser…"
                    scope.launch {
                        try {
                            val signInResult = chatGptAuth.signIn(activity)
                            chatGptConnected = withContext(Dispatchers.IO) { chatGptAuth.isConnected() }
                            chatGptSignedIn = withContext(Dispatchers.IO) { chatGptAuth.isSignedIn() }
                            chatGptAccountLabel = withContext(Dispatchers.IO) { chatGptAuth.accountLabel() }
                            chatGptStatus = if (chatGptConnected) {
                                "$signInResult Restart Friday to refresh ChatGPT external-reasoning availability."
                            } else signInResult
                        } catch (failure: Exception) {
                            chatGptStatus = failure.message?.take(240) ?: "ChatGPT sign-in did not complete."
                        } finally {
                            chatGptBusy = false
                        }
                    }
                }
            },
            enabled = !chatGptBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(
            when {
                chatGptBusy -> "Waiting for ChatGPT sign-in…"
                chatGptConnected -> "Reconnect ChatGPT"
                chatGptSignedIn -> "Enable ChatGPT plan usage"
                else -> "Continue with ChatGPT"
            }
        ) }
        Text(
            text = when {
                chatGptConnected -> "OpenAI external reasoning enabled: $chatGptAccountLabel"
                chatGptSignedIn -> "Signed in: $chatGptAccountLabel · external-reasoning permission not granted"
                else -> "No OpenAI external reasoning account is connected."
            },
            style = FridayType.Technical,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Button(
            onClick = {
                chatGptTestBusy = true
                chatGptStatus = "Testing the external reasoning resource through OpenAI Responses API…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { ChatGPTPlanSeat(context).testConnection() }
                    }
                    chatGptStatus = result.fold(
                        onSuccess = { it },
                        onFailure = { failure -> failure.message ?: "External reasoning test failed." }
                    )
                    chatGptTestBusy = false
                }
            },
            enabled = chatGptConnected && !chatGptBusy && !chatGptTestBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (chatGptTestBusy) "Testing external reasoning…" else "Test external reasoning") }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Allow background ChatGPT reasoning", style = FridayType.Body)
                Text(
                    "This consent permits bounded background research and, when the direct plan-use permission is also granted, bounded Builder work on verified public repositories. Builder receives only the approved public task context; private phone data, personal memories and private files are not sent.",
                    style = FridayType.Label
                )
            }
            Switch(
                checked = chatGptBackgroundConsent,
                enabled = chatGptConnected && !chatGptConsentSaving && !chatGptBusy,
                onCheckedChange = { enabled ->
                    chatGptConsentSaving = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { chatGptConsentStore.setEnabled(enabled) }
                        }
                        result.onSuccess {
                            chatGptBackgroundConsent = enabled
                            chatGptStatus = if (enabled) {
                                "Background ChatGPT consent enabled. Eligible Builder tasks may now use the connected plan on verified public repositories."
                            } else {
                                "Background ChatGPT consent disabled. ChatGPT plan use for Builder is now blocked; no task is silently switched to a paid provider."
                            }
                        }.onFailure { failure ->
                            chatGptStatus = "Background-use consent could not be saved: ${failure.javaClass.simpleName}."
                        }
                        chatGptConsentSaving = false
                    }
                }
            )
        }
        Text(
            text = "Friday does not access your ChatGPT account history or saved memories. External reasoning receives only the bounded task prompt and context selected for that task. Background ChatGPT reasoning and Builder use the same explicit background-consent switch. Builder additionally requires the direct plan-use OAuth permission, a verified public repository, and its normal task safety gates. OmniRoute is eligible only under its own subscription authorization and may be used as quota-only fallback. Friday’s everyday voice, cognition and continuity do not depend on this connection. Usage limits apply; no paid fallback is attempted.",
            style = FridayType.Label,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        if (chatGptConnected || chatGptSignedIn) {
            TextButton(
                enabled = !chatGptBusy,
                onClick = {
                    chatGptBackgroundConsent = false
                    chatGptBusy = true
                    chatGptStatus = "Revoking background external-resource consent and ChatGPT authorization…"
                    scope.launch {
                        val consentResult = withContext(Dispatchers.IO) {
                            runCatching { chatGptConsentStore.setEnabled(false) }
                        }
                        try {
                            chatGptStatus = chatGptAuth.disconnect()
                            if (consentResult.isFailure) {
                                chatGptStatus += " Background consent revocation could not be persisted; retry before reconnecting."
                            }
                        } catch (failure: Exception) {
                            chatGptStatus = "Local sign-out failed: ${failure.javaClass.simpleName}."
                        } finally {
                            chatGptConnected = withContext(Dispatchers.IO) { chatGptAuth.isConnected() }
                            chatGptSignedIn = withContext(Dispatchers.IO) { chatGptAuth.isSignedIn() }
                            chatGptAccountLabel = withContext(Dispatchers.IO) { chatGptAuth.accountLabel() }
                            chatGptBusy = false
                        }
                    }
                }
            ) { Text("Disconnect ChatGPT") }
        }
        Text(text = chatGptStatus, style = FridayType.Technical, modifier = Modifier.padding(bottom = 16.dp))

        }
        SettingsGroup("Friday Builder — OmniRoute", if (omniRouteConnected) "Inference key stored securely · subscription provider setup" else "Not configured · sign in inside Friday", omniRouteExpanded, { omniRouteExpanded = !omniRouteExpanded }) {
        SectionLabel("OMNIROUTE — MACHINE-SIDE BUILDER")
        Text(
            text = "OmniRoute must run inside Friday. This connection accepts only Friday's local loopback endpoint; no remote gateway or hosted OmniRoute server is supported. Friday creates and protects its management credential with Android Keystore, then stores an inference-only key restricted to auto/subscription. Provider sign-in stays inside Friday. No local-model, free/keyless, or paid API fallback is enabled.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Friday internal OmniRoute endpoint · ${OmniRouteCredentialStore.DEFAULT_BASE_URL}",
            style = FridayType.Technical,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        if (!omniRouteMfaRequired) {
            Button(
                enabled = !omniRouteBusy && !omniRouteTesting,
                onClick = {
                    omniRouteBusy = true
                    omniRouteStatus = "Starting Friday’s embedded OmniRoute runtime…"
                    scope.launch {
                        val ready = withContext(Dispatchers.IO) {
                            OmniRouteRuntimeService.start(context) &&
                                OmniRouteRuntimeService.awaitReady(context, 180_000L)
                        }
                        if (!ready) {
                            val detail = OmniRouteRuntimeService.lastError(context)
                            omniRouteStatus = if (detail.isNullOrBlank()) {
                                "Friday could not start its embedded OmniRoute runtime."
                            } else {
                                "Friday could not start its embedded OmniRoute runtime: $detail"
                            }
                            omniRouteBusy = false
                            return@launch
                        }
                        val password = withContext(Dispatchers.IO) {
                            OmniRouteRuntimeService.managementPassword(context)
                        }
                        val login = withContext(Dispatchers.IO) {
                            omniRouteManager.login(OmniRouteCredentialStore.DEFAULT_BASE_URL, password)
                        }
                        when (login) {
                            OmniRouteManagementLoginResult.Authenticated -> finishOmniRouteSignIn()
                            OmniRouteManagementLoginResult.MfaRequired -> {
                                omniRouteMfaRequired = true
                                omniRouteStatus = "OmniRoute requires two-factor verification. Enter the current code to continue."
                            }
                            is OmniRouteManagementLoginResult.Failed -> omniRouteStatus = login.message
                        }
                        omniRouteBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (omniRouteBusy) "Starting embedded OmniRoute…" else if (omniRouteConnected) "Start Friday’s OmniRoute and manage providers" else "Install and start OmniRoute inside Friday") }
        } else {
            OutlinedTextField(
                value = omniRouteMfaCode,
                onValueChange = { omniRouteMfaCode = it.trim().take(64) },
                label = { Text("Authenticator / recovery code") },
                singleLine = true,
                enabled = !omniRouteBusy,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = !omniRouteBusy && omniRouteMfaCode.isNotBlank(),
                onClick = {
                    omniRouteBusy = true
                    scope.launch {
                        val verified = withContext(Dispatchers.IO) {
                            omniRouteManager.completeMfa(omniRouteMfaCode)
                        }
                        when (verified) {
                            OmniRouteManagementLoginResult.Authenticated -> {
                                omniRouteMfaRequired = false
                                omniRouteMfaCode = ""
                                finishOmniRouteSignIn()
                            }
                            OmniRouteManagementLoginResult.MfaRequired -> omniRouteStatus = "OmniRoute still requires two-factor verification."
                            is OmniRouteManagementLoginResult.Failed -> {
                                omniRouteMfaRequired = false
                                omniRouteMfaCode = ""
                                omniRouteStatus = verified.message
                            }
                        }
                        omniRouteBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (omniRouteBusy) "Verifying…" else "Verify and continue") }
        }
        if (omniRouteDashboardCookies.isNotEmpty() && !omniRouteProviderSetupOpen) {
            TextButton(
                enabled = !omniRouteBusy && !omniRouteTesting,
                onClick = { omniRouteProviderSetupOpen = true }
            ) { Text("Continue subscription provider setup inside Friday") }
        }
        if (omniRouteProviderSetupOpen) {
            Text(
                text = "Sign in to an eligible provider using the embedded OmniRoute page. This browser view is contained in Friday; the management session remains in memory only and is cleared after a successful route test.",
                style = FridayType.Label,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            AndroidView(
                factory = { viewContext ->
                    OmniRouteEmbeddedBrowser(
                        context = viewContext,
                        baseUrl = OmniRouteCredentialStore.DEFAULT_BASE_URL,
                        cookies = omniRouteDashboardCookies
                    ).also { omniRouteWebViewContainer = it }
                },
                modifier = Modifier.fillMaxWidth().height(520.dp)
            )
            TextButton(
                enabled = !omniRouteTesting,
                onClick = {
                    omniRouteProviderSetupOpen = false
                    omniRouteWebViewContainer = null
                }
            ) { Text("Hide provider setup") }
        }
        Text(
            text = "The inference credential is separate from the management session. Friday protects the inference key and runtime secrets with separate Android Keystore-backed encryption; the live management session remains in memory only. The Builder sends engineering tasks to OmniRoute's auto/subscription route and refuses payment-required responses.",
            style = FridayType.Label,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        Button(
            enabled = omniRouteConnected && !omniRouteBusy && !omniRouteTesting,
            onClick = {
                omniRouteTesting = true
                omniRouteStatus = "Testing the subscription-only route with a small request…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        OmniRouteCloudProvider(omniRouteStore).generate(
                            "Return exactly this text and nothing else: FRIDAY_OMNIROUTE_CONNECTION_OK"
                        )
                    }
                    omniRouteStatus = when (result) {
                        is CloudResult.Success -> {
                            omniRouteProviderSetupOpen = false
                            omniRouteWebViewContainer = null
                            omniRouteDashboardCookies = emptyList()
                            omniRouteManager.clearSession()
                            CookieManager.getInstance().removeAllCookies {
                                CookieManager.getInstance().flush()
                            }
                            "OmniRoute subscription route verified · ${result.model ?: OmniRouteCloudProvider.SUBSCRIPTION_ONLY_MODEL} · input ${result.usage?.inputTokens ?: 0} tokens · output ${result.usage?.outputTokens ?: 0}. No billed or local-model fallback is enabled."
                        }
                        is CloudResult.Failure -> result.reason
                    }
                    omniRouteTesting = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (omniRouteTesting) "Testing OmniRoute…" else "Test subscription route") }
        if (omniRouteConnected) {
            TextButton(
                enabled = !omniRouteBusy && !omniRouteTesting,
                onClick = {
                    val keyId = omniRouteStore.readKeyId()
                    if (keyId != null && !omniRouteManager.isAuthenticated()) {
                        omniRouteStatus = "Sign in to OmniRoute above first. Friday must revoke its remote inference key before disconnecting."
                    } else {
                        omniRouteBusy = true
                        scope.launch {
                            val remoteRevoked = if (keyId == null) {
                                null
                            } else {
                                withContext(Dispatchers.IO) {
                                    omniRouteManager.revokeBuilderInferenceKey(keyId)
                                }
                            }
                            if (remoteRevoked == false) {
                                omniRouteStatus = "OmniRoute did not confirm remote key revocation. Friday kept the local credential."
                            } else {
                                val cleared = withContext(Dispatchers.IO) {
                                    runCatching { omniRouteStore.clear() }
                                }
                                if (cleared.isSuccess) {
                                    omniRouteConnected = false
                                    omniRouteDashboardCookies = emptyList()
                                    omniRouteProviderSetupOpen = false
                                    omniRouteWebViewContainer = null
                                    omniRouteManager.clearSession()
                                    OmniRouteRuntimeService.stop(context)
                                    CookieManager.getInstance().removeAllCookies {
                                        CookieManager.getInstance().flush()
                                    }
                                    omniRouteStatus = if (keyId == null) {
                                        "Legacy local credential removed. Its remote key was not managed by Friday and must be revoked in the embedded OmniRoute dashboard."
                                    } else {
                                        "Friday revoked the remote inference key and removed its local Android Keystore credential."
                                    }
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.wakeAfterResourceChange(context)
                                        }
                                    }
                                } else {
                                    omniRouteStatus = if (keyId == null) {
                                        "Local credential cleanup failed. The legacy remote key was not revoked."
                                    } else {
                                        "The remote key was revoked, but local credential cleanup failed. Builder requests will be rejected by OmniRoute."
                                    }
                                }
                            }
                            omniRouteBusy = false
                        }
                    }
                }
            ) { Text("Revoke and disconnect OmniRoute") }
        }
        Text(text = omniRouteStatus, style = FridayType.Technical, modifier = Modifier.padding(bottom = 16.dp))
        }
        SettingsGroup("Anthropic external reasoning", if (anthropicConfigured) "API key encrypted · ${anthropicModel}" else "Not connected · optional external reasoning resource", anthropicExpanded, { anthropicExpanded = !anthropicExpanded }) {
        SectionLabel("ANTHROPIC CLAUDE — EXTERNAL REASONING")
        Text(
            text = "Claude is an optional external reasoning resource for bounded research and explicitly authorized engineering tasks. It is not Friday’s everyday voice or cognition runtime; ordinary Presence, memory and continuity remain local and network-independent. Only the task prompt and context selected for that task are sent to Anthropic. Friday remains the individual; her local identity store, durable memory authority and phone-action permissions stay under Friday’s control. Claude receives no phone-control tools.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = anthropicKey,
            onValueChange = { anthropicKey = it },
            label = { Text("Anthropic API key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = anthropicModel,
            onValueChange = { anthropicModel = it.trim().take(120) },
            label = { Text("Claude model ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !anthropicBusy && anthropicKey.isNotBlank() && anthropicModel.isNotBlank(),
            onClick = {
                anthropicBusy = true
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching {
                            anthropicKeyStore.saveApiKey(anthropicKey)
                            check(anthropicPrefs.edit().putString("model_id", anthropicModel.trim()).commit()) {
                                "Could not save Claude model selection."
                            }
                        }
                    }
                    saved.onSuccess {
                        anthropicKey = ""
                        anthropicConfigured = true
                        anthropicStatus = "Claude credentials encrypted locally. Restart Friday to register Claude as an external reasoning resource for research tasks."
                    }.onFailure {
                        anthropicStatus = it.message ?: "Could not save Claude credentials."
                    }
                    anthropicBusy = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (anthropicBusy) "Saving securely…" else "Save Claude connection") }
        Button(
            enabled = anthropicConfigured && !anthropicTesting && !anthropicBusy,
            onClick = {
                anthropicTesting = true
                anthropicStatus = "Sending a small explicit Claude connectivity test…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        AnthropicMessagesProvider(
                            apiKeySource = anthropicKeyStore,
                            modelProvider = { anthropicModel }
                        ).generate("Return exactly this text and nothing else: FRIDAY_CLAUDE_CONNECTION_OK")
                    }
                    anthropicStatus = when (result) {
                        is CloudResult.Success -> "Claude responded · ${result.model ?: anthropicModel} · input ${result.usage?.inputTokens ?: 0} tokens · output ${result.usage?.outputTokens ?: 0} · cache write ${result.usage?.cacheCreationInputTokens ?: 0} · cache read ${result.usage?.cacheReadInputTokens ?: 0}. Request ${result.requestId ?: "not supplied"}."
                        is CloudResult.Failure -> result.reason
                    }
                    anthropicTesting = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (anthropicTesting) "Testing Claude…" else "Test Claude connection") }
        if (anthropicConfigured) {
            TextButton(
                enabled = !anthropicBusy && !anthropicTesting,
                onClick = {
                    anthropicBusy = true
                    scope.launch {
                        val removed = withContext(Dispatchers.IO) {
                            runCatching {
                                anthropicKeyStore.clear()
                                anthropicPrefs.edit().remove("model_id").commit()
                            }
                        }
                        anthropicConfigured = removed.getOrDefault(false).not()
                        anthropicStatus = if (removed.isSuccess) {
                            "Claude API key revoked and deleted from local secure storage."
                        } else {
                            "Claude credentials could not be fully revoked."
                        }
                        anthropicBusy = false
                    }
                }
            ) { Text("Revoke and delete Claude key") }
        }
        Text(
            text = "API billing is separate from a Claude web subscription unless Anthropic explicitly grants linked API credits. Check the Console billing route before use. Friday does not send background tasks automatically.",
            style = FridayType.Label,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        Text(text = anthropicStatus, style = FridayType.Technical, modifier = Modifier.padding(bottom = 16.dp))
        }
        SettingsGroup("Voice and device decisions", "Speech status and optional Jev decision support", personalExpanded, { personalExpanded = !personalExpanded }) {
        SectionLabel("VOICE")
        Text(
            text = "Voice input uses Android's system speech recognizer by default. Partial words appear while you speak; the final transcript enters Friday's normal cognition and reply flow.",
            style = FridayType.Label,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Advanced local voice", style = FridayType.Label)
                Text("Use FridayMic, Silero and Moonshine instead of Android system recognition.", style = FridayType.Technical)
            }
            Switch(
                checked = advancedLocalVoice,
                onCheckedChange = { enabled ->
                    advancedLocalVoice = enabled
                    VoiceInputSettings.setAdvancedLocalEnabled(context, enabled)
                },
                modifier = Modifier.testTag("friday_advanced_local_voice_toggle")
            )
        }
        Text(
            text = "Speech and TTS status: $speechStatus",
            style = FridayType.Technical,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("friday_voice_status")
        )
        Text(
            text = when {
                partialSpeechTranscript.isNotBlank() -> "Hearing: $partialSpeechTranscript"
                speechTranscript.isNotBlank() -> "Transcript: $speechTranscript"
                else -> "Transcript: waiting for speech"
            },
            style = FridayType.Technical,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("friday_listen_transcript")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { bodyCoordinator?.listenTest() },
                enabled = bodyCoordinator != null,
                modifier = Modifier.weight(1f).testTag("friday_listen_test_button")
            ) { Text("Listen test") }
            Button(
                onClick = { bodyCoordinator?.testSpeechOutput() },
                enabled = bodyCoordinator != null,
                modifier = Modifier.weight(1f).testTag("friday_speak_test_button")
            ) { Text("Speak test") }
        }
        Text("Live input level", style = FridayType.Technical, modifier = Modifier.padding(top = 8.dp))
        LinearProgressIndicator(
            progress = speechInputLevel,
            modifier = Modifier.fillMaxWidth().testTag("friday_listen_level_meter")
        )
        Text(
            text = "Attempt timeline: $listenTimeline",
            style = FridayType.Technical,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("friday_listen_timeline")
        )

        JevCredentialSection(context)

        }
        SettingsGroup("Phone access", "Accessibility and approved on-device actions", deviceExpanded, { deviceExpanded = !deviceExpanded }) {
        SectionLabel("PHONE CONTROL")
        Text(
            text = "Enable Android Accessibility only if you want Friday to perform approved on-screen actions. Android keeps this permission under your control.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (phoneControlConnected) "Accessibility enabled" else "Accessibility not enabled", style = FridayType.Technical)
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(if (phoneControlConnected) "Manage" else "Enable")
            }
        }


        }
        SettingsGroup("Friday runtime and capabilities", "Continuity, resource state, Shizuku and device services", runtimeExpanded, { runtimeExpanded = !runtimeExpanded }) {
        SectionLabel("OBJECTIVES AND DEVELOPMENT")
        Text(
            text = "Friday keeps the canonical objectives and evidence ledger locally. Work is tracked across the full plan; queued packets are not counted as completed work. Repository changes still require a configured, authorized development executor.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = objectiveExecutionStatus,
            style = FridayType.Technical,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        SectionLabel("LOCAL CONTINUITY")
        Text(
            text = "Friday keeps her identity, local memory and available on-device capabilities on this phone. Missing model assets, revoked permissions or Android resource limits can reduce individual capabilities. GitHub reporting is a separate owner-authorized channel; local continuity does not depend on it.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        SectionLabel("FRIDAY RUNTIME")
        Text(
            text = "Keep Friday's local continuity and background presence alive with an Android foreground service. Android still controls process scheduling; this is a persistence aid, not a way around force-stop or system policy.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Keep Friday alive", style = FridayType.Body)
                Text(
                    if (keepFridayAlive) "Setting: persistent runtime enabled" else "Setting: runtime starts only while the app is active",
                    style = FridayType.Technical
                )
                Text(
                    text = when {
                        runtimeServiceRunning && keepFridayAlive && runtimeMicrophoneActive ->
                            "Live status: foreground service confirmed running · microphone owned by Friday."
                        runtimeServiceRunning && keepFridayAlive ->
                            "Live status: foreground service confirmed running · microphone inactive."
                        runtimeServiceRunning ->
                            "Live status: service is still shutting down after the stop request."
                        keepFridayAlive ->
                            "Live status: service is not running; startup may be pending or Android may have blocked it."
                        else ->
                            "Live status: foreground service stopped."
                    },
                    style = FridayType.Technical
                )
            }
            Switch(
                checked = keepFridayAlive,
                modifier = Modifier.testTag("friday_runtime_toggle"),
                onCheckedChange = { enabled ->
                    runtimeStateRevision++
                    if (enabled) {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            keepFridayAlive = true
                            ai.friday.assistant.runtime.FridayRuntimeController.enable(context)
                            refreshRuntimeStatus(expectedRunning = true)
                        }
                    } else {
                        keepFridayAlive = false
                        ai.friday.assistant.runtime.FridayRuntimeController.disable(context)
                        refreshRuntimeStatus(expectedRunning = false)
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = FridayColors.CoreIdle)
            )
        }
        Text(
            text = if (batteryOptimizationIgnored) {
                "Battery optimization: Friday is exempt from Doze battery optimization."
            } else {
                "Battery optimization: Android may defer or stop background work. Exempt Friday below for better persistence."
            },
            style = FridayType.Technical,
            modifier = Modifier.padding(top = 6.dp)
        )
        Button(
            onClick = { ai.friday.assistant.runtime.FridayRuntimeController.openBatteryOptimizationSettings(context) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open battery optimization settings") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    scope.launch {
                        shizukuDozeStatus = runCatching {
                            ai.friday.assistant.ScreenBridge.setDozeWhitelist(true)
                                ?: "Shizuku service is not connected."
                        }.getOrElse { it.message ?: "Could not enable Doze exemption." }
                    }
                },
                enabled = shizukuStatus.startsWith("bound · verified Shizuku uid=")
            ) { Text("Shizuku: protect Friday") }
            TextButton(
                onClick = {
                    scope.launch {
                        shizukuDozeStatus = runCatching {
                            ai.friday.assistant.ScreenBridge.setDozeWhitelist(false)
                                ?: "Shizuku service is not connected."
                        }.getOrElse { it.message ?: "Could not remove Doze exemption." }
                    }
                },
                enabled = shizukuStatus.startsWith("bound · verified Shizuku uid=")
            ) { Text("Remove") }
        }
        Text(
            text = "Shizuku Doze status: $shizukuDozeStatus. This changes only Android's Device Idle whitelist for Friday; it cannot override force-stop or manufacturer task killers.",
            style = FridayType.Technical,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (runtimeStartFailure.isNotBlank()) {
            Text(
                text = "Last runtime start issue: $runtimeStartFailure. Open Friday to retry.",
                style = FridayType.Technical,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Text(
            text = "After reboot Friday restores her non-microphone core where Android permits. Microphone capture is resumed only after Friday is opened in the foreground with RECORD_AUDIO granted. Force-stop, some manufacturer task killers, permission revocation and thermal shutdown cannot be defeated by an app.",
            style = FridayType.Label,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
        )

        SectionLabel("DEVICE CAPABILITIES")
        Text(
            text = when {
                !shizukuAvailable -> "Shizuku is not running. Friday remains operational without it."
                !shizukuGranted -> "Shizuku is running; Friday has not been granted access yet."
                else -> "Shizuku permission is granted. Connect Friday's privileged device capability service."
            },
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = {
                when {
                    !shizukuAvailable -> {
                        shizukuRequestRunning = true
                        scope.launch(Dispatchers.IO) {
                            val outcome = runCatching {
                                ai.friday.assistant.ShizukuBridge.refresh()
                                if (ai.friday.assistant.ShizukuBridge.isAvailable.value) {
                                    "Shizuku is running. Friday refreshed its binder availability."
                                } else {
                                    "Shizuku is not running. Friday remains operational without it."
                                }
                            }.getOrElse { failure ->
                                "Shizuku connection check failed: " +
                                    (failure.message ?: failure.javaClass.simpleName)
                            }
                            withContext(Dispatchers.Main.immediate) {
                                shizukuSnapshot = outcome
                                shizukuRequestRunning = false
                            }
                        }
                    }
                    !shizukuGranted -> {
                        shizukuRequestRunning = true
                        scope.launch(Dispatchers.IO) {
                            try {
                                ai.friday.assistant.ShizukuBridge.requestPermission()
                            } finally {
                                withContext(Dispatchers.Main.immediate) {
                                    shizukuRequestRunning = false
                                }
                            }
                        }
                    }
                    else -> {
                        shizukuBindingRunning = true
                        shizukuSnapshot = "Connecting to Friday's verified Shizuku service…"
                        scope.launch {
                            try {
                                shizukuSnapshot = ai.friday.assistant.ScreenBridge.ensureVerifiedBinding(context)
                            } catch (failure: Exception) {
                                shizukuSnapshot = "Shizuku connection failed: ${failure.message ?: failure.javaClass.simpleName}"
                            } finally {
                                shizukuBindingRunning = false
                            }
                        }
                    }
                }
            },
            enabled = !shizukuBindingRunning && !shizukuRequestRunning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    shizukuBindingRunning -> "Connecting…"
                    shizukuRequestRunning -> "Checking Shizuku…"
                    !shizukuAvailable -> "Check Shizuku connection"
                    !shizukuGranted -> "Grant Friday Shizuku access"
                    else -> "Connect Friday to the phone"
                }
            )
        }
        Text(text = shizukuStatus, style = FridayType.Technical, modifier = Modifier.padding(vertical = 6.dp))
        Button(
            onClick = {
                shizukuDiagnosticsRunning = true
                shizukuSnapshot = "Reading bounded diagnostics from Friday's verified Shizuku service…"
                scope.launch {
                    try {
                        shizukuSnapshot = ai.friday.assistant.ScreenBridge.diagnosticsSnapshot()
                            ?: "Device diagnostics timed out or the service is not connected. Check the Shizuku connection and retry."
                    } catch (failure: Exception) {
                        shizukuSnapshot = "Device diagnostics failed: ${failure.message ?: failure.javaClass.simpleName}"
                    } finally {
                        shizukuDiagnosticsRunning = false
                    }
                }
            },
            enabled = shizukuStatus.startsWith("bound · verified Shizuku uid=") && !shizukuDiagnosticsRunning,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (shizukuDiagnosticsRunning) "Reading device diagnostics…" else "Read live device diagnostics") }
        if (shizukuSnapshot.isNotBlank()) {
            Text(text = shizukuSnapshot, style = FridayType.Technical, modifier = Modifier.padding(top = 6.dp))
        }
        Text(
            text = "Daemon survival test: run this once to save Friday's current Shizuku UserService identity. Then force-stop Friday from Android Settings (not just swipe it away), reopen Friday, and run the test again. A pass means the same remote daemon PID and instance token survived the main app's force-stop. Restarting Shizuku itself is expected to kill its UserService.",
            style = FridayType.Technical,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Button(
            onClick = {
                shizukuAcceptanceRunning = true
                shizukuAcceptanceReport = "Checking the existing daemon without creating it, verifying remote UID and daemon continuity, then running diagnostics and device-control checks. Android Settings may open during the final check."
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            ai.friday.assistant.android.ShizukuDeviceAcceptanceRunner().run(context)
                        }
                    }
                    shizukuAcceptanceReport = result.fold(
                        onSuccess = { it },
                        onFailure = { "Device acceptance failed: " + (it.message ?: it.javaClass.simpleName) }
                    )
                    shizukuAcceptanceRunning = false
                }
            },
            enabled = shizukuGranted && !shizukuAcceptanceRunning,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (shizukuAcceptanceRunning) "Running device acceptance…" else "Run Shizuku device acceptance") }
        if (shizukuAcceptanceReport.isNotBlank()) {
            Text(text = shizukuAcceptanceReport, style = FridayType.Technical, modifier = Modifier.padding(vertical = 6.dp))
        }

        }
        SettingsGroup("GitHub and advanced development", "GitHub token, repository access, REA repair, memory and Builder controls", developmentExpanded, { developmentExpanded = !developmentExpanded }) {
            var repositoryExpanded by remember { mutableStateOf(false) }
            var agentRelayExpanded by remember { mutableStateOf(false) }
            var reaExpanded by remember { mutableStateOf(false) }
            var memoryLabExpanded by remember { mutableStateOf(false) }
            SettingsGroup("GitHub repository and device reporting", "Fine-grained token, repository permissions and diagnostics", repositoryExpanded, { repositoryExpanded = !repositoryExpanded }) {
                GitHubDeviceReportingSection(context, actionTraceCount, githubCredentialStoreOverride, onGitHubCredentialSaved, onGitHubReadAccessCheck)
            }
            SettingsGroup("Friday agent collaboration", "Structured GPT task exchange and durable GitHub engineering records; private device data stays off GitHub", agentRelayExpanded, { agentRelayExpanded = !agentRelayExpanded }) {
                FridayAgentRelaySettingsSection(context)
            }
            SettingsGroup("Reverse engineering and repair", "REA investigations and controlled repair workflows", reaExpanded, { reaExpanded = !reaExpanded }) {
                ReaEngineeringSection(context)
            }
            SettingsGroup("Memory and application lab", "Recall controls and read-only installed-app analysis", memoryLabExpanded, { memoryLabExpanded = !memoryLabExpanded }) {
                MemoryRulesAndApplicationLabSection(context)
            }
        }

    }
}

@Composable
private fun SettingsGroup(
    title: String,
    description: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x1FFFFFFF), Color(0x0AFFFFFF), Color(0x12A7C8FF))
                ),
                shape
            )
            .border(1.dp, Color(0x2EFFFFFF), shape)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = FridayType.Body.copy(color = FridayColors.TextPrimary))
                Text(description, style = FridayType.Technical, modifier = Modifier.padding(top = 3.dp))
            }
            Text(if (expanded) "−" else "+", style = FridayType.Display.copy(fontSize = 24.sp))
        }
        if (expanded) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, style = FridayType.Label, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
}

private fun android.content.Context.findActivity(): Activity? {
    var current: android.content.Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}



private suspend fun scheduleAfterGitHubCredentialSaved(context: Context, autoReportConsent: Boolean) {
    ai.friday.assistant.bootstrap.host.HostBootstrapWorker.enqueue(context)
    ai.friday.assistant.model.storage.ResidentModelBootstrapWorker.enqueue(context)
    ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.wakeAfterResourceChange(context)
    if (autoReportConsent) {
        ai.friday.assistant.github.reporting.GitHubDeviceReportWorker.enqueue(context, "credential-saved")
    }
}

@Composable
private fun GitHubDeviceReportingSection(
    context: Context,
    actionTraceCount: Int,
    credentialStoreOverride: GitHubCredentialStore?,
    onCredentialSaved: suspend (Context, Boolean) -> Unit,
    onReadAccessCheck: suspend (String) -> String
) {
    val scope = rememberCoroutineScope()
    val githubCredentialStore = remember(context, credentialStoreOverride) {
        credentialStoreOverride ?: GitHubCredentialStore(context)
    }
    val githubPendingReportStore = remember(context) {
        ai.friday.assistant.github.reporting.GitHubPendingReportStore(context)
    }
    val githubDeviceReportConsentStore = remember(context) {
        ai.friday.assistant.github.reporting.GitHubDeviceReportConsentStore(context)
    }
    var githubToken by remember { mutableStateOf("") }
    var githubConfigured by remember { mutableStateOf(false) }
    var githubAutoReportConsent by remember { mutableStateOf(false) }
    var githubConsentSaving by remember { mutableStateOf(false) }
    var githubPendingReport by remember { mutableStateOf(false) }
    var githubDevelopmentStatus by remember { mutableStateOf("Repository read access has not been checked.") }
    var githubReportStatus by remember {
        mutableStateOf("GitHub repository credential is not configured. Builder cannot read source or publish candidate PRs.")
    }
    var githubBusy by remember { mutableStateOf(false) }
    var displayedActionTraceCount by remember { mutableIntStateOf(actionTraceCount) }
    var actionJournalStatus by remember { mutableStateOf("Local action journal status has not been changed.") }

    LaunchedEffect(context) {
        val snapshot = withContext(Dispatchers.IO) {
            Triple(
                githubCredentialStore.isConfigured(),
                githubDeviceReportConsentStore.isEnabled(),
                githubPendingReportStore.read() != null
            )
        }
        githubConfigured = snapshot.first
        githubAutoReportConsent = snapshot.second
        githubPendingReport = snapshot.third
        githubReportStatus = if (snapshot.first) {
            "GitHub repository credential is encrypted on this phone. Builder can use it for repository access; automatic device reporting remains separately consent-gated."
        } else {
            "GitHub repository credential is not configured. Builder cannot read source or publish candidate PRs."
        }
    }

    Column {
        SectionLabel("LIVE TEST ACTION JOURNAL")
        Text(
            text = "Friday records bounded phone-control attempts locally. The journal stores action categories, execution routes, outcomes and durations—not spoken requests, typed text, tap labels, screen contents or credentials.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "$displayedActionTraceCount action events currently stored on this phone.",
            style = FridayType.Technical,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Button(
            onClick = {
                githubBusy = true
                scope.launch {
                    val token = withContext(Dispatchers.IO) { githubCredentialStore.read() }
                    if (token == null) {
                        githubDevelopmentStatus = "Save a GitHub credential first."
                        githubBusy = false
                        return@launch
                    }
                    val result = runCatching {
                        withContext(Dispatchers.IO) { onReadAccessCheck(token) }
                    }
                    githubDevelopmentStatus = result.fold(
                        onSuccess = { it },
                        onFailure = { it.message ?: "GitHub development access check failed." }
                    )
                    githubBusy = false
                }
            },
            enabled = githubConfigured && !githubBusy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Verify GitHub repository read access") }
        Text(
            text = githubDevelopmentStatus,
            style = FridayType.Technical,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "This check is read-only. It verifies repository and canonical-plan read access only; it does not prove Contents, Pull requests, Issues or Actions write permissions, Checks or Commit statuses read permissions, or workflow dispatch. Friday validates each capability when the corresponding operation is attempted.",
            style = FridayType.Technical,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        SectionLabel("GITHUB REPOSITORY ACCESS — BUILDER + REPORTING")
        Text(
            text = "Create a fine-grained token limited to the mhw77655-hue/Friday repository, with Contents read/write, Pull requests read/write, Commit statuses read, Issues read/write, and Actions read/write (Metadata read is automatic). Actions read/write is required for Friday to dispatch and inspect her own REA MCP investigation workflow. This same repository credential powers Builder source reads, isolated candidate PR publication and CI checks, as well as REA investigations and optional sanitized device reports. Paste it here once. This is a manual fine-grained token connection, not GitHub OAuth sign-in. Friday encrypts it with Android Keystore. Automatic reporting is OFF by default and requires the separate consent switch below. If enabled, Friday submits bounded app/build identity, host capability states, sanitized crash frames and action categories after defined milestones. It never includes turn content, speech transcripts, typed content, screen text, notifications or the token. Reports create public GitHub issues/artifacts. Anyone can read them. Enable automatic reporting only if you accept this public disclosure.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic sanitized device reports", style = FridayType.Body)
                Text(
                    if (githubAutoReportConsent) "Enabled by owner consent; reports are sent to public GitHub issues after host and Builder milestones."
                    else "Off. Friday keeps reports local until you explicitly enable this.",
                    style = FridayType.Technical
                )
            }
            Switch(
                checked = githubAutoReportConsent,
                enabled = !githubConsentSaving,
                onCheckedChange = { enabled ->
                    githubConsentSaving = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                githubDeviceReportConsentStore.setEnabled(enabled)
                                if (enabled && githubConfigured) {
                                    ai.friday.assistant.github.reporting.GitHubDeviceReportWorker.enqueue(
                                        context, "owner-consent-enabled"
                                    )
                                }
                            }
                        }
                        result.onSuccess {
                            githubAutoReportConsent = enabled
                            githubReportStatus = if (enabled) {
                                "Automatic sanitized reporting enabled by your consent."
                            } else {
                                "Automatic device reporting disabled. Existing local pending reports remain local."
                            }
                        }.onFailure { failure ->
                            githubReportStatus = failure.message ?: "Reporting consent could not be saved."
                        }
                        githubConsentSaving = false
                    }
                }
            )
        }
        Button(
            onClick = {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/settings/personal-access-tokens/new")
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Create fine-grained GitHub token") }
        OutlinedTextField(
            value = githubToken,
            onValueChange = { githubToken = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Fine-grained GitHub token", style = FridayType.Body) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FridayColors.SurfaceHairline,
                unfocusedBorderColor = FridayColors.SurfaceHairline
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    val tokenToSave = githubToken
                    if (tokenToSave.isNotBlank()) scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { githubCredentialStore.save(tokenToSave) }
                        }
                        result.onSuccess {
                            githubConfigured = true
                            githubToken = ""
                            githubReportStatus = "Credential encrypted locally. Starting Friday's Builder queue…"
                            val queued = withContext(Dispatchers.IO) {
                                runCatching { onCredentialSaved(context, githubAutoReportConsent) }
                            }
                            githubReportStatus = if (queued.isSuccess) {
                                "Credential encrypted locally. Friday's Builder queue has been started."
                            } else {
                                "Credential saved, but Builder scheduling failed: ${queued.exceptionOrNull()?.javaClass?.simpleName ?: "unknown error"}."
                            }
                        }.onFailure {
                            githubReportStatus = it.message ?: "Credential could not be stored securely."
                        }
                    }
                },
                enabled = githubToken.isNotBlank()
            ) { Text("Save GitHub credential") }
            TextButton(
                enabled = !githubConsentSaving && !githubBusy,
                onClick = {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                githubDeviceReportConsentStore.setEnabled(false)
                                githubCredentialStore.clear()
                            }
                        }
                        result.onSuccess {
                            githubAutoReportConsent = false
                            githubConfigured = false
                            githubToken = ""
                            githubReportStatus = "GitHub credential and automatic-reporting consent removed from this phone. Pending evidence remains local."
                        }.onFailure { failure ->
                            githubReportStatus = "Credential removal failed: ${failure.javaClass.simpleName}. Existing credentials were not intentionally discarded."
                        }
                    }
                }
            ) { Text("Remove") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    githubBusy = true
                    scope.launch {
                        val token = withContext(Dispatchers.IO) { githubCredentialStore.read() }
                        if (token == null) {
                            githubReportStatus = "Save a GitHub credential first."
                            githubBusy = false
                            return@launch
                        }
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                FridayGitHubReportClient(token).verifyRepositoryAccess()
                            }
                        }
                        githubReportStatus = result.fold(
                            onSuccess = { it },
                            onFailure = { it.message ?: "GitHub access verification failed." }
                        )
                        githubBusy = false
                    }
                },
                enabled = githubConfigured && !githubBusy
            ) { Text("Verify access") }
            Button(
                onClick = {
                    githubBusy = true
                    githubReportStatus = "Preparing and uploading the sanitized device report…"
                    scope.launch {
                        val token = withContext(Dispatchers.IO) { githubCredentialStore.read() }
                        if (token == null) {
                            githubReportStatus = "Save a GitHub credential first."
                            githubBusy = false
                            return@launch
                        }
                        val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    val report = githubPendingReportStore.read()
                                        ?: ai.friday.assistant.diagnostics.PhoneActionDiagnostics.exportJson(context)
                                            .also(githubPendingReportStore::save)
                                    val issueUrl = FridayGitHubReportClient(token).submitDeviceReport(report)
                                    githubPendingReportStore.clear()
                                    issueUrl
                                }
                            }
                            githubPendingReport = githubPendingReportStore.read() != null
                            githubReportStatus = result.fold(
                                onSuccess = { "Report uploaded successfully: $it" },
                                onFailure = { it.message ?: "GitHub report upload failed. If a report was prepared, Friday kept the exact payload for retry." }
                            )
                        githubBusy = false
                    }
                },
                enabled = githubConfigured && !githubBusy
            ) { Text(if (githubBusy) "Working…" else if (githubPendingReport) "Retry pending report" else "Upload device report") }
        }
        if (githubPendingReport && !githubBusy) {
            TextButton(
                onClick = {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { githubPendingReportStore.clear() }
                        }
                        result.onSuccess {
                            githubPendingReport = false
                            githubReportStatus = "Pending report discarded. The next upload will capture a fresh snapshot."
                        }.onFailure { failure ->
                            githubReportStatus = "Pending report could not be discarded: ${failure.javaClass.simpleName}."
                        }
                    }
                }
            ) { Text("Discard pending report and capture a fresh one") }
        }
        Text(
            text = githubReportStatus,
            style = FridayType.Technical,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        TextButton(
            onClick = {
                actionJournalStatus = "Clearing local action journal…"
                scope.launch {
                    val cleared = withContext(Dispatchers.IO) {
                        runCatching {
                            ai.friday.assistant.diagnostics.PhoneActionDiagnostics.clearAndAwait()
                        }
                    }
                    // Compose state and Android UI feedback are always updated
                    // on Main after the journal's background executor completes.
                    withContext(Dispatchers.Main.immediate) {
                        if (cleared.isSuccess) {
                            displayedActionTraceCount = 0
                            actionJournalStatus = "Local action journal cleared."
                        } else {
                            actionJournalStatus = "Could not clear the local journal. Existing evidence was preserved."
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Clear local journal") }
        Text(
            text = actionJournalStatus,
            style = FridayType.Technical,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun MemoryRulesAndApplicationLabSection(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var recallLimit by remember { mutableStateOf(prefs.getString(KEY_RECALL_LIMIT, "") ?: "") }
    val traceCapturePreference = remember(context) { TurnTraceCapturePreference(context) }
    var turnTraceCaptureEnabled by remember { mutableStateOf(traceCapturePreference.isEnabled()) }
    var installedApps by remember { mutableStateOf<List<InstalledApplicationTarget>>(emptyList()) }
    var applicationLabStatus by remember { mutableStateOf("No application has been analyzed yet.") }
    var applicationLabReport by remember { mutableStateOf("") }
    var analyzingPackage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column {
        SectionLabel("MEMORY RULES")
        OutlinedTextField(
            value = recallLimit,
            onValueChange = {
                recallLimit = it
                prefs.edit().putString(KEY_RECALL_LIMIT, it).apply()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Recall limit", style = FridayType.Body) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FridayColors.SurfaceHairline,
                unfocusedBorderColor = FridayColors.SurfaceHairline
            )
        )

        SectionLabel("MODEL EXPERIENCE CAPTURE")
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Record local turn traces", style = FridayType.Body)
                Text(
                    "Off by default. When enabled, Friday records observable turn inputs, retrieved-memory references, prompt sections, available outputs and timings in private local storage. This is not hidden chain-of-thought and is never uploaded automatically. Turning it off stops future capture; it does not erase traces already recorded.",
                    style = FridayType.Technical
                )
            }
            Switch(
                checked = turnTraceCaptureEnabled,
                onCheckedChange = { enabled ->
                    traceCapturePreference.setEnabled(enabled)
                    turnTraceCaptureEnabled = enabled
                    ai.friday.assistant.FridayEngine.turnTraceStore?.setEnabled(enabled)
                },
                modifier = Modifier.testTag("friday_turn_trace_capture_toggle")
            )
        }

        SectionLabel("APPLICATION INTELLIGENCE LAB")
        Text(
            text = "Choose an installed launcher app. Friday performs a read-only APK structure analysis; it does not access the app's private data or modify the selected app.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = {
                scope.launch {
                    applicationLabStatus = "Discovering installed launcher applications…"
                    val result = withContext(Dispatchers.IO) {
                        runCatching { InstalledApplicationCatalog.list(context) }
                    }
                    result.onSuccess { apps ->
                        installedApps = apps
                        applicationLabStatus = if (apps.isEmpty()) {
                            "Android did not expose any other launcher applications to Friday."
                        } else {
                            "Found ${apps.size} selectable applications."
                        }
                    }.onFailure { failure ->
                        applicationLabStatus = "Application discovery failed: ${failure.message?.take(160) ?: failure.javaClass.simpleName}"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Scan installed applications") }
        Text(applicationLabStatus, style = FridayType.Technical, modifier = Modifier.padding(vertical = 6.dp))
        installedApps.forEach { target ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(target.label, style = FridayType.Body)
                    Text(target.packageName, style = FridayType.Technical)
                }
                TextButton(
                    enabled = analyzingPackage == null,
                    onClick = {
                        scope.launch {
                            analyzingPackage = target.packageName
                            applicationLabStatus = "Analyzing ${target.label}…"
                            applicationLabReport = ""
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val report = InstalledApkAnalyzer(context).analyze(target)
                                    val saved = ApplicationKnowledgeStore(context).persist(report)
                                    report to saved
                                }
                            }
                            result.onSuccess { (report, savedFile) ->
                                applicationLabReport = report.toJson().toString(2)
                                applicationLabStatus = "Analysis saved as ${savedFile.name}. No target code was executed."
                            }.onFailure { failure ->
                                applicationLabStatus = "Analysis failed for ${target.label}: ${failure.message?.take(180) ?: failure.javaClass.simpleName}"
                            }
                            analyzingPackage = null
                        }
                    }
                ) { Text(if (analyzingPackage == target.packageName) "Analyzing…" else "Analyze") }
            }
        }
        if (applicationLabReport.isNotBlank()) {
            Text(applicationLabReport, style = FridayType.Technical, modifier = Modifier.padding(top = 8.dp))
        }
    }
}


@Composable
private fun JevCredentialSection(context: Context) {
    val scope = rememberCoroutineScope()
    var jevApiKey by remember { mutableStateOf("") }
    var jevStatus by remember { mutableStateOf("Checking Jev credential status…") }
    var jevStatusRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(context) {
        val revisionAtStart = jevStatusRevision
        val configured = withContext(Dispatchers.IO) {
            ai.friday.assistant.voice.JevApiKeyStore(context).read() != null
        }
        // Return to Android's actual main dispatcher before touching Compose
        // state. The composition/test frame dispatcher is not a substitute for
        // the ViewRoot's UI thread after an IO suspension.
        withContext(Dispatchers.Main.immediate) {
            // An initial disk read must never overwrite a newer owner action.
            if (revisionAtStart == jevStatusRevision) {
                jevStatus = if (configured) {
                    "Jev credential stored securely; decision calls require internet."
                } else {
                    "Jev not configured — Friday continues with local deterministic command handling."
                }
            }
        }
    }

    Column {
        SectionLabel("JEV DEVICE-DECISION ENGINE")
        Text(
            text = "Optional TypeSafe Jev cloud decision support. Friday's local command layer handles bounded actions; an optional local model may help form more complex phone-action plans. A redacted proposed action and risk tier may be sent to Jev for review. Screen snapshots and literal text-entry payloads stay on-device. Jev cannot execute actions or grant permissions; consequential actions still require Friday's confirmation. The key is encrypted with Android Keystore.",
            style = FridayType.Label,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = jevApiKey,
            onValueChange = { jevApiKey = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("TypeSafe API key", style = FridayType.Body) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FridayColors.SurfaceHairline,
                unfocusedBorderColor = FridayColors.SurfaceHairline
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    val key = jevApiKey
                    if (key.isNotBlank()) {
                        val operationRevision = ++jevStatusRevision
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { ai.friday.assistant.voice.JevApiKeyStore(context).save(key) }
                            }
                            withContext(Dispatchers.Main.immediate) {
                                if (operationRevision == jevStatusRevision) {
                                    result.onSuccess {
                                        jevApiKey = ""
                                        jevStatus = "Jev credential stored securely; decision calls require internet."
                                    }.onFailure { failure ->
                                        jevStatus = "Jev credential was not saved: " +
                                            (failure.message?.take(180) ?: failure.javaClass.simpleName)
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = jevApiKey.isNotBlank()
            ) { Text("Save Jev key") }
            TextButton(onClick = {
                val operationRevision = ++jevStatusRevision
                jevStatus = "Removing Jev credential…"
                scope.launch {
                    val result = runCatching {
                        // Keystore deletion is a local blocking operation. Do
                        // not time it out and then report failure while the
                        // underlying IO operation continues and removes the key.
                        withContext(Dispatchers.IO) {
                            ai.friday.assistant.voice.JevApiKeyStore(context).clear()
                        }
                    }
                    // Explicitly return to Android's main thread before
                    // publishing Compose state. This also keeps UI updates
                    // correct if the caller's coroutine context is replaced
                    // by a test or host dispatcher.
                    withContext(Dispatchers.Main.immediate) {
                        if (operationRevision == jevStatusRevision) {
                            result.onSuccess {
                                jevApiKey = ""
                                jevStatus = "Jev credential removed. Friday continues with local deterministic command handling."
                            }.onFailure { failure ->
                                jevStatus = "Jev credential could not be removed: " +
                                    (failure.message?.take(180) ?: failure.javaClass.simpleName)
                            }
                        }
                    }
                }
            }) { Text("Remove key") }
        }
        Text(text = jevStatus, style = FridayType.Technical)
    }
}

@Composable
private fun ReaEngineeringSection(context: Context) {
    val coordinator = remember(context) { ReaInvestigationCoordinator(context) }
    val scope = rememberCoroutineScope()
    var snapshot by remember(context) { mutableStateOf(coordinator.current()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("REA has not been dispatched from Friday yet.") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Friday REA engineering", style = FridayType.Body)
        Text(
            "Friday can now dispatch the pinned upstream Reverse Engineer Anything MCP workflow herself. GitHub Actions runs it on an isolated cloud runner; the run continues if Friday is closed, and she can retrieve its evidence when reopened.",
            style = FridayType.Technical
        )
        Button(
            onClick = {
                busy = true
                message = "Dispatching Friday's REA MCP investigation…"
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { coordinator.start() }
                    }
                    result.onSuccess {
                        snapshot = it
                        message = "REA workflow dispatched. Friday can continue working while GitHub Actions investigates the pinned Android targets."
                    }.onFailure {
                        message = "REA dispatch failed: ${it.message ?: it.javaClass.simpleName}. Check that the saved repository token has Actions read/write."
                    }
                    busy = false
                }
            },
            enabled = !busy && snapshot?.status !in setOf("dispatched", "queued", "in_progress"),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Starting REA…" else "Start REA investigation") }

        Button(
            onClick = {
                busy = true
                message = "Checking GitHub Actions and retrieving available REA evidence…"
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { coordinator.refresh() }
                    }
                    result.onSuccess {
                        snapshot = it
                        message = when {
                            it == null -> "No saved REA investigation exists yet."
                            it.status == "completed" && it.conclusion == "success" && it.summary != null ->
                                "REA completed successfully. Friday retrieved the investigation summary."
                            it.status == "completed" && it.conclusion == "success" ->
                                "REA completed successfully, but the evidence artifact is not available yet. Retry refresh."
                            it.status == "completed" ->
                                "REA finished with conclusion: ${it.conclusion ?: "unknown"}. Inspect the run and evidence."
                            else -> "REA workflow status: ${it.status}. The cloud investigation is still running or queued."
                        }
                    }.onFailure {
                        message = "REA status check failed: ${it.message ?: it.javaClass.simpleName}"
                    }
                    busy = false
                }
            },
            enabled = !busy && snapshot != null,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Checking REA…" else "Refresh REA status and evidence") }

        Text(message, style = FridayType.Technical)
        snapshot?.let { state ->
            Text("Investigation: ${state.investigationId}", style = FridayType.Technical)
            Text("GitHub Actions: ${state.status} / ${state.conclusion ?: "pending"}", style = FridayType.Technical)
            state.url?.let { Text("Run: $it", style = FridayType.Technical) }
            val targetCount = runCatching {
                JSONObject(state.summary.orEmpty()).optJSONArray("targets")?.length()
            }.getOrNull()
            if (targetCount != null) {
                Text("Android artifacts inspected by REA: $targetCount", style = FridayType.Technical)
            }
        }
    }
}

