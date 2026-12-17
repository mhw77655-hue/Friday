package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceModelManifestTest {
    @Test fun sileroVadIsPinnedAsASmallRawOnnxModel() {
        val entry = VoiceModelManifest.sileroVadInt8
        assertTrue(VoiceModelManifest.ALL.contains(entry))
        assertEquals("silero_vad.int8.onnx", entry.archiveFileName)
        assertEquals(entry.archiveFileName, entry.modelFile)
        assertTrue(entry.tokensFile.isBlank())
        assertTrue(entry.voicesFile.isBlank())
        assertEquals(1L, entry.sizeMb)
        assertEquals(
            "c36d490aff5ab924ca6c7aeec4d8f6bd3d22db6fa17611b9c5b17eae58ac3a20",
            entry.archiveSha256
        )
        assertFalse(entry.downloadUrl.isBlank())
    }

    @Test fun defaultEnglishVoiceDoesNotSelectAnUnprovisionablePiperPack() {
        assertEquals("system", defaultVoiceProviderForLanguage("en"))
        assertEquals("system", defaultVoiceProviderForLanguage("en", "piper"))
        // The simple voice path explicitly selects Android TTS for Arabic too.
        assertEquals("system", defaultVoiceProviderForLanguage("ar-EG", "system"))
        // Legacy callers asking for the neural provider retain the old migration.
        assertEquals("sherpa-arabic", defaultVoiceProviderForLanguage("ar-EG", "piper"))
        assertFalse(VoiceModelManifest.ALL.any { it.providerId == "piper" })
    }
}
