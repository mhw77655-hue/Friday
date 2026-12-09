package ai.friday.assistant.ui

import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.session.MessageRole
import ai.friday.assistant.session.Session
import ai.friday.assistant.session.SessionManager
import ai.friday.assistant.session.SessionMessage
import ai.friday.assistant.ui.screens.SessionDetailScreen
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionDetailScreenInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun historyDisplaysSavedMessagesWithoutChangingActiveSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "session-detail-${System.nanoTime()}").apply { mkdirs() }
        val sessionsDir = File(root, "sessions").apply { mkdirs() }
        val history = Session(
            id = "session-history",
            environmentId = "archive",
            createdAt = 1L,
            updatedAt = 2L,
            messageCount = 2,
            metadata = emptyMap(),
            messages = listOf(
                SessionMessage("msg-user", MessageRole.USER, "Archived user message", 1L),
                SessionMessage("msg-assistant", MessageRole.ASSISTANT, "Archived assistant reply", 2L)
            )
        )
        val active = Session(
            id = "session-current",
            environmentId = "current",
            createdAt = 3L,
            updatedAt = 3L,
            messageCount = 0,
            metadata = emptyMap(),
            messages = emptyList()
        )
        File(sessionsDir, "sessions.jsonl").writeText(
            listOf(history, active).joinToString("\n") { it.toJson().toString() } + "\n"
        )
        File(sessionsDir, "active.json").writeText(active.id)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val manager = SessionManager(context, FileStorage(root), scope)
        try {
            compose.waitUntil(timeoutMillis = 5_000) {
                manager.sessions.value.size == 2 && manager.activeSession.value?.id == active.id
            }

            var backPressed = false
            compose.setContent {
                FridayTheme {
                    SessionDetailScreen(
                        sessionManager = manager,
                        sessionId = history.id,
                        onBack = { backPressed = true }
                    )
                }
            }

            compose.onNodeWithText("Archived user message").assertIsDisplayed()
            compose.onNodeWithText("Archived assistant reply").assertExists()
            compose.onNodeWithText("BACK TO SESSIONS").performClick()
            compose.runOnIdle {
                assertTrue(backPressed)
                assertEquals(active.id, manager.activeSession.value?.id)
            }
        } finally {
            scope.cancel()
            root.deleteRecursively()
        }
    }
}
