package ai.friday.assistant.ui

import ai.friday.assistant.inbox.TaskEntry
import ai.friday.assistant.ui.screens.TaskRow
import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDetailNavigationInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun taskRowDispatchesRegisteredDetailRoute() {
        var selectedRoute = ""
        compose.setContent {
            FridayTheme {
                TaskRow(
                    task = TaskEntry(
                        id = "task-123",
                        title = "Inspect installed capability",
                        capability = "device.inspect",
                        source = "owner",
                        status = "PENDING"
                    ),
                    onNavigate = { selectedRoute = it }
                )
            }
        }

        compose.onNodeWithText("Inspect installed capability").performClick()
        compose.runOnIdle {
            assertEquals("task_detail/task-123", selectedRoute)
        }
    }
}
