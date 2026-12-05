package ai.friday.assistant.voice

object MoonshineModelSelection {
    fun forLocale(localeTag: String): VoiceModelEntry? =
        when (localeTag.substringBefore('-').lowercase()) {
            "ar" -> VoiceModelManifest.moonshineArabicV2
            "en" -> VoiceModelManifest.moonshineEnglishV2
            else -> null
        }
}
