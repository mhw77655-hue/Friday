package ai.friday.assistant.business

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.security.MessageDigest

/**
 * Bounded, app-private storage for versioned client website packages.
 *
 * This store never executes package content. In particular, JavaScript assets are
 * not accepted and HTML containing active content or remote resource references
 * is rejected. Preview/publish are deliberately separate capabilities.
 */
internal object BusinessClientPackageStore {
    const val MAX_ASSET_BYTES = 256 * 1024
    const val MAX_PROJECT_BYTES = 2 * 1024 * 1024
    const val MAX_EXPORT_BYTES = 4 * 1024 * 1024
    const val MAX_TOTAL_STORAGE_BYTES = 20 * 1024 * 1024
    const val MAX_ASSETS_PER_PROJECT = 256
    const val MAX_STORED_VERSIONS_PER_PROJECT = 512
    private const val MAX_PROJECTS = 100
    private val allowedExtensions = setOf("html", "css", "md", "txt", "json")
    private val allowedMimeTypes = mapOf(
        "html" to "text/html",
        "css" to "text/css",
        "md" to "text/markdown",
        "txt" to "text/plain",
        "json" to "application/json"
    )

    @Synchronized
    fun create(context: Context, leadId: Long, title: String): String {
        require(leadId > 0 && title.trim().isNotEmpty() && title.length <= 120) {
            "business_project_arguments_invalid"
        }
        val db = BusinessLedgerDatabase(context.applicationContext)
        try {
            require(db.getLead(leadId) != null) { "business_lead_not_found" }
        } finally {
            db.close()
        }
        val root = root(context)
        val index = readIndex(context)
        require(index.getJSONArray("projects").length() < MAX_PROJECTS) { "business_project_limit_reached" }
        val id = UUID.randomUUID().toString()
        val project = JSONObject()
            .put("id", id)
            .put("lead_id", leadId)
            .put("title", title.trim())
            .put("created_at_epoch_ms", System.currentTimeMillis())
            .put("updated_at_epoch_ms", System.currentTimeMillis())
            .put("assets", JSONArray())
        index.getJSONArray("projects").put(project)
        File(root, id).apply { check(mkdirs() || isDirectory) }
        writeIndex(context, index)
        return id
    }

    @Synchronized
    fun writeAsset(
        context: Context,
        projectId: String,
        path: String,
        mimeType: String,
        content: String
    ): JSONObject {
        val cleanPath = validatePath(path)
        val extension = cleanPath.substringAfterLast('.').lowercase()
        require(allowedMimeTypes[extension] == mimeType) { "business_asset_mime_not_allowed" }
        val bytes = content.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_ASSET_BYTES) { "business_asset_size_invalid" }
        if (extension == "html") validateHtml(content)
        if (extension == "css") validateCss(content)

        val index = readIndex(context)
        val project = findProject(index, projectId)
        val assets = project.getJSONArray("assets")
        val existingIndex = (0 until assets.length()).firstOrNull {
            assets.getJSONObject(it).getString("path") == cleanPath
        }
        val old = existingIndex?.let { assets.getJSONObject(it) }
        if (existingIndex == null) {
            require(assets.length() < MAX_ASSETS_PER_PROJECT) {
                "business_asset_count_limit_reached"
            }
        }
        val projectAssetsRoot = File(root(context), "$projectId/assets")
        val historicalFiles = if (projectAssetsRoot.isDirectory) {
            projectAssetsRoot.walkTopDown().filter { it.isFile }.toList()
        } else emptyList()
        require(historicalFiles.size < MAX_STORED_VERSIONS_PER_PROJECT) {
            "business_project_version_count_limit_reached"
        }
        val historicalBytes = historicalFiles.sumOf { it.length() }
        require(historicalBytes + bytes.size <= MAX_PROJECT_BYTES) {
            "business_project_size_limit_reached"
        }
        val totalStoredBytes = root(context).walkTopDown()
            .filter { it.isFile && it.name != "index.json" }
            .sumOf { it.length() }
        require(totalStoredBytes + bytes.size <= MAX_TOTAL_STORAGE_BYTES) {
            "business_total_storage_limit_reached"
        }
        val version = (old?.optInt("version", 0) ?: 0) + 1
        val target = assetFile(context, projectId, cleanPath, version)
        target.parentFile?.let { check(it.mkdirs() || it.isDirectory) }
        val atomic = AtomicFile(target)
        val stream = atomic.startWrite()
        try {
            stream.write(bytes)
            atomic.finishWrite(stream)
        } catch (failure: Throwable) {
            atomic.failWrite(stream)
            throw failure
        }
        val metadata = JSONObject()
            .put("path", cleanPath)
            .put("mime_type", mimeType)
            .put("version", version)
            .put("bytes", bytes.size)
            .put("sha256", sha256(bytes))
            .put("updated_at_epoch_ms", System.currentTimeMillis())
        if (existingIndex == null) assets.put(metadata) else assets.put(existingIndex, metadata)
        project.put("updated_at_epoch_ms", System.currentTimeMillis())
        writeIndex(context, index)
        return JSONObject(metadata.toString()).put("written", true).put("executed", false)
    }

    @Synchronized
    fun readAsset(context: Context, projectId: String, path: String): JSONObject {
        val cleanPath = validatePath(path)
        val project = findProject(readIndex(context), projectId)
        val asset = findAsset(project, cleanPath)
        val file = assetFile(context, projectId, cleanPath, asset.getInt("version"))
        require(file.isFile && file.length() == asset.getInt("bytes").toLong()) {
            "business_asset_missing_or_corrupt"
        }
        val bytes = file.readBytes()
        require(sha256(bytes) == asset.getString("sha256")) { "business_asset_digest_mismatch" }
        return JSONObject()
            .put("project_id", projectId)
            .put("path", cleanPath)
            .put("mime_type", asset.getString("mime_type"))
            .put("version", asset.getInt("version"))
            .put("content", String(bytes, Charsets.UTF_8))
            .put("executed", false)
    }

    @Synchronized
    fun listProjects(context: Context, limit: Int = 20): JSONObject {
        require(limit in 1..20) { "business_project_limit_invalid" }
        val projects = readIndex(context).getJSONArray("projects")
        val ordered = (0 until projects.length()).map { projects.getJSONObject(it) }
            .sortedByDescending { it.optLong("updated_at_epoch_ms") }
        val result = JSONArray()
        ordered.take(limit).forEach { project ->
            val assets = project.getJSONArray("assets")
            val totalBytes = (0 until assets.length()).sumOf { assets.getJSONObject(it).optInt("bytes", 0) }
            result.put(JSONObject()
                .put("project_id", project.getString("id"))
                .put("lead_id", project.getLong("lead_id"))
                .put("title", project.getString("title"))
                .put("asset_count", assets.length())
                .put("current_asset_bytes", totalBytes)
                .put("updated_at_epoch_ms", project.optLong("updated_at_epoch_ms"))
                .put("preview_available", false)
                .put("published", false))
        }
        return JSONObject()
            .put("project_count_returned", result.length())
            .put("projects", result)
            .put("storage", "app_private")
    }

    @Synchronized
    fun list(context: Context, projectId: String): JSONObject {
        val project = findProject(readIndex(context), projectId)
        val assets = JSONArray()
        val source = project.getJSONArray("assets")
        var total = 0
        for (i in 0 until source.length()) {
            val asset = source.getJSONObject(i)
            total += asset.getInt("bytes")
            assets.put(JSONObject()
                .put("path", asset.getString("path"))
                .put("mime_type", asset.getString("mime_type"))
                .put("version", asset.getInt("version"))
                .put("bytes", asset.getInt("bytes"))
                .put("sha256", asset.getString("sha256")))
        }
        return JSONObject()
            .put("project_id", projectId)
            .put("lead_id", project.getLong("lead_id"))
            .put("title", project.getString("title"))
            .put("asset_count", assets.length())
            .put("total_bytes", total)
            .put("assets", assets)
            .put("preview_available", false)
            .put("published", false)
    }

    @Synchronized
    fun export(context: Context, projectId: String): ByteArray {
        val project = findProject(readIndex(context), projectId)
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            val manifest = JSONObject(project.toString())
                .put("exported_at_epoch_ms", System.currentTimeMillis())
                .put("preview_available", false)
                .put("published", false)
            zip.putNextEntry(ZipEntry("friday-client-project.json"))
            zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            val assets = project.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val path = validatePath(asset.getString("path"))
                val file = assetFile(context, projectId, path, asset.getInt("version"))
                val bytes = file.readBytes()
                require(bytes.size == asset.getInt("bytes") && sha256(bytes) == asset.getString("sha256")) {
                    "business_asset_digest_mismatch"
                }
                zip.putNextEntry(ZipEntry("site/$path"))
                zip.write(bytes)
                zip.closeEntry()
                require(output.size() <= MAX_EXPORT_BYTES) { "business_export_size_limit_reached" }
            }
        }
        require(output.size() <= MAX_EXPORT_BYTES) { "business_export_size_limit_reached" }
        return output.toByteArray()
    }

    @Synchronized
    fun exportToFile(context: Context, projectId: String): JSONObject {
        val archive = export(context, projectId)
        val exportRoot = File(root(context), "exports").apply { check(mkdirs() || isDirectory) }
        val existingExports = exportRoot.listFiles().orEmpty().count { it.isFile && it.extension == "zip" }
        require(existingExports < 5) { "business_export_count_limit_reached" }
        val totalStoredBytes = root(context).walkTopDown()
            .filter { it.isFile && it.name != "index.json" }
            .sumOf { it.length() }
        require(totalStoredBytes + archive.size <= MAX_TOTAL_STORAGE_BYTES) {
            "business_total_storage_limit_reached"
        }
        val exportId = UUID.randomUUID().toString()
        val target = File(exportRoot, "$exportId.zip")
        val atomic = AtomicFile(target)
        val stream = atomic.startWrite()
        try {
            stream.write(archive)
            atomic.finishWrite(stream)
        } catch (failure: Throwable) {
            atomic.failWrite(stream)
            throw failure
        }
        return JSONObject()
            .put("export_id", exportId)
            .put("file_name", "friday-client-$exportId.zip")
            .put("bytes", archive.size)
            .put("sha256", sha256(archive))
            .put("stored_locally", true)
            .put("preview_available", false)
            .put("published", false)
    }

    private fun validatePath(path: String): String {
        val clean = path.trim()
        require(clean.isNotEmpty() && clean.length <= 160 && !clean.startsWith("/") &&
            '\\' !in clean && clean.split('/').all {
                it.isNotBlank() && it != "." && it != ".." &&
                    it.none { ch -> ch.isISOControl() || ch == ':' }
            }) { "business_asset_path_invalid" }
        val extension = clean.substringAfterLast('.', "").lowercase()
        require(extension in allowedExtensions) { "business_asset_type_not_allowed" }
        return clean
    }

    private fun validateHtml(content: String) {
        val forbidden = Regex("(?is)<\\s*(script|iframe|object|embed|form|base|meta\\s+http-equiv)\\b|\\bon[a-z]+\\s*=|javascript\\s*:|data\\s*:|file\\s*:|(?:https?:)?//")
        require(!forbidden.containsMatchIn(content)) { "business_html_active_content_rejected" }
    }

    private fun validateCss(content: String) {
        require(!Regex("(?is)@import|url\\s*\\(|expression\\s*\\(").containsMatchIn(content)) {
            "business_css_external_or_active_content_rejected"
        }
    }

    private fun root(context: Context): File =
        File(context.applicationContext.filesDir, "business-client-packages").canonicalFile.also {
            check(it.mkdirs() || it.isDirectory)
        }

    private fun indexFile(context: Context) = AtomicFile(File(root(context), "index.json"))

    private fun readIndex(context: Context): JSONObject {
        val parsed = try {
            indexFile(context).openRead().bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        } catch (_: java.io.FileNotFoundException) {
            JSONObject().put("schema_version", 1).put("projects", JSONArray())
        } catch (failure: Throwable) {
            throw IllegalStateException("business_project_index_corrupt", failure)
        }
        require(parsed.optInt("schema_version") == 1 && parsed.optJSONArray("projects") != null) {
            "business_project_index_invalid"
        }
        return parsed
    }

    private fun writeIndex(context: Context, value: JSONObject) {
        val atomic = indexFile(context)
        val stream = atomic.startWrite()
        try {
            stream.write(value.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (failure: Throwable) {
            atomic.failWrite(stream)
            throw failure
        }
    }

    private fun findProject(index: JSONObject, id: String): JSONObject {
        require(id.matches(Regex("^[0-9a-fA-F-]{36}$"))) { "business_project_id_invalid" }
        val projects = index.getJSONArray("projects")
        return (0 until projects.length()).map { projects.getJSONObject(it) }
            .firstOrNull { it.getString("id") == id }
            ?: throw IllegalArgumentException("business_project_not_found")
    }

    private fun findAsset(project: JSONObject, path: String): JSONObject {
        val assets = project.getJSONArray("assets")
        return (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("path") == path }
            ?: throw IllegalArgumentException("business_asset_not_found")
    }

    private fun assetFile(context: Context, projectId: String, path: String, version: Int): File {
        val projectRoot = File(root(context), projectId).canonicalFile
        val target = File(projectRoot, "assets/$path.v$version").canonicalFile
        require(target.path.startsWith(projectRoot.path + File.separator)) { "business_asset_path_invalid" }
        return target
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
}
