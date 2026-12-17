package ai.friday.assistant.voice

import ai.friday.assistant.voice.provider.VoiceQuality

/**
 * R2 — Friday's voice identity, independent of any TTS engine.
 *
 * A [VoiceProfile] describes *desired* voice behavior (language, rate, pitch,
 * pronunciation, quality/resource preference) and, only where available, the
 * provider/voice mapping that currently satisfies it. The nervous system never
 * sees an engine — it speaks to the capability contract, and the habitat's
 * selector maps a profile onto whatever provider best satisfies it today.
 */
data class VoiceProfile(
    val id: String,
    val name: String,
    /** BCP-47-ish tag, e.g. "en", "ar-EG". */
    val language: String,
    /** Preferred provider id when the user has one ("sherpa", "system"). */
    val preferredProvider: String? = null,
    /** Preferred provider-local voice id when known (e.g. "speaker_0"). */
    val preferredVoice: String? = null,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    /** word → pronunciation hint, merged with the app VocabularyStore. */
    val pronunciation: Map<String, String> = emptyMap(),
    /** Provider fallback order (ids); when empty the selector picks by priority. */
    val fallbackProviders: List<String> = emptyList(),
    val qualityPreference: VoiceQuality = VoiceQuality.HIGH,
    val resourcePreference: ResourcePreference = ResourcePreference.BALANCED,
    /** App-private reference recording chosen as this voice identity's source. */
    val referenceAudioPath: String? = null,
    /** Optional exact transcript for reference-conditioned engines that require it. */
    val referenceTranscript: String? = null
)

/** Coarse resource trade-off preference for voice synthesis. */
enum class ResourcePreference { BATTERY, BALANCED, QUALITY }

/**
 * Resolve the requested local voice provider. The built-in default is Android's
 * installed offline TTS; optional neural packs are selected only when a user
 * explicitly chooses a provider that is actually provisioned.
 */
fun defaultVoiceProviderForLanguage(language: String, preferredProvider: String? = null): String {
    val requested = preferredProvider?.trim().orEmpty()
    // The simple voice default uses Android's existing SystemTtsVoiceProvider
    // for both English and Egyptian Arabic. Explicit non-legacy preferences
    // remain respected; stale Piper profiles migrate to the system provider.
    return when {
        requested.isBlank() || requested == "piper" -> "system"
        else -> requested
    }
}

/** The built-in default voice profile — "Friday" — seeded when no profiles exist yet. */
val DefaultFridayVoiceProfile = VoiceProfile(
    id = "friday",
    name = "Friday",
    language = "en",
    preferredProvider = "system",
    preferredVoice = null,
    speechRate = 1.0f,
    pitch = 1.0f,
    qualityPreference = VoiceQuality.HIGH,
    resourcePreference = ResourcePreference.BALANCED
)

/** Keep normal Friday replies on Android's system TTS provider. */
internal fun systemTtsReplyProfile(profile: VoiceProfile): VoiceProfile =
    profile.copy(preferredProvider = "system")
