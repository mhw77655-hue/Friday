package ai.friday.assistant.business

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class BusinessShareImportResult(
    val inboxIds: List<Long>,
    val imageCount: Int,
    val textCount: Int
)

/**
 * Receives only content the owner explicitly shares to the dedicated
 * "Friday Business Inbox" share target. Images are copied into app-private
 * storage with size/free-space limits and SHA-256 deduplication. It never
 * reads another app's private storage or silently watches conversations.
 */
class BusinessShareIntakeRepository(context: Context) {
    private val app = context.applicationContext
    private val db = BusinessLedgerDatabase(app)
    private val mediaRoot = File(app.filesDir, MEDIA_DIRECTORY)

    suspend fun importSharedIntent(intent: Intent): BusinessShareImportResult = withContext(Dispatchers.IO) {
        try {
            require(intent.action in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) {
                "business_share_action_unsupported"
            }
            ensureMediaRoot()
            val uris = collectUris(intent)
            require(uris.size <= MAX_IMAGES_PER_SHARE) { "business_share_image_count_exceeded" }
            val caption = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty().trim()
            require(caption.toByteArray(Charsets.UTF_8).size <= BusinessLedgerDatabase.MAX_INBOX_TEXT_BYTES) {
                "business_share_text_too_large"
            }
            val inboxIds = mutableListOf<Long>()
            var imageCount = 0
            for (uri in uris) {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                require(mime in ALLOWED_SHARE_MIME_TYPES) { "business_share_file_type_unsupported" }
                inboxIds += importFile(uri, mime, caption)
                imageCount++
            }
            var textCount = 0
            if (caption.isNotBlank()) {
                inboxIds += db.addInboxText(caption)
                textCount = 1
            }
            require(inboxIds.isNotEmpty()) { "business_share_contains_no_supported_content" }
            BusinessShareImportResult(inboxIds.distinct(), imageCount, textCount)
        } finally {
            db.close()
        }
    }

    private fun collectUris(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_SEND -> buildList {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let(::add)
            intent.clipData?.let { clip ->
                for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let(::add)
            }
            intent.data?.let(::add)
        }.distinct()
        Intent.ACTION_SEND_MULTIPLE -> buildList {
            @Suppress("DEPRECATION")
            (intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: arrayListOf()).forEach(::add)
            intent.clipData?.let { clip ->
                for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let(::add)
            }
            intent.data?.let(::add)
        }.distinct()
        else -> emptyList()
    }

    @Synchronized
    private fun importFile(uri: Uri, mimeType: String, caption: String): Long {
        val declaredSize = querySize(uri)
        val currentBytes = mediaRoot.listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(".part") }
            .sumOf { it.length() }
        require(declaredSize < 0 || declaredSize <= MAX_IMAGE_BYTES) { "business_share_image_too_large" }
        require(declaredSize < 0 || currentBytes + declaredSize <= MAX_LIBRARY_BYTES) {
            "business_share_media_budget_exceeded"
        }
        require(mediaRoot.usableSpace >= (if (declaredSize > 0) declaredSize else 0L) + MIN_FREE_BYTES) {
            "business_share_free_space_reserve"
        }

        val temporary = File(mediaRoot, UUID.randomUUID().toString() + ".part")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            val input = app.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("business_share_uri_unreadable")
            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_IMAGE_BYTES) { "business_share_image_too_large" }
                        require(currentBytes + copied <= MAX_LIBRARY_BYTES) {
                            "business_share_media_budget_exceeded"
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(copied > 0L) { "business_share_image_empty" }
            require(mediaRoot.usableSpace >= MIN_FREE_BYTES) { "business_share_free_space_reserve" }
        } catch (failure: Throwable) {
            temporary.delete()
            throw failure
        }

        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        db.findInboxBySha(sha)?.let { existing ->
            temporary.delete()
            return existing.id
        }
        val target = File(mediaRoot, "$sha.${extensionFor(mimeType)}")
        if (target.exists()) {
            val existingHash = sha256(target)
            require(existingHash == sha) { "business_share_existing_file_digest_mismatch" }
            temporary.delete()
        } else if (!temporary.renameTo(target)) {
            temporary.delete()
            throw IllegalStateException("business_share_media_commit_failed")
        }
        return try {
            db.addInboxMedia(
                mediaPath = target.absolutePath,
                mimeType = mimeType,
                digest = sha,
                caption = caption
            )
        } catch (failure: Throwable) {
            if (target.exists() && db.findInboxBySha(sha) == null) target.delete()
            throw failure
        }
    }

    private fun ensureMediaRoot() {
        require(mediaRoot.mkdirs() || mediaRoot.isDirectory) { "business_share_storage_unavailable" }
        require(mediaRoot.canonicalFile.parentFile == app.filesDir.canonicalFile) {
            "business_share_storage_path_invalid"
        }
    }

    private fun querySize(uri: Uri): Long {
        val cursor = app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?: return -1L
        return try {
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } finally {
            cursor.close()
        }
    }

    private fun extensionFor(mime: String): String = when (mime.lowercase()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        "image/avif" -> "avif"
        else -> "img"
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MEDIA_DIRECTORY = "business-media"
        private const val MAX_IMAGE_BYTES = 25L * 1024 * 1024
        private const val MAX_LIBRARY_BYTES = 200L * 1024 * 1024
        private const val MIN_FREE_BYTES = 64L * 1024 * 1024
        private const val MAX_IMAGES_PER_SHARE = 10
        private val ALLOWED_SHARE_MIME_TYPES = setOf(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif",
            "image/heic", "image/heif", "image/avif",
            "text/plain", "text/markdown", "text/css", "text/html", "application/json",
            "application/pdf", "application/zip", "application/octet-stream"
        )
    }
}
