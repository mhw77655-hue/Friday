package ai.friday.assistant.model.storage

import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModelLibraryCancellationTest {
    @Test
    fun cancellingBlockedProviderReadClosesTheActiveStream() = runBlocking {
        val stream = InterruptResistantInputStream()
        val read = async(Dispatchers.Default) {
            readModelChunk(stream, ByteArray(16))
        }

        assertTrue(withContext(Dispatchers.IO) {
            stream.readEntered.await(2, TimeUnit.SECONDS)
        })

        read.cancelAndJoin()
        assertTrue("Cancellation must close the provider stream", stream.wasClosed.get())
    }

    private class InterruptResistantInputStream : InputStream() {
        val readEntered = CountDownLatch(1)
        private val closeSignal = CountDownLatch(1)
        val wasClosed = AtomicBoolean(false)

        override fun read(): Int {
            readEntered.countDown()
            while (!wasClosed.get()) {
                try {
                    closeSignal.await()
                } catch (_: InterruptedException) {
                    // Simulate a document provider that ignores thread interruption.
                }
            }
            throw IOException("stream closed")
        }

        override fun close() {
            wasClosed.set(true)
            closeSignal.countDown()
        }
    }
}
