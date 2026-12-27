package ai.friday.assistant.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import ai.friday.assistant.ui.screens.CouncilRelayScreen
import ai.friday.assistant.ui.theme.FridayTheme
import org.junit.Rule
import org.junit.Test

class CouncilRelayInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun ownerCanSelectProviderAndInspectExactPromptBeforeHandoff() {
        compose.setContent {
            FridayTheme {
                CouncilRelayScreen()
            }
        }

        compose.onNodeWithText("Gemini", substring = true).performClick()
        compose.onNodeWithText("Question or task for this provider")
            .performTextInput("Independently review the Friday tablet action receipt design.")

        compose.onNodeWithText("EXACT PROMPT PREVIEW").assertIsDisplayed()
        compose.onNodeWithText(
            "You are Gemini, participating in an owner-directed Friday AI council.",
            substring = true
        ).assertIsDisplayed()
        compose.onNodeWithText(
            "Only this task is copied. Friday attaches no other local context; review your text for secrets or sensitive information before opening the provider.",
            substring = true
        ).assertIsDisplayed()
        compose.onNodeWithText("Copy prompt and open Gemini").assertIsDisplayed()
    }
}
