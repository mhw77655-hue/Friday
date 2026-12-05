package ai.friday.assistant.voice

/**
 * Shared bounds for a single locally-recognized microphone turn.
 *
 * 60-second turns were previously impossible: Silero forced a 10-second
 * segment and the first-segment consumer stopped capture immediately. A
 * 30-second ceiling keeps capture memory below 1 MiB of PCM while matching
 * MoonshineSpeechInput's bounded WAV admission.
 */
internal object VoiceCaptureLimits {
    const val SAMPLE_RATE = 16_000
    const val CHANNELS = 1
    const val BYTES_PER_SAMPLE = 2
    const val WAV_HEADER_BYTES = 44
    const val MAX_UTTERANCE_SECONDS = 30
    const val MAX_PCM_BYTES =
        SAMPLE_RATE * CHANNELS * BYTES_PER_SAMPLE * MAX_UTTERANCE_SECONDS
    const val MAX_WAV_BYTES = WAV_HEADER_BYTES + MAX_PCM_BYTES
}
