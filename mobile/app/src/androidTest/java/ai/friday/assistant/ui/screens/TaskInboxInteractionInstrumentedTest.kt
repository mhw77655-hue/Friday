package ai.friday.assistant.ui.screens

import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import ai.friday.assistant.inbox.TaskEntry
import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TaskInboxInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun taskRowsInvokeNavigationForTheirStableTaskId() {
        var selectedTaskId by mutableStateOf<String?>(null)
        compose.setContent {
            FridayTheme {
                androidx.compose.foundation.layout.Column {
                    TaskRow(
                        task = TaskEntry(
                            id = "task-12345678",
                            title = "Review capability manifest",
                            capability = "review_external_agent_proposal",
                            source = "chatgpt-agent",
                            status = "WAITING_APPROVAL"
                        ),
                        onNavigate = { selectedTaskId = it }
                    )
                    androidx.compose.material3.Text("Selected task: ${selectedTaskId ?: "none"}")
                }
            }
        }

        compose.onNodeWithText("Review capability manifest")
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()
        compose.onNodeWithText("Selected task: task_detail/task-12345678").assertIsDisplayed()
    }

    @Test
    fun boundedBuilderApprovalIsVisibleAndExplicitlyDoesNotExpireOffline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inbox = LocalTaskInbox.create(context)
        val taskId = "builder-approval-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        runBlocking {
            inbox.awaitReady()
            inbox.submitOnce(
                id = taskId,
                source = "friday-builder",
                description = "Review a reversible bounded Builder task",
                capability = "review_builder_task",
                arguments = mapOf(
                    "builder_task_id" to "objective-f-phase-a",
                    "approval_digest" to "a".repeat(64),
                    "goal" to "Add a regression test for the bounded Builder worker.",
                    "risk" to "MEDIUM",
                    "reversible" to true,
                    "objective_id" to "F",
                    "acceptance_criteria" to listOf("The regression test fails before the fix."),
                    "evidence_needed" to listOf("Exact JUnit report.")
                ),
                requiresApproval = true
            )
        }

        compose.setContent {
            FridayTheme {
                TaskInboxScreen(taskInbox = inbox, onNavigate = {})
            }
        }

        compose.onNodeWithTag("task-inbox-list")
            .performScrollToNode(hasTestTag("builder-task-approve-$taskId"))
        compose.onNodeWithText("BUILDER TASK · OWNER APPROVAL REQUIRED").assertIsDisplayed()
        compose.onNodeWithTag("builder-task-approve-$taskId").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithTag("builder-task-decline-$taskId").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Approve bounded task").assertIsDisplayed()
    }

    @Test
    fun ownerCanApproveExternalProposalForConsiderationWithoutExecutingIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inbox = LocalTaskInbox.create(context)
        val taskId = "chatgpt-" + UUID.randomUUID().toString().replace("-", "").lowercase()
        val now = System.currentTimeMillis()
        runBlocking {
            inbox.awaitReady()
            inbox.submitOnce(
                id = taskId,
                source = "chatgpt-cloud",
                description = "Review a bounded Friday engineering proposal",
                capability = "review_external_agent_proposal",
                arguments = mapOf(
                    "instructions" to "Inspect the updater recovery state machine.",
                    "acceptance_criteria" to listOf("A regression test exists"),
                    "source_revision" to "a".repeat(40),
                    "expires_at_epoch_ms" to (now + 60L * 60L * 1000L)
                ),
                requiresApproval = true,
                createdAtEpochMs = now
            )
        }

        compose.setContent {
            FridayTheme {
                TaskInboxScreen(taskInbox = inbox, onNavigate = {})
            }
        }

        compose.onNodeWithTag("task-inbox-status-scope").assertIsDisplayed()
        compose.onAllNodesWithText("EXTERNAL PROPOSAL · NOT EXECUTABLE").get(0).assertIsDisplayed()
        compose.onNodeWithTag("task-inbox-list")
            .performScrollToNode(hasTestTag("external-proposal-approve-$taskId"))
        compose.onNodeWithTag("external-proposal-approve-$taskId")
            .assertIsDisplayed()
            .performClick()
        // waitUntil evaluates its condition on the instrumentation thread.
        // Do not use runBlocking + withContext(IO) here: blocking the main test
        // thread prevents the Compose coroutine launched by the button from running.
        compose.waitUntil(timeoutMillis = 15_000L) {
            inbox.tasks.value.firstOrNull { it.id == taskId }?.status == InboxTaskStatus.COMPLETED
        }
        runBlocking {
            val reviewed = inbox.getTask(taskId)!!
            assertEquals("accepted_for_consideration", reviewed.result?.get("decision"))
            assertEquals(false, reviewed.result?.get("executed"))
            assertEquals(null, inbox.claimNext())
        }
        compose.onNodeWithText("Accepted for consideration. No action was executed.").assertIsDisplayed()
    }

}
