package ai.friday.assistant.voice

import android.os.Process
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.EngineReadinessState
import ai.friday.assistant.voice.provider.VoiceSynthesisParams
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R1 substrate — the ON-DEVICE isolation proof.
 *
 * Runs in the app process (the instrumentation target). It proves the three
 * R1 claims against the real manifest-declared `:voice` service:
 *
 *   1. **Isolation** — the voice habitat binds in a different process
 *      (app pid != voice pid).
 *   2. **Contract** — text round-trips to audio bytes (WAV) across the
 *      process boundary.
 *   3. **Containment + rebuild** — `crashNow()` kills ONLY the `:voice`
 *      process; this test (the app) survives with an unchanged pid, and the
 *      host rebuilds the habitat in a fresh process, reporting the death.
 *
 * Requires a device/emulator: `gradle :mobile:app:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class VoiceSubstrateTest {

    // NOTE: no spaces in the method name — D8 rejects space characters in
    // generated lambda class names (the runBlocking block below compiles to a
    // nested class inheriting the method name). Backtick names are fine for
    // JVM tests but break instrumentation dexing.
    @Test
    fun voiceHabitatIsolatesAndSurvivesCrash() {
        val readiness = runBlocking {
            withTimeoutOrNull(30_000L) {
                FridayEngine.readinessState.first {
                    it is EngineReadinessState.Ready || it is EngineReadinessState.FailedToWake
                }
            }
        }
        assertTrue("production engine must finish wiring before substrate test: $readiness", readiness is EngineReadinessState.Ready)

        // Exercise the one production supervisor. Creating a second host here
        // races FridayEngine's own supervisor for the same Android Service and
        // can produce competing unbind/rebind sequences after process death.
        val host = FridayEngine.getVoiceOrganismHost()
        val failureSurface = FridayEngine.getFailureSurface()
        assertTrue("production voice substrate should reach BOUND", awaitState(host) { it.state == VoiceOrganismHost.State.BOUND })

            val appPid = Process.myPid()
            val initial = host.state.value
            assertEquals("app pid matches the test process", appPid, initial.appPid)
            assertNotNull("voice habitat reports its pid", initial.voicePid)
            assertNotEquals("voice habitat runs in its own process", appPid, initial.voicePid)

            // R2 contract: capabilities cross the process boundary WITHOUT any
            // download (the habitat reports providers + model manifest truthfully).
            val caps = host.capabilitiesJson()
            assertNotNull("capabilities JSON crosses the boundary", caps)
            assertTrue("capabilities expose the Kokoro model", caps!!.contains("kokoro-int8-en-v0_19"))
            assertTrue("retired Piper model is not advertised", !caps.contains("piper-en-us-amy-low"))
            assertTrue("capabilities expose the Sherpa provider", caps.contains("\"id\":\"sherpa\""))
            assertTrue("capabilities expose the installed Android system TTS provider", caps.contains("\"id\":\"system\""))

            // R2 synthesis: exercise the production local Sherpa provider.
            // If its optional model pack is not provisioned, the explicit
            // installed Android offline-TTS fallback runs in the same process.
            val audio = runBlocking {
                host.synthesizeText(
                    text = "hello from the voice habitat",
                    language = "en",
                    params = VoiceSynthesisParams(preferredProvider = "sherpa")
                )
            }
            assertNotNull("synthesis produced audio from the :voice process", audio)
            assertTrue("audio is a WAV on disk", audio!!.audioFile.exists() && audio.audioFile.length() > 44)

            // The built-in English default resolves to the installed system
            // provider and must produce a real WAV without a model download.
            val systemAudio = runBlocking {
                host.synthesizeText(
                    text = "Friday voice output verification",
                    language = "en",
                    params = VoiceSynthesisParams(preferredProvider = defaultVoiceProviderForLanguage("en"))
                )
            }
            assertNotNull("offline system TTS produces WAV in the :voice process", systemAudio)
            assertTrue("system TTS output is a non-empty WAV", systemAudio!!.audioFile.exists() && systemAudio.audioFile.length() > 44)

            // Containment: crash the voice process, prove the app survives.
            val oldVoicePid = initial.voicePid
            // A process crash is followed by a genuine Android process start.
            // Allow for cold Application/service initialization on a loaded
            // emulator; the bound is generous but finite and never treats a
            // missing/reused process as a successful recovery.
            val rebuiltMs = runBlocking { host.runCrashRestartCycle(timeoutMs = 30_000) }
            assertTrue("host rebuilt the habitat, got: ${rebuiltMs}ms", rebuiltMs >= 0)

            assertEquals("app process pid unchanged after voice crash", appPid, Process.myPid())
            assertEquals("host still tracks the app pid", appPid, host.state.value.appPid)
            assertNotNull("new voice pid present", host.state.value.voicePid)
            assertNotEquals("voice habitat was rebuilt in a fresh process", oldVoicePid, host.state.value.voicePid)
            assertTrue("restart counted", host.state.value.restartCount >= 1)
            assertNotNull("restart timing recorded", host.state.value.lastRestartMs)
            assertTrue(
                "death was reported to the production failure surface",
                failureSurface.recentFailures.value.any {
                    it.subsystem == "VOICE_SUBSTRATE" && it.message.contains("voice process died")
                }
            )
    }

    private fun awaitState(
        host: VoiceOrganismHost,
        timeoutMs: Long = 10_000,
        pred: (VoiceOrganismHost.SubstrateState) -> Boolean
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (pred(host.state.value)) return true
            Thread.sleep(50)
        }
        return pred(host.state.value)
    }
}
