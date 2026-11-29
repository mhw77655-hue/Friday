package ai.friday.assistant.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSynthesisFallbackPolicyTest {
    @Test fun failedNeuralProviderMayUseSystemVoice() {
        assertTrue(shouldAttemptSystemTtsFallback("piper", "{\"success\":false}", null))
        assertTrue(shouldAttemptSystemTtsFallback("sherpa", "{\"success\":false}", ""))
    }

    @Test fun successfulPrimaryDoesNotFallBack() {
        assertFalse(shouldAttemptSystemTtsFallback("piper", "{\"success\":true}", null))
    }

    @Test fun systemProviderDoesNotFallBackToItself() {
        assertFalse(shouldAttemptSystemTtsFallback("system", "{\"success\":false}", null))
    }

    @Test fun referenceVoiceNeverSilentlyChangesIdentity() {
        assertFalse(shouldAttemptSystemTtsFallback("pocket", "{\"success\":false}", "/data/user/0/ai.friday.assistant/files/voice/ref.wav"))
    }

    @Test fun malformedProviderResultFailsClosedToNoFallback() {
        assertTrue(shouldAttemptSystemTtsFallback("piper", "not-json", null))
    }
}
