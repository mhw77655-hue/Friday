package ai.friday.assistant.bootstrap.plan

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Minimal execution evidence for the existing WorkManager-backed Builder.
 *
 * This records worker entry/exit only. WorkManager state remains authoritative
 * for queued/running/succeeded/failed status; a heartbeat is not proof that a
 * task completed or that the phone stayed alive continuously.
 */
internal class BuilderExecutionHeartbeatStore(
    private val file: File,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context) : this(
        File(context.noBackupFilesDir, "builder-runtime/heartbeat.json")
    )

    fun recordStarted(runAttemptCount: Int) = synchronized(LOCK) {
        val previous = readUnsafe()
        val wasInterrupted = previous?.optString("state") == STATE_RUNNING
        val startedAt = nowMs().coerceAtLeast(1L)
        val next = JSONObject()
            .put("schema_version", SCHEMA_VERSION)
            .put("state", STATE_RUNNING)
            .put("last_started_at_epoch_ms", startedAt)
            .put("last_finished_at_epoch_ms", previous?.optLong("last_finished_at_epoch_ms") ?: 0L)
            .put("last_duration_ms", previous?.optLong("last_duration_ms")?.coerceAtLeast(0L) ?: 0L)
            .put("last_run_attempt", runAttemptCount.coerceAtLeast(0))
            .put(
                "interrupted_run_count",
                (previous?.optInt("interrupted_run_count") ?: 0).coerceAtLeast(0) +
                    if (wasInterrupted) 1 else 0
            )
            .put(
                "last_interrupted_start_at_epoch_ms",
                if (wasInterrupted) previous?.optLong("last_started_at_epoch_ms") ?: 0L
                else previous?.optLong("last_interrupted_start_at_epoch_ms") ?: 0L
            )
        writeUnsafe(next)
    }

    fun recordFinished() = synchronized(LOCK) {
        val previous = readUnsafe() ?: return@synchronized
        if (previous.optString("state") != STATE_RUNNING) return@synchronized
        val finishedAt = nowMs().coerceAtLeast(1L)
        val startedAt = previous.optLong("last_started_at_epoch_ms").coerceAtLeast(1L)
        previous.put("state", STATE_FINISHED)
            .put("last_finished_at_epoch_ms", finishedAt)
            .put("last_duration_ms", (finishedAt - startedAt).coerceAtLeast(0L))
        writeUnsafe(previous)
    }

    fun snapshot(): JSONObject? = synchronized(LOCK) {
        val stored = readUnsafe() ?: return@synchronized null
        if (stored.optInt("schema_version") != SCHEMA_VERSION ||
            stored.optString("state") !in setOf(STATE_RUNNING, STATE_FINISHED)
        ) return@synchronized null
        val startedAt = stored.optLong("last_started_at_epoch_ms").coerceAtLeast(0L)
        val now = nowMs().coerceAtLeast(0L)
        JSONObject()
            .put("state", stored.optString("state"))
            .put("last_started_at_epoch_ms", startedAt)
            .put("last_finished_at_epoch_ms", stored.optLong("last_finished_at_epoch_ms").coerceAtLeast(0L))
            .put("last_duration_ms", stored.optLong("last_duration_ms").coerceAtLeast(0L))
            .put("last_run_attempt", stored.optInt("last_run_attempt").coerceAtLeast(0))
            .put("interrupted_run_count", stored.optInt("interrupted_run_count").coerceAtLeast(0))
            .put("last_interrupted_start_at_epoch_ms", stored.optLong("last_interrupted_start_at_epoch_ms").coerceAtLeast(0L))
            .put("running_age_ms", if (stored.optString("state") == STATE_RUNNING && startedAt > 0L) {
                (now - startedAt).coerceAtLeast(0L)
            } else JSONObject.NULL)
    }

    private fun readUnsafe(): JSONObject? {
        if (!file.isFile || file.length() !in 1..MAX_FILE_BYTES.toLong()) return null
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    private fun writeUnsafe(value: JSONObject) {
        val directory = file.parentFile ?: throw IllegalStateException("Builder heartbeat directory is missing.")
        check(directory.isDirectory || directory.mkdirs()) { "Could not create Builder heartbeat directory." }
        val temporary = File(directory, file.name + ".tmp")
        FileOutputStream(temporary).use { output ->
            output.write(value.toString().toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        private const val SCHEMA_VERSION = 1
        private const val MAX_FILE_BYTES = 4 * 1024
        private const val STATE_RUNNING = "RUNNING"
        private const val STATE_FINISHED = "FINISHED"
        private val LOCK = Any()
    }
}
