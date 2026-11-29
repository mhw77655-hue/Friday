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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import ai.friday.assistant.inbox.TaskEntry
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType

/**
 * Task Inbox Screen — displays queued tasks awaiting execution.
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
                it.status == InboxTaskStatus.WAITING_APPROVAL
        }.map { TaskEntry.from(it) }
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
            text = "${tasks.size} pending task(s)",
            style = FridayType.Body.copy(fontSize = 14.sp),
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn {
            items(tasks) { task ->
                TaskRow(task = task, onNavigate = onNavigate)
            }
        }
    }
}

@Composable
internal fun TaskRow(task: TaskEntry, onNavigate: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onNavigate(task.id) }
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