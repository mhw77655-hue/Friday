package ai.friday.assistant.model.asm

import java.io.ByteArrayInputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsmWorkerProtocolTest {

    @Test
    fun `frame header is little endian and round trips payload`() {
        val payload = byteArrayOf(1, 2, 3, 4)
        val bytes = AsmWorkerProtocol.encodeFrame(AsmWorkerProtocol.Type.TOKEN, payload)

        assertEquals(4, ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).int)
        assertEquals(1, bytes[4].toInt())
        assertEquals(AsmWorkerProtocol.Type.TOKEN.toByte(), bytes[5])
        assertEquals(0, bytes[6].toInt())
        assertEquals(0, bytes[7].toInt())
        val frame = AsmWorkerProtocol.readFrame(ByteArrayInputStream(bytes))
        assertEquals(AsmWorkerProtocol.Type.TOKEN, frame?.type)
        assertArrayEquals(payload, frame?.payload)
    }

    @Test
    fun `cancel is an empty version one worker frame`() {
        val bytes = AsmWorkerProtocol.encodeCancel()
        val frame = AsmWorkerProtocol.readFrame(ByteArrayInputStream(bytes))!!
        assertEquals(AsmWorkerProtocol.Type.CANCEL, frame.type)
        assertEquals(0, frame.payload.size)
    }

    @Test
    fun `generate encodes one raw text segment with reset and deterministic seed`() {
        val frameBytes = AsmWorkerProtocol.encodeGenerate(
            prompt = "Hello Friday",
            maxTokens = 64,
            temperature = 0.25f,
            topP = 0.9f,
            seed = 123L
        )
        val frame = AsmWorkerProtocol.readFrame(ByteArrayInputStream(frameBytes))!!
        assertEquals(AsmWorkerProtocol.Type.GENERATE, frame.type)
        val b = ByteBuffer.wrap(frame.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(AsmWorkerProtocol.GenerateFlag.RESET or AsmWorkerProtocol.GenerateFlag.SEED, b.int)
        assertEquals(64, b.int)
        assertEquals(0.25f, b.float, 0.0001f)
        assertEquals(0.9f, b.float, 0.0001f)
        assertEquals(123L, b.long)
        assertEquals(1, b.int)
        assertEquals(0, b.int)
        assertEquals(AsmWorkerProtocol.SegmentKind.TEXT, b.int)
        val count = b.int
        val text = ByteArray(count)
        b.get(text)
        assertEquals("Hello Friday", String(text, Charsets.UTF_8))
        assertEquals(0, b.remaining())
    }

    @Test
    fun `generate can request model chat template explicitly`() {
        val frame = AsmWorkerProtocol.readFrame(
            ByteArrayInputStream(AsmWorkerProtocol.encodeGenerate("Hello", useChatTemplate = true))
        )!!
        val b = ByteBuffer.wrap(frame.payload).order(ByteOrder.LITTLE_ENDIAN)
        b.position(32)
        assertEquals(AsmWorkerProtocol.SegmentKind.CHAT, b.int)
    }

    @Test
    fun `ready token done and error payloads decode`() {
        val readyBytes = ByteBuffer.allocate(36).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(1).putInt(151936).putInt(2048).putInt(8192).putInt(8192)
            .putInt(1).putInt(2).putInt(4).putInt(4).array()
        val ready = AsmWorkerProtocol.parseReady(readyBytes)
        assertEquals(151936L, ready.vocabularySize)
        assertEquals(2048L, ready.contextLength)
        assertEquals(4L, ready.poolThreads)

        val tokenBytes = ByteBuffer.allocate(11).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(42).putInt(3).put(byteArrayOf(65, 66, 67)).array()
        val token = AsmWorkerProtocol.parseToken(tokenBytes)
        assertEquals(42L, token.first)
        assertArrayEquals(byteArrayOf(65, 66, 67), token.second)

        val doneBytes = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(1).putInt(0).putInt(12).putInt(7)
            .putLong(100).putLong(200).putInt(19).putInt(2048).array()
        val done = AsmWorkerProtocol.parseDone(doneBytes)
        assertEquals(1L, done.stopReason)
        assertEquals(7L, done.generatedTokens)
        assertEquals(2048L, done.contextLength)

        val errorBytes = ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(5).putInt(5).put("bad!!".toByteArray(Charsets.US_ASCII)).array()
        val error = AsmWorkerProtocol.parseError(errorBytes)
        assertEquals(5L, error.code)
        assertEquals("bad!!", error.message)
    }

    @Test
    fun `clean frame boundary eof differs from truncated frame`() {
        assertNull(AsmWorkerProtocol.readFrame(ByteArrayInputStream(byteArrayOf())))
        val truncated = AsmWorkerProtocol.encodeFrame(AsmWorkerProtocol.Type.READY, byteArrayOf(1, 2))
            .copyOf(9)
        try {
            AsmWorkerProtocol.readFrame(ByteArrayInputStream(truncated))
            throw AssertionError("Truncated payload must fail.")
        } catch (expected: EOFException) {
            assertTrue(expected.message.orEmpty().contains("Truncated"))
        }
    }
}
