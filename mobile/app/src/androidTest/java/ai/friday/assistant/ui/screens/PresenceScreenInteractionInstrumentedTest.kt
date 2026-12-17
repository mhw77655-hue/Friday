package ai.friday.assistant.ui.screens

import ai.friday.assistant.ui.theme.FridayTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies Presence stays voice-first and exposes only the current voice action. */
@RunWith(AndroidJUnit4::class)
class PresenceScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun presenceHasNoChatOrSessionControlsAndStartsListening() {
        var status by mutableStateOf("IDLE")
        var voiceActionCount = 0
        var listenTestCount = 0
        var speakTestCount = 0

        compose.setContent {
            FridayTheme {
                PresenceSurface(
                    status = status,
                    voiceLevel = 0f,
                    voiceActive = false,
                    morphologySeed = 0L,
                    transcript = "",
                    failure = "",
                    speechStatus = "ready",
                    inputLevel = 0f,
                    listenTimeline = "No listen attempt yet.",
                    onSpeakClick = { voiceActionCount++ },
                    onListenTestClick = { listenTestCount++ },
                    onTestSpeak = { speakTestCount++ }
                )
            }
        }

        compose.onNodeWithText("FRIDAY").assertIsDisplayed()
        compose.onNodeWithText("PRESENCE").assertIsDisplayed()
        compose.onNodeWithText("Friday is here.").assertIsDisplayed()
        compose.onNodeWithText("TALK TO FRIDAY").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(1, voiceActionCount) }
        compose.onNodeWithText("LISTEN TEST · VOICE TURN").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(1, listenTestCount) }
        compose.onNodeWithText("SPEAK TEST · SYSTEM TTS").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(1, speakTestCount) }

        listOf("Conversation", "Sessions", "Session Detail", "Send message", "Type a message")
            .forEach { label ->
                assertTrue(
                    "Presence must not expose chatbot/session UI: $label",
                    compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isEmpty()
                )
            }

        compose.runOnIdle { status = "SPEAKING" }
        compose.onNodeWithText("I'm speaking.").assertIsDisplayed()
        compose.onNodeWithText("INTERRUPT").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(2, voiceActionCount) }
    }
}
