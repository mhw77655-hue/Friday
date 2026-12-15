package ai.friday.assistant

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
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
    @Test
    fun `closing a blocked reader on another thread does not leak an uncaught exception`() {
        val enteredRead = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val readerFailure = AtomicReference<IOException?>()
        val uncaught = AtomicReference<Throwable?>()
        val input = object : InputStream() {
            override fun read(): Int = read(ByteArray(1), 0, 1)

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                enteredRead.countDown()
                try {
                    if (!closed.await(2, TimeUnit.SECONDS)) return -1
                } catch (interrupted: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("reader interrupted")
                }
                throw InterruptedIOException("read interrupted by close() on another thread")
            }

            override fun close() {
                closed.countDown()
            }
        }
        val reader = Thread({
            readerFailure.set(
                drainBoundedProcessOutput(input, ByteArrayOutputStream(), maxBytes = 8)
            )
        }, "FridayShellOutputReaderTest").apply {
            uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, failure ->
                uncaught.set(failure)
            }
            start()
        }

        assertTrue("reader did not enter read()", enteredRead.await(1, TimeUnit.SECONDS))
        input.close()
        reader.join(1_000)

        assertTrue("reader thread did not terminate", !reader.isAlive)
        assertTrue(readerFailure.get() is InterruptedIOException)
        assertNull(uncaught.get())
    }

}
