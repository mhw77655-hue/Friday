package ai.friday.assistant.model.storage

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GgufInspectorTest {
    @Test
    fun readsArchitectureAndTensorDirectoryWithoutLoadingWeights() {
        val file = File.createTempFile("friday-gguf-", ".gguf")
        try {
            file.writeBytes(validSingleTensorGguf())
            val result = GgufInspector.inspect(file)
            assertEquals("llama", result.architecture)
            assertEquals("Fixture", result.name)
            assertEquals(1L, result.tensorCount)
            assertEquals(2L, result.metadataCount)
            assertTrue(0L in result.tensorTypes)
            assertEquals(144L, result.fileBytes)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMagicOnlyFakeFixture() {
        val file = File.createTempFile("friday-gguf-fake-", ".gguf")
        try {
            file.writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x03, 0x00, 0x00, 0x00))
            GgufInspector.inspect(file)
        } finally {
            file.delete()
        }
    }

    private fun validSingleTensorGguf(): ByteArray {
        val bytes = ByteBuffer.allocate(144).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        bytes.putInt(3)
        bytes.putLong(1L) // tensor count
        bytes.putLong(2L) // metadata count
        putString(bytes, "general.architecture")
        bytes.putInt(8) // string
        putString(bytes, "llama")
        putString(bytes, "general.name")
        bytes.putInt(8)
        putString(bytes, "Fixture")
        putString(bytes, "weight")
        bytes.putInt(1) // dimensions
        bytes.putLong(4L)
        bytes.putInt(0) // F32
        bytes.putLong(0L) // tensor data offset
        while (bytes.position() < 128) bytes.put(0)
        bytes.putFloat(1f)
        bytes.putFloat(2f)
        bytes.putFloat(3f)
        bytes.putFloat(4f)
        return bytes.array()
    }

    private fun putString(buffer: ByteBuffer, value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        buffer.putLong(encoded.size.toLong())
        buffer.put(encoded)
    }
}
