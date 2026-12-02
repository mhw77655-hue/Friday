package ai.friday.assistant.body

/**
 * Conservative model-agnostic token estimate for preflight context budgeting.
 * It is deliberately not presented as an exact tokenizer. A provider's usage
 * metadata is authoritative after inference; before inference we overestimate
 * rather than rely on a handset-local tokenizer/runtime.
 */
object TokenBudgetEstimator {
    fun estimate(text: String): Int {
        if (text.isBlank()) return 0
        val codePoints = text.codePointCount(0, text.length)
        val words = Regex("\\s+").split(text.trim()).count { it.isNotEmpty() }
        val cjkCodePoints = text.codePoints().filter { cp ->
            cp in 0x4E00..0x9FFF || cp in 0x3040..0x30FF || cp in 0xAC00..0xD7AF
        }.count().toInt()
        val characterEstimate = (codePoints + 2) / 3
        return maxOf(words, characterEstimate, cjkCodePoints)
    }
}
