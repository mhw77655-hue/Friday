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
            val bytes = ByteArray(45)
            "RIFF".toByteArray().copyInto(bytes, 0)
            "WAVE".toByteArray().copyInto(bytes, 8)
            wav.writeBytes(bytes)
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

    @Test
    fun `non-empty file without RIFF WAVE signature is not reported ready`() {
        val invalid = File.createTempFile("friday-voice-invalid", ".wav")
        try {
            invalid.writeBytes(ByteArray(45))
            val result = VoiceOrganismHost.VoiceAudio(
                sampleRate = 24_000,
                channels = 1,
                durationMs = 100,
                audioFile = invalid
            )

            assertEquals(
                VoiceOrganismHost.VoiceState.FAILED,
                classifyVoiceSynthesisResult(result)
            )
        } finally {
            invalid.delete()
        }
    }


    @Test
    fun `WAV with invalid sample rate or duration is not reported ready`() {
        val wav = File.createTempFile("friday-voice-metadata", ".wav")
        try {
            val bytes = ByteArray(45)
            "RIFF".toByteArray().copyInto(bytes, 0)
            "WAVE".toByteArray().copyInto(bytes, 8)
            wav.writeBytes(bytes)
            val invalidRate = VoiceOrganismHost.VoiceAudio(
                sampleRate = 0,
                channels = 1,
                durationMs = 100,
                audioFile = wav
            )
            val invalidDuration = invalidRate.copy(sampleRate = 24_000, durationMs = 0)

            assertEquals(
                VoiceOrganismHost.VoiceState.FAILED,
                classifyVoiceSynthesisResult(invalidRate)
            )
            assertEquals(
                VoiceOrganismHost.VoiceState.FAILED,
                classifyVoiceSynthesisResult(invalidDuration)
            )
        } finally {
            wav.delete()
        }
    }

}
