package ai.friday.assistant.model.asm

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsmWorkerProtocolPointTest {
    @Test
    fun `encodes one group and mark per raw text without invoking chat template`() {
        val frame = AsmWorkerProtocol.encodePoint(listOf("hello", "semantic memory"))
        val header = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN)
        val payloadLength = header.int
        assertEquals(AsmWorkerProtocol.VERSION, header.get().toInt())
        assertEquals(AsmWorkerProtocol.Type.POINT, header.get().toInt() and 0xff)
        assertEquals(0, header.short.toInt())
        assertEquals(frame.size - 8, payloadLength)

        val payload = ByteBuffer.wrap(frame, 8, payloadLength).slice().order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, payload.int) // flags
        assertEquals(6, payload.int) // two groups, each GROUP + TEXT + MARK
        assertEquals(0L, payload.long)

        assertEquals(AsmWorkerProtocol.SegmentKind.GROUP, payload.int)
        assertEquals(0, payload.int)
        assertEquals(AsmWorkerProtocol.SegmentKind.TEXT, payload.int)
        val firstLength = payload.int
        val first = ByteArray(firstLength)
        payload.get(first)
        assertArrayEquals("hello".toByteArray(Charsets.UTF_8), first)
        assertEquals(AsmWorkerProtocol.SegmentKind.MARK, payload.int)
        assertEquals(0, payload.int)

        assertEquals(AsmWorkerProtocol.SegmentKind.GROUP, payload.int)
        assertEquals(0, payload.int)
        assertEquals(AsmWorkerProtocol.SegmentKind.TEXT, payload.int)
        val secondLength = payload.int
        val second = ByteArray(secondLength)
        payload.get(second)
        assertArrayEquals("semantic memory".toByteArray(Charsets.UTF_8), second)
        assertEquals(AsmWorkerProtocol.SegmentKind.MARK, payload.int)
        assertEquals(0, payload.int)
        assertEquals(0, payload.remaining())
    }

    @Test
    fun `decodes finite hidden vector and preserves group mark and token position`() {
        val payload = ByteBuffer.allocate(16 + 3 * 4).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(2)
            .putInt(0)
            .putInt(3)
            .putInt(19)
            .putFloat(0.25f)
            .putFloat(-1.5f)
            .putFloat(2.0f)
            .array()

        val hidden = AsmWorkerProtocol.parseHidden(payload)

        assertEquals(2L, hidden.groupIndex)
        assertEquals(0L, hidden.markIndex)
        assertEquals(3, hidden.dimension)
        assertEquals(19L, hidden.position)
        assertArrayEquals(floatArrayOf(0.25f, -1.5f, 2.0f), hidden.values, 0.0f)
    }

    @Test
    fun `rejects malformed hidden vectors and non finite values`() {
        val short = runCatching { AsmWorkerProtocol.parseHidden(ByteArray(16)) }
        assertTrue(short.isFailure)

        val nonFinite = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(0).putInt(0).putInt(1).putInt(0).putFloat(Float.NaN).array()
        assertTrue(runCatching { AsmWorkerProtocol.parseHidden(nonFinite) }.isFailure)
    }

    @Test
    fun `rejects oversized and empty point batches`() {
        assertTrue(runCatching { AsmWorkerProtocol.encodePoint(emptyList()) }.isFailure)
        assertTrue(
            runCatching {
                AsmWorkerProtocol.encodePoint(listOf("x".repeat(AsmWorkerProtocol.MAX_POINT_TEXT_BYTES + 1)))
            }.isFailure
        )
        assertTrue(
            runCatching {
                AsmWorkerProtocol.encodePoint(List(AsmWorkerProtocol.MAX_POINT_TEXTS + 1) { "x" })
            }.isFailure
        )
    }
}
