package ai.friday.assistant.tunnel

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.diagnostics.FridayInspectionSnapshotProvider
import java.io.File

/**
 * Publishes only FridayInspectionSnapshot's strict privacy projection to a
 * private app-internal file that the embedded Go MCP tool can read by path.
 * The file is never placed in shared/external storage.
 */
object FridayTunnelSnapshotStore {
    fun file(context: Context): File =
        File(context.applicationContext.filesDir, "friday-tunnel/inspection-snapshot.json")

    fun refresh(context: Context): File {
        val destination = file(context)
        check(destination.parentFile?.mkdirs() == true || destination.parentFile?.isDirectory == true) {
            "Could not create Friday's private tunnel snapshot directory."
        }
        val bytes = FridayInspectionSnapshotProvider.capture(context.applicationContext)
            .toJson()
            .toString()
            .toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_SNAPSHOT_BYTES) {
            "Friday inspection snapshot exceeds the private tunnel size limit."
        }
        val atomic = AtomicFile(destination)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
        return destination
    }

    private const val MAX_SNAPSHOT_BYTES = 64 * 1024
}
