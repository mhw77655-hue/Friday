package ai.friday.assistant.model.storage

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Downloads only the owner-selected, immutable resident-model artifact.
 * The download is temporary until the existing private-vault importer has
 * independently checked its exact size, GGUF header and pinned SHA-256.
 */
internal class PinnedModelDownloader(
    private val client: OkHttpClient = defaultClient()
) {
    suspend fun downloadAndImport(
        context: Context,
        library: OfflineModelLibrary,
        asset: OfflineModelAsset,
        onProgress: suspend (downloadedBytes: Long, expectedBytes: Long) -> Unit = { _, _ -> }
    ): File {
        require(asset == OfflineModelCatalog.resident) {
            "Only Friday's pinned resident model can be downloaded by this workflow."
        }
        val expectedBytes = requireNotNull(asset.expectedBytes) {
            "The pinned resident model has no exact byte length."
        }
        val expectedSha256 = requireNotNull(asset.sha256) {
            "The pinned resident model has no SHA-256 digest."
        }
        require(expectedSha256.matches(Regex("[0-9a-f]{64}"))) {
            "The pinned resident model SHA-256 metadata is invalid."
        }

        val requiredStorageBytes = Math.addExact(
            Math.multiplyExact(expectedBytes, 2L),
            64L * 1024L * 1024L
        )
        val availableStorageBytes = android.os.StatFs(context.cacheDir.absolutePath).availableBytes
        require(availableStorageBytes >= requiredStorageBytes) {
            "Friday needs at least ${requiredStorageBytes / (1024L * 1024L)} MiB free to download and privately install this model."
        }

        val temporary = File(context.cacheDir, "${asset.id}.gguf.download.part")
        check(!temporary.exists() || temporary.delete()) {
            "A previous partial model download could not be removed."
        }

        try {
            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(pinnedModelUrl(asset))
                    .header("User-Agent", "Friday-Android-ModelProvisioner/1.0")
                    .get()
                    .build()
                val call = client.newCall(request)
                call.execute().use { response ->
                    require(response.isSuccessful) {
                        "The pinned model host returned HTTP ${response.code}."
                    }
                    val finalUrl = response.request.url
                    require(finalUrl.isHttps && isTrustedModelHost(finalUrl.host)) {
                        "The model download redirected outside the trusted HTTPS model hosts."
                    }
                    val body = requireNotNull(response.body) { "The pinned model response did not include a body." }
                    val contentLength = body.contentLength()
                    require(contentLength < 0L || contentLength == expectedBytes) {
                        "The pinned model response length does not match the catalog."
                    }

                    val digest = MessageDigest.getInstance("SHA-256")
                    var copied = 0L
                    var lastReported = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(temporary, false).use { output ->
                            val buffer = ByteArray(128 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                copied = Math.addExact(copied, count.toLong())
                                require(copied <= expectedBytes) {
                                    "The model download exceeded the pinned artifact size."
                                }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                                if (copied - lastReported >= 4L * 1024L * 1024L) {
                                    onProgress(copied, expectedBytes)
                                    lastReported = copied
                                }
                            }
                            output.fd.sync()
                        }
                    }
                    require(copied == expectedBytes) {
                        "The downloaded model is incomplete: received $copied of $expectedBytes bytes."
                    }
                    val actualSha256 = digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
                    require(actualSha256 == expectedSha256) {
                        "The downloaded model SHA-256 does not match Friday's pinned catalog."
                    }
                    onProgress(copied, expectedBytes)
                }
            }

            // The existing vault importer repeats size, header and digest checks
            // before atomically promoting the file into app-private storage.
            return library.importFromUri(Uri.fromFile(temporary), asset)
        } finally {
            temporary.delete()
        }
    }

    companion object {
        internal fun pinnedModelUrl(asset: OfflineModelAsset): HttpUrl {
            require(asset.repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")))
            require(asset.revision.matches(Regex("[0-9a-f]{7,40}")))
            require(asset.filename.matches(Regex("[A-Za-z0-9_.-]+\\.gguf")))
            return "https://huggingface.co/${asset.repository}/resolve/${asset.revision}/${asset.filename}?download=true"
                .toHttpUrl()
        }

        internal fun isTrustedModelHost(host: String): Boolean {
            val normalized = host.lowercase()
            return normalized == "huggingface.co" ||
                normalized == "hf.co" ||
                normalized.endsWith(".huggingface.co") ||
                normalized.endsWith(".hf.co")
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.MINUTES)
            .followRedirects(true)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }
}
