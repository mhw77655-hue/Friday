package ai.friday.assistant.model.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest

data class VerifiedModelBundleDirectory(
    val validated: ValidatedModelBundle,
    val root: File,
    val files: Map<String, File>
)

/**
 * Verifies an already-staged bundle directory before it can be registered or promoted.
 *
 * This verifier never follows symbolic links, rejects non-regular entries, checks
 * the exact directory file set, and streams every file through SHA-256. Callers
 * must stage into a private directory; archive extraction must separately reject
 * hardlinks before writing, as the manifest validator does for archive entries.
 */
object ModelBundleDirectoryVerifier {
    suspend fun verify(
        root: File,
        manifest: ModelBundleManifest,
        trustedManifestSha256: String,
        onProgress: (verifiedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): VerifiedModelBundleDirectory = withContext(Dispatchers.IO) {
        require(root.exists() && root.isDirectory) { "Bundle staging root is missing or is not a directory." }
        require(!Files.isSymbolicLink(root.toPath())) { "Bundle staging root cannot be a symbolic link." }
        val canonicalRoot = root.canonicalFile
        val rootPrefix = canonicalRoot.path + File.separator
        val entries = ArrayList<BundleArchiveEntry>()
        val regularFiles = ArrayList<java.nio.file.Path>()

        Files.walk(root.toPath()).use { paths ->
            val iterator = paths.iterator()
            while (iterator.hasNext()) {
                currentCoroutineContext().ensureActive()
                val path = iterator.next()
                if (path == root.toPath()) continue
                val file = path.toFile()
                val canonical = file.canonicalFile
                require(canonical.path.startsWith(rootPrefix)) {
                    "Bundle entry resolves outside the private staging root: ${file.name}"
                }
                val relative = canonicalRoot.toPath().relativize(path.toAbsolutePath().normalize())
                    .toString().replace(File.separatorChar, '/')
                val type = when {
                    Files.isSymbolicLink(path) -> throw IllegalArgumentException(
                        "Bundle contains a symbolic link: $relative"
                    )
                    Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) -> {
                        require(regularFiles.none { Files.isSameFile(it, path) }) {
                            "Bundle contains multiple paths to the same underlying file (hard link): $relative"
                        }
                        regularFiles.add(path)
                        BundleArchiveEntryType.REGULAR_FILE
                    }
                    Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ->
                        BundleArchiveEntryType.DIRECTORY
                    else -> BundleArchiveEntryType.SPECIAL
                }
                entries += BundleArchiveEntry(relative, type)
            }
        }

        val validated = ModelBundleManifestValidator.validate(
            manifest = manifest,
            archiveEntries = entries,
            trustedManifestSha256 = trustedManifestSha256
        )
        val verifiedFiles = LinkedHashMap<String, File>()
        var verifiedBytes = 0L
        validated.filesByPath.toSortedMap().forEach { (relative, record) ->
            currentCoroutineContext().ensureActive()
            val file = File(canonicalRoot, relative)
            require(!Files.isSymbolicLink(file.toPath())) {
                "Bundle file became a symbolic link during verification: $relative"
            }
            require(file.isFile && file.length() == record.bytes) {
                "Bundle file size does not match its trusted manifest: $relative"
            }
            val digest = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS).buffered().use { input ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                    verifiedBytes = Math.addExact(verifiedBytes, count.toLong())
                    onProgress(verifiedBytes, validated.totalBytes)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            require(actual.equals(record.sha256, ignoreCase = true)) {
                "Bundle file SHA-256 does not match its trusted manifest: $relative"
            }
            verifiedFiles[relative] = file
        }
        check(verifiedBytes == validated.totalBytes) {
            "Verified byte count differs from the trusted bundle size."
        }
        VerifiedModelBundleDirectory(validated, canonicalRoot, verifiedFiles)
    }
}
