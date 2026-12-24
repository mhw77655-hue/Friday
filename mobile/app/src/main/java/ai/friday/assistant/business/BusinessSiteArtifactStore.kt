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
    private val lock = ReentrantLock()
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
        val inboxRoot = File(app.filesDir, "business-inbox").canonicalFile
        val source = File(app.filesDir, mediaPath).canonicalFile
        require(source.path.startsWith(inboxRoot.path + File.separator)) {
            "business_inbox_media_path_invalid"
        }
        require(source.isFile && source.length() in 1..BusinessSiteArtifactPathPolicy.MAX_FILE_BYTES) {
            "business_inbox_media_file_invalid"
        }
        val expectedSha = item.sha256?.lowercase()
            ?: throw IllegalArgumentException("business_inbox_media_digest_missing")
        require(sha256(source).equals(expectedSha, ignoreCase = true)) {
            "business_inbox_media_digest_mismatch"
        }
        return writeBytes(siteId, relativePath, mimeType, FileInputStream(source), source.length())
    }

    fun readTextFile(siteId: Long, relativePath: String): String {
        val artifact = database.getSiteArtifact(siteId, relativePath)
            ?: throw IllegalArgumentException("business_site_artifact_not_found")
        require(BusinessSiteArtifactPathPolicy.isTextMimeType(artifact.mimeType)) {
            "business_site_artifact_not_text"
        }
        val file = verifiedFile(siteId, artifact)
            ?: throw IllegalStateException("business_site_artifact_file_missing")
        require(file.length() <= BusinessSiteArtifactPathPolicy.MAX_TEXT_FILE_BYTES) {
            "business_site_text_file_size_invalid"
        }
        require(sha256(file).equals(artifact.sha256, ignoreCase = true)) {
            "business_site_artifact_digest_mismatch"
        }
        return file.readText(Charsets.UTF_8)
    }

    /** Returns an app-private file only when its DB record and byte count agree. */
    fun openFile(siteId: Long, relativePath: String): File? {
        val artifact = database.getSiteArtifact(siteId, relativePath) ?: return null
        val file = verifiedFile(siteId, artifact) ?: return null
        val digest = runCatching { sha256(file) }.getOrNull() ?: return null
        return file.takeIf { digest.equals(artifact.sha256, ignoreCase = true) }
    }

    fun hasPreview(siteId: Long): Boolean = openFile(siteId, "index.html") != null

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
                    val file = verifiedFile(siteId, artifact)
                        ?: throw IllegalStateException("business_site_artifact_file_missing:" + artifact.relativePath)
                    require(sha256(file).equals(artifact.sha256, ignoreCase = true)) {
                        "business_site_artifact_digest_mismatch:" + artifact.relativePath
                    }
                    zip.putNextEntry(ZipEntry(artifact.relativePath))
                    FileInputStream(file).use { input -> input.copyTo(zip) }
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

    private fun writeBytes(
        siteId: Long,
        relativePath: String,
        mimeType: String,
        input: InputStream,
        expectedBytes: Long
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
    private val EVENT_HANDLER = Regex("(?i)\\bon[a-z]{2,}\\s*=")
    private val SCRIPT_OR_ACTIVE_CONTENT = Regex("(?is)<\\s*(script|iframe|object|embed|form|base|applet|frame|frameset|foreignObject)\\b")
    private val DANGEROUS_SCHEME = Regex("(?i)(javascript|file|content|intent|data)\\s*:")
    private val REMOTE_SUBRESOURCE = Regex("(?i)\\b(src|srcset)\\s*=\\s*(['\"]?)(https?:|//|data:)")
    private val REMOTE_SVG_REFERENCE = Regex("(?i)(href|xlink:href)\\s*=\\s*(['\"])(https?:|//|data:|file:)")
    private val UNSAFE_CSS = Regex("(?is)(@import|expression\\s*\\(|behavior\\s*:|-moz-binding|url\\s*\\(\\s*(['\"]?)(https?:|//|data:|file:|javascript:))")
    private val META_REFRESH = Regex("(?is)<\\s*meta\\b[^>]*http-equiv\\s*=\\s*(['\"]?)refresh")

    fun validateRelativePath(path: String) {
        require(path.isNotBlank() && path.length <= 180) { "business_site_path_invalid" }
        require(!path.startsWith("/") && !path.contains('\\') && !path.contains(':') && !path.contains('%')) {
            "business_site_path_invalid"
        }
        val segments = path.split('/')
        require(segments.size in 1..6 && segments.all { segment ->
            segment.isNotBlank() && segment != "." && segment != ".." &&
                segment.matches(Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$"))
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
