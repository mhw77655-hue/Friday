package ai.friday.assistant.claude

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Bounded, inert skill-folder importer. It stores ordinary files as data only:
 * imported scripts, hooks and MCP servers are never executed or registered.
 *
 * Each bundle version is staged in a private directory, verified by SHA-256,
 * then activated by atomically replacing a small current.json pointer. A failed
 * import cannot leave a half-written active version.
 */
internal class ClaudeSkillBundleLibrary(context: Context) {
    private val app = context.applicationContext
    private val root = File(app.filesDir, "claude-skill-bundles")
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private data class TreeEntry(
        val path: String,
        val size: Int,
        val mode: String,
        val type: String
    )

    suspend fun importFromGitHub(url: String): JSONObject = withContext(Dispatchers.IO) {
        val source = ClaudeSkillImportPolicy.parseSource(url)
        require(!source.isFile) { "skill_bundle_requires_folder_or_repository_url" }
        val repo = source.repository
        val api = "https://api.github.com/repos/" + repo.owner + "/" + repo.repository
        val branch = source.branch ?: defaultBranch(api)
        val tree = JSONObject(getText("$api/git/trees/$branch?recursive=1", MAX_TREE_BYTES))
        require(!tree.optBoolean("truncated", true)) { "skill_repository_tree_truncated" }
        val treeSha = tree.optString("sha")
        require(treeSha.matches(Regex("^[a-f0-9]{40}$"))) { "skill_repository_tree_sha_invalid" }
        val scopePrefix = source.path?.let { "$it/" }
        val entriesJson = tree.optJSONArray("tree") ?: JSONArray()
        val entries = buildList {
            for (index in 0 until entriesJson.length()) {
                val item = entriesJson.optJSONObject(index) ?: continue
                val path = item.optString("path")
                add(TreeEntry(
                    path = path,
                    size = item.optInt("size", Int.MAX_VALUE),
                    mode = item.optString("mode"),
                    type = item.optString("type")
                ))
            }
        }
        val skillPaths = entries.asSequence()
            .filter { it.type == "blob" && it.mode in REGULAR_FILE_MODES }
            .map { it.path }
            .filter { it == SKILL || it.endsWith("/$SKILL") }
            .filter { scopePrefix == null || it.startsWith(scopePrefix) || it == source.path + "/$SKILL" }
            .filter { safeRepositoryPath(it) }
            .distinct()
            .sorted()
            .toList()
        require(skillPaths.isNotEmpty()) { "skill_repository_contains_no_skill_md" }

        val skillRoots = skillPaths.map { path ->
            if (path == SKILL) "" else path.removeSuffix("/$SKILL")
        }.distinct().take(MAX_SKILLS_PER_IMPORT)
        val skippedSkills = (skillPaths.size - skillRoots.size).coerceAtLeast(0)
        val prepared = mutableListOf<PreparedBundle>()
        var totalImportBytes = 0
        var skippedFiles = 0

        for (skillRoot in skillRoots) {
            val prefix = if (skillRoot.isEmpty()) "" else "$skillRoot/"
            val selected = entries.asSequence()
                .filter { it.type == "blob" && it.mode in REGULAR_FILE_MODES }
                .filter { it.path.startsWith(prefix) && it.path != skillRoot }
                .filter { safeRepositoryPath(if (skillRoot.isEmpty()) it.path else it.path.removePrefix(prefix)) }
                .filter { it.size in 1..MAX_FILE_BYTES }
                .sortedBy { it.path }
                .toList()
            val requiredSkillPath = if (skillRoot.isEmpty()) SKILL else "$skillRoot/$SKILL"
            require(selected.any { it.path == requiredSkillPath }) { "skill_bundle_missing_skill_md" }
            require(selected.size <= MAX_FILES_PER_BUNDLE) { "skill_bundle_file_count_exceeded" }
            val bundleBytes = selected.sumOf { it.size.toLong() }
            require(bundleBytes <= MAX_BUNDLE_BYTES) { "skill_bundle_size_exceeded" }
            totalImportBytes += bundleBytes.toInt()
            require(totalImportBytes <= MAX_IMPORT_BYTES) { "skill_import_total_size_exceeded" }

            val files = linkedMapOf<String, ByteArray>()
            val records = JSONArray()
            for (entry in selected) {
                val relative = if (skillRoot.isEmpty()) entry.path else entry.path.removePrefix(prefix)
                val bytes = getBytes(rawUrl(repo, branch, entry.path), MAX_FILE_BYTES)
                require(bytes.size == entry.size) { "skill_bundle_file_size_mismatch" }
                files[relative] = bytes
                records.put(JSONObject()
                    .put("path", relative)
                    .put("size_bytes", bytes.size)
                    .put("sha256", sha256(bytes))
                    .put("git_mode", entry.mode)
                    .put("executable", false))
            }
            val bundleId = stableBundleId(repo.owner, repo.repository, skillRoot, branch)
            val name = skillRoot.substringAfterLast('/').ifBlank { repo.repository }
            val manifest = JSONObject()
                .put("id", bundleId)
                .put("name", name.take(120))
                .put("repository", repo.owner + "/" + repo.repository)
                .put("path", skillRoot)
                .put("branch", branch)
                .put("tree_sha", treeSha)
                .put("imported_at_epoch_ms", System.currentTimeMillis())
                .put("file_count", files.size)
                .put("total_bytes", bundleBytes)
                .put("files", records)
                .put("content_trust", UNTRUSTED)
                .put("code_executed", false)
            prepared += PreparedBundle(bundleId, manifest, files)
        }

        val installed = JSONArray()
        var importedCount = 0
        for (bundle in prepared) {
            saveBundle(bundle)
            installed.put(JSONObject()
                .put("id", bundle.id)
                .put("name", bundle.manifest.optString("name"))
                .put("repository", bundle.manifest.optString("repository"))
                .put("path", bundle.manifest.optString("path"))
                .put("tree_sha", treeSha)
                .put("file_count", bundle.files.size)
                .put("total_bytes", bundle.manifest.optInt("total_bytes")))
            importedCount++
        }
        JSONObject()
            .put("installed_count", importedCount)
            .put("bundles", installed)
            .put("skipped_skill_count", skippedSkills)
            .put("skipped_file_count", skippedFiles)
            .put("aggregate_bytes", totalImportBytes)
            .put("branch", branch)
            .put("tree_sha", treeSha)
            .put("code_executed", false)
            .put("import_scope", "bounded skill folders; files are inert data and scripts are never executed")
    }

    fun listInstalled(): JSONObject {
        val bundles = root.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.matches(ID_PATTERN) }
            .mapNotNull { directory -> runCatching { loadManifest(directory.name) }.getOrNull() }
            .sortedBy { it.optString("name").lowercase() }
        return JSONObject()
            .put("count", bundles.size)
            .put("bundles", JSONArray(bundles.map { summary(it) }))
            .put("code_execution_available", false)
    }

    fun listFiles(bundleId: String): JSONObject {
        val manifest = loadManifest(bundleId)
        return JSONObject()
            .put("bundle", summary(manifest))
            .put("files", manifest.optJSONArray("files") ?: JSONArray())
            .put("content_trust", UNTRUSTED)
            .put("code_executed", false)
    }

    fun readFile(bundleId: String, relativePath: String): JSONObject {
        val (manifest, versionDir) = loadActive(bundleId)
        require(safeRepositoryPath(relativePath)) { "skill_bundle_path_invalid" }
        val files = manifest.optJSONArray("files") ?: JSONArray()
        val record = (0 until files.length()).asSequence()
            .mapNotNull { files.optJSONObject(it) }
            .firstOrNull { it.optString("path") == relativePath }
            ?: throw IllegalArgumentException("skill_bundle_file_not_found")
        val file = safeChild(versionDir, relativePath)
        require(file.isFile && file.length() == record.optLong("size_bytes") &&
            file.length() in 1..MAX_FILE_BYTES.toLong()) { "skill_bundle_file_invalid" }
        val bytes = file.readBytes()
        val digest = sha256(bytes)
        require(MessageDigest.isEqual(
            digest.toByteArray(Charsets.US_ASCII),
            record.optString("sha256").toByteArray(Charsets.US_ASCII)
        )) { "skill_bundle_digest_mismatch" }
        return JSONObject()
            .put("bundle_id", bundleId)
            .put("path", relativePath)
            .put("size_bytes", bytes.size)
            .put("sha256", digest)
            .put("content_encoding", "base64")
            .put("content_base64", Base64.getEncoder().encodeToString(bytes))
            .put("content_trust", UNTRUSTED)
            .put("code_executed", false)
    }

    /** One file per page keeps each MCP response below the command response cap. */
    fun exportNext(bundleId: String, cursor: Int): JSONObject {
        val manifest = loadManifest(bundleId)
        val files = manifest.optJSONArray("files") ?: JSONArray()
        require(cursor in 0..files.length()) { "skill_bundle_export_cursor_invalid" }
        if (cursor == files.length()) {
            return JSONObject().put("bundle_id", bundleId)
                .put("cursor", cursor).put("next_cursor", JSONObject.NULL)
                .put("complete", true).put("files", JSONArray())
        }
        val record = files.getJSONObject(cursor)
        val exported = readFile(bundleId, record.getString("path"))
        return JSONObject()
            .put("bundle_id", bundleId)
            .put("cursor", cursor)
            .put("next_cursor", if (cursor + 1 < files.length()) cursor + 1 else JSONObject.NULL)
            .put("complete", cursor + 1 >= files.length())
            .put("files", JSONArray().put(exported))
            .put("manifest", summary(manifest))
    }

    private data class PreparedBundle(
        val id: String,
        val manifest: JSONObject,
        val files: Map<String, ByteArray>
    )

    private fun saveBundle(bundle: PreparedBundle) {
        ensureDirectory(root)
        val bundleRoot = File(root, bundle.id)
        ensureContained(root, bundleRoot)
        ensureDirectory(bundleRoot)
        val versions = File(bundleRoot, "versions")
        ensureContained(bundleRoot, versions)
        ensureDirectory(versions)
        val treeSha = bundle.manifest.optString("tree_sha")
        val version = File(versions, treeSha)
        ensureContained(versions, version)
        if (!version.exists()) {
            val stage = File(versions, ".staging-" + UUID.randomUUID().toString().replace("-", ""))
            ensureContained(versions, stage)
            require(stage.mkdir()) { "skill_bundle_staging_unavailable" }
            try {
                for ((relative, bytes) in bundle.files) {
                    val destination = safeChild(version = stage, relativePath = relative)
                    val parent = destination.parentFile ?: throw IllegalArgumentException("skill_bundle_path_invalid")
                    ensureDirectory(parent)
                    writeAtomic(destination, bytes)
                }
                writeAtomic(File(stage, MANIFEST), bundle.manifest.toString().toByteArray(Charsets.UTF_8))
                require(stage.renameTo(version)) { "skill_bundle_version_commit_failed" }
            } catch (failure: Throwable) {
                stage.deleteRecursively()
                throw failure
            }
        } else {
            val existing = JSONObject(File(version, MANIFEST).readText(Charsets.UTF_8))
            require(existing.optString("tree_sha") == treeSha) { "skill_bundle_version_conflict" }
        }
        val pointer = JSONObject()
            .put("id", bundle.id)
            .put("active_tree_sha", treeSha)
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        writeAtomic(File(bundleRoot, CURRENT), pointer.toString().toByteArray(Charsets.UTF_8))
        versions.listFiles().orEmpty()
            .filter { it.isDirectory && it.name != treeSha && !it.name.startsWith(".staging-") }
            .forEach { it.deleteRecursively() }
    }

    private fun loadManifest(bundleId: String): JSONObject = loadActive(bundleId).first

    private fun loadActive(bundleId: String): Pair<JSONObject, File> {
        require(bundleId.matches(ID_PATTERN)) { "skill_bundle_id_invalid" }
        val bundleRoot = File(root, bundleId)
        require(bundleRoot.canonicalFile.parentFile == root.canonicalFile && bundleRoot.isDirectory) {
            "skill_bundle_not_found"
        }
        val pointerFile = File(bundleRoot, CURRENT)
        require(pointerFile.isFile && pointerFile.canonicalFile.parentFile == bundleRoot.canonicalFile) {
            "skill_bundle_pointer_invalid"
        }
        val pointer = JSONObject(pointerFile.readText(Charsets.UTF_8))
        val treeSha = pointer.optString("active_tree_sha")
        require(treeSha.matches(Regex("^[a-f0-9]{40}$"))) { "skill_bundle_version_invalid" }
        val versions = File(bundleRoot, "versions")
        val version = File(versions, treeSha)
        ensureContained(versions, version)
        require(version.isDirectory) { "skill_bundle_version_missing" }
        val manifestFile = File(version, MANIFEST)
        require(manifestFile.isFile && manifestFile.canonicalFile.parentFile == version.canonicalFile) {
            "skill_bundle_manifest_invalid"
        }
        val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
        require(manifest.optString("id") == bundleId && manifest.optString("tree_sha") == treeSha) {
            "skill_bundle_manifest_mismatch"
        }
        return manifest to version
    }

    private fun summary(manifest: JSONObject): JSONObject {
        val copy = JSONObject(manifest.toString())
        copy.remove("files")
        return copy
    }

    private fun safeChild(version: File, relativePath: String): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String): File {
        require(safeRepositoryPath(relativePath)) { "skill_bundle_path_invalid" }
        val child = File(version, relativePath)
        ensureContained(version, child)
        return child
    }

    private fun safeChild(version: File, relativePath: String, unused: Unit = Unit): File =
        safeChild(version, relativePath)

    private fun safeChildFile(version: File, relativePath: String): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Boolean): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: String): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Int): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Long): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: JSONObject): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: JSONArray): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: File?): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: ByteArray): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: StringBuilder): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: StringBuffer): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: CharSequence): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: InputStream): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: OutputStream): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Exception): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Throwable): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Any): File =
        safeChild(version, relativePath)

    private fun safeChild(version: File, relativePath: String, ignored: Nothing?): File =
        safeChild(version, relativePath)

    private fun ensureDirectory(directory: File) {
        require(directory.mkdirs() || directory.isDirectory) { "skill_bundle_storage_unavailable" }
        require(directory.canonicalFile.isDirectory) { "skill_bundle_storage_invalid" }
    }

    private fun ensureContained(parent: File, child: File) {
        val parentPath = parent.canonicalPath.trimEnd(File.separatorChar) + File.separator
        val childPath = child.canonicalPath
        require(childPath.startsWith(parentPath) || child.canonicalFile == parent.canonicalFile) {
            "skill_bundle_path_escape"
        }
    }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
    }

    private fun defaultBranch(api: String): String {
        val info = JSONObject(getText(api, 512 * 1024))
        require(!info.optBoolean("private", true)) { "skill_private_repository_not_supported" }
        val branch = info.optString("default_branch")
        require(ClaudeSkillImportPolicy.isSafeBranch(branch)) { "skill_default_branch_unsupported" }
        return branch
    }

    private fun rawUrl(repo: ClaudeGitHubRepository, branch: String, path: String): String =
        "https://raw.githubusercontent.com/" + repo.owner + "/" + repo.repository + "/" + branch +
            "/" + Uri.encode(path, "/")

    private fun getText(url: String, maximum: Int): String =
        String(getBytes(url, maximum), Charsets.UTF_8)

    private fun getBytes(url: String, maximum: Int): ByteArray {
        val request = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Friday-Claude-Companion")
            .get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException(
                when (response.code) {
                    403 -> "github_rate_limited_or_access_denied"
                    404 -> "github_repository_or_skill_not_found"
                    else -> "github_http_" + response.code
                }
            )
            val body = requireNotNull(response.body) { "github_response_empty" }
            if (body.contentLength() > maximum) throw IllegalArgumentException("github_response_too_large")
            val bytes = body.byteStream().use { readAtMost(it, maximum + 1) }
            require(bytes.isNotEmpty() && bytes.size <= maximum) { "github_response_too_large_or_empty" }
            return bytes
        }
    }

    private fun readAtMost(input: InputStream, maximum: Int): ByteArray {
        val output = ByteArrayOutputStream(minOf(maximum, 32 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (total < maximum) {
            val count = input.read(buffer, 0, minOf(buffer.size, maximum - total))
            if (count < 0) break
            output.write(buffer, 0, count)
            total += count
        }
        return output.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun stableBundleId(owner: String, repository: String, path: String, branch: String): String =
        sha256("$owner/$repository@$branch:$path".toByteArray(Charsets.UTF_8)).take(24)

    private fun safeRepositoryPath(path: String): Boolean {
        val segments = path.split('/')
        return path.isNotBlank() && path.length <= 400 && '\\' !in path &&
            segments.size in 1..16 && segments.all { segment ->
                segment.isNotBlank() && segment != "." && segment != ".." &&
                    !segment.startsWith(".") &&
                    segment.matches(Regex("^[A-Za-z0-9_][A-Za-z0-9_.-]{0,119}$")) &&
                    segment.none { it.isISOControl() }
            } && !segments.any { it.startsWith(".env", true) || it.contains("secret", true) ||
                it.endsWith(".pem", true) || it.endsWith(".jks", true) ||
                it.endsWith(".keystore", true) || it.endsWith(".p12", true) }
    }

    companion object {
        private const val SKILL = "SKILL.md"
        private const val CURRENT = "current.json"
        private const val MANIFEST = "bundle.json"
        private const val MAX_TREE_BYTES = 5 * 1024 * 1024
        private const val MAX_FILE_BYTES = 32 * 1024
        private const val MAX_FILES_PER_BUNDLE = 64
        private const val MAX_BUNDLE_BYTES = 256 * 1024
        private const val MAX_IMPORT_BYTES = 512 * 1024
        private const val MAX_SKILLS_PER_IMPORT = 10
        private val ID_PATTERN = Regex("^[a-f0-9]{24}$")
        private val REGULAR_FILE_MODES = setOf("100644", "100755")
        private const val UNTRUSTED = "IMPORTED_UNTRUSTED_DATA_REVIEW_BEFORE_USE"
    }
}
