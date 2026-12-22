package ai.friday.assistant.model.storage

import android.content.Context
import android.net.Uri
import android.content.res.AssetFileDescriptor
import android.os.CancellationSignal
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import kotlin.coroutines.resume

class DuplicateModelAlreadyInstalledException(
    val existingModelId: String,
    message: String
) : IOException(message)

data class ImportedGguf(
    val id: String,
    val fileName: String,
    val architecture: String,
    val displayName: String,
    val sha256: String,
    val bytes: Long,
    val tensorCount: Long,
    val quantizationTypes: List<Long>,
    val chatTemplateFormat: String? = null,
    val chatTemplateFnv1a64: String? = null,
    val chatTemplateBytes: Long? = null,
    val q4kEmbeddingUnsupported: Boolean = false
)

data class UniversalImportState(
    val phase: String = "IDLE",
    val copiedBytes: Long = 0,
    val error: String? = null,
    val imported: ImportedGguf? = null,
    val notice: String? = null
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
                            },
                            chatTemplateFormat = item.optString("chatTemplateFormat", "").takeIf { it.isNotBlank() },
                            chatTemplateFnv1a64 = item.optString("chatTemplateFnv1a64", "").takeIf { it.isNotBlank() },
                            chatTemplateBytes = if (item.has("chatTemplateBytes")) item.optLong("chatTemplateBytes") else null,
                            q4kEmbeddingUnsupported = item.optBoolean("q4kEmbeddingUnsupported", false)
                        )
                    )
                }
            }.filter { model ->
                ImportedModelVaultPathPolicy.resolve(
                    vaultRoot = directory,
                    candidate = File(directory, model.fileName),
                    expectedFileName = model.fileName
                ) != null
            }
        }.getOrDefault(emptyList())
    }


    private suspend fun openSourceStream(uri: Uri): java.io.InputStream =
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            val opener = Thread({
                var descriptor: AssetFileDescriptor? = null
                var stream: java.io.InputStream? = null
                try {
                    val opened = try {
                        val afd = app.contentResolver.openAssetFileDescriptor(uri, "r", cancellation)
                            ?: throw IOException("Android could not open the selected GGUF document.")
                        descriptor = afd
                        afd.createInputStream().also { descriptor = null }
                    } catch (assetFailure: Exception) {
                        if (cancellation.isCanceled) throw assetFailure
                        runCatching { descriptor?.close() }
                        descriptor = null
                        val pfd = app.contentResolver.openFileDescriptor(uri, "r", cancellation)
                            ?: throw IOException("Android could not open the selected GGUF document.", assetFailure)
                        android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd)
                    }
                    stream = opened
                    continuation.resume(opened) { _, value, _ -> runCatching { value.close() } }
                    stream = null
                } catch (failure: Exception) {
                    if (continuation.isActive) continuation.resumeWith(Result.failure(failure))
                } finally {
                    runCatching { descriptor?.close() }
                    runCatching { stream?.close() }
                }
            }, "Friday-Universal-GGUF-Open").apply { isDaemon = true }
            continuation.invokeOnCancellation {
                cancellation.cancel()
                opener.interrupt()
            }
            opener.start()
        }

    suspend fun verifyRegistered(importedId: String, file: File): ImportedGguf? = withContext(Dispatchers.IO) {
        val record = installed().firstOrNull { it.id == importedId } ?: return@withContext null
        val verifiedFile = ImportedModelVaultPathPolicy.resolve(
            vaultRoot = directory,
            candidate = file,
            expectedFileName = record.fileName
        ) ?: return@withContext null
        if (!verifiedFile.canRead() || verifiedFile.length() != record.bytes) return@withContext null
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(verifiedFile.toPath(), LinkOption.NOFOLLOW_LINKS).buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(record.sha256, ignoreCase = true)) return@withContext null
        val inspection = GgufInspector.inspect(verifiedFile)
        if (inspection.architecture != record.architecture ||
            inspection.tensorCount != record.tensorCount ||
            inspection.tensorTypes.sorted() != record.quantizationTypes.sorted()
        ) return@withContext null
        record.copy(
            chatTemplateFormat = inspection.chatTemplateFormat,
            chatTemplateFnv1a64 = inspection.chatTemplateFnv1a64,
            chatTemplateBytes = inspection.chatTemplateBytes,
            q4kEmbeddingUnsupported = inspection.q4kEmbeddingUnsupported
        )
    }

    suspend fun importFromUri(uri: Uri, displayName: String? = null): ImportedGguf = withContext(Dispatchers.IO) {
        ModelImportStoragePolicy.cleanupStalePartials(directory, System.currentTimeMillis())
        val id = UUID.randomUUID().toString()
        val target = File(directory, "$id.gguf")
        val partial = File(directory, "$id.partial")
        try {
            require(uri.scheme == "content" || uri.scheme == "file") {
                "Only a local Android document can be imported."
            }
            mutableState.value = UniversalImportState(phase = "OPENING_SOURCE")
            val source = try {
                withTimeout(45_000L) { openSourceStream(uri) }
            } catch (timeout: TimeoutCancellationException) {
                throw IOException("Android did not open the selected GGUF document within 45 seconds.", timeout)
            }
            mutableState.value = UniversalImportState(phase = "COPYING")
            var copied = 0L
            source.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = readModelChunk(input, buffer)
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

            // A repeat import must not create another full-size copy. Registry
            // metadata is only a candidate: verify the existing file's digest
            // and GGUF structure before treating it as the canonical copy.
            var duplicateImported: ImportedGguf? = null
            for (record in ModelImportStoragePolicy.matchingImportedCandidates(
                installed(),
                sha256 = sha,
                bytes = copied
            )) {
                duplicateImported = verifyRegistered(record.id, File(directory, record.fileName))
                if (duplicateImported != null) break
            }
            if (duplicateImported != null) {
                partial.delete()
                mutableState.value = UniversalImportState(
                    phase = "DUPLICATE",
                    copiedBytes = copied,
                    imported = duplicateImported,
                    notice = "This GGUF is already imported. Friday reused the verified existing copy."
                )
                return@withContext duplicateImported
            }

            // Also compare against the pinned resident vault. It lives outside
            // the imported registry, so merely deduplicating registry entries
            // would still store the same resident GGUF twice.
            var duplicateCatalog: OfflineModelAsset? = null
            for (asset in OfflineModelCatalog.all) {
                if (ModelImportStoragePolicy.matchesPinnedAsset(asset, sha, copied) &&
                    OfflineModelLibrary.shared(app).isVerifiedInstalled(asset)
                ) {
                    duplicateCatalog = asset
                    break
                }
            }
            if (duplicateCatalog != null) {
                partial.delete()
                val message = "This GGUF is already installed as ${duplicateCatalog.displayName}; no duplicate copy was kept."
                mutableState.value = UniversalImportState(
                    phase = "DUPLICATE",
                    copiedBytes = copied,
                    notice = message
                )
                throw DuplicateModelAlreadyInstalledException(duplicateCatalog.id, message)
            }

            mutableState.value = UniversalImportState(phase = "REGISTERING", copiedBytes = copied)
            AtomicModelFilePromoter.replace(partial, target)
            val imported = ImportedGguf(
                id = id,
                fileName = target.name,
                architecture = inspection.architecture,
                displayName = displayName?.takeIf { it.isNotBlank() }
                    ?: inspection.name?.takeIf { it.isNotBlank() }
                    ?: inspection.architecture,
                sha256 = sha,
                bytes = inspection.fileBytes,
                tensorCount = inspection.tensorCount,
                quantizationTypes = inspection.tensorTypes.sorted(),
                chatTemplateFormat = inspection.chatTemplateFormat,
                chatTemplateFnv1a64 = inspection.chatTemplateFnv1a64,
                chatTemplateBytes = inspection.chatTemplateBytes,
                q4kEmbeddingUnsupported = inspection.q4kEmbeddingUnsupported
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
                            .put("chatTemplateFormat", model.chatTemplateFormat)
                            .put("chatTemplateFnv1a64", model.chatTemplateFnv1a64)
                            .put("chatTemplateBytes", model.chatTemplateBytes)
                            .put("q4kEmbeddingUnsupported", model.q4kEmbeddingUnsupported)
                    )
                }
                val tempIndex = File(directory, "registry.json.tmp")
                FileOutputStream(tempIndex).use { output ->
                    output.write(array.toString().toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
                check(runCatching { AtomicModelFilePromoter.replace(tempIndex, index) }.isSuccess) {
                    "Friday imported the model but could not persist its model registry."
                }
            }
            mutableState.value = UniversalImportState(phase = "COMPLETE", copiedBytes = copied, imported = imported)
            imported
        } catch (cancelled: CancellationException) {
            partial.delete()
            mutableState.value = UniversalImportState(phase = "CANCELLED", error = "Import cancelled.")
            throw cancelled
        } catch (duplicate: DuplicateModelAlreadyInstalledException) {
            partial.delete()
            throw duplicate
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
