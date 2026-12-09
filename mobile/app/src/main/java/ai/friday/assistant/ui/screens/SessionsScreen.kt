package ai.friday.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.session.Session
import ai.friday.assistant.session.SessionManager
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Sessions Screen — displays conversation sessions.
 * Wired to the SessionManager backend.
 */
@Composable
fun SessionsScreen(
    sessionManager: SessionManager,
    onNavigate: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val activeSession by sessionManager.activeSession.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .padding(16.dp)
    ) {
        Text(
            text = "SESSIONS",
            style = FridayType.Label
        )

        Text(
            text = "${sessions.size} session(s)",
            style = FridayType.Body.copy(fontSize = 14.sp),
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn {
            items(sessions) { session ->
                SessionRow(
                    session = session,
                    isActive = activeSession?.id == session.id,
                    onClick = { onNavigate("session_detail/${session.id}") },
                    onDelete = { scope.launch { sessionManager.deleteSession(session.id) } }
                )
            }
        }
    }
}


/**
 * Read-only detail view for a persisted session. This is intentionally separate
 * from Talk: opening history must not silently switch or mutate the active turn.
 */
@Composable
fun SessionDetailScreen(
    sessionManager: SessionManager,
    sessionId: String,
    onBack: () -> Unit
) {
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val session = sessions.firstOrNull { it.id == sessionId }
    val timestampFormat = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm")
            .withZone(ZoneId.systemDefault())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("BACK TO SESSIONS") }
        when {
            sessions.isEmpty() -> Text(
                "Loading saved session…",
                style = FridayType.Body.copy(color = FridayColors.TextSecondary)
            )
            session == null -> Text(
                "SESSION NOT FOUND",
                style = FridayType.Label.copy(color = FridayColors.TextSecondary)
            )
            else -> {
                Text("SESSION HISTORY", style = FridayType.Label)
                Text(
                    "Session ${session.id.takeLast(8)}",
                    style = FridayType.Display
                )
                Text(
                    "${session.environmentId} · ${session.messages.size} saved messages",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
                Spacer(Modifier.height(18.dp))
                if (session.messages.isEmpty()) {
                    Text(
                        "This session has no saved messages.",
                        style = FridayType.Body.copy(color = FridayColors.TextSecondary)
                    )
                } else {
                    session.messages.forEach { message ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp)
                        ) {
                            Text(
                                message.role.name,
                                style = FridayType.Label.copy(color = FridayColors.TextSecondary)
                            )
                            Text(message.content, style = FridayType.Body)
                            Text(
                                timestampFormat.format(Instant.ofEpochMilli(message.timestamp)),
                                style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "History is read-only. Opening a saved session does not change Friday's active conversation.",
                    style = FridayType.Technical.copy(color = FridayColors.TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: Session,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .background(if (isActive) FridayColors.CoreIdle.copy(alpha = 0.15f) else FridayColors.SurfacePanel),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        tint = if (isActive) FridayColors.CoreIdle else FridayColors.TextSecondary,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column {
                        Text(
                            text = "Session ${session.id.takeLast(8)}",
                            style = FridayType.Body.copy(fontSize = 14.sp)
                        )
                        Text(
                            text = "${session.messageCount} messages • ${session.environmentId}",
                            style = FridayType.Technical.copy(fontSize = 12.sp, color = FridayColors.TextSecondary)
                        )
                    }
                }

                if (isActive) {
                    Text(
                        text = "ACTIVE",
                        style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.CoreIdle)
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete session",
                        tint = FridayColors.TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Created: ${SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(java.util.Date(session.createdAt))}",
                    style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                )
                Text(
                    text = "Updated: ${SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(java.util.Date(session.updatedAt))}",
                    style = FridayType.Technical.copy(fontSize = 10.sp, color = FridayColors.TextSecondary)
                )
            }
        }
    }
}

/** Engine-held process-scoped singleton (nav graph injection). */
fun getSessionManager(): SessionManager? = ai.friday.assistant.ui.EngineAccess.sessionManager().value