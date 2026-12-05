package ai.friday.assistant.model.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

data class ModelBundleRegistration(
    val manifest: ModelBundleManifest,
    val manifestSha256: String,
    val relativeDirectory: String,
    val registeredAtEpochMs: Long
)

/**
 * Private, restart-persistent vault for trusted multi-file model bundles.
 *
 * This first adapter accepts a directory tree. It copies only manifest-listed
 * regular files into a private staging directory, verifies the copy again,
 * atomically promotes the directory, then atomically commits the registry.
 * Archive extraction is intentionally a separate adapter; no archive bytes are
 * ever unpacked by this class.
 */
class ModelBundleVault(
    root: File,
    private val minimumFreeBytes: Long = 128L * 1024L * 1024L,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val rootInput = root.absoluteFile
    private val root = rootInput.canonicalFile
    private val registryFile = File(this.root, REGISTRY_NAME)
    private val mutex = Mutex()

    init {
        require(minimumFreeBytes >= 0L)
    }

    fun installed(): List<ModelBundleRegistration> = synchronized(this) {
        readRegistry().values.sortedBy { it.manifest.bundleId }
    }

    suspend fun importDirectory(
        sourceDirectory: File,
        manifest: ModelBundleManifest,
        trustedManifestSha256: String,
        onProgress: (copiedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): ModelBundleRegistration = mutex.withLock {
        withContext(Dispatchers.IO) {
            ensurePrivateRoot()
            require(sourceDirectory.exists() && sourceDirectory.isDirectory) {
                "Model bundle source must be a directory."
            }
            require(!Files.isSymbolicLink(sourceDirectory.toPath())) {
                "Model bundle source cannot be a symbolic link."
            }
            val sourceRoot = sourceDirectory.canonicalFile
            val sourceVerified = ModelBundleDirectoryVerifier.verify(
                sourceRoot, manifest, trustedManifestSha256
            )
            val validated = sourceVerified.validated
            val requiredBytes = Math.addExact(validated.totalBytes, minimumFreeBytes)
            require(root.usableSpace >= requiredBytes) {
                "Insufficient private storage for the bundle and safety reserve."
            }

            val registrations = readRegistry()
            registrations[manifest.bundleId]?.let { existing ->
                require(existing.manifestSha256.equals(validated.canonicalManifestSha256, true)) {
                    "A different trusted bundle is already registered under this bundle ID."
                }
                val destination = resolveRegisteredDirectory(existing)
                ModelBundleDirectoryVerifier.verify(destination, manifest, trustedManifestSha256)
                return@withContext existing
            }

            val bundleRoot = File(root, BUNDLE_DIRECTORY)
            ensureChildDirectory(bundleRoot)
            val destination = File(bundleRoot, manifest.bundleId)
            require(!Files.exists(destination.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                "An unregistered bundle directory already exists; refusing to overwrite it."
            }
            val staging = File(root, ".staging-${UUID.randomUUID()}")
            check(staging.mkdir()) { "Could not create a private model-bundle staging directory." }

            try {
                var copiedBytes = 0L
                for ((relative, record) in validated.filesByPath.toSortedMap()) {
                    currentCoroutineContext().ensureActive()
                    val source = File(sourceRoot, relative)
                    val canonicalSource = source.canonicalFile
                    require(canonicalSource.path.startsWith(sourceRoot.path + File.separator)) {
                        "Bundle source path escaped its root."
                    }
                    require(Files.isRegularFile(source.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        !Files.isSymbolicLink(source.toPath())) {
                        "Bundle source changed or is not a regular file: $relative"
                    }
                    val target = File(staging, relative)
                    check(target.parentFile?.mkdirs() == true || target.parentFile?.isDirectory == true) {
                        "Could not create a bundle staging subdirectory."
                    }
                    val digest = MessageDigest.getInstance("SHA-256")
                    var fileBytes = 0L
                    FileOutputStream(target, false).use { output ->
                        Files.newInputStream(source.toPath(), LinkOption.NOFOLLOW_LINKS).buffered().use { input ->
                            val buffer = ByteArray(COPY_BUFFER_BYTES)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                fileBytes = Math.addExact(fileBytes, count.toLong())
                                copiedBytes = Math.addExact(copiedBytes, count.toLong())
                                require(fileBytes <= record.bytes) {
                                    "Bundle source grew beyond its trusted size: $relative"
                                }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                                onProgress(copiedBytes, validated.totalBytes)
                            }
                        }
                        output.fd.sync()
                    }
                    val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
                    require(fileBytes == record.bytes && actualDigest.equals(record.sha256, true)) {
                        "Bundle source changed during copy or failed its trusted digest: $relative"
                    }
                }

                val stagedVerified = ModelBundleDirectoryVerifier.verify(
                    staging, manifest, trustedManifestSha256
                )
                check(stagedVerified.validated.totalBytes == validated.totalBytes)

                // Same-filesystem atomic rename: a partial directory is never selectable.
                Files.move(staging.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
                val registration = ModelBundleRegistration(
                    manifest = manifest,
                    manifestSha256 = validated.canonicalManifestSha256,
                    relativeDirectory = "$BUNDLE_DIRECTORY/${manifest.bundleId}",
                    registeredAtEpochMs = clock().coerceAtLeast(0L)
                )
                try {
                    val updated = readRegistry().toMutableMap()
                    updated[manifest.bundleId] = registration
                    writeRegistry(updated)
                } catch (failure: Exception) {
                    destination.deleteRecursively()
                    throw failure
                }
                registration
            } finally {
                if (staging.exists()) staging.deleteRecursively()
            }
        }
    }

    suspend fun verifyRegistered(
        bundleId: String,
        trustedManifestSha256: String
    ): VerifiedModelBundleDirectory? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val registration = readRegistry()[bundleId] ?: return@withContext null
            require(registration.manifestSha256.equals(trustedManifestSha256, true)) {
                "Caller trust anchor does not match the registered bundle."
            }
            val directory = resolveRegisteredDirectory(registration)
            ModelBundleDirectoryVerifier.verify(
                directory, registration.manifest, trustedManifestSha256
            )
        }
    }

    private fun ensurePrivateRoot() {
        require(!Files.isSymbolicLink(rootInput.toPath())) { "Model bundle vault root cannot be a symbolic link." }
        if (!root.isDirectory && !root.mkdirs()) {
            throw IOException("Could not create the private model bundle vault.")
        }
        require(root.isDirectory && root.canonicalFile.path == root.path) {
            "Model bundle vault root is unavailable."
        }
    }

    private fun ensureChildDirectory(directory: File) {
        require(!Files.isSymbolicLink(directory.toPath())) { "Vault directory cannot be a symbolic link." }
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Could not create a private vault directory.")
        }
        require(directory.canonicalFile.parentFile == root.canonicalFile) {
            "Vault directory resolves outside the private root."
        }
    }

    private fun resolveRegisteredDirectory(registration: ModelBundleRegistration): File {
        val expected = "$BUNDLE_DIRECTORY/${registration.manifest.bundleId}"
        require(registration.relativeDirectory == expected) {
            "Registered bundle path is not canonical."
        }
        val directory = File(root, expected)
        require(!Files.isSymbolicLink(directory.toPath()) && directory.isDirectory) {
            "Registered bundle directory is missing or unsafe."
        }
        require(directory.canonicalFile.path.startsWith(File(root, BUNDLE_DIRECTORY).canonicalPath + File.separator)) {
            "Registered bundle resolves outside the private vault."
        }
        return directory
    }

    private fun readRegistry(): Map<String, ModelBundleRegistration> {
        require(!Files.isSymbolicLink(registryFile.toPath())) {
            "Model bundle registry cannot be a symbolic link."
        }
        if (!registryFile.exists()) return emptyMap()
        require(registryFile.isFile) {
            "Model bundle registry is not a regular private file."
        }
        val rootJson = JSONObject(registryFile.readText(Charsets.UTF_8))
        require(rootJson.optString("schema") == SCHEMA) { "Unsupported model bundle registry schema." }
        val array = rootJson.getJSONArray("bundles")
        val result = LinkedHashMap<String, ModelBundleRegistration>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val manifestJson = item.getJSONObject("manifest")
            val filesJson = manifestJson.getJSONArray("files")
            val files = (0 until filesJson.length()).map { fileIndex ->
                val file = filesJson.getJSONObject(fileIndex)
                ModelBundleFile(
                    path = file.getString("path"),
                    bytes = file.getLong("bytes"),
                    sha256 = file.getString("sha256"),
                    role = file.getString("role")
                )
            }
            val manifest = ModelBundleManifest(
                formatVersion = manifestJson.getInt("format_version"),
                bundleId = manifestJson.getString("bundle_id"),
                architecture = manifestJson.getString("architecture"),
                sourceRepository = manifestJson.getString("source_repository"),
                sourceRevision = manifestJson.getString("source_revision"),
                license = manifestJson.getString("license"),
                files = files
            )
            val registration = ModelBundleRegistration(
                manifest = manifest,
                manifestSha256 = item.getString("manifest_sha256"),
                relativeDirectory = item.getString("relative_directory"),
                registeredAtEpochMs = item.getLong("registered_at_epoch_ms")
            )
            require(result.put(manifest.bundleId, registration) == null) {
                "Model bundle registry contains duplicate bundle IDs."
            }
        }
        return result
    }

    private fun writeRegistry(registrations: Map<String, ModelBundleRegistration>) {
        val json = JSONObject()
            .put("schema", SCHEMA)
            .put("bundles", JSONArray().apply {
                registrations.toSortedMap().values.forEach { registration ->
                    val manifest = registration.manifest
                    put(JSONObject()
                        .put("manifest_sha256", registration.manifestSha256)
                        .put("relative_directory", registration.relativeDirectory)
                        .put("registered_at_epoch_ms", registration.registeredAtEpochMs)
                        .put("manifest", JSONObject()
                            .put("format_version", manifest.formatVersion)
                            .put("bundle_id", manifest.bundleId)
                            .put("architecture", manifest.architecture)
                            .put("source_repository", manifest.sourceRepository)
                            .put("source_revision", manifest.sourceRevision)
                            .put("license", manifest.license)
                            .put("files", JSONArray().apply {
                                manifest.files.forEach { file ->
                                    put(JSONObject()
                                        .put("path", file.path)
                                        .put("bytes", file.bytes)
                                        .put("sha256", file.sha256)
                                        .put("role", file.role))
                                }
                            }))
                    )
                }
            })
        val temporary = File(root, "$REGISTRY_NAME.tmp")
        require(!Files.isSymbolicLink(temporary.toPath())) {
            "Temporary model bundle registry cannot be a symbolic link."
        }
        if (temporary.exists()) {
            require(temporary.isFile && temporary.delete()) {
                "Could not safely replace the interrupted temporary registry."
            }
        }
        check(temporary.createNewFile()) { "Could not create a temporary model bundle registry." }
        FileOutputStream(temporary, false).use { output ->
            output.write(json.toString().toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            require(!Files.isSymbolicLink(registryFile.toPath())) {
                "Model bundle registry cannot be a symbolic link."
            }
            Files.move(
                temporary.toPath(),
                registryFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
    }

    companion object {
        const val SCHEMA = "friday-model-bundle-registry-v1"
        const val REGISTRY_NAME = "bundles.json"
        const val BUNDLE_DIRECTORY = "bundles"
        private const val COPY_BUFFER_BYTES = 1024 * 1024
    }
}
