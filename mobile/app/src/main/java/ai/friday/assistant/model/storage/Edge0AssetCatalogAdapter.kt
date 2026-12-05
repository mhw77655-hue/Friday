package ai.friday.assistant.model.storage

import org.json.JSONObject
import java.io.File
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest

/**
 * Adapts Edge0-35B's native asset catalog to Friday's independently trusted
 * model-bundle contract. The Edge0 catalog's own hashes are not a trust root:
 * callers must still pin the resulting canonical Friday manifest digest.
 */
object Edge0AssetCatalogAdapter {
    const val ARCHITECTURE = "edge0_35b"
    const val SOURCE_REPOSITORY = "Edge0-AI/Edge0"
    const val LICENSE = "Apache-2.0"

    private val expectedRoles = linkedMapOf(
        "base" to "base.gguf",
        "lora" to "lora.gguf",
        "tokenizer" to "tokenizer.json",
        "chat_template" to "chat_template.jinja",
        "generation_config" to "generation_config.json",
        "model" to "model.json",
        "provenance" to "provenance.json",
        "prerouter" to "prerouter.gguf"
    )
    private val digestPattern = Regex("[0-9a-f]{64}")
    private val revisionPattern = Regex("[0-9a-f]{40}")

    /**
     * Parse the exact Edge0-35B catalog shape. [pinnedSourceRevision] must be
     * the reviewed 40-character Edge0 source commit, not a branch name/tag.
     *
     * The returned manifest still requires an independently pinned
     * [ModelBundleManifestValidator.canonicalBytes] SHA-256 before promotion.
     */
    fun readManifest(root: File, pinnedSourceRevision: String): ModelBundleManifest {
        require(revisionPattern.matches(pinnedSourceRevision)) {
            "Edge0 source revision must be a full 40-character commit SHA."
        }
        require(root.isDirectory && !Files.isSymbolicLink(root.toPath())) {
            "Edge0 asset root must be a real directory."
        }

        val modelBytes = readRegularFile(root, "model.json", MAX_MODEL_JSON_BYTES)
        val model = JSONObject(decodeUtf8(modelBytes))
        require(model.keys().asSequence().toSet() == setOf("format_version", "architecture")) {
            "Edge0 model.json contains unsupported or missing fields."
        }
        require(model.get("format_version") is Int && model.getInt("format_version") == 1) {
            "Unsupported Edge0 model manifest version."
        }
        require(model.get("architecture") == ARCHITECTURE) {
            "Only the registered $ARCHITECTURE asset architecture is supported."
        }

        val catalogBytes = readRegularFile(root, "assets.tsv", MAX_ASSET_CATALOG_BYTES)
        val catalogText = decodeUtf8(catalogBytes)
        val lines = catalogText.split('\n')
        require(lines.firstOrNull() == "role\tbytes\tsha256\tfilename") {
            "Edge0 assets.tsv has an invalid header."
        }
        val body = lines.drop(1).let { if (it.lastOrNull().isNullOrEmpty()) it.dropLast(1) else it }
        require(body.isNotEmpty() && body.none { it.isEmpty() }) {
            "Edge0 assets.tsv contains no entries or an empty row."
        }

        val rows = LinkedHashMap<String, ModelBundleFile>()
        val filenames = HashSet<String>()
        body.forEach { line ->
            val columns = line.split('\t')
            require(columns.size == 4) { "Edge0 assets.tsv rows must contain exactly four columns." }
            val (role, bytesText, sha256, filename) = columns
            require(role in expectedRoles && expectedRoles[role] == filename) {
                "Unexpected Edge0 asset role or filename: $role."
            }
            require(rows[role] == null && filenames.add(filename)) {
                "Duplicate Edge0 role or filename: $role."
            }
            require(bytesText.isNotEmpty() && bytesText.all { it in '0'..'9' }) {
                "Invalid Edge0 asset byte count: $filename."
            }
            val bytes = bytesText.toLongOrNull()
                ?: throw IllegalArgumentException("Edge0 asset byte count overflows: $filename.")
            require(bytes > 0L) { "Edge0 asset is empty: $filename." }
            require(digestPattern.matches(sha256)) { "Invalid Edge0 SHA-256: $filename." }
            rows[role] = ModelBundleFile(filename, bytes, sha256, role)
        }
        require(rows.keys == expectedRoles.keys) {
            "Edge0 asset catalog is incomplete or has an unsupported role set."
        }

        val catalogDigest = sha256(catalogBytes)
        val catalogRecord = ModelBundleFile(
            path = "assets.tsv",
            bytes = catalogBytes.size.toLong(),
            sha256 = catalogDigest,
            role = "catalog"
        )
        val files = rows.values.toList() + catalogRecord
        return ModelBundleManifest(
            formatVersion = 1,
            bundleId = "edge0-35b-${pinnedSourceRevision.take(12)}",
            architecture = ARCHITECTURE,
            sourceRepository = SOURCE_REPOSITORY,
            sourceRevision = pinnedSourceRevision,
            license = LICENSE,
            files = files
        )
    }

    private fun readRegularFile(root: File, name: String, maximumBytes: Long): ByteArray {
        val file = File(root, name)
        require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
            !Files.isSymbolicLink(file.toPath())) {
            "Edge0 asset is missing or is not a regular file: $name."
        }
        require(file.length() <= maximumBytes) { "Edge0 metadata file exceeds its size limit: $name." }
        val bytes = Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS).use { it.readBytes() }
        require(bytes.size.toLong() <= maximumBytes) { "Edge0 metadata file grew beyond its size limit: $name." }
        return bytes
    }

    private fun decodeUtf8(bytes: ByteArray): String =
        StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes))
            .toString()

    private const val MAX_MODEL_JSON_BYTES = 16L * 1024L
    private const val MAX_ASSET_CATALOG_BYTES = 64L * 1024L

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
