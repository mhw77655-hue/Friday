package ai.friday.assistant.symbiosis

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Crash-safe replacement for small private Properties snapshots.
 *
 * The previous committed file is never deleted before the replacement is
 * ready. The temporary file is flushed and fsynced before the rename.
 */
internal object AtomicPropertiesFile {
    private val locks = ConcurrentHashMap<String, Any>()

    fun write(target: File, properties: Properties, comment: String) {
        val key = runCatching { target.canonicalPath }.getOrElse { target.absolutePath }
        synchronized(locks.computeIfAbsent(key) { Any() }) {
            val parent = target.absoluteFile.parentFile
                ?: throw IllegalStateException("Properties target has no parent directory.")
            check(parent.isDirectory || parent.mkdirs()) {
                "Could not create properties directory."
            }
            val temporary = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
            try {
                FileOutputStream(temporary, false).use { output ->
                    properties.store(output, comment)
                    output.flush()
                    output.fd.sync()
                }
                try {
                    Files.move(
                        temporary.toPath(),
                        target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    // Still replace without a delete-then-rename gap. If this
                    // fallback fails, the previous committed file remains.
                    Files.move(
                        temporary.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } finally {
                temporary.delete()
            }
        }
    }
}
