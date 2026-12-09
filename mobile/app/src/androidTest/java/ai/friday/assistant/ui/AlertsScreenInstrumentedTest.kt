package ai.friday.assistant.ui

import ai.friday.assistant.alerts.LocalAlertStore
import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.ui.screens.AlertsScreen
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlertsScreenInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dismissActionRemovesAlertFromActiveScreen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "alerts-screen-${System.nanoTime()}").apply { mkdirs() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val store = LocalAlertStore(FileStorage(root), scope)
        try {
            val alert = store.error("Disk space", "Low storage remains")

            compose.setContent {
                FridayTheme {
                    AlertsScreen(alertStore = store, onNavigate = {})
                }
            }

            compose.onNodeWithText("Disk space").assertIsDisplayed()
            compose.onNodeWithText("DISMISS").performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                store.alerts.value.firstOrNull { it.id == alert.id }?.dismissed == true
            }
            assertTrue(compose.onAllNodesWithText("Disk space").fetchSemanticsNodes().isEmpty())
        } finally {
            scope.cancel()
            root.deleteRecursively()
        }
    }
}
