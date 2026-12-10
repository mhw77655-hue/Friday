package ai.friday.assistant.ui

import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.session.SessionManager
import ai.friday.assistant.ui.screens.SessionsScreen
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionsScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun deletingSessionThroughListPersistsAndPreservesOtherActiveSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "sessions-screen-${System.nanoTime()}").apply { mkdirs() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val manager = SessionManager(context, FileStorage(root), scope)
        val reloadScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val archived = runBlocking {
                manager.startSession("archive-fixture", "Archived fixture message")
            }
            val active = runBlocking {
                manager.startSession("current-fixture", "Current fixture message")
            }
            assertEquals(1, archived.messageCount)
            assertEquals(1, active.messageCount)
            compose.waitUntil(timeoutMillis = 5_000) {
                manager.sessions.value.size == 2 && manager.activeSession.value?.id == active.id
            }

            var selectedRoute = ""
            compose.setContent {
                FridayTheme {
                    SessionsScreen(
                        sessionManager = manager,
                        onNavigate = { selectedRoute = it }
                    )
                }
            }

            compose.onNodeWithText("Session ${archived.id.takeLast(8)}")
                .assertIsDisplayed()
                .performClick()
            compose.runOnIdle {
                assertEquals("session_detail/${archived.id}", selectedRoute)
            }

            compose.onAllNodesWithContentDescription("Delete session")
                .get(0)
                .performClick()

            compose.waitUntil(timeoutMillis = 5_000) {
                manager.sessions.value.size == 1 &&
                    manager.sessions.value.singleOrNull()?.id == active.id
            }
            compose.runOnIdle {
                assertEquals("The unrelated active session must remain active.", active.id, manager.activeSession.value?.id)
            }

            val persisted = File(root, "sessions/sessions.jsonl").readText()
            assertFalse("Deleted session must not remain in the durable session journal.", persisted.contains(archived.id))
            assertTrue("The remaining session must still be persisted.", persisted.contains(active.id))

            val reloaded = SessionManager(context, FileStorage(root), reloadScope)
            compose.waitUntil(timeoutMillis = 5_000) {
                reloaded.sessions.value.size == 1 &&
                    reloaded.sessions.value.singleOrNull()?.id == active.id &&
                    reloaded.activeSession.value?.id == active.id
            }
            assertEquals(active.id, reloaded.activeSession.value?.id)
        } finally {
            scope.cancel()
            reloadScope.cancel()
            root.deleteRecursively()
        }
    }
}
