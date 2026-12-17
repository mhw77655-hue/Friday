package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemTtsDefaultSelectionTest {
    @Test
    fun `system TTS is the default for English and Egyptian Arabic`() {
        assertEquals("system", defaultVoiceProviderForLanguage("en-US"))
        assertEquals("sherpa-arabic", defaultVoiceProviderForLanguage("ar-EG"))
        assertEquals("sherpa-arabic", defaultVoiceProviderForLanguage("ar-EG", "system"))
    }

    @Test
    fun `reply profile forces system TTS while preserving language and speech tuning`() {
        val original = VoiceProfile(
            id = "owner",
            name = "Owner voice",
            language = "ar-EG",
            preferredProvider = "sherpa-arabic",
            speechRate = 0.9f,
            pitch = 1.1f
        )
        val selected = systemTtsReplyProfile(original)
        assertEquals("system", selected.preferredProvider)
        assertEquals("ar-EG", selected.language)
        assertEquals(0.9f, selected.speechRate)
        assertEquals(1.1f, selected.pitch)
    }

    @Test
    fun `explicit provider selection remains respected while stale Piper migrates`() {
        assertEquals("sherpa", defaultVoiceProviderForLanguage("en-US", "sherpa"))
        assertEquals("sherpa-arabic", defaultVoiceProviderForLanguage("ar-EG", "piper"))
    }
}
