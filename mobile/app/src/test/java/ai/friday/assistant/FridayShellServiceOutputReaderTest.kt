package ai.friday.assistant

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InterruptedIOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShellServiceOutputReaderTest {
    @Test
    fun `reader retains only the configured byte limit while draining the stream`() {
        val output = ByteArrayOutputStream()

        val failure = drainBoundedProcessOutput(
            ByteArrayInputStream("abcdef".toByteArray()),
            output,
            maxBytes = 3
        )

        assertNull(failure)
        assertEquals("abc", output.toString("UTF-8"))
    }

    @Test
    fun `interrupted close is returned as an expected reader termination`() {
        val input = object : InputStream() {
            private var delivered = false

            override fun read(): Int {
                if (!delivered) {
                    delivered = true
                    return 'x'.code
                }
                throw InterruptedIOException("read interrupted by close() on another thread")
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (!delivered) {
                    delivered = true
                    buffer[offset] = 'x'.code.toByte()
                    return 1
                }
                throw InterruptedIOException("read interrupted by close() on another thread")
            }
        }
        val output = ByteArrayOutputStream()

        val failure = drainBoundedProcessOutput(input, output, maxBytes = 8)

        assertTrue(failure is InterruptedIOException)
        assertEquals("x", output.toString("UTF-8"))
    }
}
