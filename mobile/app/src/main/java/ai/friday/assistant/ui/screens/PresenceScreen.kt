package ai.friday.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.friday.assistant.FridayMic
import ai.friday.assistant.SpeechBridge
import ai.friday.assistant.ui.EngineAccess
import ai.friday.assistant.ui.WakingSurface
import ai.friday.assistant.ui.components.GlassPanel
import ai.friday.assistant.ui.theme.FridayColors
import ai.friday.assistant.ui.theme.FridayType
import kotlinx.coroutines.flow.flowOf

/**
 * Friday's presence surface is voice-first. It intentionally has no chat
 * transcript, message bubbles, send composer, turn counter, or user-managed
 * conversation/session list. Durable continuity remains an internal system.
 */
@Composable
fun PresenceScreen() {
    val bodySlot = EngineAccess.bodyCoordinator()
    val body = bodySlot.value
    if (body == null) {
        WakingSurface(bodySlot.readiness)
        return
    }

    val context = LocalContext.current
    LaunchedEffect(context) { SpeechBridge.restoreFailure(context) }
    val state by body.state.collectAsStateWithLifecycle()
    val transcript by SpeechBridge.lastResult.collectAsStateWithLifecycle()
    val partialTranscript by SpeechBridge.partialTranscript.collectAsStateWithLifecycle()
    val speechFailure by SpeechBridge.failureMessage.collectAsStateWithLifecycle()
    val speechStatus by SpeechBridge.status.collectAsStateWithLifecycle()
    val speechInputLevel by SpeechBridge.inputLevel.collectAsStateWithLifecycle()
    val listenTimeline by SpeechBridge.listenTimeline.collectAsStateWithLifecycle()
    val microphoneLevel by FridayMic.lastLevel.collectAsStateWithLifecycle(initialValue = 0)
    val microphoneRecording by FridayMic.isRecording.collectAsStateWithLifecycle(initialValue = false)
    val voiceOutput = EngineAccess.voiceOutputPath().value
    val speaking by (voiceOutput?.isSpeaking ?: flowOf(false))
        .collectAsStateWithLifecycle(initialValue = false)
    val outputLevel by (voiceOutput?.audioLevel ?: flowOf(0f))
        .collectAsStateWithLifecycle(initialValue = 0f)

    val status = when (state.name) {
        "WAKE", "LISTENING", "HEARING" -> "LISTENING"
        "THINKING", "RETRIEVING", "RESPONDING" -> "THINKING"
        "SPEAKING" -> "SPEAKING"
        "ERROR" -> "NEEDS ATTENTION"
        else -> if (speaking) "SPEAKING" else "IDLE"
    }
    val active = status in setOf("LISTENING", "THINKING", "SPEAKING")
    val voiceLevel = maxOf(
        outputLevel,
        (microphoneLevel.coerceAtLeast(0) / 120f).coerceIn(0f, 1f)
    )

    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) body.toggleListening()
        else Toast.makeText(
            context,
            "Microphone permission is required for voice input.",
            Toast.LENGTH_LONG
        ).show()
    }

    PresenceSurface(
        status = status,
        transcript = partialTranscript.ifBlank { transcript },
        failure = speechFailure,
        speechStatus = speechStatus,
        inputLevel = speechInputLevel,
        listenTimeline = listenTimeline,
        voiceLevel = voiceLevel,
        voiceActive = active || microphoneRecording,
        morphologySeed = ai.friday.assistant.FridayEngine.fridayIndividual
            ?.identity?.morphologySeed ?: 0L,
        onSpeakClick = {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                body.toggleListening()
            } else {
                microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onListenTestClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                body.listenTest()
            } else {
                microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onTestSpeak = { body.testSpeechOutput() }
    )
}

@Composable
internal fun PresenceSurface(
    status: String,
    transcript: String,
    failure: String,
    speechStatus: String,
    inputLevel: Float,
    listenTimeline: String,
    voiceLevel: Float,
    voiceActive: Boolean,
    morphologySeed: Long,
    onSpeakClick: () -> Unit,
    onListenTestClick: () -> Unit,
    onTestSpeak: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .background(FridayColors.SurfaceBase)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("FRIDAY", style = FridayType.Label.copy(color = FridayColors.CoreIdle))
        Text(
            "PRESENCE",
            style = FridayType.Technical.copy(color = FridayColors.TextSecondary),
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(28.dp))
        ai.friday.assistant.ui.components.FridayAvatar(
            size = 248.dp,
            voiceActive = voiceActive,
            voiceLevel = voiceLevel,
            morphologySeed = morphologySeed
        )
        Spacer(Modifier.height(24.dp))
        Text(status, style = FridayType.Display, textAlign = TextAlign.Center)
        Text(
            when (status) {
                "LISTENING" -> "I'm listening."
                "THINKING" -> "Give me a moment."
                "SPEAKING" -> "I'm speaking."
                "NEEDS ATTENTION" -> "The voice system needs attention."
                else -> "Friday is here."
            },
            style = FridayType.Body.copy(color = FridayColors.TextSecondary),
            modifier = Modifier.padding(top = 8.dp),
            textAlign = TextAlign.Center
        )
        if (transcript.isNotBlank()) {
            Text("Heard: " + transcript, style = FridayType.Body, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
        }
        if (failure.isNotBlank()) {
            Text("VOICE INPUT FAILED: " + failure, style = FridayType.Technical.copy(color = FridayColors.CoreIdle), modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
        }
        if (speechStatus.isNotBlank() && speechStatus != "idle") {
            Text(speechStatus, style = FridayType.Technical.copy(color = FridayColors.TextSecondary), modifier = Modifier.padding(top = 6.dp), textAlign = TextAlign.Center)
        }
        if (listenTimeline != "No listen attempt yet.") {
            Text("LIVE INPUT LEVEL", style = FridayType.Technical, modifier = Modifier.padding(top = 8.dp))
            LinearProgressIndicator(progress = inputLevel, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Text("LISTEN TIMELINE · $listenTimeline", style = FridayType.Technical, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(28.dp))
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextButton(onClick = onSpeakClick) {
                    Text(
                        when (status) {
                            "LISTENING" -> "STOP TALK"
                            "THINKING", "SPEAKING" -> "INTERRUPT"
                            else -> "TALK TO FRIDAY"
                        },
                        style = FridayType.Label.copy(color = FridayColors.CoreIdle)
                    )
                }
                TextButton(onClick = onListenTestClick) {
                    Text(
                        if (speechStatus.startsWith("Connecting to Android") ||
                            speechStatus.startsWith("Android speech service") ||
                            speechStatus.startsWith("Speech detected") ||
                            speechStatus.startsWith("Speech ended") ||
                            speechStatus.contains("opening system speech dialog", ignoreCase = true)
                        ) "STOP LISTEN TEST" else "LISTEN TEST · VOICE TURN",
                        style = FridayType.Label.copy(color = FridayColors.CoreIdle)
                    )
                }
                TextButton(onClick = onTestSpeak) {
                    Text("SPEAK TEST · SYSTEM TTS", style = FridayType.Label.copy(color = FridayColors.CoreIdle))
                }
            }
        }
    }
}
