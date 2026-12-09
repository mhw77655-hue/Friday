package ai.friday.assistant.ui.screens

import ai.friday.assistant.bootstrap.FridayOneButtonMaintenance
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun primaryHomeDestinationsInvokeTheirNavigationCallbacks() {
        var destination by mutableStateOf("none")
        compose.setContent {
            FridayTheme {
                androidx.compose.foundation.layout.Column {
                    HomeScreen(
                        onOpenTools = { destination = "capabilities" },
                        onOpenConversation = { destination = "talk" },
                        onOpenObjectives = { destination = "objectives" },
                        onOpenIndividual = { destination = "individuality" },
                        maintenanceStarter = { fixtureReport() }
                    )
                    Text("Selected destination: $destination")
                }
            }
        }

        compose.onNodeWithText("OBJECTIVES").assertHasClickAction().performClick()
        compose.onNodeWithText("Selected destination: objectives").assertIsDisplayed()

        compose.onNodeWithText("INDIVIDUALITY").assertHasClickAction().performClick()
        compose.onNodeWithText("Selected destination: individuality").assertIsDisplayed()

        compose.onNodeWithText("TALK").assertHasClickAction().performClick()
        compose.onNodeWithText("Selected destination: talk").assertIsDisplayed()

        compose.onNodeWithText("CAPABILITIES").assertHasClickAction().performClick()
        compose.onNodeWithText("Selected destination: capabilities").assertIsDisplayed()
    }

    @Test
    fun buildRepairInvokesInjectedMaintenanceAndReportsQueuedNotCompletedWork() {
        var starts = 0
        compose.setContent {
            FridayTheme {
                HomeScreen(
                    onOpenTools = {},
                    onOpenConversation = {},
                    onOpenObjectives = {},
                    onOpenIndividual = {},
                    maintenanceStarter = {
                        starts += 1
                        fixtureReport()
                    }
                )
            }
        }

        compose.onNodeWithText("BUILD / REPAIR")
            .assertHasClickAction()
            .performClick()

        compose.waitUntil(timeoutMillis = 5_000) { starts == 1 }
        compose.onNodeWithText("Started 1 maintenance lane(s): test lane.", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Work is queued, not yet complete.", substring = true)
            .assertIsDisplayed()
        assertEquals(1, starts)
    }

    private fun fixtureReport() = FridayOneButtonMaintenance.LaunchReport(
        queued = listOf("test lane"),
        shizuku = "Shizuku fixture",
        github = "GitHub fixture",
        relay = "Relay fixture",
        deviceReporting = "Reporting fixture"
    )
}
