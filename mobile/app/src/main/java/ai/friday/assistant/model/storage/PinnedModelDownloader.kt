package ai.friday.assistant.model.storage

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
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
        // Bind every API request, asset request and redirect to this exact Wi-Fi
        // network. If Wi-Fi disappears, fail rather than falling back to mobile data.
        return ModelDownloadNetwork { url -> network.openConnection(url) }
    }
}

/** Only exact GitHub release and GitHub asset-CDN hosts are trusted. */
internal fun isTrustedGitHubModelHost(host: String): Boolean {
    val normalized = host.lowercase(Locale.ROOT).trimEnd('.')
    return normalized in setOf(
        "github.com",
        "api.github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com"
    )
}

/** Build a release URL from catalog fields; callers cannot supply arbitrary URLs. */
internal fun pinnedGitHubReleaseAssetUrl(asset: OfflineModelAsset): URL {
    require(asset.repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
        "The pinned GitHub model repository is invalid."
    }
    require(asset.revision.matches(Regex("[0-9a-f]{40}"))) {
        "A downloadable model must pin the immutable GitHub tag commit."
    }
    require(asset.githubReleaseTag?.matches(Regex("[A-Za-z0-9_.-]{1,80}")) == true) {
        "A downloadable model must pin a GitHub release tag."
    }
    require(asset.githubReleaseAssetId?.let { it > 0L } == true) {
        "A downloadable model must pin a GitHub release asset ID."
    }
    require(asset.filename.matches(Regex("[A-Za-z0-9_.-]+")) && !asset.filename.startsWith(".")) {
        "The pinned model filename is invalid."
    }
    require(asset.sha256?.matches(Regex("[0-9a-f]{64}")) == true) {
        "A downloadable model must pin a SHA-256 digest."
    }
    return URL("https://github.com/${asset.repository}/releases/download/${asset.githubReleaseTag}/${asset.filename}")
}

/** Verify the release tag, commit, asset ID, name, byte count and GitHub digest. */
internal fun validateGitHubReleaseMetadata(
    asset: OfflineModelAsset,
    expectedBytes: Long,
    tagRef: JSONObject,
    release: JSONObject
) {
    val tag = requireNotNull(asset.githubReleaseTag)
    val assetId = requireNotNull(asset.githubReleaseAssetId)
    val expectedSha = requireNotNull(asset.sha256)
    require(release.optString("tag_name") == tag) {
        "The GitHub release tag does not match Friday's pinned catalog."
    }
    val tagObject = tagRef.optJSONObject("object")
        ?: throw IllegalArgumentException("GitHub did not return the pinned tag object.")
    require(tagObject.optString("type") == "commit" && tagObject.optString("sha") == asset.revision) {
        "The GitHub release tag no longer points to Friday's pinned commit."
    }
    val assets = release.optJSONArray("assets")
        ?: throw IllegalArgumentException("The pinned GitHub release has no asset list.")
    val pinned = (0 until assets.length())
        .asSequence()
        .mapNotNull { assets.optJSONObject(it) }
        .firstOrNull { it.optLong("id", -1L) == assetId }
        ?: throw IllegalArgumentException("The pinned GitHub release asset ID is missing.")
    require(pinned.optString("state") == "uploaded") {
        "The pinned GitHub model asset is not in the uploaded state."
    }
    require(pinned.optString("name") == asset.filename) {
        "The pinned GitHub release asset filename does not match Friday's catalog."
    }
    require(pinned.optLong("size", -1L) == expectedBytes) {
        "The pinned GitHub release asset size does not match Friday's catalog."
    }
    require(pinned.optString("digest").equals("sha256:$expectedSha", ignoreCase = true)) {
        "The GitHub release asset digest does not match Friday's pinned SHA-256."
    }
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
        currentCoroutineContext().ensureActive()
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
                            throw IOException("The GitHub model asset exceeded Friday's pinned byte limit.")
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
            throw IOException("The GitHub model download was incomplete: received $copied of $expectedBytes bytes.")
        }
        copied
    }

    private suspend fun openPinnedResponse(
        asset: OfflineModelAsset,
        expectedBytes: Long,
        network: ModelDownloadNetwork
    ): PinnedResponse {
        var current = pinnedGitHubReleaseAssetUrl(asset)
        verifyGitHubRelease(asset, expectedBytes, network)
        currentCoroutineContext().ensureActive()
        repeat(MAX_REDIRECTS + 1) { redirectIndex ->
            require(current.protocol.equals("https", ignoreCase = true) &&
                isTrustedGitHubModelHost(current.host)
            ) { "The model source redirected outside GitHub's trusted HTTPS domains." }

            val connection = network.openConnection(current) as? HttpsURLConnection
                ?: throw IOException("The pinned GitHub model source did not provide HTTPS.")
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
                throw IOException("Could not connect to the pinned GitHub model asset.", failure)
            }

            if (responseCode in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirectIndex >= MAX_REDIRECTS) {
                    throw IOException("The pinned GitHub model asset exceeded Friday's redirect limit.")
                }
                val next = URL(current, location)
                if (!next.protocol.equals("https", ignoreCase = true) ||
                    !isTrustedGitHubModelHost(next.host)
                ) {
                    throw IOException("The model source redirected outside GitHub's trusted HTTPS domains.")
                }
                current = next
                return@repeat
            }

            if (responseCode != HTTP_OK) {
                connection.disconnect()
                throw IOException("The pinned GitHub model asset returned HTTP $responseCode.")
            }

            val contentLength = connection.contentLengthLong
            if (contentLength >= 0L && contentLength != expectedBytes) {
                connection.disconnect()
                throw IOException("The GitHub model asset Content-Length does not match Friday's pinned size.")
            }
            return PinnedResponse(connection)
        }
        throw IOException("The pinned GitHub model asset could not be opened.")
    }

    private suspend fun verifyGitHubRelease(
        asset: OfflineModelAsset,
        expectedBytes: Long,
        network: ModelDownloadNetwork
    ) {
        val repository = asset.repository
        val tag = requireNotNull(asset.githubReleaseTag)
        val apiBase = "https://api.github.com/repos/$repository"
        val tagRef = fetchGitHubJson(URL("$apiBase/git/ref/tags/$tag"), network)
        currentCoroutineContext().ensureActive()
        val release = fetchGitHubJson(URL("$apiBase/releases/tags/$tag"), network)
        currentCoroutineContext().ensureActive()
        validateGitHubReleaseMetadata(asset, expectedBytes, tagRef, release)
    }

    private fun fetchGitHubJson(url: URL, network: ModelDownloadNetwork): JSONObject {
        require(url.protocol.equals("https", ignoreCase = true) && isTrustedGitHubModelHost(url.host)) {
            "Friday refused a GitHub metadata request outside trusted HTTPS hosts."
        }
        val connection = network.openConnection(url) as? HttpsURLConnection
            ?: throw IOException("GitHub metadata did not provide HTTPS.")
        connection.instanceFollowRedirects = false
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = METADATA_TIMEOUT_MS
        connection.requestMethod = "GET"
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        connection.setRequestProperty("User-Agent", "Friday-Offline-Model-Provisioner/1")
        return try {
            if (connection.responseCode != HTTP_OK) {
                throw IOException("GitHub release metadata returned HTTP ${connection.responseCode}.")
            }
            val body = connection.inputStream.use { readBoundedText(it, MAX_METADATA_BYTES) }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBoundedText(input: InputStream, maximumBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > maximumBytes) {
                throw IOException("GitHub release metadata exceeded Friday's size limit.")
            }
            output.write(buffer, 0, count)
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }

    private data class PinnedResponse(val connection: HttpsURLConnection)

    companion object {
        private const val BUFFER_BYTES = 1024 * 1024
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 120_000
        private const val METADATA_TIMEOUT_MS = 20_000
        private const val MAX_METADATA_BYTES = 1_048_576
        private const val MAX_REDIRECTS = 5
        private const val HTTP_OK = 200
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
