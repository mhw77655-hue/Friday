package ai.friday.assistant

import android.Manifest
import android.content.Intent
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import ai.friday.assistant.video.VideoIntakeRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ai.friday.assistant.ui.navigation.FridayNavHost
import ai.friday.assistant.ui.theme.FridayTheme

internal fun videoShareSummary(mediaCount: Int, linkCount: Int): String {
    require(mediaCount >= 0 && linkCount >= 0) { "Video counts cannot be negative." }
    val messages = buildList {
        if (mediaCount > 0) {
            add(
                "Imported $mediaCount video(s) into Friday's private storage. " +
                    "Keyframe extraction is attempted; browsing and visual model interpretation are not available yet."
            )
        }
        if (linkCount > 0) {
            add(
                "Saved $linkCount video link(s) privately. Friday does not download creator media from links; " +
                    "share the actual video file to import it."
            )
        }
    }
    return messages.takeIf { it.isNotEmpty() }?.joinToString(" ")
        ?: "No supported video content was imported."
}

class MainActivity : ComponentActivity() {
    private val systemSpeechDialogLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        SpeechBridge.completeSystemSpeechDialog(result.resultCode, result.data)
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(this)) {
                ai.friday.assistant.runtime.FridayRuntimeController.startWithMicrophone(this)
            } else {
                lifecycleScope.launch(Dispatchers.IO) { FridayMic.start(lifecycleScope) }
            }
            if (intent.getBooleanExtra(
                    ai.friday.assistant.voice.FridayVoiceInteractionSession.EXTRA_FRIDAY_VOICE_INVOCATION,
                    false
                )
            ) beginAssistantListening()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SpeechBridge.installSystemSpeechDialogLauncher { request ->
            systemSpeechDialogLauncher.launch(request)
        }
        // Friday owns a true AMOLED-black system chrome; keep status/navigation
        // glyphs light so contrast remains correct on Android 10+.
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        handleSharedContentIntent(intent)
        // KWS/Vosk/TTS are owned by FridayEngine, started once in
        // FridayApplication.onCreate() — never re-initialized or released
        // here. That per-Activity churn was itself a crash source.

        // Friday's human-facing surface is voice-first Presence. Do not request
        // microphone permission just because Friday was installed or opened;
        // only an explicit voice entry point or the owner's MIC action may request it.
        if (intent.getBooleanExtra(
                ai.friday.assistant.voice.FridayVoiceInteractionSession.EXTRA_FRIDAY_VOICE_INVOCATION,
                false
            )
        ) beginAssistantListening()

        // Companion Core is constructed once by FridayEngine on its background init lane.

        val setupPreferences = getSharedPreferences("friday_first_launch", MODE_PRIVATE)
        val showSetup = !setupPreferences.getBoolean("completed", false)
        setContent {
            FridayTheme {
                val initialRoute = if (intent.getBooleanExtra(
                    ai.friday.assistant.business.BusinessFollowUpWorker.EXTRA_OPEN_BUSINESS, false
                )) "business" else "home"
                FridayNavHost(showSetup = showSetup, initialRoute = initialRoute) {
                    setupPreferences.edit().putBoolean("completed", true).apply()
                    recreate()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FridayEngine.startMainThreadWatchdog()
        // Refresh permission state first, then reattach. Reading isGranted
        // before the asynchronous refresh races the return from Shizuku Settings.
        lifecycleScope.launch(Dispatchers.IO) {
            ShizukuBridge.refresh()
            if (ShizukuBridge.isGranted.value) {
                ScreenBridge.bind(applicationContext)
            }
        }
        if (ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(this)) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                // This visible-activity handoff is the permitted place to
                // restore microphone capture after boot or service restart.
                ai.friday.assistant.runtime.FridayRuntimeController.startWithMicrophone(this)
            } else {
                ai.friday.assistant.runtime.FridayRuntimeController.startCore(this)
            }
        }
    }

    override fun onPause() {
        FridayEngine.stopMainThreadWatchdog()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedContentIntent(intent)
        if (intent.getBooleanExtra(
                ai.friday.assistant.voice.FridayVoiceInteractionSession.EXTRA_FRIDAY_VOICE_INVOCATION,
                false
            )
        ) beginAssistantListening()
    }

    private suspend fun awaitEngineReadiness(): EngineReadinessState? =
        FridayEngine.readinessGate.awaitTerminal(30_000)

    private fun beginAssistantListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        lifecycleScope.launch {
            val readiness = awaitEngineReadiness()
            if (readiness is EngineReadinessState.Ready) {
                FridayEngine.getBodyCoordinator().apply {
                    emitEvent(ai.friday.assistant.body.BodyEvent.WakeDetected(1.0f))
                    emitEvent(ai.friday.assistant.body.BodyEvent.SpeechStart)
                }
            } else {
                Toast.makeText(
                    this@MainActivity,
                    if (readiness == null) {
                        "Friday is taking longer than expected to initialise. You can keep using Settings and retry voice shortly."
                    } else {
                        "Friday's voice system is not ready yet."
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /**
     * Android shares are an input surface, not all video. Preserve the existing
     * video/TikTok intake path, but route ordinary shared text into the same
     * owner-supplied turn pipeline used for contextual input. This gives the
     * owner a user-controlled way to hand a report or excerpt back into Friday.
     */
    private fun handleSharedContentIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND && intent?.action != Intent.ACTION_SEND_MULTIPLE) return
        lifecycleScope.launch {
            val sharedText = if (intent.action == Intent.ACTION_SEND) {
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    VideoIntakeRepository(applicationContext).importSharedIntent(intent)
                }
            }
            imported.onFailure {
                Toast.makeText(
                    this@MainActivity,
                    it.message ?: "Shared content could not be imported.",
                    Toast.LENGTH_LONG
                ).show()
            }
            val items = imported.getOrNull() ?: return@launch
            if (items.isNotEmpty()) {
                val mediaCount = items.count { it.localPath != null }
                val linkCount = items.count { it.sharedUrl != null }
                val message = videoShareSummary(mediaCount, linkCount)
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                return@launch
            }

            if (intent.type?.startsWith("text/") == true && sharedText.isNotBlank()) {
                if (sharedText.length > MAX_SHARED_TEXT_CHARS) {
                    Toast.makeText(
                        this@MainActivity,
                        "That shared text is too large. Copy a shorter excerpt into Friday.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val readiness = awaitEngineReadiness()
                if (readiness is EngineReadinessState.Ready) {
                    FridayEngine.getBodyCoordinator().submitText(sharedText)
                    Toast.makeText(this@MainActivity, "Shared text sent to Friday.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        if (readiness == null) {
                            "Friday is still initialising. Reopen Friday and share the text again shortly."
                        } else {
                            "Friday is not ready to receive shared text yet."
                        },
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "Friday could not find supported video, TikTok link or text in that share.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private companion object {
        const val MAX_SHARED_TEXT_CHARS = 64_000
    }

    override fun onDestroy() {
        SpeechBridge.installSystemSpeechDialogLauncher(null)
        super.onDestroy()
        if (!ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(this) ||
            !ai.friday.assistant.runtime.FridayRuntimeController.isMicrophoneServiceActive(this)
        ) {
            FridayMic.stopAsync()
        }
        // KWS/Vosk/TTS intentionally NOT released here — they belong to
        // FridayEngine for the life of the process, not this Activity.
    }
}
