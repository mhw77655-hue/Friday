package ai.friday.assistant.diagnostics

import android.content.Context
import ai.friday.assistant.livecontrol.FridayEngineeringEventLedger
import ai.friday.assistant.livecontrol.FridayEngineeringCommandBridge
import org.json.JSONObject
import java.io.File
import java.nio.file.Files

/**
 * Privacy-minimised health projection for the durable Live Control command inbox.
 * Only counts, age, expiry totals and ledger integrity state leave the handset.
 */
internal object FridayEngineeringQueueSnapshot {
    fun capture(context: Context, nowEpochMs: Long = System.currentTimeMillis()): JSONObject {
        val root = FridayEngineeringCommandBridge.engineeringStorageRoot(context)
        val commands = File(root, "engineering-commands")
        val pendingDirectory = File(commands, "pending")
        val pending = pendingDirectory.listFiles().orEmpty().filter { it.name.endsWith(".json") }
        val eligiblePending = pending.filter { isEligiblePendingFile(it, pendingDirectory) }
        val pendingNameInvalid = pending.count { !it.name.matches(Regex("^cmd-[0-9a-f]{32}\\.json$")) }
        val pendingSymlink = pending.count { Files.isSymbolicLink(it.toPath()) }
        val pendingNonRegular = pending.count { !it.isFile }
        val pendingPathMismatch = pending.count { file ->
            runCatching {
                file.absoluteFile != file.canonicalFile ||
                    file.canonicalFile.parentFile != pendingDirectory.canonicalFile
            }.getOrDefault(true)
        }
        val pendingSizeInvalid = pending.count { it.length() !in 1..(12 * 1024L) }
        val completed = jsonFiles(File(commands, "completed"))
        val quarantined = jsonFiles(File(commands, "quarantine"))

        val expired = eligiblePending.count { file ->
            runCatching {
                val envelope = JSONObject(file.readText(Charsets.UTF_8))
                val expiry = envelope.optLong("expires_at_epoch_ms", 0L)
                expiry > 0L && expiry <= nowEpochMs
            }.getOrDefault(false)
        }
        val oldestModified = pending.map { it.lastModified() }.filter { it > 0L }.minOrNull()
        val ledgerFile = File(root, "engineering-ledger.jsonl")
        val ledger = runCatching {
            FridayEngineeringEventLedger(ledgerFile).observe(0L, 1)
        }
        val ledgerIntegrity = when {
            ledger.isFailure -> "UNAVAILABLE"
            ledgerFile.exists() -> "VERIFIED"
            else -> "VERIFIED_EMPTY"
        }
        val ledgerEventCount = ledger.getOrNull()?.optInt("head_sequence", 0)?.coerceAtLeast(0)

        return JSONObject()
            .put("pending_count", pending.size)
            .put("eligible_pending_count", eligiblePending.size)
            .put("unusable_pending_count", (pending.size - eligiblePending.size).coerceAtLeast(0))
            .put("pending_name_invalid_count", pendingNameInvalid)
            .put("pending_symlink_count", pendingSymlink)
            .put("pending_non_regular_count", pendingNonRegular)
            .put("pending_path_mismatch_count", pendingPathMismatch)
            .put("pending_size_invalid_count", pendingSizeInvalid)
            .put("completed_count", completed.size)
            .put("quarantined_count", quarantined.size)
            .put("expired_pending_count", expired)
            .put("oldest_pending_age_ms", oldestModified?.let { (nowEpochMs - it).coerceAtLeast(0L) } ?: JSONObject.NULL)
            .put("ledger_integrity", ledgerIntegrity)
            .put("ledger_event_count", ledgerEventCount ?: JSONObject.NULL)
            .put("queue_capacity", 32)
            .put("privacy", JSONObject()
                .put("command_ids_included", false)
                .put("command_arguments_included", false)
                .put("command_results_included", false)
                .put("raw_errors_included", false)
                .put("file_contents_included", false))
    }

    private fun isEligiblePendingFile(file: File, directory: File): Boolean = runCatching {
        val canonical = file.canonicalFile
        file.name.matches(Regex("^cmd-[0-9a-f]{32}\\.json$")) &&
            file.absoluteFile == canonical &&
            canonical.parentFile == directory.canonicalFile &&
            file.isFile &&
            !Files.isSymbolicLink(file.toPath()) &&
            file.length() in 1..(12 * 1024)
    }.getOrDefault(false)

    private fun jsonFiles(directory: File): List<File> =
        directory.listFiles().orEmpty().filter { file ->
            file.name.endsWith(".json") && file.isFile &&
                !Files.isSymbolicLink(file.toPath()) &&
                runCatching { file.canonicalFile.parentFile == directory.canonicalFile }.getOrDefault(false)
        }
}
