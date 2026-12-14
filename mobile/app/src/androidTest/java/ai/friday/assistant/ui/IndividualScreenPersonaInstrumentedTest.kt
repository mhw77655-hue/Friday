package ai.friday.assistant.ui

import ai.friday.assistant.ui.screens.IndividualScreen
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualScreenPersonaInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun responseStyleDescriptionUsesFridayPronouns() {
        compose.setContent {
            FridayTheme {
                IndividualScreen()
            }
        }

        compose.onNodeWithText(
            "Changes how Friday answers, not what she knows or which actions she is allowed to perform."
        ).assertIsDisplayed()
    }

    @Test
    fun responseStyleControlPersistsFromIndividualScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_settings", Context.MODE_PRIVATE)
        preferences.edit().remove("persona_text").commit()

        compose.setContent {
            FridayTheme {
                IndividualScreen()
            }
        }

        compose.onNodeWithText("Response style")
            .assertIsDisplayed()
            .performTextInput("Use concise, direct replies.")

        compose.runOnIdle {
            assertEquals("Use concise, direct replies.", preferences.getString("persona_text", ""))
        }

        preferences.edit().remove("persona_text").commit()
    }
}
