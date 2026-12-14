package ai.friday.assistant.ui

import ai.friday.assistant.bootstrap.FridayOneButtonMaintenance
import ai.friday.assistant.ui.screens.HomeScreen
import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.ui.test.assertHasClickAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenActionabilityInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun experienceAndAssociationCardsOpenTheIndividualScreen() {
        var individualOpenCount = 0
        compose.setContent {
            FridayTheme {
                HomeScreen(
                    onOpenTools = {},
                    onOpenPresence = {},
                    onOpenObjectives = {},
                    onOpenIndividual = { individualOpenCount++ },
                    maintenanceStarter = {
                        FridayOneButtonMaintenance.LaunchReport(
                            queued = emptyList(),
                            shizuku = "",
                            github = "",
                            relay = "",
                            deviceReporting = ""
                        )
                    }
                )
            }
        }

        compose.onNodeWithText("EXPERIENCES").assertHasClickAction().performClick()
        compose.onNodeWithText("ASSOCIATIONS").assertHasClickAction().performClick()

        compose.runOnIdle {
            assertEquals(2, individualOpenCount)
        }
    }
}
