package ai.friday.assistant

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InterruptedIOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShellOutputReaderTest {
    @Test
    fun `interrupted pipe read during cancellation is treated as normal shutdown`() {
        val input = object : InputStream() {
            override fun read(): Int =
                throw InterruptedIOException("read interrupted by close() on another thread")
        }

        val failure = drainProcessOutput(
            input = input,
            output = ByteArrayOutputStream(),
            maxBytes = 128,
            cancellationRequested = { true }
        )

        assertNull(failure)
    }

    @Test
    fun `unexpected pipe read failure is returned to the caller`() {
        val input = object : InputStream() {
            override fun read(): Int =
                throw InterruptedIOException("unexpected pipe interruption")
        }

        val failure = drainProcessOutput(
            input = input,
            output = ByteArrayOutputStream(),
            maxBytes = 128,
            cancellationRequested = { false }
        )

        assertTrue(failure is InterruptedIOException)
        assertEquals("unexpected pipe interruption", failure?.message)
    }

    @Test
    fun `reader retains only the configured prefix while consuming normal output`() {
        val output = ByteArrayOutputStream()

        val failure = drainProcessOutput(
            input = ByteArrayInputStream("abcdefgh".toByteArray()),
            output = output,
            maxBytes = 3,
            cancellationRequested = { false }
        )

        assertNull(failure)
        assertEquals("abc", output.toString("UTF-8"))
    }
}
