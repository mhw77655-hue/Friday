package ai.friday.assistant.ui

import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.ui.screens.ModelScreen
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModelScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun modelCatalogueAndProviderControlsRemainReachableInOneScrollablePage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val manager = ModelManager(
            context = context,
            scope = managerScope,
            autoSweep = false
        )

        try {
            compose.setContent {
                FridayTheme {
                    ModelScreen(modelManager = manager, onNavigate = {})
                }
            }

            // The catalog lives below the first LazyColumn items. Off-screen
            // descendants are not composed until the list scrolls to them, so
            // waiting for their text before scrolling can never succeed.
            compose.onNodeWithTag("model-manager-list")
                .performScrollToNode(hasText("Qwen3 0.6B Resident · Q8_0"))
            compose.onNodeWithText("Qwen3 0.6B Resident · Q8_0")
                .assertIsDisplayed()

            compose.onNodeWithTag("model-manager-list")
                .performScrollToNode(hasText("Heuristic fallback is active. No neural model is loaded."))
            compose.onNodeWithText("Heuristic fallback is active. No neural model is loaded.")
                .assertIsDisplayed()

            compose.onNodeWithText("Import any GGUF model")
                .performScrollTo()
                .assertIsDisplayed()
            compose.onNodeWithTag("model-manager-list")
                .performScrollToNode(hasText("Available Providers"))
            compose.onNodeWithText("Available Providers")
                .assertIsDisplayed()
            compose.onNodeWithTag("model-manager-list")
                .performScrollToNode(hasText("Active: HEURISTIC"))
            compose.onNodeWithText("Active: HEURISTIC")
                .assertIsDisplayed()
            compose.onNodeWithText("Start cooldown")
                .performScrollTo()
                .assertIsDisplayed()

            assertTrue(
                "The local resident model remains explicitly catalogued even when its weights are not installed.",
                compose.onAllNodesWithText("Qwen3 0.6B Resident · Q8_0")
                    .fetchSemanticsNodes().isNotEmpty()
            )
        } finally {
            managerScope.cancel()
        }
    }
}
