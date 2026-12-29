package ai.friday.assistant.voice

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSynthesisHealthPolicyTest {

    @Test
    fun `missing or empty synthesis artifact is not reported ready`() {
        val missing = File.createTempFile("friday-voice-missing", ".wav").apply {
            delete()
        }
        val result = VoiceOrganismHost.VoiceAudio(
            sampleRate = 24_000,
            channels = 1,
            durationMs = 0,
            audioFile = missing
        )

        assertEquals(
            VoiceOrganismHost.VoiceState.FAILED,
            classifyVoiceSynthesisResult(result)
        )
    }

    @Test
    fun `non-empty WAV synthesis artifact is reported ready`() {
        val wav = File.createTempFile("friday-voice-valid", ".wav")
        try {
            wav.writeBytes(ByteArray(45))
            val result = VoiceOrganismHost.VoiceAudio(
                sampleRate = 24_000,
                channels = 1,
                durationMs = 100,
                audioFile = wav
            )

            assertEquals(
                VoiceOrganismHost.VoiceState.READY,
                classifyVoiceSynthesisResult(result)
            )
        } finally {
            wav.delete()
        }
    }
}
