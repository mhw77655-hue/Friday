package ai.friday.assistant.symbiosis

import java.io.File
import java.io.FileOutputStream
import java.util.Base64
import java.util.Properties

/**
 * Durable, host-local checkpoint for Friday's host-independent continuity capsule.
 *
 * The store contains references and revision counters only, never model weights,
 * prompts, transcripts, credentials or raw task payloads. A host adapter is
 * responsible for transferring referenced checkpoints before a new host is
 * promoted as active.
 *
 * Writes use a same-directory temporary file, fsync and rename so a process
 * death cannot leave a partially-written continuity record as the latest state.
 */
class VenomContinuityStore(private val file: File) {
    private val lock = Any()

    fun load(entityId: String): VenomContinuityCapsule = synchronized(lock) {
        require(entityId.isNotBlank())
        if (!file.exists()) return@synchronized VenomContinuityCapsule()
        check(file.isFile) { "Venom continuity path is not a regular file" }

        val properties = Properties()
        file.inputStream().use(properties::load)
        check(properties.getProperty("schema") == SCHEMA) {
            "Unsupported or corrupt Venom continuity schema"
        }
        check(properties.getProperty("entity") == encode(entityId)) {
            "Venom continuity belongs to a different Friday identity"
        }

        val tasks = decodeList(properties.getProperty("tasks", ""))
        val checkpoints = decodeMap(properties.getProperty("checkpoints", ""))
        VenomContinuityCapsule(
            activeTaskIds = tasks,
            checkpointReferences = checkpoints,
            memoryRevision = properties.getProperty("memoryRevision").toLongChecked(),
            identityRevision = properties.getProperty("identityRevision").toLongChecked()
        )
    }

    fun save(entityId: String, capsule: VenomContinuityCapsule) = synchronized(lock) {
        require(entityId.isNotBlank())
        val previous = if (file.exists()) load(entityId) else VenomContinuityCapsule()
        require(capsule.identityRevision >= previous.identityRevision) {
            "Identity revision cannot move backwards in durable Venom continuity"
        }
        require(capsule.memoryRevision >= previous.memoryRevision) {
            "Memory revision cannot move backwards in durable Venom continuity"
        }

        val properties = Properties().apply {
            setProperty("schema", SCHEMA)
            setProperty("entity", encode(entityId))
            setProperty("identityRevision", capsule.identityRevision.toString())
            setProperty("memoryRevision", capsule.memoryRevision.toString())
            setProperty("tasks", encodeList(capsule.activeTaskIds))
            setProperty("checkpoints", encodeMap(capsule.checkpointReferences))
        }

        val parent = file.parentFile ?: error("Venom continuity file requires a parent directory")
        check(parent.exists() || parent.mkdirs()) { "Could not create Venom continuity directory" }
        val temporary = File(parent, "${file.name}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                properties.store(output, "Friday Venom continuity; schema=$SCHEMA")
                output.fd.sync()
            }
            if (!temporary.renameTo(file)) {
                // On filesystems where rename-over-existing is unsupported,
                // remove only the stale destination after the durable temp exists.
                val backup = File(parent, "${file.name}.previous")
                if (backup.exists()) check(backup.delete()) { "Could not clear stale continuity backup" }
                if (file.exists()) check(file.renameTo(backup)) { "Could not preserve previous continuity state" }
                if (!temporary.renameTo(file)) {
                    if (backup.exists()) backup.renameTo(file)
                    error("Could not atomically promote Venom continuity state")
                }
                backup.delete()
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun decodeList(raw: String): Set<String> =
        if (raw.isBlank()) emptySet() else raw.split(',').map(::decode).toSet()

    private fun decodeMap(raw: String): Map<String, String> =
        if (raw.isBlank()) emptyMap() else raw.split(',').associate { entry ->
            val pair = entry.split(':', limit = 2)
            require(pair.size == 2) { "Malformed Venom checkpoint reference" }
            decode(pair[0]) to decode(pair[1])
        }

    private fun encodeList(values: Set<String>): String =
        values.sorted().joinToString(",") { encode(it) }

    private fun encodeMap(values: Map<String, String>): String =
        values.toSortedMap().entries.joinToString(",") { (key, value) ->
            "${encode(key)}:${encode(value)}"
        }

    private fun encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decode(value: String): String =
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)

    private fun String?.toLongChecked(): Long =
        this?.toLongOrNull()?.takeIf { it >= 0L }
            ?: error("Missing or invalid Venom continuity revision")

    private companion object {
        const val SCHEMA = "1"
    }
}
