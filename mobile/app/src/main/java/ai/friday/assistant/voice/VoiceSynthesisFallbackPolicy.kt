package ai.friday.assistant.voice

/** Pure policy: only a failed non-system, non-cloned request may fall back once to Android TTS. */
internal fun shouldAttemptSystemTtsFallback(
    primaryProviderId: String,
    primarySucceeded: Boolean,
    referenceAudioPath: String?
): Boolean {
    if (primaryProviderId.isBlank() || primaryProviderId == "system" || !referenceAudioPath.isNullOrBlank()) return false
    return !primarySucceeded
}


/** True only when Android reports a resident, non-network TTS voice. */
internal fun isEligibleOfflineSystemVoice(networkRequired: Boolean, notInstalled: Boolean): Boolean =
    !networkRequired && !notInstalled
