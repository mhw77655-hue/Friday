package ai.friday.assistant.ui.screens

import ai.friday.assistant.bootstrap.FridayOneButtonMaintenance
import ai.friday.assistant.ui.theme.FridayTheme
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
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class HomeScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun primaryHomeDestinationsInvokeTheirNavigationCallbacks() {
        var destination by mutableStateOf("none")
        compose.setContent {
            FridayTheme {
                HomeScreen(
                    onOpenTools = { destination = "capabilities" },
                    onOpenPresence = { destination = "presence" },
                    onOpenObjectives = { destination = "objectives" },
                    onOpenIndividual = { destination = "individuality" },
                    maintenanceStarter = { fixtureReport() }
                )
            }
        }

        compose.onNodeWithText("APP ENGINE ONLY · MODEL STATUS SEPARATE").assertIsDisplayed()
        compose.onNodeWithText("OBJECTIVES").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals("objectives", destination) }

        compose.onNodeWithText("INDIVIDUALITY").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals("individuality", destination) }

        compose.onNodeWithText("PRESENCE").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals("presence", destination) }

        compose.onNodeWithText("CAPABILITIES").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals("capabilities", destination) }
    }

    @Test
    fun buildRepairInvokesInjectedMaintenanceAndReportsQueuedNotCompletedWork() {
        val starts = AtomicInteger(0)
        compose.setContent {
            FridayTheme {
                HomeScreen(
                    onOpenTools = {},
                    onOpenConversation = {},
                    onOpenObjectives = {},
                    onOpenIndividual = {},
                    maintenanceStarter = {
                        starts.incrementAndGet()
                        fixtureReport()
                    }
                )
            }
        }

        compose.onNodeWithText("BUILD / REPAIR")
            .assertHasClickAction()
            .performClick()

        compose.waitUntil(timeoutMillis = 5_000) { starts.get() == 1 }
        compose.onNodeWithText("Started 1 maintenance lane(s): test lane.", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Work is queued, not yet complete.", substring = true)
            .assertIsDisplayed()
        assertEquals(1, starts.get())
    }

    private fun fixtureReport() = FridayOneButtonMaintenance.LaunchReport(
        queued = listOf("test lane"),
        shizuku = "Shizuku fixture",
        github = "GitHub fixture",
        relay = "Relay fixture",
        deviceReporting = "Reporting fixture"
    )
}
