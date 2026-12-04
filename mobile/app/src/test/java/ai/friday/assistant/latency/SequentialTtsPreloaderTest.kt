package ai.friday.assistant.latency

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SequentialTtsPreloaderTest {

    @Test
    fun preloadsAreSerializedAndAllComplete() = runBlocking {
        val active = AtomicInteger(0)
        val maximumActive = AtomicInteger(0)
        val completed = mutableListOf<String>()

        val result = runSequentialPreloads(
            phrases = listOf("one", "two", "three"),
            timeoutMs = 1_000L,
            spacingMs = 1L
        ) { phrase ->
            val now = active.incrementAndGet()
            maximumActive.updateAndGet { previous -> maxOf(previous, now) }
            delay(5L)
            completed += phrase
            active.decrementAndGet()
            true
        }

        assertTrue(result)
        assertEquals(1, maximumActive.get())
        assertEquals(listOf("one", "two", "three"), completed)
    }

    @Test
    fun failedPreloadStopsTheRemainingQueue() = runBlocking {
        val attempted = mutableListOf<String>()

        val result = runSequentialPreloads(
            phrases = listOf("one", "broken", "three"),
            timeoutMs = 1_000L,
            spacingMs = 0L
        ) { phrase ->
            attempted += phrase
            phrase != "broken"
        }

        assertFalse(result)
        assertEquals(listOf("one", "broken"), attempted)
    }

    @Test
    fun timedOutPreloadStopsTheRemainingQueue() = runBlocking {
        val attempted = mutableListOf<String>()

        val result = runSequentialPreloads(
            phrases = listOf("slow", "never-start"),
            timeoutMs = 10L,
            spacingMs = 0L
        ) { phrase ->
            attempted += phrase
            delay(100L)
            true
        }

        assertFalse(result)
        assertEquals(listOf("slow"), attempted)
    }
}
