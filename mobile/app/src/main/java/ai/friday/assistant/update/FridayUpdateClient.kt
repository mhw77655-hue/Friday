package ai.friday.assistant.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.util.concurrent.TimeUnit

/**
 * Discovers, downloads and verifies signed Friday releases without installing them.
 * Installation is delegated to Friday's Shizuku-compatible privileged UserService
 * when its live server is authorized; native PackageInstaller remains the fallback.
 * This client never treats a verified download as a successful installation.
 */
class FridayUpdateClient(
    context: Context,
    private val http: OkHttpClient = defaultHttpClient(),
    private val repository: String = DEFAULT_REPOSITORY
) {
    private val appContext = context.applicationContext
    private val stagingDirectory = File(appContext.noBackupFilesDir, "friday-update-staging")

    data class Delta(
        val algorithm: String,
        val baseVersionCode: Long,
        val baseApkSha256: String,
        val patchSha256: String,
        val targetApkSizeBytes: Long,
        val targetApkSha256: String,
        val patchUrl: String
    )

    data class Release(
        val packageId: String,
        val versionCode: Long,
        val versionName: String,
        val sourceCommit: String,
        val certificateSha256: String,
        val apkSha256: String,
        val apkUrl: String,
        val delta: Delta? = null
    )

    sealed interface Result {
        data class UpToDate(val installedVersionCode: Long) : Result
        data class Staged(val release: Release, val apk: File) : Result
        data class Rejected(val reason: String) : Result
    }

    /**
     * Re-check the staged bytes immediately before installation. Staging and
     * installation are separate user-visible steps, so the file is not trusted
     * merely because it passed verification earlier.
     */
    fun verifyStagedArtifact(staged: Result.Staged): String? = runCatching {
        val apk = staged.apk.canonicalFile
        if (apk.parentFile != stagingDirectory.canonicalFile || !apk.isFile || apk.length() <= 0L) {
            return "Staged APK is outside Friday's private update directory or is empty."
        }
        if (sha256(apk) != staged.release.apkSha256) {
            return "Staged APK changed after download; checksum verification failed."
        }
        verifyApkArchive(apk, staged.release)
    }.getOrElse {
        it.message?.take(240) ?: "Staged APK could not be re-verified."
    }

    suspend fun checkAndStage(
        onDownloadProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result = withContext(Dispatchers.IO) {
        try {
            if (!isOnUnmeteredNetwork()) {
                return@withContext Result.Rejected("Friday update download is waiting for an unmetered network.")
            }
            val installed = installedIdentity()
            val latest = getJson("https://api.github.com/repos/$repository/releases/latest")
            val assets = latest.getJSONArray("assets")
            // GitHub distinguishes an asset's underlying filename from its
            // optional display label. The established release workflow labels
            // app-release.apk as friday.apk, so accept either field.
            val metadataUrl = findReleaseAssetUrl(assets, METADATA_ASSET)
            val apkUrl = findReleaseAssetUrl(assets, APK_ASSET)
            val metadataLink = metadataUrl?.takeIf { it.startsWith("https://") }
                ?: return@withContext Result.Rejected("Latest release has no trusted metadata asset.")
            val apkLink = apkUrl?.takeIf { it.startsWith("https://") }
                ?: return@withContext Result.Rejected("Latest release has no Friday APK asset.")

            val metadataBytes = getBytes(metadataLink)
            val signatureLink = findReleaseAssetUrl(assets, METADATA_SIGNATURE_ASSET)
            val metadataSigned = signatureLink?.let {
                verifyMetadataSignature(metadataBytes, getBytes(it), installed.signerCertificateDer)
            } ?: false
            if (!acceptsMetadataSignature(signatureAssetPresent = signatureLink != null, signatureValid = metadataSigned)) {
                return@withContext Result.Rejected("Release metadata signature is missing or does not match the installed production signing identity.")
            }
            val json = JSONObject(String(metadataBytes, Charsets.UTF_8))
            val release = Release(
                packageId = json.getString("application_id"),
                versionCode = json.getLong("version_code"),
                versionName = json.getString("version_name"),
                sourceCommit = json.getString("commit_sha"),
                certificateSha256 = normalizeFingerprint(json.getString("certificate_sha256")),
                apkSha256 = json.getString("apk_sha256").lowercase(),
                apkUrl = apkLink,
                delta = if (metadataSigned) json.optJSONObject("delta")?.let { deltaJson ->
                    val assetName = deltaJson.optString("asset_name")
                    val patchUrl = findReleaseAssetUrl(assets, assetName)
                    val candidate = Delta(
                        algorithm = deltaJson.optString("algorithm"),
                        baseVersionCode = deltaJson.optLong("base_version_code", -1L),
                        baseApkSha256 = deltaJson.optString("base_apk_sha256").lowercase(),
                        patchSha256 = deltaJson.optString("patch_sha256").lowercase(),
                        targetApkSizeBytes = deltaJson.optLong("target_apk_size_bytes", -1L),
                        targetApkSha256 = deltaJson.optString("target_apk_sha256").lowercase(),
                        patchUrl = patchUrl.orEmpty()
                    )
                    candidate.takeIf {
                        it.algorithm == "BSDIFF40" &&
                            it.baseVersionCode > 0L &&
                            it.baseApkSha256.matches(Regex("[0-9a-f]{64}")) &&
                            it.patchSha256.matches(Regex("[0-9a-f]{64}")) &&
                            it.targetApkSizeBytes in 1..MAX_APK_BYTES &&
                            it.targetApkSha256 == json.getString("apk_sha256").lowercase() &&
                            it.patchUrl.startsWith("https://")
                    }
                } else null
            )
            if (release.packageId != appContext.packageName) {
                return@withContext Result.Rejected("Release package identity does not match this Friday installation.")
            }
            if (!release.sourceCommit.matches(Regex("[0-9a-fA-F]{40}"))) {
                return@withContext Result.Rejected("Release source revision is malformed.")
            }
            if (!release.apkSha256.matches(Regex("[0-9a-f]{64}"))) {
                return@withContext Result.Rejected("Release APK checksum is malformed.")
            }
            if (release.certificateSha256 != installed.certificateSha256) {
                return@withContext Result.Rejected("Release signing certificate differs from the installed production identity.")
            }
            if (release.versionCode <= installed.versionCode) {
                return@withContext Result.UpToDate(installed.versionCode)
            }

            stagingDirectory.mkdirs()
            val apk = File(stagingDirectory, "friday-${release.versionCode}.apk")
            if (apk.isFile) {
                val existing = Result.Staged(release, apk)
                if (verifyStagedArtifact(existing) == null) {
                    return@withContext existing
                }
                apk.delete()
            }
            val delta = release.delta?.takeIf {
                it.baseVersionCode == installed.versionCode &&
                    it.baseApkSha256 == installed.apkSha256 &&
                    it.targetApkSha256 == release.apkSha256
            }
            if (delta != null) {
                val patch = File(stagingDirectory, "friday-${release.versionCode}.bsdiff")
                val reconstructed = File(stagingDirectory, "friday-${release.versionCode}.reconstructed.apk")
                try {
                    patch.delete()
                    reconstructed.delete()
                    download(delta.patchUrl, patch, onDownloadProgress)
                    require(sha256(patch) == delta.patchSha256) { "Downloaded delta patch checksum mismatch." }
                    require(StatFs(stagingDirectory.absolutePath).availableBytes >=
                        delta.targetApkSizeBytes + MIN_FREE_SPACE_RESERVE_BYTES) {
                        "Not enough free storage to reconstruct the Friday update safely."
                    }
                    Bsdiff40Applier.apply(installed.apkFile, patch, reconstructed)
                    require(sha256(reconstructed) == release.apkSha256) { "Reconstructed APK checksum mismatch." }
                    val problem = verifyApkArchive(reconstructed, release)
                    require(problem == null) { problem ?: "Reconstructed APK verification failed." }
                    require(reconstructed.renameTo(apk)) { "Verified reconstructed APK could not be atomically staged." }
                    patch.delete()
                    return@withContext Result.Staged(release, apk)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reconstructed.delete()
                    patch.delete()
                    File(stagingDirectory, patch.name + ".part").delete()
                    File(stagingDirectory, patch.name + ".part.json").delete()
                    // A mismatched or corrupt delta falls back to the verified full APK.
                }
            }
            download(apkLink, apk, onDownloadProgress)
            val actualHash = sha256(apk)
            if (actualHash != release.apkSha256) {
                apk.delete()
                return@withContext Result.Rejected("Downloaded APK checksum mismatch; staged file was discarded.")
            }
            val archiveProblem = verifyApkArchive(apk, release)
            if (archiveProblem != null) {
                apk.delete()
                return@withContext Result.Rejected(archiveProblem)
            }
            Result.Staged(release, apk)
        } catch (cancelled: CancellationException) {
            // WorkManager cancellation must propagate. The downloader has
            // already closed the stream and retained its resumable partial.
            throw cancelled
        } catch (error: Exception) {
            Result.Rejected(error.message?.take(240) ?: error.javaClass.simpleName)
        }
    }

    /**
     * Verify the downloaded APK's own manifest and signing certificate before
     * it reaches Android's installer. Metadata alone is not trusted to describe
     * the bytes that were downloaded.
     */
    @Suppress("DEPRECATION")
    private fun verifyApkArchive(apk: File, release: Release): String? {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            appContext.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
        } ?: return "Downloaded APK is not a readable Android package."

        if (info.packageName != release.packageId) {
            return "Downloaded APK package identity does not match signed release metadata."
        }
        val archiveVersion = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        if (archiveVersion != release.versionCode) {
            return "Downloaded APK version code does not match signed release metadata."
        }
        if (info.versionName != release.versionName) {
            return "Downloaded APK version name does not match release metadata."
        }
        val signers = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return "Downloaded APK signing identity is unavailable."
        val signer = signers.singleOrNull()
            ?: return "Downloaded APK has an unsupported multiple-signer identity."
        val fingerprint = sha256(signer.toByteArray()).uppercase()
        if (fingerprint != release.certificateSha256) {
            return "Downloaded APK signer does not match the release certificate fingerprint."
        }
        return null
    }

    private data class InstalledIdentity(
        val versionCode: Long,
        val certificateSha256: String,
        val signerCertificateDer: ByteArray,
        val apkSha256: String,
        val apkFile: File
    )

    @Suppress("DEPRECATION")
    private fun installedIdentity(): InstalledIdentity {
        val signingFlags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.PackageInfoFlags.of(signingFlags.toLong())
            )
        } else {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                signingFlags
            )
        }
        val version = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        val signers = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: error("Installed Friday signing identity is unavailable.")
        val signer = signers.singleOrNull()
            ?: error("Multiple current APK signers are not supported by the update verifier.")
        val installedApk = File(appContext.applicationInfo.sourceDir)
        check(installedApk.isFile && installedApk.length() > 0L) {
            "Installed Friday APK bytes are unavailable for exact-base delta verification."
        }
        return InstalledIdentity(
            version,
            sha256(signer.toByteArray()).uppercase(),
            signer.toByteArray(),
            sha256(installedApk),
            installedApk
        )
    }

    private fun isOnUnmeteredNetwork(): Boolean {
        val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun getBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).header("Accept", "application/octet-stream").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Update endpoint returned HTTP ${response.code}.")
            return response.body?.bytes() ?: error("Update endpoint returned an empty body.")
        }
    }

    private fun getJson(url: String): JSONObject = JSONObject(String(getBytes(url), Charsets.UTF_8))

    private fun verifyMetadataSignature(
        metadata: ByteArray,
        signatureBytes: ByteArray,
        signerCertificateDer: ByteArray
    ): Boolean = runCatching {
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(signerCertificateDer))
        val algorithm = when (certificate.publicKey.algorithm.uppercase()) {
            "RSA" -> "SHA256withRSA"
            "EC" -> "SHA256withECDSA"
            else -> return@runCatching false
        }
        Signature.getInstance(algorithm).run {
            initVerify(certificate.publicKey)
            update(metadata)
            verify(signatureBytes)
        }
    }.getOrDefault(false)

    /**
     * Resumable, integrity-checked download. A failed attempt deliberately keeps
     * the partial bytes and the representation validator so WorkManager's retry
     * (or the owner's next manual check) can continue with HTTP Range.
     */
    internal suspend fun download(
        url: String,
        destination: File,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) {
        stagingDirectory.mkdirs()
        val partial = File(destination.parentFile, destination.name + ".part")
        val resumeState = File(destination.parentFile, destination.name + ".part.json")

        var offset = partial.length()
        var resumeValidator: String? = null
        var resumeHeader: String? = null
        if (offset > 0L) {
            val saved = runCatching { JSONObject(resumeState.readText()) }.getOrNull()
            if (saved?.optString("url") == url) {
                resumeValidator = saved.optString("validator").takeIf { it.isNotBlank() }
                resumeHeader = saved.optString("validator_header").takeIf { it.isNotBlank() }
            }
            if (saved?.optString("url") != url || resumeValidator == null || resumeHeader !in setOf("ETag", "Last-Modified")) {
                partial.delete()
                resumeState.delete()
                offset = 0L
                resumeValidator = null
                resumeHeader = null
            }
        } else {
            resumeState.delete()
        }

        try {
            val requestBuilder = Request.Builder().url(url)
            if (offset > 0L) {
                requestBuilder.header("Range", "bytes=$offset-")
                if (resumeValidator != null && resumeHeader != null) {
                    requestBuilder.header("If-Range", resumeValidator)
                }
            }

            http.newCall(requestBuilder.build()).execute().use { response ->
                val append: Boolean
                if (offset > 0L && response.code == 200) {
                    // The server ignored Range or the representation changed. A
                    // full 200 response is safe only when we truncate and restart.
                    partial.delete()
                    resumeState.delete()
                    offset = 0L
                    append = false
                } else if (offset > 0L && response.code == 206) {
                    append = true
                } else if (offset == 0L && response.code == 200) {
                    append = false
                } else {
                    if (offset > 0L && response.code == 416) {
                        partial.delete()
                        resumeState.delete()
                    }
                    error("APK download returned HTTP ${response.code} while resuming at byte $offset.")
                }

                if (!response.isSuccessful) error("APK download returned HTTP ${response.code}.")
                val body = response.body ?: error("APK download had no response body.")
                val responseLength = body.contentLength()
                val totalLength = if (append) {
                    val range = CONTENT_RANGE_REGEX.matchEntire(response.header("Content-Range").orEmpty())
                        ?: run {
                            partial.delete()
                            resumeState.delete()
                            error("APK server returned an invalid Content-Range; partial download was reset.")
                        }
                    val rangeStart = range.groupValues[1].toLong()
                    val rangeEnd = range.groupValues[2].toLong()
                    val rangeTotal = range.groupValues[3].toLongOrNull()
                    val rangeBytes = rangeEnd - rangeStart + 1L
                    if (rangeStart != offset || rangeEnd < rangeStart ||
                        (rangeTotal != null && rangeEnd >= rangeTotal) ||
                        (responseLength > 0L && responseLength != rangeBytes)
                    ) {
                        partial.delete()
                        resumeState.delete()
                        error("APK server returned a mismatched Content-Range; partial download was reset.")
                    }
                    val currentValidator = response.header(resumeHeader ?: "ETag")
                    if (resumeValidator != null && currentValidator != resumeValidator) {
                        partial.delete()
                        resumeState.delete()
                        error("APK changed while resuming; partial download was reset.")
                    }
                    rangeTotal ?: if (responseLength > 0L) offset + responseLength else -1L
                } else {
                    responseLength
                }

                if (totalLength > MAX_APK_BYTES) {
                    partial.delete()
                    resumeState.delete()
                    error("APK exceeds the configured size limit.")
                }
                val remainingBytes = if (totalLength > 0L) {
                    (totalLength - offset).coerceAtLeast(0L)
                } else {
                    (MAX_APK_BYTES - offset).coerceAtLeast(0L)
                }
                val availableBytes = StatFs(stagingDirectory.absolutePath).availableBytes
                if (availableBytes < remainingBytes + MIN_FREE_SPACE_RESERVE_BYTES) {
                    error("Not enough free storage to safely resume the Friday update.")
                }

                val etag = response.header("ETag")
                val lastModified = response.header("Last-Modified")
                val validatorHeader = when {
                    etag != null -> "ETag"
                    lastModified != null -> "Last-Modified"
                    else -> null
                }
                val validator = when (validatorHeader) {
                    "ETag" -> etag
                    "Last-Modified" -> lastModified
                    else -> null
                }
                // Persist resume metadata before writing bytes. If the process
                // dies during streaming, the next run can safely issue Range.
                resumeState.writeText(
                    JSONObject()
                        .put("url", url)
                        .put("validator", validator ?: "")
                        .put("validator_header", validatorHeader ?: "")
                        .put("total_bytes", totalLength)
                        .toString()
                )

                var downloadedBytes = offset
                var bytesThisResponse = 0L
                var lastProgressAt = 0L
                onProgress(downloadedBytes, totalLength)
                FileOutputStream(partial, append).buffered().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            bytesThisResponse += count
                            downloadedBytes += count
                            if (downloadedBytes > MAX_APK_BYTES) {
                                error("APK exceeded the configured streaming size limit.")
                            }
                            output.write(buffer, 0, count)
                            val now = System.currentTimeMillis()
                            if (bytesThisResponse == count.toLong() ||
                                (totalLength > 0L && downloadedBytes >= totalLength) ||
                                now - lastProgressAt >= 400L
                            ) {
                                onProgress(downloadedBytes, totalLength)
                                lastProgressAt = now
                            }
                        }
                        output.flush()
                    }
                }
                if (bytesThisResponse == 0L ||
                    (responseLength > 0L && bytesThisResponse != responseLength)
                ) {
                    error("APK download was interrupted; the partial file is retained for resume.")
                }
                if (totalLength > 0L && partial.length() != totalLength) {
                    error("APK download is incomplete; the partial file is retained for resume.")
                }
            }

            if (!partial.isFile || partial.length() <= 0L || !partial.renameTo(destination)) {
                error("Downloaded APK could not be atomically moved into Friday's staging directory.")
            }
            resumeState.delete()
        } catch (error: Exception) {
            // Keep non-empty partial data and its validator. A later WorkManager
            // retry/manual check resumes it instead of downloading from byte zero.
            if (!partial.isFile || partial.length() <= 0L) {
                partial.delete()
                resumeState.delete()
            }
            throw error
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun normalizeFingerprint(value: String): String =
        value.filterNot { it == ':' || it.isWhitespace() }.uppercase()

    companion object {
        internal fun findReleaseAssetUrl(assets: org.json.JSONArray, expectedName: String): String? {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                if (asset.optString("name") == expectedName || asset.optString("label") == expectedName) {
                    return asset.optString("browser_download_url").takeIf { it.startsWith("https://") }
                }
            }
            return null
        }

        internal fun acceptsMetadataSignature(signatureAssetPresent: Boolean, signatureValid: Boolean): Boolean =
            signatureAssetPresent && signatureValid

        const val DEFAULT_REPOSITORY = "mhw77655-hue/Friday"
        private const val METADATA_ASSET = "friday-release-metadata.json"
        private const val APK_ASSET = "friday.apk"
        private const val METADATA_SIGNATURE_ASSET = "friday-release-metadata.sig"
        private const val MAX_APK_BYTES = 1_500L * 1024L * 1024L
        private const val MIN_FREE_SPACE_RESERVE_BYTES = 128L * 1024L * 1024L
        private val CONTENT_RANGE_REGEX = Regex("^bytes (\\d+)-(\\d+)/(\\d+|\\*)$")

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()
    }
}
