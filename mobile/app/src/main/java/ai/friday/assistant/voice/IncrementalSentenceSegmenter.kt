package ai.friday.assistant.voice

/**
 * Converts an incremental model text stream into speakable chunks without
 * waiting for the complete answer. Sentence punctuation is preferred; a
 * bounded word-boundary flush prevents very long unpunctuated output stalling.
 */
internal class IncrementalSentenceSegmenter(
    private val maxBufferedChars: Int = 140,
    private val minSplitChars: Int = 80
) {
    private val buffer = StringBuilder()

    @Synchronized
    fun append(delta: String): List<String> {
        if (delta.isEmpty()) return emptyList()
        buffer.append(delta)
        val ready = mutableListOf<String>()

        while (true) {
            val boundary = findSentenceBoundary()
            if (boundary < 0) break
            val chunk = buffer.substring(0, boundary).trim()
            if (chunk.isNotEmpty()) ready += chunk
            buffer.delete(0, boundary)
            trimLeadingWhitespace()
        }

        if (buffer.length >= maxBufferedChars) {
            val split = findWordBoundary()
            if (split >= minSplitChars) {
                val chunk = buffer.substring(0, split).trim()
                if (chunk.isNotEmpty()) ready += chunk
                buffer.delete(0, split + 1)
                trimLeadingWhitespace()
            }
        }
        return ready
    }

    @Synchronized
    fun finish(): String? {
        val tail = buffer.toString().trim()
        buffer.setLength(0)
        return tail.takeIf { it.isNotEmpty() }
    }

    private fun findSentenceBoundary(): Int {
        for (index in 0 until buffer.length) {
            val current = buffer[index]
            if (current == '\n') return index + 1
            if (current !in SENTENCE_PUNCTUATION) continue

            var next = index + 1
            while (next < buffer.length && buffer[next] in CLOSING_MARKS) next++
            if (next < buffer.length && buffer[next].isWhitespace()) return next + 1
        }
        return -1
    }

    private fun findWordBoundary(): Int {
        val limit = minOf(maxBufferedChars, buffer.length - 1)
        for (index in limit downTo minSplitChars) {
            if (buffer[index].isWhitespace()) return index
        }
        return -1
    }

    private fun trimLeadingWhitespace() {
        while (buffer.isNotEmpty() && buffer[0].isWhitespace()) buffer.deleteCharAt(0)
    }

    private companion object {
        val SENTENCE_PUNCTUATION = setOf('.', '!', '?', '。', '！', '？', '؟', '؛', '،')
        val CLOSING_MARKS = setOf('"', '\'', '”', '’', ')', ']', '»', '}')
    }
}
