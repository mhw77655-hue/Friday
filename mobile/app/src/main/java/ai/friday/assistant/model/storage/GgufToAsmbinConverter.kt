package ai.friday.assistant.model.storage

/**
 * Converts a GGUF Q8_0 row into the pinned llm.asm native row layout.
 *
 * GGUF stores each 34-byte block as fp16 scale followed by 32 signed values.
 * The native .asmbin worker expects 32 signed values followed by the fp16 scale.
 */
internal object GgufToAsmbinConverter {
    /**
     * Temporary identity implementation. The regression test intentionally
     * fails until the scale/value reorder is implemented.
     */
    internal fun reorderQ8_0Row(ggufRow: ByteArray, elements: Int): ByteArray {
        require(elements > 0 && elements % 32 == 0) { "Q8_0 row elements must be a positive multiple of 32." }
        require(ggufRow.size == (elements / 32) * 34) { "GGUF Q8_0 row has an invalid block length." }
        return ggufRow.copyOf()
    }
}
