package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Append-only, hash-chained engineering event ledger.
 *
 * The first production slice records privacy-minimised command lifecycle events.
 * It deliberately stores no arguments, command results, conversations, tokens,
 * personal data or raw failure messages.
 */
internal class FridayEngineeringEventLedger(private val file: File) {
    @Synchronized
    fun append(
        eventType: String,
        commandId: String,
        operation: String,
        status: String,
        failureCode: String?,
        sourceRevision: String,
        manifestHash: String,
        atEpochMs: Long = System.currentTimeMillis()
    ): JSONObject {
        require(eventType in EVENT_TYPES) { "ledger_event_type_invalid" }
        require(commandId.matches(COMMAND_ID)) { "ledger_command_id_invalid" }
        require(operation.matches(OPERATION_ID)) { "ledger_operation_invalid" }
        require(status in STATUSES) { "ledger_status_invalid" }
        require(failureCode == null || failureCode.matches(FAILURE_CODE)) { "ledger_failure_code_invalid" }
        require(sourceRevision.matches(REVISION)) { "ledger_source_revision_invalid" }
        require(manifestHash.matches(HASH)) { "ledger_manifest_hash_invalid" }
        require(atEpochMs > 0) { "ledger_timestamp_invalid" }

        val parent = file.absoluteFile.parentFile ?: error("ledger_parent_missing")
        require(parent.mkdirs() || parent.isDirectory) { "ledger_parent_unavailable" }
        require(parent.canonicalFile == parent.absoluteFile) { "ledger_parent_path_invalid" }
        require(!file.exists() || (file.isFile && !java.nio.file.Files.isSymbolicLink(file.toPath()))) {
            "ledger_file_invalid"
        }
        val existing = verifyAll()
        val commandEvents = existing.filter { it.optString("command_id") == commandId }
        when (eventType) {
            "COMMAND_STARTED" -> require(commandEvents.isEmpty()) { "ledger_command_already_started" }
            "COMMAND_FINISHED" -> require(
                commandEvents.size == 1 && commandEvents.single().optString("event_type") == "COMMAND_STARTED"
            ) { "ledger_command_start_missing_or_already_finished" }
        }
        val previousHash = existing.lastOrNull()?.optString("event_hash").orEmpty().ifEmpty { ZERO_HASH }
        val sequence = existing.size.toLong() + 1L
        val event = JSONObject()
            .put("schema", SCHEMA)
            .put("sequence", sequence)
            .put("at_epoch_ms", atEpochMs)
            .put("event_type", eventType)
            .put("command_id", commandId)
            .put("operation", operation)
            .put("status", status)
            .put("failure_code", failureCode ?: JSONObject.NULL)
            .put("source_revision", sourceRevision.lowercase())
            .put("manifest_hash", manifestHash)
            .put("previous_hash", previousHash)
        val digest = sha256(canonicalJson(event).toByteArray(Charsets.UTF_8))
        event.put("event_hash", digest)
        val line = event.toString() + "\n"
        val bytes = line.toByteArray(Charsets.UTF_8)
        val currentSize = if (file.exists()) file.length() else 0L
        require(currentSize + bytes.size <= MAX_BYTES - RESERVED_BYTES) { "ledger_capacity_reserved_or_full" }
        FileOutputStream(file, true).use { output ->
            output.write(bytes)
            output.fd.sync()
        }
        return event
    }

    /** Return the validated lifecycle pair for recovery without replaying uncertain side effects. */
    @Synchronized
    fun commandState(commandId: String): JSONObject? {
        require(commandId.matches(COMMAND_ID)) { "ledger_command_id_invalid" }
        val matches = verifyAll().filter { it.optString("command_id") == commandId }
        if (matches.isEmpty()) return null
        require(matches.size <= 2 && matches.first().optString("event_type") == "COMMAND_STARTED") {
            "ledger_command_lifecycle_invalid"
        }
        require(matches.size == 1 || matches.last().optString("event_type") == "COMMAND_FINISHED") {
            "ledger_command_lifecycle_invalid"
        }
        return JSONObject()
            .put("started", JSONObject(matches.first().toString()))
            .put("finished", matches.getOrNull(1)?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
    }

    @Synchronized
    fun observe(afterSequence: Long, limit: Int): JSONObject {
        require(afterSequence >= 0L) { "ledger_cursor_invalid" }
        require(limit in 1..MAX_PAGE_SIZE) { "ledger_limit_invalid" }
        val all = verifyAll()
        val selected = all.filter { it.optLong("sequence") > afterSequence }.take(limit)
        val lastSequence = selected.lastOrNull()?.optLong("sequence") ?: afterSequence
        val head = all.lastOrNull()
        val hasMore = all.any { it.optLong("sequence") > lastSequence }
        return JSONObject()
            .put("schema", OBSERVE_SCHEMA)
            .put("integrity", "VERIFIED")
            .put("head_sequence", all.size)
            .put("head_hash", head?.optString("event_hash") ?: ZERO_HASH)
            .put("events", JSONArray().apply { selected.forEach { put(JSONObject(it.toString())) } })
            .put("next_cursor", lastSequence)
            .put("has_more", hasMore)
    }

    private fun verifyAll(): List<JSONObject> {
        if (!file.exists()) return emptyList()
        require(file.isFile && !java.nio.file.Files.isSymbolicLink(file.toPath())) { "ledger_file_invalid" }
        require(file.length() <= MAX_BYTES) { "ledger_size_limit_exceeded" }
        val lines = file.readLines(Charsets.UTF_8)
        val verified = ArrayList<JSONObject>(lines.size)
        var previousHash = ZERO_HASH
        lines.forEachIndexed { index, line ->
            require(line.isNotBlank() && line.length <= MAX_LINE_CHARS) { "ledger_line_invalid" }
            val event = runCatching { JSONObject(line) }.getOrElse { error("ledger_json_invalid") }
            require(event.keys().asSequence().toSet() == EVENT_KEYS) { "ledger_event_fields_invalid" }
            require(event.optString("schema") == SCHEMA) { "ledger_schema_invalid" }
            require(event.optLong("sequence") == index.toLong() + 1L) { "ledger_sequence_invalid" }
            require(event.optString("previous_hash") == previousHash) { "ledger_chain_link_invalid" }
            require(event.optString("event_type") in EVENT_TYPES) { "ledger_event_type_invalid" }
            require(event.optString("command_id").matches(COMMAND_ID)) { "ledger_command_id_invalid" }
            require(event.optString("operation").matches(OPERATION_ID)) { "ledger_operation_invalid" }
            require(event.optString("status") in STATUSES) { "ledger_status_invalid" }
            val failure = event.opt("failure_code")
            require(failure == JSONObject.NULL || (failure is String && failure.matches(FAILURE_CODE))) {
                "ledger_failure_code_invalid"
            }
            require(event.optString("source_revision").matches(REVISION)) { "ledger_source_revision_invalid" }
            require(event.optString("manifest_hash").matches(HASH)) { "ledger_manifest_hash_invalid" }
            require(event.optLong("at_epoch_ms") > 0L) { "ledger_timestamp_invalid" }
            val suppliedHash = event.optString("event_hash")
            val unsigned = JSONObject(event.toString()).apply { remove("event_hash") }
            val expectedHash = sha256(canonicalJson(unsigned).toByteArray(Charsets.UTF_8))
            require(MessageDigest.isEqual(
                suppliedHash.toByteArray(Charsets.US_ASCII),
                expectedHash.toByteArray(Charsets.US_ASCII)
            )) { "ledger_event_hash_invalid" }
            previousHash = suppliedHash
            verified += event
        }
        return verified
    }

    private fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(
            prefix = "{", postfix = "}", separator = ","
        ) { key -> "${JSONObject.quote(key)}:${canonicalJson(value.get(key))}" }
        is JSONArray -> (0 until value.length()).joinToString(
            prefix = "[", postfix = "]", separator = ","
        ) { index -> canonicalJson(value.get(index)) }
        is String -> JSONObject.quote(value)
        is Boolean, is Number -> value.toString()
        else -> error("ledger_value_type_invalid")
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        const val SCHEMA = "friday-engineering-ledger-event-v1"
        const val OBSERVE_SCHEMA = "friday-engineering-ledger-observe-v1"
        const val MAX_PAGE_SIZE = 100
        const val MAX_BYTES = 4 * 1024 * 1024L
        private const val RESERVED_BYTES = 8 * 1024L
        private const val MAX_LINE_CHARS = 4096
        private val ZERO_HASH = "0".repeat(64)
        private val COMMAND_ID = Regex("^cmd-[0-9a-f]{32}$")
        private val OPERATION_ID = Regex("^[a-z][a-z0-9_.]{1,63}$")
        private val FAILURE_CODE = Regex("^[a-z][a-z0-9_]{1,63}$")
        private val REVISION = Regex("^[0-9a-fA-F]{40}$")
        private val HASH = Regex("^[0-9a-f]{64}$")
        private val EVENT_TYPES = setOf("COMMAND_STARTED", "COMMAND_FINISHED")
        private val STATUSES = setOf("STARTED", "completed", "failed")
        private val EVENT_KEYS = setOf(
            "schema", "sequence", "at_epoch_ms", "event_type", "command_id",
            "operation", "status", "failure_code", "source_revision",
            "manifest_hash", "previous_hash", "event_hash"
        )
    }
}
