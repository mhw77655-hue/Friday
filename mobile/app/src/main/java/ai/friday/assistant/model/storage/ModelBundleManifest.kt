package ai.friday.assistant.model.storage

import java.security.MessageDigest
import java.util.Locale

/**
 * Model-neutral, versioned description of a multi-file inference asset bundle.
 *
 * This object is data, not a trust root. A caller must supply an independently
 * pinned manifest digest (or verify a signed provenance envelope) before the
 * manifest is accepted. Hashes copied from an untrusted archive are not trusted.
 */
data class ModelBundleManifest(
    val formatVersion: Int,
    val bundleId: String,
    val architecture: String,
    val sourceRepository: String,
    val sourceRevision: String,
    val license: String,
    val files: List<ModelBundleFile>
)

data class ModelBundleFile(
    /** Canonical POSIX-relative path, never an OS-specific path. */
    val path: String,
    val bytes: Long,
    val sha256: String,
    val role: String
)

enum class BundleArchiveEntryType { REGULAR_FILE, DIRECTORY, SYMLINK, HARDLINK, SPECIAL }

data class BundleArchiveEntry(
    val path: String,
    val type: BundleArchiveEntryType
)

data class ValidatedModelBundle(
    val manifest: ModelBundleManifest,
    val canonicalManifestSha256: String,
    val totalBytes: Long,
    val filesByPath: Map<String, ModelBundleFile>
)

/**
 * Pure validation shared by directory and archive importers.
 *
 * Archive extraction must still use a private staging directory and no-follow
 * file creation. This validator rejects unsafe entry names/types before any
 * bytes are written, and exact-set comparison rejects both missing and extra files.
 */
object ModelBundleManifestValidator {
    private val digestPattern = Regex("[0-9a-f]{64}")
    private val identifierPattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    private val architecturePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    private val repositoryPattern = Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}")
    private val revisionPattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{6,127}")
    private val rolePattern = Regex("[a-z][a-z0-9_-]{0,31}")

    fun validate(
        manifest: ModelBundleManifest,
        archiveEntries: List<BundleArchiveEntry>,
        trustedManifestSha256: String
    ): ValidatedModelBundle {
        require(trustedManifestSha256.matches(digestPattern)) {
            "A pinned, independently trusted manifest SHA-256 is required."
        }
        require(manifest.formatVersion == 1) { "Unsupported model bundle manifest version." }
        require(manifest.bundleId.matches(identifierPattern)) { "Bundle identifier is invalid." }
        require(manifest.architecture.matches(architecturePattern)) { "Bundle architecture is invalid." }
        require(manifest.sourceRepository.matches(repositoryPattern)) { "Source repository must be owner/repository." }
        require(manifest.sourceRevision.matches(revisionPattern)) { "Source revision is invalid or not pinned." }
        require(manifest.license.isNotBlank() && manifest.license.length <= 128 &&
            manifest.license.none { it.isISOControl() }) { "Bundle license metadata is invalid." }
        require(manifest.files.isNotEmpty()) { "A model bundle must contain at least one file." }

        val files = LinkedHashMap<String, ModelBundleFile>()
        val foldedManifestPaths = HashSet<String>()
        var totalBytes = 0L
        manifest.files.forEach { file ->
            validateRelativePath(file.path)
            require(file.bytes > 0L) { "Bundle file size must be positive: ${file.path}" }
            require(file.sha256.matches(digestPattern)) { "Bundle file SHA-256 is invalid: ${file.path}" }
            require(file.role.matches(rolePattern)) { "Bundle file role is invalid: ${file.path}" }
            val folded = file.path.lowercase(Locale.ROOT)
            require(foldedManifestPaths.add(folded)) {
                "Bundle contains duplicate or case-colliding paths: ${file.path}"
            }
            require(files.put(file.path, file) == null) { "Bundle contains a duplicate path: ${file.path}" }
            totalBytes = Math.addExact(totalBytes, file.bytes)
        }

        val archivePaths = HashMap<String, BundleArchiveEntry>()
        val foldedArchivePaths = HashSet<String>()
        archiveEntries.forEach { entry ->
            validateRelativePath(entry.path)
            val folded = entry.path.lowercase(Locale.ROOT)
            require(foldedArchivePaths.add(folded)) {
                "Archive contains duplicate or case-colliding paths: ${entry.path}"
            }
            require(archivePaths.put(entry.path, entry) == null) {
                "Archive contains a duplicate path: ${entry.path}"
            }
            require(entry.type == BundleArchiveEntryType.REGULAR_FILE ||
                entry.type == BundleArchiveEntryType.DIRECTORY) {
                "Archive contains a link or special file: ${entry.path}"
            }
            if (entry.type == BundleArchiveEntryType.DIRECTORY) {
                require(files.keys.any { it.startsWith(entry.path + "/") }) {
                    "Archive contains an unexpected directory: ${entry.path}"
                }
            } else {
                require(entry.path in files) { "Archive contains an unexpected file: ${entry.path}" }
            }
        }

        val archiveFiles = archiveEntries
            .filter { it.type == BundleArchiveEntryType.REGULAR_FILE }
            .map { it.path }
            .toSet()
        require(archiveFiles == files.keys) {
            val missing = files.keys - archiveFiles
            val extra = archiveFiles - files.keys
            "Archive file set does not match the trusted manifest (missing=$missing, extra=$extra)."
        }

        val canonicalDigest = sha256(canonicalBytes(manifest))
        require(canonicalDigest.equals(trustedManifestSha256, ignoreCase = true)) {
            "Bundle manifest does not match the independently trusted digest."
        }

        return ValidatedModelBundle(
            manifest = manifest,
            canonicalManifestSha256 = canonicalDigest,
            totalBytes = totalBytes,
            filesByPath = files.toMap()
        )
    }

    /** Stable canonical representation used for the externally pinned manifest digest. */
    fun canonicalBytes(manifest: ModelBundleManifest): ByteArray {
        val header = listOf(
            "friday-model-bundle",
            manifest.formatVersion.toString(),
            manifest.bundleId,
            manifest.architecture,
            manifest.sourceRepository,
            manifest.sourceRevision,
            manifest.license
        ).joinToString("\n")
        val rows = manifest.files.sortedBy { it.path }.map {
            listOf(it.path, it.bytes.toString(), it.sha256.lowercase(Locale.ROOT), it.role)
                .joinToString("\t")
        }
        return (header + "\n" + rows.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
    }

    fun sha256(bytes: ByteArray): String = sha256Digest(bytes)

    private fun validateRelativePath(path: String) {
        require(path.isNotBlank() && path.length <= 1024) { "Bundle path is empty or too long." }
        require(!path.startsWith("/") && !path.startsWith("\\") && !Regex("^[A-Za-z]:").containsMatchIn(path)) {
            "Bundle path must be relative: $path"
        }
        require('\\' !in path && path.none { it.isISOControl() }) {
            "Bundle path contains a forbidden character: $path"
        }
        val segments = path.split('/')
        require(segments.all { it.isNotEmpty() && it != "." && it != ".." }) {
            "Bundle path contains an empty, dot or traversal segment: $path"
        }
        require(segments.none { ':' in it }) { "Bundle path contains a platform-specific separator: $path" }
    }

    private fun sha256(bytes: ByteArray): String = sha256Digest(bytes)

    private fun sha256Digest(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
