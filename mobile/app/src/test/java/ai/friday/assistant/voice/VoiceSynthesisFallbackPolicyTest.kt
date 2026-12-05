package ai.friday.assistant.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSynthesisFallbackPolicyTest {
    @Test fun failedNeuralProviderMayUseSystemVoice() {
        assertTrue(shouldAttemptSystemTtsFallback("piper", false, null))
        assertTrue(shouldAttemptSystemTtsFallback("sherpa", false, ""))
    }

    @Test fun successfulPrimaryDoesNotFallBack() {
        assertFalse(shouldAttemptSystemTtsFallback("piper", true, null))
    }

    @Test fun systemProviderDoesNotFallBackToItself() {
        assertFalse(shouldAttemptSystemTtsFallback("system", false, null))
    }

    @Test fun referenceVoiceNeverSilentlyChangesIdentity() {
        assertFalse(
            shouldAttemptSystemTtsFallback(
                "pocket",
                false,
                "/data/user/0/ai.friday.assistant/files/voice/ref.wav"
            )
        )
    }

    @Test fun systemTtsFallbackRejectsNetworkAndNotInstalledVoices() {
        assertTrue(isEligibleOfflineSystemVoice(networkRequired = false, notInstalled = false))
        assertFalse(isEligibleOfflineSystemVoice(networkRequired = true, notInstalled = false))
        assertFalse(isEligibleOfflineSystemVoice(networkRequired = false, notInstalled = true))
    }

    @Test fun missingPrimaryProviderDoesNotTriggerUnboundedFallback() {
        assertFalse(shouldAttemptSystemTtsFallback("", false, null))
    }
}
