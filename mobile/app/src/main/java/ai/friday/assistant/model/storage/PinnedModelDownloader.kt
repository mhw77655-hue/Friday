package ai.friday.assistant.model.storage

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * Explicit, pinned model provisioning transport. The caller owns consent,
 * storage preflight, checksum verification and atomic promotion.
 */
internal fun interface ModelDownloadNetwork {
    fun openConnection(url: URL): java.net.URLConnection
}

internal interface PinnedModelDownloader {
    suspend fun download(
        asset: OfflineModelAsset,
        destination: File,
        expectedBytes: Long,
        network: ModelDownloadNetwork,
        onProgress: (Long) -> Unit
    ): Long
}

internal fun interface ModelDownloadNetworkPolicy {
    fun validatedUnmeteredWifiNetwork(): ModelDownloadNetwork?
}

internal class AndroidUnmeteredModelNetworkPolicy(context: Context) : ModelDownloadNetworkPolicy {
    private val appContext = context.applicationContext

    override fun validatedUnmeteredWifiNetwork(): ModelDownloadNetwork? {
        val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val network = connectivity.activeNetwork ?: return null
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return null
        val validatedUnmeteredWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        if (!validatedUnmeteredWifi) return null
        // Bind every request and redirect to this exact Wi-Fi network. If Wi-Fi
        // disappears, the transfer fails instead of silently falling back to mobile data.
        return ModelDownloadNetwork { url -> network.openConnection(url) }
    }
}

/** Hugging Face may serve immutable assets through its own CDN domains only. */
internal fun isTrustedHuggingFaceModelHost(host: String): Boolean {
    val normalized = host.lowercase(Locale.ROOT).trimEnd('.')
    return normalized == "huggingface.co" ||
        normalized.endsWith(".huggingface.co") ||
        normalized == "hf.co" ||
        normalized.endsWith(".hf.co")
}

/** Build the URL from catalog fields; callers cannot supply arbitrary URLs. */
internal fun pinnedHuggingFaceModelUrl(asset: OfflineModelAsset): URL {
    require(asset.repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
        "The pinned model repository is invalid."
    }
    require(asset.revision.matches(Regex("[0-9a-fA-F]{40}"))) {
        "A downloadable model must use an immutable 40-character source revision."
    }
    require(asset.filename.matches(Regex("[A-Za-z0-9_.-]+")) && !asset.filename.startsWith(".")) {
        "The pinned model filename is invalid."
    }
    return URL("https://huggingface.co/${asset.repository}/resolve/${asset.revision}/${asset.filename}")
}

internal class HttpsPinnedModelDownloader : PinnedModelDownloader {
    override suspend fun download(
        asset: OfflineModelAsset,
        destination: File,
        expectedBytes: Long,
        network: ModelDownloadNetwork,
        onProgress: (Long) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        require(expectedBytes > 0L) { "The pinned model size is missing." }
        val response = openPinnedResponse(asset, expectedBytes, network)
        var copied = 0L
        try {
            response.connection.inputStream.use { input ->
                FileOutputStream(destination, false).use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = readModelChunk(input, buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > expectedBytes) {
                            throw IOException("The model source exceeded Friday's pinned byte limit.")
                        }
                        output.write(buffer, 0, count)
                        onProgress(copied)
                    }
                    output.fd.sync()
                }
            }
        } finally {
            response.connection.disconnect()
        }
        if (copied != expectedBytes) {
            throw IOException("The model download was incomplete: received $copied of $expectedBytes bytes.")
        }
        copied
    }

    private fun openPinnedResponse(
        asset: OfflineModelAsset,
        expectedBytes: Long,
        network: ModelDownloadNetwork
    ): PinnedResponse {
        var current = pinnedHuggingFaceModelUrl(asset)
        repeat(MAX_REDIRECTS + 1) { redirectIndex ->
            require(current.protocol.equals("https", ignoreCase = true) &&
                isTrustedHuggingFaceModelHost(current.host)
            ) { "The model source redirected outside Hugging Face's trusted HTTPS domains." }

            val connection = network.openConnection(current) as? HttpsURLConnection
                ?: throw IOException("The pinned model source did not provide HTTPS.")
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/octet-stream")
            connection.setRequestProperty("Accept-Encoding", "identity")
            connection.setRequestProperty("User-Agent", "Friday-Offline-Model-Provisioner/1")

            val responseCode = try {
                connection.responseCode
            } catch (failure: Exception) {
                connection.disconnect()
                throw IOException("Could not connect to the pinned model source.", failure)
            }

            if (responseCode in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirectIndex >= MAX_REDIRECTS) {
                    throw IOException("The pinned model source exceeded Friday's redirect limit.")
                }
                val next = URL(current, location)
                if (!next.protocol.equals("https", ignoreCase = true) ||
                    !isTrustedHuggingFaceModelHost(next.host)
                ) {
                    throw IOException("The model source redirected outside Hugging Face's trusted HTTPS domains.")
                }
                current = next
                return@repeat
            }

            if (responseCode != HTTP_OK) {
                connection.disconnect()
                throw IOException("The pinned model source returned HTTP $responseCode.")
            }

            val contentLength = connection.contentLengthLong
            if (contentLength >= 0L && contentLength != expectedBytes) {
                connection.disconnect()
                throw IOException("The model source Content-Length does not match Friday's pinned size.")
            }
            return PinnedResponse(connection)
        }
        throw IOException("The pinned model source could not be opened.")
    }

    private data class PinnedResponse(val connection: HttpsURLConnection)

    companion object {
        private const val BUFFER_BYTES = 1024 * 1024
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 120_000
        private const val MAX_REDIRECTS = 5
        private const val HTTP_OK = 200
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
