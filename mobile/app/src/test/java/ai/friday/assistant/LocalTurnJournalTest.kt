package ai.friday.assistant

import java.io.File
import java.nio.file.Files
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LocalTurnJournalTest {
    @Test
    fun appendAcknowledgesOnlyAfterUserAndFridayEventsAreDurable() {
        val directory = Files.createTempDirectory("friday-turn-journal").toFile()
        val executor = newExecutor()
        try {
            val journal = DurableTurnJournal(directory, executor)
            val user = journal.append(false, "hello\nFriday").get(5, TimeUnit.SECONDS)
            val friday = journal.append(true, "Hello back").get(5, TimeUnit.SECONDS)

            val file = File(directory, "turns.jsonl")
            val content = file.readText()
            assertTrue(file.isFile)
            assertTrue(user != null && content.contains(user.eventId))
            assertTrue(friday != null && content.contains(friday.eventId))
            assertTrue(content.contains("\"schema_version\":1"))
            assertTrue(content.contains("\"speaker\":\"user\""))
            assertTrue(content.contains("\"speaker\":\"friday\""))
            assertTrue(content.contains("hello\\nFriday"))
            assertTrue(content.contains("Hello back"))
        } finally {
            executor.shutdownNow()
            directory.deleteRecursively()
        }
    }

    @Test
    fun queueSaturationRejectsNewEventWithoutDiscardingAcceptedWork() {
        val directory = Files.createTempDirectory("friday-turn-journal-pressure").toFile()
        val executor = newExecutor(queueCapacity = 1)
        val workerStarted = CountDownLatch(1)
        val releaseWorker = CountDownLatch(1)
        val queuedWorkRan = AtomicBoolean(false)
        try {
            executor.execute {
                workerStarted.countDown()
                releaseWorker.await()
            }
            assertTrue(workerStarted.await(5, TimeUnit.SECONDS))
            executor.execute { queuedWorkRan.set(true) }

            val journal = DurableTurnJournal(directory, executor)
            val rejected = journal.append(false, "must not disappear")
            try {
                rejected.get(1, TimeUnit.SECONDS)
                fail("A full queue must reject the event explicitly")
            } catch (expected: ExecutionException) {
                assertTrue(expected.cause is JournalQueueFullException)
            }
            assertFalse(File(directory, "turns.jsonl").exists())
        } finally {
            releaseWorker.countDown()
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            directory.deleteRecursively()
        }
        assertTrue("Previously accepted queued work must not be discarded", queuedWorkRan.get())
    }

    @Test
    fun durableEntriesRemainAvailableWhenJournalWriterIsRecreated() {
        val directory = Files.createTempDirectory("friday-turn-journal-restart").toFile()
        val firstExecutor = newExecutor()
        val secondExecutor = newExecutor()
        try {
            val first = DurableTurnJournal(directory, firstExecutor)
                .append(false, "before restart").get(5, TimeUnit.SECONDS)
            firstExecutor.shutdown()
            assertTrue(firstExecutor.awaitTermination(5, TimeUnit.SECONDS))

            val second = DurableTurnJournal(directory, secondExecutor)
                .append(true, "after restart").get(5, TimeUnit.SECONDS)
            val content = File(directory, "turns.jsonl").readText()
            assertTrue(first != null && content.contains(first.eventId))
            assertTrue(second != null && content.contains(second.eventId))
            assertTrue(content.contains("before restart"))
            assertTrue(content.contains("after restart"))
        } finally {
            firstExecutor.shutdownNow()
            secondExecutor.shutdownNow()
            directory.deleteRecursively()
        }
    }

    private fun newExecutor(queueCapacity: Int = 128) = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(queueCapacity),
        { runnable -> Thread(runnable, "FridayTurnJournalTest").apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy()
    )
}
