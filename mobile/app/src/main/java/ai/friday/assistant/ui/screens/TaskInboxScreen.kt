package ai.friday.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.Instant
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.bootstrap.plan.ObjectiveTaskApprovalCoordinator
import ai.friday.assistant.inbox.InboxTask
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import ai.friday.assistant.inbox.TaskEntry
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType

/**
 * Task Inbox Screen — displays queued tasks and their local handling state.
 * Wired to the LocalTaskInbox backend.
 */
@Composable
fun TaskInboxScreen(
    taskInbox: LocalTaskInbox,
    onNavigate: (String) -> Unit
) {
    val inboxTasks by taskInbox.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks = remember(inboxTasks) {
        inboxTasks.filter {
            it.status == InboxTaskStatus.PENDING ||
                it.status == InboxTaskStatus.RUNNING ||
                it.status == InboxTaskStatus.WAITING_APPROVAL ||
                (it.status == InboxTaskStatus.COMPLETED &&
                    ((it.source == "chatgpt-cloud" && it.capability == "review_external_agent_proposal") ||
                        (it.source == "friday-builder" && it.capability == "review_builder_task"))) ||
                (it.status == InboxTaskStatus.FAILED &&
                    it.source == "friday-builder" &&
                    it.capability == "review_builder_task")
        }
    }
    val openTaskCount = remember(inboxTasks) {
        inboxTasks.count {
            it.status == InboxTaskStatus.PENDING ||
                it.status == InboxTaskStatus.RUNNING ||
                it.status == InboxTaskStatus.WAITING_APPROVAL
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .padding(16.dp)
    ) {
        Text(
            text = "TASK INBOX",
            style = FridayType.Label
        )

        Text(
            text = "${openTaskCount} open · ${tasks.size} shown",
            style = FridayType.Body.copy(fontSize = 14.sp),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Inbox status describes local task handling or review; it is not proof that a code change was merged, released or installed.",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary),
            modifier = Modifier.testTag("task-inbox-status-scope").padding(bottom = 12.dp)
        )

        LazyColumn(
            modifier = Modifier.testTag("task-inbox-list")
        ) {
            items(tasks, key = { it.id }) { task ->
                Column {
                    TaskRow(task = TaskEntry.from(task), onNavigate = onNavigate)
                    when {
                        task.source == "chatgpt-cloud" &&
                            task.capability == "review_external_agent_proposal" -> {
                            if (task.status == InboxTaskStatus.WAITING_APPROVAL) {
                                ExternalProposalReviewCard(task = task, taskInbox = taskInbox)
                            } else if (task.status == InboxTaskStatus.COMPLETED) {
                                ExternalProposalOutcomeCard(task = task)
                            }
                        }
                        task.source == "friday-builder" &&
                            task.capability == "review_builder_task" -> {
                            if (task.status == InboxTaskStatus.WAITING_APPROVAL) {
                                BuilderTaskApprovalCard(task = task, taskInbox = taskInbox)
                            } else {
                                BuilderTaskApprovalOutcomeCard(task = task)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun BuilderTaskApprovalCard(task: InboxTask, taskInbox: LocalTaskInbox) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var busy by remember(task.id) { mutableStateOf(false) }
    var resultMessage by remember(task.id) { mutableStateOf("") }
    val goal = task.arguments["goal"] as? String ?: task.description
    val risk = task.arguments["risk"] as? String ?: "UNKNOWN"
    val criteria = inboxStringList(task.arguments["acceptance_criteria"])
    val evidence = inboxStringList(task.arguments["evidence_needed"])
    val dependencies = inboxStringList(task.arguments["dependencies"])

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .background(FridayColors.SurfacePanel)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "BUILDER TASK · OWNER APPROVAL REQUIRED",
            style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
        )
        Text(goal, style = FridayType.Label, color = FridayColors.TextPrimary)
        Text(
            "Task ${task.arguments["builder_task_id"] ?: task.id} · Digest ${(task.arguments["approval_digest"] as? String)?.take(12) ?: "unavailable"}",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
        )
        Text(
            "Risk $risk · Reversible ${task.arguments["reversible"] == true} · Objective ${task.arguments["objective_id"] ?: "unknown"}",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
        )
        criteria.forEach { Text("Acceptance · $it", style = FridayType.Label, color = FridayColors.TextSecondary) }
        evidence.forEach { Text("Evidence · $it", style = FridayType.Technical, color = FridayColors.TextSecondary) }
        dependencies.forEach { Text("Depends on · $it", style = FridayType.Technical, color = FridayColors.TextSecondary) }
        Text(
            "Approval is bound to this exact task digest. It authorizes only this bounded reversible task; dependency, network, public-repository and verification gates still apply. It does not approve a merge, release, permission change or device action. This request does not expire while you are offline.",
            style = FridayType.Label,
            color = FridayColors.TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f).testTag("builder-task-approve-${task.id}"),
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        resultMessage = ObjectiveTaskApprovalCoordinator.review(
                            context, taskInbox, task.id, accepted = true
                        ).fold(
                            { "Approved. Friday may now schedule this exact task subject to all remaining gates." },
                            { it.message ?: "The Builder task could not be approved." }
                        )
                        busy = false
                    }
                }
            ) { Text(if (busy) "Saving…" else "Approve bounded task", maxLines = 2) }
            Button(
                modifier = Modifier.weight(1f).testTag("builder-task-decline-${task.id}"),
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        resultMessage = ObjectiveTaskApprovalCoordinator.review(
                            context, taskInbox, task.id, accepted = false
                        ).fold(
                            { "Declined. This task remains blocked and will not be retried automatically." },
                            { it.message ?: "The Builder task could not be declined." }
                        )
                        busy = false
                    }
                }
            ) { Text(if (busy) "Saving…" else "Decline", maxLines = 2) }
        }
        if (resultMessage.isNotBlank()) {
            Text(resultMessage, style = FridayType.Technical, color = FridayColors.TextSecondary)
        }
    }
}

private fun inboxStringList(value: Any?): List<String> = when (value) {
    is List<*> -> value.filterIsInstance<String>().filter { it.isNotBlank() }
    is JSONArray -> (0 until value.length()).mapNotNull { index ->
        value.optString(index).takeIf { it.isNotBlank() }
    }
    else -> emptyList()
}

@Composable
private fun BuilderTaskApprovalOutcomeCard(task: InboxTask) {
    val decision = task.result?.get("decision") as? String
    val message = when (decision) {
        "owner_approved_bounded_builder_task" ->
            "Owner approved this exact Builder task. Execution is separately gated and audited."
        "owner_declined_bounded_builder_task" ->
            "Owner declined this Builder task. It remains blocked."
        else -> "Builder approval review recorded."
    }
    Text(
        message,
        style = FridayType.Technical,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
    )
}

/**
 * Read-only task detail. It exposes task state and audit history without
 * granting approval, retrying, or executing the task.
 */
@Composable
fun TaskDetailScreen(
    taskInbox: LocalTaskInbox,
    taskId: String,
    onBack: () -> Unit
) {
    val inboxTasks by taskInbox.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val task = inboxTasks.firstOrNull { it.id == taskId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("BACK TO TASK INBOX") }
        when {
            inboxTasks.isEmpty() -> Text(
                "Loading task…",
                style = FridayType.Body.copy(color = FridayColors.TextSecondary)
            )
            task == null -> Text(
                "TASK NOT FOUND",
                style = FridayType.Label.copy(color = FridayColors.TextSecondary)
            )
            else -> {
                Text("TASK DETAIL", style = FridayType.Label)
                Text(task.description, style = FridayType.Display)
                Text(
                    "${task.status.name} · ${task.capability}",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
                Text("Source · ${task.source}", style = FridayType.Body)
                Text("Task ID · ${task.id}", style = FridayType.Technical)
                Text("Created · ${Instant.ofEpochMilli(task.createdAt)}", style = FridayType.Technical)
                task.startedAt?.let {
                    Text("Started · ${Instant.ofEpochMilli(it)}", style = FridayType.Technical)
                }
                task.completedAt?.let {
                    Text("Completed · ${Instant.ofEpochMilli(it)}", style = FridayType.Technical)
                }
                Text("Attempts · ${task.attempts}", style = FridayType.Technical)
                if (task.requiresApproval || task.status == InboxTaskStatus.WAITING_APPROVAL) {
                    Text(
                        "OWNER APPROVAL REQUIRED",
                        style = FridayType.Label.copy(color = FridayColors.TextSecondary)
                    )
                }
                task.error?.let {
                    Text("Last failure · ${it.take(500)}", style = FridayType.Body)
                }
                Text("ARGUMENT FIELDS", style = FridayType.Label)
                if (task.arguments.isEmpty()) {
                    Text("No arguments recorded.", style = FridayType.Technical)
                } else {
                    task.arguments.keys.sorted().forEach { key ->
                        Text(key, style = FridayType.Technical)
                    }
                }
                task.result?.let { result ->
                    Text("RESULT FIELDS", style = FridayType.Label)
                    result.keys.sorted().forEach { key ->
                        Text(key, style = FridayType.Technical)
                    }
                }
                Text("AUDIT HISTORY", style = FridayType.Label)
                if (task.history.isEmpty()) {
                    Text("No task history recorded.", style = FridayType.Technical)
                } else {
                    task.history.forEach { event ->
                        Text(
                            "${event.action} · ${Instant.ofEpochMilli(event.timestamp)}",
                            style = FridayType.Technical
                        )
                        event.detail?.let { Text(it.take(500), style = FridayType.Body) }
                    }
                }
                Text(
                    "This view is read-only. It does not approve, retry, or execute the task.",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun ExternalProposalOutcomeCard(task: InboxTask) {
    val decision = task.result?.get("decision") as? String
    val executed = task.result?.get("executed") as? Boolean
    val message = when {
        decision == "accepted_for_consideration" && executed == false ->
            "Accepted for consideration. No action was executed."
        decision == "declined" && executed == false ->
            "Declined. No action was executed."
        else -> "Proposal review completed. No action was executed."
    }
    Text(
        text = message,
        style = FridayType.Technical,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
    )
}

@Composable
private fun ExternalProposalReviewCard(task: InboxTask, taskInbox: LocalTaskInbox) {
    val scope = rememberCoroutineScope()
    var busy by remember(task.id) { mutableStateOf(false) }
    var resultMessage by remember(task.id) { mutableStateOf("") }
    val instructions = task.arguments["instructions"] as? String
    val criteria = when (val value = task.arguments["acceptance_criteria"]) {
        is List<*> -> value.filterIsInstance<String>()
        is JSONArray -> (0 until value.length()).mapNotNull { index ->
            value.optString(index).takeIf { it.isNotBlank() }
        }
        else -> emptyList()
    }
    val revision = task.arguments["source_revision"] as? String
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .background(FridayColors.SurfacePanel)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "EXTERNAL PROPOSAL · NOT EXECUTABLE",
            style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
        )
        instructions?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = FridayType.Label, color = FridayColors.TextPrimary)
        }
        criteria.forEach { criterion ->
            Text("• $criterion", style = FridayType.Label, color = FridayColors.TextSecondary)
        }
        revision?.let {
            Text("Source revision: $it", style = FridayType.Technical.copy(fontSize = 10.sp))
        }
        Text(
            "Accepting records approval for consideration only. It does not execute the proposal.",
            style = FridayType.Label,
            color = FridayColors.TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f).testTag("external-proposal-approve-${task.id}"),
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        resultMessage = taskInbox.reviewExternalProposal(task.id, accepted = true)
                            .fold(
                                { "Accepted for consideration. No action was executed." },
                                { it.message ?: "The proposal could not be accepted." }
                            )
                        busy = false
                    }
                }
            ) { Text(if (busy) "Saving…" else "Approve for consideration", maxLines = 2) }
            Button(
                modifier = Modifier.weight(1f),
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        resultMessage = taskInbox.reviewExternalProposal(task.id, accepted = false)
                            .fold(
                                { "Declined. No action was executed." },
                                { it.message ?: "The proposal could not be declined." }
                            )
                        busy = false
                    }
                }
            ) { Text("Decline") }
        }
        if (resultMessage.isNotBlank()) {
            Text(resultMessage, style = FridayType.Technical)
        }
    }
}

@Composable
internal fun TaskRow(task: TaskEntry, onNavigate: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onNavigate("task_detail/${task.id}") }
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = FridayColors.SurfacePanel)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = task.title,
                    style = FridayType.Body.copy(fontSize = 14.sp)
                )
                Text(
                    text = task.status,
                    style = FridayType.Technical.copy(fontSize = 10.sp)
                )
            }

            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Capability: ${task.capability}",
                    style = FridayType.Technical.copy(fontSize = 12.sp, color = FridayColors.TextSecondary)
                )
                Text(
                    text = "Source: ${task.source}",
                    style = FridayType.Technical.copy(fontSize = 12.sp, color = FridayColors.TextSecondary)
                )
            }
        }
    }
}

/** Engine-held process-scoped singleton (nav graph injection). */
fun getTaskInbox(): LocalTaskInbox? = ai.friday.assistant.ui.EngineAccess.taskInbox().value