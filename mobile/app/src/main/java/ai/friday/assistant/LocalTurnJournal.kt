package ai.friday.assistant

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Bounded app-private conversation journal.
 *
 * Every accepted append completes its future only after the file descriptor has
 * been synced. Queue saturation is explicit: an event is rejected and its
 * future fails rather than silently discarding an older accepted event.
 */
object LocalTurnJournal {
    private const val MAX_BYTES = 1_048_576L
    private const val MAX_ENTRIES = 1_000
    private const val MAX_ENTRY_CHARS = 20_000
    private const val FILE_NAME = "turns.jsonl"

    private val journalExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(128),
        { runnable -> Thread(runnable, "FridayTurnJournal").apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy()
    )

    @Volatile
    private var journal: DurableTurnJournal? = null

    fun initialize(context: Context) {
        initialize(File(context.applicationContext.filesDir, "memory/turn-journal"))
    }

    internal fun initialize(directory: File) {
        journal = DurableTurnJournal(directory, journalExecutor)
    }

    /**
     * Returns a future that completes only after the event is durably appended.
     * Callers that need a persistence guarantee must await this result.
     */
    fun logTurn(fromFriday: Boolean, text: String): CompletableFuture<JournalAppendResult?> {
        val current = journal ?: return failedFuture(
            IllegalStateException("LocalTurnJournal has not been initialized")
        )
        return current.append(fromFriday, text)
    }

    /** Test-only barrier for deterministic assertions after queued journal writes. */
    internal fun flushForTesting(timeoutMs: Long = 5_000L): Boolean =
        journal?.flush(timeoutMs) ?: false

    private fun <T> failedFuture(error: Throwable): CompletableFuture<T> =
        CompletableFuture<T>().also { it.completeExceptionally(error) }

    private const val TAG = "LocalTurnJournal"
}

/** Result returned only after the append has been synced to storage. */
internal data class JournalAppendResult(
    val eventId: String,
    val durableBytes: Long
)

/** Explicit failure used when the bounded journal queue cannot accept an event. */
internal class JournalQueueFullException(cause: RejectedExecutionException) :
    IOException("Turn journal queue is full; event was not persisted", cause)

/**
 * Small, testable durable journal writer. The executor is injected so tests can
 * deterministically exercise backpressure without depending on scheduler timing.
 */
internal class DurableTurnJournal(
    private val directory: File,
    private val executor: ThreadPoolExecutor,
    private val maxBytes: Long = 1_048_576L,
    private val maxEntries: Int = 1_000,
    private val maxEntryChars: Int = 20_000
) {
    private val lock = Any()

    fun append(fromFriday: Boolean, text: String): CompletableFuture<JournalAppendResult?> {
        if (text.isBlank()) return CompletableFuture.completedFuture(null)

        val eventId = UUID.randomUUID().toString()
        val completion = CompletableFuture<JournalAppendResult?>()
        try {
            executor.execute {
                try {
                    val durableBytes = synchronized(lock) {
                        if (!directory.exists() && !directory.mkdirs()) {
                            throw IOException("Could not create private journal directory")
                        }
                        val file = File(directory, "turns.jsonl")
                        val entry = buildString {
                            append("{\"schema_version\":1,\"event_id\":\"")
                            append(eventId)
                            append("\",\"timestamp\":")
                            append(System.currentTimeMillis())
                            append(",\"speaker\":\"")
                            append(if (fromFriday) "friday" else "user")
                            append("\",\"text\":\"")
                            append(escapeJson(text.take(maxEntryChars)))
                            append("\"}")
                        }
                        FileOutputStream(file, true).use { output ->
                            output.write((entry + "\n").toByteArray(StandardCharsets.UTF_8))
                            output.fd.sync()
                        }
                        compactIfNeeded(file)
                        file.length()
                    }
                    completion.complete(JournalAppendResult(eventId, durableBytes))
                } catch (error: Throwable) {
                    Log.e("LocalTurnJournal", "Could not durably append private turn journal entry", error)
                    completion.completeExceptionally(error)
                }
            }
        } catch (rejected: RejectedExecutionException) {
            val visibleFailure = JournalQueueFullException(rejected)
            Log.e("LocalTurnJournal", "Turn journal rejected an event because its bounded queue is full", visibleFailure)
            completion.completeExceptionally(visibleFailure)
        }
        return completion
    }

    fun flush(timeoutMs: Long): Boolean {
        val barrier = CountDownLatch(1)
        return try {
            executor.execute { barrier.countDown() }
            barrier.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    private fun compactIfNeeded(file: File) {
        if (file.length() <= maxBytes) return

        val retainedText = RandomAccessFile(file, "r").use { input ->
            val start = (input.length() - maxBytes).coerceAtLeast(0L)
            input.seek(start)
            val bytes = ByteArray((input.length() - start).toInt())
            input.readFully(bytes)
            String(bytes, StandardCharsets.UTF_8).substringAfter('\n', "")
        }
        val retained = retainedText.lineSequence()
            .filter { it.isNotBlank() }
            .takeLast(maxEntries)
            .toList()
        val compacted = retained.joinToString(
            separator = "\n",
            postfix = if (retained.isEmpty()) "" else "\n"
        )

        // Write and sync a sibling file first so a crash during compaction does
        // not truncate the last known-good journal.
        val temporary = File(directory, "turns.jsonl.compacting")
        FileOutputStream(temporary, false).use { output ->
            output.write(compacted.toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
        }
        if (!temporary.renameTo(file)) {
            temporary.delete()
            throw IOException("Could not atomically replace compacted turn journal")
        }
    }

    private fun escapeJson(value: String): String = buildString(value.length + 16) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
    }
}
