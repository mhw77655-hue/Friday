package ai.friday.assistant.latency

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs optional speech-cache preloads one at a time. A timeout or failed
 * preload stops the queue so a slow TTS provider cannot accumulate Binder work.
 */
internal suspend fun runSequentialPreloads(
    phrases: List<String>,
    timeoutMs: Long,
    spacingMs: Long,
    preload: suspend (String) -> Boolean
): Boolean {
    require(timeoutMs > 0L) { "Preload timeout must be positive." }
    require(spacingMs >= 0L) { "Preload spacing cannot be negative." }

    for ((index, phrase) in phrases.withIndex()) {
        val completed = withTimeoutOrNull(timeoutMs) { preload(phrase) } ?: return false
        if (!completed) return false
        if (index < phrases.lastIndex && spacingMs > 0L) delay(spacingMs)
    }
    return true
}
