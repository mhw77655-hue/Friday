package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoonshineModelSelectionTest {
    @Test fun arabicLocalesSelectTheArabicModel() {
        assertEquals(VoiceModelManifest.moonshineArabicV2, MoonshineModelSelection.forLocale("ar-EG"))
        assertEquals(VoiceModelManifest.moonshineArabicV2, MoonshineModelSelection.forLocale("ar"))
    }

    @Test fun englishLocalesSelectTheEnglishModel() {
        assertEquals(VoiceModelManifest.moonshineEnglishV2, MoonshineModelSelection.forLocale("en-US"))
        assertEquals(VoiceModelManifest.moonshineEnglishV2, MoonshineModelSelection.forLocale("en-GB"))
    }

    @Test fun unsupportedLanguagesDoNotSilentlyRouteToAnotherModel() {
        assertNull(MoonshineModelSelection.forLocale("fr-FR"))
        assertNull(MoonshineModelSelection.forLocale(""))
    }
}
