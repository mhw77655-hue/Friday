package ai.friday.assistant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Production navigation acceptance for Friday's voice-first, non-chat Presence surface. */
@RunWith(AndroidJUnit4::class)
class PresenceNavigationInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun productionAppOpensPresenceWithoutChatOrSessionSurface() {
        composeRule.waitUntil(timeoutMillis = 30_000L) {
            composeRule.onAllNodesWithText("Finish setup").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("PRESENCE").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithText("Finish setup").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Finish setup").performClick()
        }

        composeRule.waitUntil(timeoutMillis = 30_000L) {
            composeRule.onAllNodesWithText("PRESENCE").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("PRESENCE").performClick()

        composeRule.waitUntil(timeoutMillis = 30_000L) {
            composeRule.onAllNodesWithText("PRESENCE").fetchSemanticsNodes().isNotEmpty() &&
                (
                    composeRule.onAllNodesWithText("SPEAK").fetchSemanticsNodes().isNotEmpty() ||
                        composeRule.onAllNodesWithText("WAKING").fetchSemanticsNodes().isNotEmpty()
                    )
        }
        composeRule.onNodeWithText("PRESENCE").assertIsDisplayed()

        listOf(
            "Talk",
            "Message Friday",
            "SEND",
            "Sessions",
            "Session Detail",
            "Conversation"
        ).forEach { label ->
            assertTrue(
                "The production app must not expose chatbot/session UI: $label",
                composeRule.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isEmpty()
            )
        }
    }
}
