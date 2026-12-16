package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemTtsDefaultSelectionTest {
    @Test
    fun `system TTS is the default for English and Egyptian Arabic`() {
        assertEquals("system", defaultVoiceProviderForLanguage("en-US"))
        assertEquals("system", defaultVoiceProviderForLanguage("ar-EG"))
        assertEquals("system", defaultVoiceProviderForLanguage("ar-EG", "system"))
    }

    @Test
    fun `explicit provider selection remains respected while stale Piper migrates`() {
        assertEquals("sherpa", defaultVoiceProviderForLanguage("en-US", "sherpa"))
        assertEquals("system", defaultVoiceProviderForLanguage("ar-EG", "piper"))
    }
}
