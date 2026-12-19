package ai.friday.assistant.model.storage

/**
 * Converts a GGUF Q8_0 row into the pinned llm.asm native row layout.
 *
 * GGUF stores each 34-byte block as fp16 scale followed by 32 signed values.
 * The native .asmbin worker expects 32 signed values followed by the fp16 scale.
 */
internal object GgufToAsmbinConverter {
    /**
     * Reorders every GGUF Q8_0 block without dequantizing it.
     *
     * The operation is byte-preserving: each block's 32 signed quantized
     * values are copied first, followed by the original two scale bytes.
     * A new row is returned so the GGUF source remains immutable.
     */
    internal fun reorderQ8_0Row(ggufRow: ByteArray, elements: Int): ByteArray {
        require(elements > 0 && elements % 32 == 0) {
            "Q8_0 row elements must be a positive multiple of 32."
        }
        val blockCount = elements / 32
        val expectedBytes = Math.multiplyExact(blockCount, Q8_0_BLOCK_BYTES)
        require(ggufRow.size == expectedBytes) {
            "GGUF Q8_0 row has an invalid block length."
        }

        val nativeRow = ByteArray(expectedBytes)
        repeat(blockCount) { block ->
            val sourceOffset = block * Q8_0_BLOCK_BYTES
            val targetOffset = sourceOffset
            System.arraycopy(ggufRow, sourceOffset + Q8_0_SCALE_BYTES, nativeRow, targetOffset, Q8_0_VALUES_BYTES)
            System.arraycopy(ggufRow, sourceOffset, nativeRow, targetOffset + Q8_0_VALUES_BYTES, Q8_0_SCALE_BYTES)
        }
        return nativeRow
    }

    private const val Q8_0_VALUES_BYTES = 32
    private const val Q8_0_SCALE_BYTES = 2
    private const val Q8_0_BLOCK_BYTES = Q8_0_VALUES_BYTES + Q8_0_SCALE_BYTES
}
