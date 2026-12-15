package ai.friday.assistant.latency

/**
 * Internal record of a completed or pending Friday turn.
 * Provider success describes runtime delivery, not factual verification.
 */
data class Turn(
    val fromFriday: Boolean,
    val text: String,
    val providerSucceeded: Boolean = false,
    /** Opaque STT lifecycle identity, when this turn originated from voice input. */
    val voiceTurnId: String? = null,
    /** True when the turn's cognitive path completed before the reply was delivered. */
    val cognitionCompleted: Boolean = false
)
