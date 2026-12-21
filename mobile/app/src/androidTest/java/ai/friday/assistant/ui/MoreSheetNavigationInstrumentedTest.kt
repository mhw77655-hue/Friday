package ai.friday.assistant.ui

import ai.friday.assistant.ui.screens.MoreSheet
import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies every More-menu destination dispatches its real navigation route. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
class MoreSheetNavigationInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyMoreMenuItemDispatchesItsMappedRoute() {
        var selectedRoute = ""
        compose.setContent {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            FridayTheme {
                MoreSheet(
                    sheetState = sheetState,
                    onDismiss = {},
                    onNavigate = { selectedRoute = it }
                )
            }
        }
        compose.waitForIdle()

        val destinations = listOf(
            "Objectives" to "missions",
            "Task Inbox" to "task_inbox",
            "Alerts" to "alerts",
            "Environment" to "environment",
            "Memory" to "memory",
            "Voice Studio" to "voice_studio",
            "Model Manager" to "model",
            "Capabilities" to "tools",
            "Claude Companion" to "claude_companion",
            "System" to "system",
            "Settings" to "settings"
        )

        destinations.forEach { (label, route) ->
            compose.onNodeWithText(label).performScrollTo().assertHasClickAction().performClick()
            compose.runOnIdle { assertEquals("Wrong route for $label", route, selectedRoute) }
        }
        listOf("Sessions", "Session Detail", "Conversation", "Talk", "Chat", "Send message", "Approvals", "Visual Presence", "Video Experience", "Model-Free Device Lab", "AI Table")
            .forEach { hidden ->
                assertEquals(
                    "Hidden destination should not be exposed: $hidden",
                    0,
                    compose.onAllNodesWithText(hidden).fetchSemanticsNodes().size
                )
            }
    }
}
