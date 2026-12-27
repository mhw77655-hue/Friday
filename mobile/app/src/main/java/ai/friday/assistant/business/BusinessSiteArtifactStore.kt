package ai.friday.assistant.business

import android.content.Context
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

data class BusinessSiteExport(
    val file: File,
    val fileName: String,
    val bytes: Long,
    val sha256: String
)

/**
 * Local-only static website source storage. JavaScript, forms, executable assets,
 * remote subresources and path traversal are intentionally unsupported.
 */
class BusinessSiteArtifactStore(context: Context) {
    private val app = context.applicationContext
    private val database = BusinessLedgerDatabase(app)
    private val lock = GLOBAL_LOCK
    private val root = File(app.filesDir, "business-sites")
    private val exportRoot = File(app.filesDir, "business-site-exports")

    fun close() = database.close()

    fun listFiles(siteId: Long): List<BusinessSiteArtifact> {
        require(database.getSite(siteId) != null) { "business_site_not_found" }
        return database.listSiteArtifacts(siteId)
    }

    fun writeTextFile(
        siteId: Long,
        relativePath: String,
        mimeType: String,
        content: String
    ): BusinessSiteArtifact {
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        val expectedMime = BusinessSiteArtifactPathPolicy.mimeTypeFor(relativePath)
        require(mimeType == expectedMime && BusinessSiteArtifactPathPolicy.isTextMimeType(mimeType)) {
            "business_site_text_mime_invalid"
        }
        val bytes = content.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= BusinessSiteArtifactPathPolicy.MAX_TEXT_FILE_BYTES) {
            "business_site_text_file_size_invalid"
        }
        BusinessSiteArtifactPathPolicy.validateTextContent(mimeType, content)
        return writeBytes(siteId, relativePath, mimeType, ByteArrayInputStream(bytes), bytes.size.toLong())
    }

    fun copyInboxMedia(siteId: Long, inboxItemId: Long, relativePath: String): BusinessSiteArtifact {
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        val mimeType = BusinessSiteArtifactPathPolicy.mimeTypeFor(relativePath)
        require(mimeType in BusinessSiteArtifactPathPolicy.IMAGE_MIME_TYPES) {
            "business_site_media_target_must_be_image"
        }
        val item = database.getInboxItem(inboxItemId)
            ?: throw IllegalArgumentException("business_inbox_item_not_found")
        val mediaPath = item.mediaPath
            ?: throw IllegalArgumentException("business_inbox_item_has_no_media")
        require(item.mimeType == mimeType) { "business_inbox_media_mime_mismatch" }
        val inboxRoot = File(app.filesDir, "business-media").canonicalFile
        // BusinessLedgerDatabase.addInboxMedia persists the canonical absolute path.
        // Resolve that path directly; it is not relative to filesDir.
        val source = File(mediaPath).canonicalFile
        require(source.path.startsWith(inboxRoot.path + File.separator)) {
            "business_inbox_media_path_invalid"
        }
        require(source.isFile && source.length() in 1..BusinessSiteArtifactPathPolicy.MAX_FILE_BYTES) {
            "business_inbox_media_file_invalid"
        }
        val expectedSha = item.sha256?.lowercase()
            ?: throw IllegalArgumentException("business_inbox_media_digest_missing")
        return writeBytes(
            siteId, relativePath, mimeType, FileInputStream(source), source.length(), expectedSha
        )
    }

    fun readTextFile(siteId: Long, relativePath: String): String = lock.withLock {
        val artifact = database.getSiteArtifact(siteId, relativePath)
            ?: throw IllegalArgumentException("business_site_artifact_not_found")
        require(BusinessSiteArtifactPathPolicy.isTextMimeType(artifact.mimeType)) {
            "business_site_artifact_not_text"
        }
        require(artifact.bytes <= BusinessSiteArtifactPathPolicy.MAX_TEXT_FILE_BYTES) {
            "business_site_text_file_size_invalid"
        }
        val input = openVerifiedStream(siteId, relativePath)
            ?: throw IllegalStateException("business_site_artifact_digest_mismatch")
        val bytes = input.use { it.readBytes() }
        require(bytes.size.toLong() == artifact.bytes &&
            bytes.size <= BusinessSiteArtifactPathPolicy.MAX_TEXT_FILE_BYTES) {
            "business_site_text_file_size_invalid"
        }
        String(bytes, Charsets.UTF_8)
    }

    fun hasPreview(siteId: Long): Boolean =
        openVerifiedStream(siteId, "index.html")?.use { true } ?: false

    /**
     * Hash and serve through the same open file descriptor. This closes the
     * verify-then-reopen race where an atomic replacement could otherwise swap
     * unverified bytes between the digest check and WebView opening the path.
     */
    fun openVerifiedStream(siteId: Long, relativePath: String): InputStream? = lock.withLock {
        val artifact = database.getSiteArtifact(siteId, relativePath) ?: return@withLock null
        val file = verifiedFile(siteId, artifact) ?: return@withLock null
        val input = runCatching { FileInputStream(file) }.getOrNull() ?: return@withLock null
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(artifact.sha256, ignoreCase = true)) {
                input.close()
                return@withLock null
            }
            input.channel.position(0L)
            input
        } catch (failure: Throwable) {
            runCatching { input.close() }
            null
        }
    }

    fun deleteFile(siteId: Long, relativePath: String): Boolean = lock.withLock {
        database.getSiteArtifact(siteId, relativePath) ?: return false
        val file = resolveFile(siteId, relativePath)
        val backup = File(file.parentFile, file.name + ".delete-backup")
        backup.delete()
        if (file.exists() && !file.renameTo(backup)) {
            throw IllegalStateException("business_site_artifact_delete_stage_failed")
        }
        try {
            val removed = database.deleteSiteArtifact(siteId, relativePath)
            if (!removed) throw IllegalStateException("business_site_artifact_metadata_delete_failed")
            backup.delete()
            true
        } catch (failure: Throwable) {
            if (backup.exists()) backup.renameTo(file)
            throw failure
        }
    }

    fun exportZip(siteId: Long): BusinessSiteExport = lock.withLock {
        require(database.getSite(siteId) != null) { "business_site_not_found" }
        val quality = auditStaticSite(siteId)
        require(quality.optString("status") == "PASS") { "business_site_quality_gate_failed" }
        val artifacts = database.listSiteArtifacts(siteId)
        require(artifacts.any { it.relativePath == "index.html" }) {
            "business_site_index_html_missing"
        }
        require(artifacts.size <= BusinessSiteArtifactPathPolicy.MAX_FILES_PER_SITE) {
            "business_site_file_count_limit"
        }
        val totalBytes = artifacts.sumOf { it.bytes }
        require(totalBytes <= BusinessSiteArtifactPathPolicy.MAX_SITE_BYTES) {
            "business_site_total_size_limit"
        }
        exportRoot.mkdirs()
        val target = File(exportRoot, "site-$siteId.zip")
        val staging = File(exportRoot, "site-$siteId.zip.tmp")
        val backup = File(exportRoot, "site-$siteId.zip.backup")
        if (backup.exists() && !target.exists()) {
            if (!backup.renameTo(target)) {
                throw IllegalStateException("business_site_export_backup_recovery_failed")
            }
        } else {
            backup.delete()
        }
        staging.delete()
        FileOutputStream(staging).use { raw ->
            val zip = ZipOutputStream(BufferedOutputStream(raw))
            try {
                artifacts.forEach { artifact ->
                    val input = openVerifiedStream(siteId, artifact.relativePath)
                        ?: throw IllegalStateException("business_site_artifact_digest_mismatch:" + artifact.relativePath)
                    zip.putNextEntry(ZipEntry(artifact.relativePath))
                    input.use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                zip.finish()
                zip.flush()
                raw.fd.sync()
            } finally {
                zip.close()
            }
        }
        if (target.exists() && !target.renameTo(backup)) {
            staging.delete()
            throw IllegalStateException("business_site_export_replace_stage_failed")
        }
        if (!staging.renameTo(target)) {
            if (backup.exists()) backup.renameTo(target)
            staging.delete()
            throw IllegalStateException("business_site_export_promote_failed")
        }
        backup.delete()
        BusinessSiteExport(target, target.name, target.length(), sha256(target))
    }

    /**
     * Deterministic, local-only quality checks for a saved static website.
     * This is a source/package audit, not a browser automation or SEO ranking claim.
     */
    fun auditStaticSite(siteId: Long): JSONObject = lock.withLock {
        require(database.getSite(siteId) != null) { "business_site_not_found" }
        val artifacts = database.listSiteArtifacts(siteId)
        val byPath = artifacts.associateBy { it.relativePath }
        val issues = JSONArray()
        var errors = 0
        var warnings = 0
        var checkedFiles = 0

        fun addIssue(severity: String, code: String, message: String) {
            if (severity == "ERROR") errors++ else warnings++
            if (issues.length() < 50) {
                issues.put(JSONObject()
                    .put("severity", severity)
                    .put("code", code)
                    .put("message", message))
            }
        }

        if (byPath["index.html"] == null) {
            addIssue("ERROR", "index_html_missing", "The package needs an index.html homepage.")
            return@withLock qualityReport(siteId, artifacts.size, checkedFiles, errors, warnings, issues, false)
        }

        // Verify every packaged byte stream, not only the files referenced by the
        // homepage. A corrupt orphan asset must not be silently exported or called
        // a clean package.
        val unverifiedPaths = mutableSetOf<String>()
        artifacts.forEach { artifact ->
            val verified = runCatching {
                openVerifiedStream(siteId, artifact.relativePath)?.use { true } ?: false
            }.getOrDefault(false)
            if (!verified) {
                unverifiedPaths += artifact.relativePath
                val isIndex = artifact.relativePath == "index.html"
                addIssue(
                    "ERROR",
                    if (isIndex) "index_html_unverified" else "artifact_unverified",
                    if (isIndex) "The homepage is missing or failed its SHA-256 integrity check."
                    else "A packaged file failed its SHA-256 integrity check: ${artifact.relativePath}"
                )
            }
        }

        fun readVerifiedText(relativePath: String, errorCode: String): String? {
            if (relativePath in unverifiedPaths) return null
            return runCatching { readTextFile(siteId, relativePath) }.getOrElse {
                addIssue("ERROR", errorCode, "A text file is missing or failed its integrity check: $relativePath")
                null
            }
        }

        fun attribute(attributes: String, name: String): String? {
            val match = Regex("""(?is)\b${Regex.escape(name)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")
                .find(attributes) ?: return null
            return match.groups[1]?.value ?: match.groups[2]?.value ?: match.groups[3]?.value
        }

        fun checkLocalResource(fromPath: String, rawReference: String?) {
            val raw = rawReference?.trim()?.trim('"', '\'') ?: return
            if (raw.isEmpty() || raw.startsWith("#")) return
            if (raw.startsWith("/") || raw.startsWith("//") ||
                Regex("(?i)^[a-z][a-z0-9+.-]*:").containsMatchIn(raw)) {
                addIssue("ERROR", "resource_not_local", "Resource reference must be a local package path: $fromPath")
                return
            }
            val clean = raw.substringBefore('#').substringBefore('?')
            if (clean.isEmpty()) return
            val parts = mutableListOf<String>()
            fromPath.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }?.split('/')?.let(parts::addAll)
            for (segment in clean.split('/')) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> {
                        if (parts.isEmpty()) {
                            addIssue("ERROR", "resource_path_escape", "Resource path escapes the site package: $fromPath")
                            return
                        }
                        parts.removeAt(parts.lastIndex)
                    }
                    else -> parts.add(segment)
                }
            }
            val resolved = parts.joinToString("/")
            if (runCatching { BusinessSiteArtifactPathPolicy.validateRelativePath(resolved) }.isFailure) {
                addIssue("ERROR", "resource_path_invalid", "Resource path is not a supported local file: $fromPath")
            } else if (resolved !in byPath) {
                addIssue("ERROR", "resource_missing", "A referenced local file is missing: $resolved")
            } else if (resolved in unverifiedPaths) {
                addIssue("ERROR", "resource_unverified", "A referenced local file failed integrity verification: $resolved")
            }
        }

        fun checkLocalNavigation(fromPath: String, rawReference: String?) {
            val reference = rawReference?.trim() ?: return
            if (reference.isEmpty() || reference.startsWith("#") || reference.startsWith("?") ||
                reference.startsWith("//") ||
                Regex("(?i)^(https?://|mailto:|tel:)").containsMatchIn(reference)) return
            checkLocalResource(fromPath, reference)
        }

        fun checkSrcSet(fromPath: String, attributes: String) {
            val srcSet = attribute(attributes, "srcset") ?: return
            srcSet.split(',').forEach { candidate ->
                val reference = candidate.trim().split(Regex("\\s+"), limit = 2).firstOrNull()
                if (!reference.isNullOrBlank()) checkLocalResource(fromPath, reference)
            }
        }

        fun checkCssReferences(fromPath: String, css: String) {
            val urlPattern = Regex("""(?is)url\(\s*(?:"([^"]*)"|'([^']*)'|([^)]*?))\s*\)""")
            urlPattern.findAll(css).forEach { match ->
                val reference = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }?.trim()
                checkLocalResource(fromPath, reference)
            }
        }

        val htmlArtifacts = artifacts.filter { it.mimeType == "text/html" }
        htmlArtifacts.forEach { htmlArtifact ->
            val fromPath = htmlArtifact.relativePath
            val html = readVerifiedText(fromPath, "html_unverified") ?: return@forEach
            checkedFiles++

            val title = Regex("(?is)<title\\b[^>]*>(.*?)</title>")
                .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]*>"), "")?.trim()
            if (title.isNullOrBlank()) {
                addIssue("ERROR", "title_missing", "Add a non-empty page title: $fromPath")
            }
            val viewport = Regex("""(?is)<meta\b(?=[^>]*\bname\s*=\s*["']viewport["'])[^>]*>""")
            if (!viewport.containsMatchIn(html)) {
                addIssue("ERROR", "viewport_missing", "Add the mobile viewport meta tag: $fromPath")
            }
            val description = Regex("""(?is)<meta\b(?=[^>]*\bname\s*=\s*["']description["'])[^>]*>""")
            if (!description.containsMatchIn(html)) {
                addIssue("WARNING", "description_missing", "Add a concise search-result description: $fromPath")
            }

            val htmlAttributes = Regex("(?is)<html\\b([^>]*)>").find(html)?.groupValues?.get(1).orEmpty()
            if (attribute(htmlAttributes, "lang").isNullOrBlank()) {
                addIssue("WARNING", "html_lang_missing", "Declare the page language on the html element: $fromPath")
            }
            if (attribute(htmlAttributes, "dir").isNullOrBlank()) {
                addIssue("WARNING", "html_direction_missing", "Declare ltr or rtl direction: $fromPath")
            }

            val h1Count = Regex("(?is)<h1\\b[^>]*>.*?</h1>").findAll(html).count()
            if (h1Count == 0) addIssue("ERROR", "h1_missing", "Add one clear primary page heading: $fromPath")
            if (h1Count > 1) addIssue("WARNING", "multiple_h1", "Use one primary h1 heading where practical: $fromPath")

            Regex("(?is)<a\\b([^>]*)>").findAll(html).forEach { match ->
                checkLocalNavigation(fromPath, attribute(match.groupValues[1], "href"))
            }
            Regex("(?is)<img\\b([^>]*)>").findAll(html).forEach { match ->
                val attrs = match.groupValues[1]
                if (attribute(attrs, "alt") == null) {
                    addIssue("WARNING", "image_alt_missing", "An image is missing alternative text: $fromPath")
                }
                val src = attribute(attrs, "src")
                if (src.isNullOrBlank()) addIssue("ERROR", "image_src_missing", "An image has no local source: $fromPath")
                else checkLocalResource(fromPath, src)
                checkSrcSet(fromPath, attrs)
            }
            Regex("(?is)<source\\b([^>]*)>").findAll(html).forEach { match ->
                val attrs = match.groupValues[1]
                val src = attribute(attrs, "src")
                if (src.isNullOrBlank() && attribute(attrs, "srcset").isNullOrBlank()) {
                    addIssue("ERROR", "source_src_missing", "A source element has no local source: $fromPath")
                } else if (!src.isNullOrBlank()) {
                    checkLocalResource(fromPath, src)
                }
                checkSrcSet(fromPath, attrs)
            }
            Regex("(?is)<(audio|video|track)\\b([^>]*)>").findAll(html).forEach { match ->
                val attrs = match.groupValues[2]
                attribute(attrs, "src")?.let { checkLocalResource(fromPath, it) }
                if (match.groupValues[1].equals("video", true)) {
                    attribute(attrs, "poster")?.let { checkLocalResource(fromPath, it) }
                }
            }
            Regex("(?is)<link\\b([^>]*)>").findAll(html).forEach { match ->
                val attrs = match.groupValues[1]
                val rels = attribute(attrs, "rel").orEmpty().split(Regex("\\s+")).map { it.lowercase() }
                if (rels.any { it in setOf("stylesheet", "icon", "apple-touch-icon", "manifest", "preload") }) {
                    val href = attribute(attrs, "href")
                    if (href.isNullOrBlank()) {
                        addIssue("ERROR", "stylesheet_href_missing", "A local resource link has no href: $fromPath")
                    } else {
                        checkLocalResource(fromPath, href)
                    }
                }
            }

            // Inline style blocks/attributes are also subresource declarations;
            // auditing only standalone CSS files would miss remote URL fetches.
            Regex("(?is)<style\\b[^>]*>(.*?)</style>").findAll(html).forEach { match ->
                checkCssReferences(fromPath, match.groupValues[1])
            }
            Regex("(?is)<[a-z][^>]*>").findAll(html).forEach { match ->
                val attrs = match.value.substringAfter(' ', "").substringBeforeLast('>')
                attribute(attrs, "style")?.let { checkCssReferences(fromPath, it) }
            }
        }

        artifacts.filter { it.mimeType == "text/css" }.forEach { cssArtifact ->
            val css = readVerifiedText(cssArtifact.relativePath, "stylesheet_unverified") ?: return@forEach
            checkedFiles++
            checkCssReferences(cssArtifact.relativePath, css)
        }

        qualityReport(
            siteId, artifacts.size, checkedFiles, errors, warnings, issues,
            previewReady = errors == 0
        )
    }

    private fun qualityReport(
        siteId: Long,
        fileCount: Int,
        checkedFiles: Int,
        errors: Int,
        warnings: Int,
        issues: JSONArray,
        previewReady: Boolean
    ): JSONObject = JSONObject()
        .put("site_id", siteId)
        .put("status", if (errors == 0) "PASS" else "FAIL")
        .put("quality_passed", previewReady)
        .put("preview_ready", previewReady)
        .put("published", false)
        .put("file_count", fileCount)
        .put("checked_text_files", checkedFiles)
        .put("error_count", errors)
        .put("warning_count", warnings)
        .put("issues", issues)

    private fun writeBytes(
        siteId: Long,
        relativePath: String,
        mimeType: String,
        input: InputStream,
        expectedBytes: Long,
        expectedSha256: String? = null
    ): BusinessSiteArtifact = lock.withLock {
        require(database.getSite(siteId) != null) { "business_site_not_found" }
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        require(mimeType == BusinessSiteArtifactPathPolicy.mimeTypeFor(relativePath)) {
            "business_site_artifact_mime_invalid"
        }
        require(expectedBytes in 1..BusinessSiteArtifactPathPolicy.MAX_FILE_BYTES) {
            "business_site_artifact_size_invalid"
        }
        val existing = database.getSiteArtifact(siteId, relativePath)
        val siteArtifacts = database.listSiteArtifacts(siteId)
        require(existing != null || siteArtifacts.size < BusinessSiteArtifactPathPolicy.MAX_FILES_PER_SITE) {
            "business_site_file_count_limit"
        }
        val siteBytes = siteArtifacts.sumOf { it.bytes } - (existing?.bytes ?: 0L)
        require(siteBytes + expectedBytes <= BusinessSiteArtifactPathPolicy.MAX_SITE_BYTES) {
            "business_site_total_size_limit"
        }
        val globalBytes = database.listSites().sumOf { site ->
            database.listSiteArtifacts(site.id).sumOf { it.bytes }
        } - (existing?.bytes ?: 0L)
        require(globalBytes + expectedBytes <= BusinessSiteArtifactPathPolicy.MAX_TOTAL_BYTES) {
            "business_sites_storage_limit"
        }

        val target = resolveFile(siteId, relativePath)
        target.parentFile?.mkdirs()
        val staging = File(target.parentFile, target.name + ".tmp")
        val backup = File(target.parentFile, target.name + ".backup")
        if (backup.exists() && !target.exists()) {
            if (!backup.renameTo(target)) {
                throw IllegalStateException("business_site_artifact_backup_recovery_failed")
            }
        } else {
            backup.delete()
        }
        staging.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            FileOutputStream(staging).use { output ->
                input.use { source ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= BusinessSiteArtifactPathPolicy.MAX_FILE_BYTES) {
                            "business_site_artifact_size_invalid"
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
                output.fd.sync()
            }
            require(copied == expectedBytes) { "business_site_artifact_size_changed" }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            require(expectedSha256 == null || hash.equals(expectedSha256, ignoreCase = true)) {
                "business_inbox_media_digest_mismatch"
            }
            if (target.exists() && !target.renameTo(backup)) {
                throw IllegalStateException("business_site_artifact_replace_stage_failed")
            }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                throw IllegalStateException("business_site_artifact_promote_failed")
            }
            try {
                database.upsertSiteArtifact(siteId, relativePath, mimeType, hash, copied)
                val saved = database.getSiteArtifact(siteId, relativePath)
                    ?: throw IllegalStateException("business_site_artifact_metadata_missing")
                backup.delete()
                saved
            } catch (failure: Throwable) {
                target.delete()
                if (backup.exists()) backup.renameTo(target)
                throw failure
            }
        } catch (failure: Throwable) {
            staging.delete()
            if (backup.exists() && !target.exists()) backup.renameTo(target)
            throw failure
        }
    }

    private fun verifiedFile(siteId: Long, artifact: BusinessSiteArtifact): File? {
        val file = resolveFile(siteId, artifact.relativePath)
        return file.takeIf { it.isFile && it.length() == artifact.bytes }
    }

    private fun resolveFile(siteId: Long, relativePath: String): File {
        require(siteId > 0L) { "business_site_id_invalid" }
        BusinessSiteArtifactPathPolicy.validateRelativePath(relativePath)
        val siteRoot = File(root, siteId.toString()).canonicalFile
        val file = File(siteRoot, relativePath).canonicalFile
        require(file.path.startsWith(siteRoot.path + File.separator)) {
            "business_site_artifact_path_escape"
        }
        return file
    }

    private companion object {
        // Claude MCP, the UI and the preview Activity each own a store instance.
        // Share one lock so their atomic file/metadata transitions cannot race.
        val GLOBAL_LOCK = ReentrantLock()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

internal object BusinessSiteArtifactPathPolicy {
    const val MAX_FILE_BYTES = 10L * 1024 * 1024
    const val MAX_TEXT_FILE_BYTES = 256 * 1024
    const val MAX_SITE_BYTES = 25L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 100L * 1024 * 1024
    const val MAX_FILES_PER_SITE = 100

    val IMAGE_MIME_TYPES = setOf("image/png", "image/jpeg", "image/webp", "image/gif", "image/avif")
    private val MIME_BY_EXTENSION = mapOf(
        "html" to "text/html",
        "css" to "text/css",
        "json" to "application/json",
        "txt" to "text/plain",
        "svg" to "image/svg+xml",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "avif" to "image/avif"
    )
    private val EVENT_HANDLER = Regex("(?i)\\bon[a-z]{2,}\s*=")
    private val SCRIPT_OR_ACTIVE_CONTENT = Regex("(?is)<\s*(script|iframe|object|embed|form|base|applet|frame|frameset|foreignObject)\\b")
    private val DANGEROUS_SCHEME = Regex("(?i)(javascript|file|content|intent|data)\s*:")
    private val REMOTE_SUBRESOURCE = Regex("(?i)\\b(src|srcset)\s*=\s*(['\"]?)(https?:|//|data:)")
    private val REMOTE_SVG_REFERENCE = Regex("(?i)(href|xlink:href)\s*=\s*(['\"])(https?:|//|data:|file:)")
    private val UNSAFE_CSS = Regex("(?is)(@import|expression\s*\\(|behavior\s*:|-moz-binding|url\s*\\(\s*(['\"]?)(https?:|//|data:|file:|javascript:))")
    private val META_REFRESH = Regex("(?is)<\s*meta\\b[^>]*http-equiv\s*=\s*(['\"]?)refresh")

    fun validateRelativePath(path: String) {
        require(path.isNotBlank() && path.length <= 180) { "business_site_path_invalid" }
        require(!path.startsWith("/") && !path.contains('\\') && !path.contains(':') && !path.contains('%')) {
            "business_site_path_invalid"
        }
        val segments = path.split('/')
        require(segments.size in 1..6 && segments.all { segment ->
            segment.isNotBlank() && segment != "." && segment != ".." &&
                segment.matches(Regex("^[A-Za-z0-9][A-Za-z0-9._@-]{0,63}$"))
        }) { "business_site_path_invalid" }
        require(mimeTypeFor(path).isNotBlank()) { "business_site_extension_unsupported" }
    }

    fun mimeTypeFor(path: String): String {
        val extension = path.substringAfterLast('.', "").lowercase()
        return MIME_BY_EXTENSION[extension] ?: ""
    }

    fun isTextMimeType(mimeType: String): Boolean =
        mimeType in setOf("text/html", "text/css", "application/json", "text/plain", "image/svg+xml")

    fun validateTextContent(mimeType: String, content: String) {
        require(content.length <= MAX_TEXT_FILE_BYTES) { "business_site_text_file_size_invalid" }
        if (mimeType == "text/html" || mimeType == "image/svg+xml") {
            require(!SCRIPT_OR_ACTIVE_CONTENT.containsMatchIn(content)) { "business_site_active_html_blocked" }
            require(!EVENT_HANDLER.containsMatchIn(content)) { "business_site_event_handler_blocked" }
            require(!DANGEROUS_SCHEME.containsMatchIn(content)) { "business_site_dangerous_url_blocked" }
            require(!REMOTE_SUBRESOURCE.containsMatchIn(content)) { "business_site_remote_subresource_blocked" }
            if (mimeType == "image/svg+xml") {
                require(!REMOTE_SVG_REFERENCE.containsMatchIn(content)) { "business_site_remote_svg_reference_blocked" }
            }
            require(!META_REFRESH.containsMatchIn(content)) { "business_site_meta_refresh_blocked" }
        }
        if (mimeType == "text/css") {
            require(!UNSAFE_CSS.containsMatchIn(content)) { "business_site_unsafe_css_blocked" }
        }
    }
}
