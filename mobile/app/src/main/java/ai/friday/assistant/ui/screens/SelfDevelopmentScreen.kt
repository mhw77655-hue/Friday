package ai.friday.assistant.ui.screens

import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanAuth
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore
import ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import ai.friday.assistant.model.ModelTier
import ai.friday.assistant.update.FridayUpdateStateStore
import android.content.Context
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

private data class SelfDevelopmentSnapshot(
    val currentVersion: String,
    val sourceRevision: String,
    val planSourceRevision: String,
    val canonicalPlanVerified: Boolean,
    val objectiveCount: Int,
    val taskCount: Int,
    val completedTaskCount: Int,
    val staleTaskCount: Int,
    val unassignedTaskCount: Int,
    val phasesNeedingReassessment: Int,
    val residentModelAvailable: Boolean,
    val chatGptConnected: Boolean,
    val backgroundConsent: Boolean,
    val repositoryCredentialConfigured: Boolean,
    val workerStates: List<String>,
    val stagedUpdateVersion: String?,
    val blockers: List<String>
) {
    val canStart: Boolean get() = blockers.isEmpty()
}

@Composable
fun SelfDevelopmentScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<SelfDevelopmentSnapshot?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    var showReleaseConfirmation by remember { mutableStateOf(false) }
    var releaseBuildBusy by remember { mutableStateOf(false) }
    var releaseBuildStatus by remember { mutableStateOf("No release build has been requested from this screen.") }
    var message by remember { mutableStateOf("Reading Friday's on-device development state…") }

    suspend fun refresh() {
        refreshing = true
        val result = withContext(Dispatchers.IO) { readSelfDevelopmentSnapshot(context) }
        snapshot = result
        message = if (result.canStart) {
            "The phone-side Builder has the prerequisites to start or resume its work queue."
        } else {
            "The phone-side Builder is safely paused until the listed prerequisites are satisfied."
        }
        refreshing = false
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Friday's development", style = ai.friday.assistant.ui.theme.FridayType.Display)
        Text(
            "Friday on this phone owns the development intent, local evidence, permissions and approval gates. Build workers are replaceable resources; they do not own Friday or authorize their own releases.",
            style = ai.friday.assistant.ui.theme.FridayType.Body
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ai.friday.assistant.ui.theme.FridayColors.SurfacePanel)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Installed Friday", style = ai.friday.assistant.ui.theme.FridayType.Label)
                Text("Version: ${snapshot?.currentVersion ?: BuildConfig.VERSION_NAME}")
                Text("Installed source revision: ${snapshot?.sourceRevision ?: BuildConfig.SOURCE_REVISION}")
                Text("Plan source revision: ${snapshot?.planSourceRevision ?: "unknown"}")
                Text(
                    if (snapshot?.canonicalPlanVerified == true) "Canonical development plan: integrity verified"
                    else "Canonical development plan: missing or integrity not verified"
                )
                if (snapshot != null) {
                    Text("Objectives: ${snapshot!!.objectiveCount} · tasks: ${snapshot!!.taskCount} · completed records: ${snapshot!!.completedTaskCount}")
                    Text("Stale tasks: ${snapshot!!.staleTaskCount} · unassigned tasks: ${snapshot!!.unassignedTaskCount} · phases needing reassessment: ${snapshot!!.phasesNeedingReassessment}")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ai.friday.assistant.ui.theme.FridayColors.SurfacePanel)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Execution prerequisites", style = ai.friday.assistant.ui.theme.FridayType.Label)
                StatusLine("Resident model tier available (not proof it is loaded)", snapshot?.residentModelAvailable)
                StatusLine("ChatGPT Plan credentials connected", snapshot?.chatGptConnected)
                StatusLine("Background ChatGPT use explicitly authorized", snapshot?.backgroundConsent)
                StatusLine("Repository credential stored (access not yet validated)", snapshot?.repositoryCredentialConfigured)
                if (snapshot?.blockers?.isNotEmpty() == true) {
                    Text("Blocked by", style = ai.friday.assistant.ui.theme.FridayType.Label)
                    snapshot!!.blockers.forEach { Text("• $it") }
                } else if (snapshot != null) {
                    Text("Local preflight checks pass. Repository access and remote execution are still verified when work starts.")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ai.friday.assistant.ui.theme.FridayColors.SurfacePanel)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Build and verification", style = ai.friday.assistant.ui.theme.FridayType.Label)
                Text(
                    "Friday's on-device queue selects and tracks bounded work. A resident model is preferred; an explicitly authorized remote model may be used as a replaceable reasoning resource. GitHub CI currently compiles and tests Android candidates in isolated workers; this APK does not yet contain the full Android SDK/NDK toolchain for local APK compilation. Friday remains the authority for work selection, approval and verification, and a measured local build lane can be added later. The remote compiler is replaceable, not the owner of Friday.",
                    style = ai.friday.assistant.ui.theme.FridayType.Body
                )
                Text(
                    "Worker state: ${snapshot?.workerStates?.joinToString().takeUnless { it.isNullOrBlank() } ?: "not yet observed"}"
                )
                Button(
                    onClick = {
                        scope.launch {
                            starting = true
                            message = "Friday is scheduling her on-device development queue…"
                            withContext(Dispatchers.IO) { ObjectiveExecutionWorker.enqueue(context) }
                            refresh()
                            starting = false
                        }
                    },
                    enabled = snapshot?.canStart == true && !starting && !refreshing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (starting) "Scheduling…" else "Start / resume Friday's build cycle")
                }
                Text(message, style = ai.friday.assistant.ui.theme.FridayType.Technical)
                if (snapshot?.repositoryCredentialConfigured == true) {
                    OutlinedButton(
                        onClick = { showReleaseConfirmation = true },
                        enabled = !releaseBuildBusy && !refreshing,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (releaseBuildBusy) "Preparing signed release…" else "Build signed update from verified main") }
                    Text(releaseBuildStatus, style = ai.friday.assistant.ui.theme.FridayType.Technical)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ai.friday.assistant.ui.theme.FridayColors.SurfacePanel)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Self-update", style = ai.friday.assistant.ui.theme.FridayType.Label)
                val staged = snapshot?.stagedUpdateVersion
                Text(
                    if (staged != null) {
                        "Verified update staged: Friday $staged. Review and install it through Android's package installer."
                    } else {
                        "No verified update is currently staged. Friday's updater checks release identity, version, APK digest and signing certificate before installation."
                    }
                )
                OutlinedButton(
                    onClick = { onNavigate("settings") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (staged != null) "Review and install verified update" else "Open update controls") }
            }
        }

        OutlinedButton(
            onClick = { onNavigate("settings") },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open development and connection setup") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { onNavigate("task_inbox") }, modifier = Modifier.weight(1f)) {
                Text("Task inbox")
            }
            OutlinedButton(onClick = { onNavigate("approvals") }, modifier = Modifier.weight(1f)) {
                Text("Approvals")
            }
        }
        OutlinedButton(
            onClick = { scope.launch { refresh() } },
            enabled = !refreshing && !starting,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (refreshing) "Refreshing…" else "Refresh on-device evidence") }
        Spacer(Modifier.height(12.dp))
    }

    if (showReleaseConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!releaseBuildBusy) showReleaseConfirmation = false },
            title = { Text("Build and publish a signed Friday update?") },
            text = {
                Text(
                    "Friday will request her fixed production-release workflow against the exact current main commit. Before dispatch, she verifies that the stored credential belongs to the repository owner and that all required CI checks for that commit passed. This can publish a public signed release. It does not merge a candidate or install the APK. Android installation remains a separate step."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !releaseBuildBusy,
                    onClick = {
                        showReleaseConfirmation = false
                        releaseBuildBusy = true
                        releaseBuildStatus = "Checking owner identity and exact-main CI before dispatch…"
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    val token = GitHubCredentialStore(context).read()
                                        ?: error("Friday's repository credential is not configured.")
                                    GitHubDevelopmentRepositoryClient(token)
                                        .dispatchSignedReleaseBuild(ownerConfirmed = true)
                                }
                            }
                            releaseBuildStatus = result.fold(
                                onSuccess = { dispatch ->
                                    "Dispatch accepted for main ${dispatch.mainCommitSha.take(12)} after ${dispatch.verifiedChecks} successful checks. The signed build, signer verification and release publication are still pending."
                                },
                                onFailure = { failure ->
                                    "No release was dispatched: ${failure.message ?: failure.javaClass.simpleName}"
                                }
                            )
                            releaseBuildBusy = false
                            refresh()
                        }
                    }
                ) { Text("Authorize signed release build") }
            },
            dismissButton = {
                TextButton(
                    enabled = !releaseBuildBusy,
                    onClick = { showReleaseConfirmation = false }
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatusLine(label: String, value: Boolean?) {
    val status = when (value) {
        true -> "READY"
        false -> "NOT READY"
        null -> "UNKNOWN"
    }
    Text("$label: $status", style = ai.friday.assistant.ui.theme.FridayType.Technical)
}

private fun readSelfDevelopmentSnapshot(context: Context): SelfDevelopmentSnapshot {
    val planDirectory = File(context.filesDir, "friday-development/plan")
    val planFile = File(planDirectory, "canonical-delivery-plan.md")
    val metadataFile = File(planDirectory, "objective-ledger.json")
    var planVerified = false
    var objectiveCount = 0
    var taskCount = 0
    var completedTaskCount = 0
    var staleTaskCount = 0
    var unassignedTaskCount = 0
    var phasesNeedingReassessment = 0
    var planSourceRevision = "unknown"
    runCatching {
        if (planFile.isFile && metadataFile.isFile) {
            val plan = planFile.readText(Charsets.UTF_8)
            val metadata = JSONObject(metadataFile.readText(Charsets.UTF_8))
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(plan.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            planVerified = metadata.optInt("schema_version") == 1 &&
                metadata.optString("content_sha256").equals(digest, ignoreCase = true)
            planSourceRevision = metadata.optString("source_revision_at_install", "unknown")
            val ledgerFile = File(planDirectory, "execution-ledger.json")
            if (ledgerFile.isFile) {
                val ledger = JSONObject(ledgerFile.readText(Charsets.UTF_8))
                objectiveCount = ledger.optJSONArray("objectives")?.length() ?: 0
                val tasks = ledger.optJSONArray("tasks")
                taskCount = tasks?.length() ?: 0
                if (tasks != null) {
                    for (index in 0 until tasks.length()) {
                        val task = tasks.optJSONObject(index) ?: continue
                        when (task.optString("status")) {
                            "COMPLETED" -> completedTaskCount++
                            "STALE_PLAN_CHANGED", "REASSESSMENT_REQUIRED" -> staleTaskCount++
                        }
                        if (task.optString("executor") == "NOT_ASSIGNED") unassignedTaskCount++
                    }
                }
                val phases = ledger.optJSONArray("phases")
                if (phases != null) {
                    for (index in 0 until phases.length()) {
                        val phase = phases.optJSONObject(index) ?: continue
                        if (phase.optString("status") in setOf("STALE_PLAN_CHANGED", "REASSESSMENT_REQUIRED")) {
                            phasesNeedingReassessment++
                        }
                    }
                }
            }
        }
    }

    val residentAvailable = runCatching {
        FridayEngine.modelManager?.isTierAvailable(ModelTier.RESIDENT) == true
    }.getOrDefault(false)
    val chatGptConnected = runCatching { ChatGPTPlanAuth(context).isConnected() }.getOrDefault(false)
    val backgroundConsent = runCatching {
        ChatGPTPlanBackgroundConsentStore(context).isEnabled()
    }.getOrDefault(false)
    val githubConfigured = runCatching { GitHubCredentialStore(context).read() != null }.getOrDefault(false)

    val infos = runCatching {
        val manager = WorkManager.getInstance(context)
        manager.getWorkInfosForUniqueWork(ObjectiveExecutionWorker.UNIQUE_INITIAL_WORK).get() +
            manager.getWorkInfosForUniqueWork(ObjectiveExecutionWorker.UNIQUE_PERIODIC_WORK).get() +
            manager.getWorkInfosByTag("friday-objective-decomposition").get()
    }.getOrDefault(emptyList())
    val workerStates = infos.distinctBy { it.id }.map { info ->
        "${info.state.name.lowercase()} (${info.tags.firstOrNull { tag -> tag.startsWith("friday-objective") } ?: "Builder"})"
    }.take(8)

    val blockers = buildList {
        if (!planVerified) add("canonical development plan is missing or its integrity ledger does not match")
        if (!githubConfigured) add("Friday's repository credential is not configured")
        if (!residentAvailable && !(chatGptConnected && backgroundConsent)) {
            add("no resident Builder model, and no connected ChatGPT plan with explicit background-use consent")
        }
    }

    val stagedVersion = runCatching {
        FridayUpdateStateStore(context).loadStaged()?.release?.versionName
    }.getOrNull()

    return SelfDevelopmentSnapshot(
        currentVersion = BuildConfig.VERSION_NAME,
        sourceRevision = BuildConfig.SOURCE_REVISION,
        planSourceRevision = planSourceRevision,
        canonicalPlanVerified = planVerified,
        objectiveCount = objectiveCount,
        taskCount = taskCount,
        completedTaskCount = completedTaskCount,
        staleTaskCount = staleTaskCount,
        unassignedTaskCount = unassignedTaskCount,
        phasesNeedingReassessment = phasesNeedingReassessment,
        residentModelAvailable = residentAvailable,
        chatGptConnected = chatGptConnected,
        backgroundConsent = backgroundConsent,
        repositoryCredentialConfigured = githubConfigured,
        workerStates = workerStates,
        stagedUpdateVersion = stagedVersion,
        blockers = blockers
    )
}
