package ai.friday.assistant.ui.screens

import ai.friday.assistant.inbox.TaskEntry
import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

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
        compose.onNodeWithText("Selected task: task-12345678").assertIsDisplayed()
    }
}
