package ai.friday.assistant.model.storage

import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class ImportedGguf(
    val id: String,
    val fileName: String,
    val architecture: String,
    val displayName: String,
    val sha256: String,
    val bytes: Long,
    val tensorCount: Long,
    val quantizationTypes: List<Long>
)

data class UniversalImportState(
    val phase: String = "IDLE",
    val copiedBytes: Long = 0,
    val error: String? = null,
    val imported: ImportedGguf? = null
)

/**
 * Model-neutral local GGUF acquisition. Import acceptance is independent of
 * inference compatibility: a structurally valid model is catalogued even when
 * the currently installed execution adapter cannot run its architecture.
 */
class UniversalGgufImporter(context: Context) {
    private val app = context.applicationContext
    private val directory = File(app.filesDir, "models/imported").apply { mkdirs() }
    private val index = File(directory, "registry.json")
    private val mutableState = MutableStateFlow(UniversalImportState())
    val state = mutableState.asStateFlow()

    fun installed(): List<ImportedGguf> = synchronized(this) {
        runCatching {
            val json = if (index.isFile) JSONArray(index.readText()) else JSONArray()
            buildList {
                for (i in 0 until json.length()) {
                    val item = json.getJSONObject(i)
                    add(
                        ImportedGguf(
                            id = item.getString("id"),
                            fileName = item.getString("fileName"),
                            architecture = item.getString("architecture"),
                            displayName = item.getString("displayName"),
                            sha256 = item.getString("sha256"),
                            bytes = item.getLong("bytes"),
                            tensorCount = item.getLong("tensorCount"),
                            quantizationTypes = item.getJSONArray("quantizationTypes").let { values ->
                                (0 until values.length()).map(values::getLong)
                            }
                        )
                    )
                }
            }.filter { File(directory, it.fileName).isFile }
        }.getOrDefault(emptyList())
    }

    suspend fun importFromUri(uri: Uri, displayName: String? = null): ImportedGguf = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val target = File(directory, "$id.gguf")
        val partial = File(directory, "$id.partial")
        try {
            require(uri.scheme == "content" || uri.scheme == "file") {
                "Only a local Android document can be imported."
            }
            mutableState.value = UniversalImportState(phase = "OPENING_SOURCE")
            val source = app.contentResolver.openInputStream(uri)
                ?: throw java.io.IOException("Android could not open the selected model document.")
            mutableState.value = UniversalImportState(phase = "COPYING")
            var copied = 0L
            source.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        check(StatFs(directory.absolutePath).availableBytes >= 128L * 1024L * 1024L + count) {
                            "Friday's private storage reserve would be exhausted."
                        }
                        output.write(buffer, 0, count)
                        copied += count
                        mutableState.value = UniversalImportState(phase = "COPYING", copiedBytes = copied)
                    }
                    output.fd.sync()
                }
            }
            mutableState.value = UniversalImportState(phase = "INSPECTING", copiedBytes = copied)
            val inspection = GgufInspector.inspect(partial)
            mutableState.value = UniversalImportState(phase = "VERIFYING", copiedBytes = copied)
            val digest = MessageDigest.getInstance("SHA-256")
            partial.inputStream().buffered().use { input ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            mutableState.value = UniversalImportState(phase = "REGISTERING", copiedBytes = copied)
            check(partial.renameTo(target)) { "Friday could not atomically register the imported GGUF in its private vault." }
            val imported = ImportedGguf(
                id = id,
                fileName = target.name,
                architecture = inspection.architecture,
                displayName = displayName?.takeIf(String::isNotBlank)
                    ?: inspection.name?.takeIf(String::isNotBlank)
                    ?: inspection.architecture,
                sha256 = sha,
                bytes = inspection.fileBytes,
                tensorCount = inspection.tensorCount,
                quantizationTypes = inspection.tensorTypes.sorted()
            )
            synchronized(this@UniversalGgufImporter) {
                val records = installed().filterNot { it.id == id }
                val array = JSONArray()
                (records + imported).forEach { model ->
                    array.put(
                        JSONObject()
                            .put("id", model.id)
                            .put("fileName", model.fileName)
                            .put("architecture", model.architecture)
                            .put("displayName", model.displayName)
                            .put("sha256", model.sha256)
                            .put("bytes", model.bytes)
                            .put("tensorCount", model.tensorCount)
                            .put("quantizationTypes", JSONArray(model.quantizationTypes))
                    )
                }
                val tempIndex = File(directory, "registry.json.tmp")
                FileOutputStream(tempIndex).use { output ->
                    output.write(array.toString().toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
                check(tempIndex.renameTo(index) || (tempIndex.copyTo(index, overwrite = true).exists() && tempIndex.delete())) {
                    "Friday imported the model but could not persist its model registry."
                }
            }
            mutableState.value = UniversalImportState(phase = "COMPLETE", copiedBytes = copied, imported = imported)
            imported
        } catch (cancelled: CancellationException) {
            partial.delete()
            mutableState.value = UniversalImportState(phase = "CANCELLED", error = "Import cancelled.")
            throw cancelled
        } catch (failure: Exception) {
            partial.delete()
            mutableState.value = UniversalImportState(
                phase = "FAILED",
                copiedBytes = mutableState.value.copiedBytes,
                error = failure.message ?: failure.javaClass.simpleName
            )
            throw failure
        }
    }
}
