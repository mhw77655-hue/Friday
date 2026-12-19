package ai.friday.assistant.model.storage

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GgufToAsmbinConverterTest {
    @Test
    fun q8_0RowsMoveEachBlockScaleAfterIts32QuantizedValues() {
        val gguf = ByteArray(68)
        gguf[0] = 0x34
        gguf[1] = 0x12
        for (i in 0 until 32) gguf[2 + i] = (i + 1).toByte()
        gguf[34] = 0x78
        gguf[35] = 0x56
        for (i in 0 until 32) gguf[36 + i] = (i + 33).toByte()

        val expected = ByteArray(68)
        for (i in 0 until 32) expected[i] = (i + 1).toByte()
        expected[32] = 0x34
        expected[33] = 0x12
        for (i in 0 until 32) expected[34 + i] = (i + 33).toByte()
        expected[66] = 0x78
        expected[67] = 0x56

        assertArrayEquals(expected, GgufToAsmbinConverter.reorderQ8_0Row(gguf, elements = 64))
    }

    @Test
    fun q8_0RowRejectsPartialBlocks() {
        assertThrows(IllegalArgumentException::class.java) {
            GgufToAsmbinConverter.reorderQ8_0Row(ByteArray(33), elements = 32)
        }
    }
}
