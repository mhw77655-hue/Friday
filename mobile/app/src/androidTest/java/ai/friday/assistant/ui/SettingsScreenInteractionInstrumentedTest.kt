package ai.friday.assistant.ui

import ai.friday.assistant.ui.screens.SettingsScreen
import ai.friday.assistant.ui.theme.FridayTheme
import ai.friday.assistant.diagnostics.PhoneActionDiagnostics
import ai.friday.assistant.voice.JevApiKeyStore
import ai.friday.assistant.voice.VoiceInputSettings
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/**
 * Regression coverage for the Settings surface that failed on the owner's
 * first physical install. These checks run the real Compose screen and verify
 * its primary controls expose executable click semantics, not just labels.
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    private var disposeComposeThreadAudit: (() -> Unit)? = null
    private val offMainComposeWrites = AtomicInteger()
    private val offMainComposeApplies = AtomicInteger()

    @After
    fun disposeComposeThreadAudit() {
        Log.i(
            "FridayComposeThreadAudit",
            "Observer summary: off_main_writes=${offMainComposeWrites.get()}, off_main_applies=${offMainComposeApplies.get()}"
        )
        disposeComposeThreadAudit?.invoke()
        disposeComposeThreadAudit = null
    }

    private fun captureOffMainComposeStateWriters() {
        val mainThread = Looper.getMainLooper().thread
        val writes = Snapshot.registerGlobalWriteObserver {
            val thread = Thread.currentThread()
            if (thread !== mainThread) {
                offMainComposeWrites.incrementAndGet()
                Log.e(
                    "FridayComposeThreadAudit",
                    "Compose snapshot state written off main by ${thread.name}",
                    Throwable("off_main_compose_snapshot_write")
                )
            }
        }
        val applies = Snapshot.registerApplyObserver { _, _ ->
            val thread = Thread.currentThread()
            if (thread !== mainThread) {
                offMainComposeApplies.incrementAndGet()
                Log.e(
                    "FridayComposeThreadAudit",
                    "Compose snapshot applied off main by ${thread.name}",
                    Throwable("off_main_compose_snapshot_apply")
                )
            }
        }
        disposeComposeThreadAudit = {
            writes.dispose()
            applies.dispose()
        }
    }

    @Test
    fun primarySettingsActionsExposeClickSemantics() {
        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Friday runtime and capabilities").performScrollTo().performClick()
        compose.onNodeWithText("Voice and device decisions").performScrollTo().performClick()
        compose.onNodeWithText("Friday updates").performScrollTo().performClick()
        compose.onNodeWithText("Check for Friday updates").assertHasClickAction()
        compose.onNodeWithText("Open battery optimization settings").assertHasClickAction()
        compose.onNodeWithText("Remove key").assertHasClickAction()
    }

    @Test
    fun simpleVoiceControlsAndAdvancedOptInAreVisible() {
        VoiceInputSettings.setAdvancedLocalEnabled(ApplicationProvider.getApplicationContext(), false)
        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Voice and device decisions").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("friday_advanced_local_voice_toggle")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOff()
        compose.onNodeWithTag("friday_listen_test_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
        compose.onNodeWithTag("friday_speak_test_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
        compose.onNodeWithTag("friday_voice_status")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun independentJevStoreInstancesCannotLeaveUndecryptableCredentialState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("jev_secure", Context.MODE_PRIVATE)
        val observer = JevApiKeyStore(context)
        observer.clear()

        repeat(30) { iteration ->
            val start = java.util.concurrent.CountDownLatch(1)
            val workers = java.util.concurrent.Executors.newFixedThreadPool(2)
            try {
                val save = workers.submit {
                    start.await()
                    JevApiKeyStore(context).save("friday-concurrent-fixture-$iteration")
                }
                val clear = workers.submit {
                    start.await()
                    JevApiKeyStore(context).clear()
                }
                start.countDown()
                save.get(10, java.util.concurrent.TimeUnit.SECONDS)
                clear.get(10, java.util.concurrent.TimeUnit.SECONDS)

                val ciphertextPresent = preferences.contains("api_ciphertext") ||
                    preferences.contains("api_iv")
                val readable = observer.read()
                assertTrue(
                    "A persisted encrypted credential must remain decryptable after concurrent save/clear; iteration=$iteration",
                    !ciphertextPresent || readable != null
                )
                assertTrue(
                    "Only a complete fixture credential may be readable; iteration=$iteration",
                    readable == null || readable == "friday-concurrent-fixture-$iteration"
                )
            } finally {
                workers.shutdownNow()
            }
            observer.clear()
        }
    }

    @Test
    fun independentGitHubStoreInstancesCannotLeaveUndecryptableCredentialState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_github_secure", Context.MODE_PRIVATE)
        val observer = GitHubCredentialStore(context)
        observer.clear()

        repeat(30) { iteration ->
            val start = java.util.concurrent.CountDownLatch(1)
            val workers = java.util.concurrent.Executors.newFixedThreadPool(2)
            try {
                val token = "github_pat_friday_concurrency_fixture_$iteration"
                val save = workers.submit {
                    start.await()
                    GitHubCredentialStore(context).save(token)
                }
                val clear = workers.submit {
                    start.await()
                    GitHubCredentialStore(context).clear()
                }
                start.countDown()
                save.get(10, java.util.concurrent.TimeUnit.SECONDS)
                clear.get(10, java.util.concurrent.TimeUnit.SECONDS)

                val ciphertextPresent = preferences.contains("token_ciphertext") ||
                    preferences.contains("token_iv")
                val readable = observer.read()
                assertTrue(
                    "Persisted GitHub ciphertext must remain decryptable after concurrent save/clear; iteration=$iteration",
                    !ciphertextPresent || readable != null
                )
                assertTrue(
                    "Only the complete fixture token may be readable; iteration=$iteration",
                    readable == null || readable == token
                )
            } finally {
                workers.shutdownNow()
            }
            observer.clear()
        }
    }

    @Test
    fun clearLocalDiagnosticJournalCompletesAndReportsItsOutcome() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PhoneActionDiagnostics.install(context)
        PhoneActionDiagnostics.record(
            action = "SettingsJournalClearFixture",
            route = "instrumented_test",
            outcome = "success_reported",
            durationMs = 1
        )
        compose.waitUntil(5_000) { PhoneActionDiagnostics.eventCount() > 0 }

        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("GitHub and advanced development").performScrollTo().performClick()
        compose.onNodeWithText("GitHub repository and device reporting").performScrollTo().performClick()
        // This control is far below the initial viewport in Settings. Scroll it
        // into the visible viewport before injecting the tap; otherwise the
        // test can target a clipped semantics node without exercising the UI.
        compose.onNodeWithText("Clear local journal").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithText("Clear local journal").assertHasClickAction().performClick()
        // The scroll action can leave the semantics node partially clipped on this
        // long Settings surface. Verify its action semantics and invoke it; the
        // durable terminal outcome below proves whether the real handler ran.
        // performClick synchronizes with Compose idleness; the IO clear can finish
        // before this call returns. Assert the durable terminal outcome below,
        // not a transient progress label that may correctly disappear quickly.
        compose.waitUntil(9_000) {
            compose.onAllNodesWithText("Local action journal cleared.", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Could not clear the local journal.", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().printToLog("FRIDAY_JOURNAL_CLEAR_RESULT")
        assertTrue(
            "Settings must publish a successful journal-clear result.",
            compose.onAllNodesWithText("Local action journal cleared.", substring = true).fetchSemanticsNodes().isNotEmpty()
        )
        compose.waitUntil(9_000) { PhoneActionDiagnostics.eventCount() == 0 }
        val remaining = PhoneActionDiagnostics.eventCount()
        assertTrue("Clear action must empty the persisted journal; remaining=$remaining", remaining == 0)
        compose.onNodeWithText("Clear local journal").assertHasClickAction()
    }

    @Test
    fun keepFridayAliveTogglePersistsTheOwnerSetting() {
        captureOffMainComposeStateWriters()
        val context = ApplicationProvider.getApplicationContext<Context>()
        // This test exercises the authorized owner-toggle path, not Android notification denial.
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        assertTrue(
            "The emulator must grant the notification permission before testing the runtime toggle.",
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        )
        val prefs = context.getSharedPreferences("friday_runtime", Context.MODE_PRIVATE)
        // Stop any foreground service left by an earlier instrumentation case,
        // then synchronously reset only the owner-controlled preference before
        // Settings reads its initial snapshot.
        context.stopService(
            android.content.Intent(
                context,
                ai.friday.assistant.runtime.FridayRuntimeService::class.java
            )
        )
        prefs.edit()
            .putBoolean("keep_alive_enabled", false)
            .putBoolean("microphone_service_active", false)
            .remove("last_start_failure")
            .commit()
        assertTrue(
            "The runtime toggle fixture must start disabled.",
            !ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(context)
        )

        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Friday runtime and capabilities").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("friday_runtime_toggle").fetchSemanticsNodes().isNotEmpty()
        }
        // The label shares a row with the switch and may remain clipped while
        // Compose is resolving the expanded SettingsGroup. The owner control is
        // the actual contract: scroll and assert the interactive switch itself.
        compose.onNodeWithText("Keep Friday alive").assertExists()
        // Scroll the containing row first, then the actual interactive switch.
        // The disposable emulator has intermittently left the small switch bounds
        // outside the viewport even after the label was present; scrolling both
        // nodes makes the hit target, not only its text, the tested contract.
        compose.onNodeWithText("Keep Friday alive").performScrollTo()
        compose.onNodeWithTag("friday_runtime_toggle").performScrollTo()
        compose.waitForIdle()
        // Allow slower emulator recomposition/bring-into-view to settle without
        // weakening the requirement that the actual switch becomes visible.
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNodeWithTag("friday_runtime_toggle").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("friday_runtime_toggle")
            .assertIsDisplayed()
            .assertIsOff()
            // Exercise the real switch hit target, not only its semantics
            // action. This mirrors the owner's physical tap on the control.
            .performTouchInput { click() }
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNodeWithTag("friday_runtime_toggle").assertIsOn()
                true
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("friday_runtime_toggle").assertIsOn()
        compose.waitUntil(10_000) { prefs.getBoolean("keep_alive_enabled", false) }
        assertTrue(
            "Enabling Keep Friday alive must persist the owner setting even if Android blocks service startup.",
            prefs.getBoolean("keep_alive_enabled", false)
        )

        // Re-query after recomposition and assert the actual switch state before
        // toggling back. This prevents a stale semantics handle from making the
        // second click a no-op on slower/emulator-backed Compose test runners.
        // The live-status copy expands after enabling the service, which can move
        // the switch below the viewport on a slow emulator. Re-scroll before the
        // second tap so the test exercises the real control rather than a clipped node.
        compose.onNodeWithTag("friday_runtime_toggle").performScrollTo()
        compose.waitUntil(5_000) {
            runCatching {
                compose.onNodeWithTag("friday_runtime_toggle").assertIsDisplayed()
                compose.onNodeWithTag("friday_runtime_toggle").assertIsOn()
                true
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("friday_runtime_toggle")
            .assertIsDisplayed()
            .assertIsOn()
            .performTouchInput { click() }
        // The second transition crosses the foreground-service stop path. On
        // a slow emulator, the preference commit and Compose semantics update
        // are not guaranteed to be observable in the same frame as performClick.
        // Wait for the durable owner preference first, then for the rendered
        // switch state; never turn a scheduling delay into a false UI failure.
        // First prove the UI accepted the second tap and recomposed to OFF.
        // Only then assert persistence. This separates a missed Compose action
        // from a controller/preference write failure instead of reporting both
        // as the same opaque 10-second timeout.
        compose.waitUntil(5_000) {
            runCatching {
                compose.onNodeWithTag("friday_runtime_toggle").assertIsOff()
                true
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("friday_runtime_toggle").assertIsOff()
        compose.waitUntil(10_000) { !prefs.getBoolean("keep_alive_enabled", true) }
        assertTrue(
            "Disabling Keep Friday alive must persist the owner setting after the switch visibly turns off.",
            !prefs.getBoolean("keep_alive_enabled", true)
        )
    }

    @Test
    fun shizukuConnectionCheckIsAnExecutableAction() {
        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Friday runtime and capabilities").performScrollTo().performClick()
        compose.onNodeWithText("Check Shizuku connection").performScrollTo()
        compose.onNodeWithText("Check Shizuku connection").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Shizuku is not running. Friday remains operational without it.", substring = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Shizuku is running. Friday refreshed its binder availability.", substring = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Shizuku connection check failed:", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        val reported = compose.onAllNodesWithText("Shizuku is not running.", substring = true)
            .fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithText("Shizuku is running.", substring = true)
                .fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithText("Shizuku connection check failed:", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        assertTrue("Shizuku check must publish an explicit outcome.", reported)
    }

    @Test
    fun removeCredentialControlExecutesWithoutCrashingSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = JevApiKeyStore(context)
        store.save("friday-instrumented-removal-fixture")
        assertTrue("Credential fixture must be readable before removal.", store.read() == "friday-instrumented-removal-fixture")

        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }

        compose.waitForIdle()
        // Jev controls live inside the collapsed personalization group.
        compose.onNodeWithText("Voice and device decisions").performScrollTo().performClick()
        compose.onNodeWithText("Remove key").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithText("Remove key").assertIsDisplayed().performClick()
        // The removal may complete before performClick returns. Verify the
        // terminal UI state and encrypted-store contents below instead of
        // requiring a transient progress label to remain on screen.
        compose.waitUntil(9_000) {
            compose.onAllNodesWithText(
                "Jev credential removed. Friday continues with local deterministic command handling.",
                substring = true
            ).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Jev credential could not be removed:", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().printToLog("FRIDAY_JEV_REMOVE_RESULT")
        assertTrue(
            "Settings must publish a successful credential-removal result.",
            compose.onAllNodesWithText(
                "Jev credential removed. Friday continues with local deterministic command handling.",
                substring = true
            ).fetchSemanticsNodes().isNotEmpty()
        )
        compose.waitUntil(9_000) { store.read() == null }

        assertTrue("Remove key must erase the encrypted credential.", store.read() == null)
        compose.onNodeWithText("Remove key").assertHasClickAction()
    }


    @Test
    fun settingsGitHubCredentialEntryEncryptsAndPersistsWithoutEchoingToken() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = GitHubCredentialStore(context)
        store.clear()
        val fixtureToken = "friday_ui_fixture_token_not_real_12345"
        val wakeInvoked = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            compose.setContent {
                FridayTheme {
                    SettingsScreen(
                        githubCredentialStoreOverride = store,
                        onGitHubCredentialSaved = { _, _ -> wakeInvoked.set(true) }
                    )
                }
            }
            compose.waitForIdle()

            compose.onNodeWithText("GitHub and advanced development")
                .performScrollTo()
                .performClick()
            compose.onNodeWithText("GitHub repository and device reporting")
                .performScrollTo()
                .performClick()
            compose.onNodeWithText("Fine-grained GitHub token")
                .performScrollTo()
                .performTextInput(fixtureToken)
            compose.onNodeWithText("Save GitHub credential")
                .performScrollTo()
                .performClick()

            compose.waitUntil(5_000) { store.read() == fixtureToken && wakeInvoked.get() }
            assertTrue("Settings must persist the token through the encrypted store.", store.isConfigured())
            assertTrue("Saving a credential must invoke the Builder wake hook.", wakeInvoked.get())
            assertTrue("The saved token must be recoverable only through the secure store.", store.read() == fixtureToken)
            assertTrue(
                "Settings must report local encryption rather than claim GitHub write access.",
                compose.onAllNodesWithText("Credential encrypted locally.", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
            assertTrue(
                "The raw token must not be echoed into visible UI text.",
                compose.onAllNodesWithText(fixtureToken).fetchSemanticsNodes().isEmpty()
            )
        } finally {
            store.clear()
        }
    }


    @Test
    fun settingsGitHubReadAccessActionUsesEncryptedCredentialAndShowsResult() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = GitHubCredentialStore(context)
        store.clear()
        val fixtureToken = "friday_ui_fixture_token_for_read_check_12345"
        val observedToken = java.util.concurrent.atomic.AtomicReference<String?>(null)
        store.save(fixtureToken)
        try {
            compose.setContent {
                FridayTheme {
                    SettingsScreen(
                        githubCredentialStoreOverride = store,
                        onGitHubCredentialSaved = { _, _ -> },
                        onGitHubReadAccessCheck = { token ->
                            observedToken.set(token)
                            "Repository read access verified at main (0123456789ab). Candidate creation additionally requires write scopes."
                        }
                    )
                }
            }
            compose.waitForIdle()
            compose.onNodeWithText("GitHub and advanced development")
                .performScrollTo()
                .performClick()
            compose.onNodeWithText("GitHub repository and device reporting")
                .performScrollTo()
                .performClick()

            compose.onNodeWithText("Verify GitHub repository read access")
                .performScrollTo()
                .assertIsEnabled()
                .performClick()

            compose.waitUntil(5_000) {
                observedToken.get() == fixtureToken &&
                    compose.onAllNodesWithText(
                        "Repository read access verified at main",
                        substring = true
                    ).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                "The read-access action must use the credential recovered from encrypted storage.",
                observedToken.get() == fixtureToken
            )
            assertTrue(
                "The UI must display the read-only verification result.",
                compose.onAllNodesWithText(
                    "Repository read access verified at main",
                    substring = true
                ).fetchSemanticsNodes().isNotEmpty()
            )
        } finally {
            store.clear()
        }
    }

    @Test
    fun settingsActionsBeyondExportExposeClickSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        GitHubCredentialStore(context).clear()
        compose.setContent {
            FridayTheme {
                SettingsScreen()
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Friday runtime and capabilities").performScrollTo().performClick()
        compose.onNodeWithText("Voice and device decisions").performScrollTo().performClick()
        compose.onNodeWithText("GitHub and advanced development").performScrollTo().performClick()
        compose.onNodeWithText("GitHub repository and device reporting").performScrollTo().performClick()
        compose.onNodeWithText("Friday updates").performScrollTo().performClick()
        compose.onNodeWithText("Check for Friday updates").assertHasClickAction()
        compose.onNodeWithText("Open battery optimization settings").assertHasClickAction()
        compose.onNodeWithText("Create fine-grained GitHub token").assertHasClickAction()
        compose.onNodeWithText("Verify GitHub repository read access").assertHasClickAction()
        compose.onNodeWithText("GITHUB REPOSITORY ACCESS — BUILDER + REPORTING").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("GitHub repository credential is not configured. Builder cannot read source or publish candidate PRs.", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Clear local journal").assertHasClickAction()
        compose.onNodeWithText("Remove key").assertHasClickAction()
    }
    @Test
    fun externalAiProvidersAreNotAdvertisedAsFridayLiveConversationRuntime() {
        compose.setContent {
            FridayTheme { SettingsScreen() }
        }

        compose.onNodeWithText("EXTERNAL REASONING — OPENAI CHATGPT PLAN")
            .performScrollTo()
            .assertIsDisplayed()
        // Both external-provider descriptions intentionally repeat this local-first
        // boundary; assert the two disclosures rather than using an ambiguous
        // single-node selector.
        assertTrue(
            compose.onAllNodesWithText(
                "ordinary Presence, memory and continuity remain local and network-independent.",
                substring = true
            ).fetchSemanticsNodes().size == 2
        )
        compose.onNodeWithText("ANTHROPIC CLAUDE — EXTERNAL REASONING")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(
            compose.onAllNodesWithText("everyday voice or cognition runtime", substring = true)
                .fetchSemanticsNodes().size == 2
        )

        assertTrue(
            "External providers must not be presented as Friday's everyday voice or cognition runtime.",
            compose.onAllNodesWithText("live conversation provider", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "External providers must not be presented as the route for ordinary Presence turns.",
            compose.onAllNodesWithText("normal conversations", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

}
