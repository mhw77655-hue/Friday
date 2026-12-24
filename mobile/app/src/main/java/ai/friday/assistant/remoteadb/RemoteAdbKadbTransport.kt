package ai.friday.assistant.remoteadb

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Xml
import com.flyfishxu.kadb.Kadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest

/** ADB-backed, typed UI transport. Claude never receives a shell-command field. */
internal class RemoteAdbKadbTransport(
    private val adb: Kadb,
    override val screenWidth: Int,
    override val screenHeight: Int
) : RemoteAdbTransport, AutoCloseable {
    override suspend fun snapshot(): RemoteAdbUiSnapshot = withContext(Dispatchers.IO) {
        val xml = runShell(UI_DUMP_COMMAND)
        require(xml.isNotBlank() && xml.length <= MAX_UI_XML_CHARS) { "remote_adb_ui_dump_invalid" }
        parseUiTree(xml, screenWidth, screenHeight)
    }

    override suspend fun screenshot(): ByteArray = withContext(Dispatchers.IO) {
        val raw = adb.open("exec-out:screencap -p").use { stream ->
            stream.source.readByteArray()
        }
        require(raw.isNotEmpty() && raw.size <= MAX_RAW_SCREENSHOT_BYTES) {
            "remote_adb_screenshot_capture_invalid"
        }
        val original = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            ?: throw IllegalStateException("remote_adb_screenshot_decode_failed")
        try {
            compressScreenshot(original)
        } finally {
            original.recycle()
        }
    }

    override suspend fun openUrl(url: String) = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(url) }.getOrNull()
            ?: throw IllegalArgumentException("remote_adb_url_invalid")
        require(uri.scheme.equals("https", true) && uri.host.equals(APPROVED_HOST, true) &&
            uri.userInfo == null && (uri.port == -1 || uri.port == 443)) {
            "remote_adb_url_not_approved"
        }
        runShell("am start -a android.intent.action.VIEW -d ${shellQuote(url)} -p com.android.chrome")
        Unit
    }

    override suspend fun tap(x: Int, y: Int) = withContext(Dispatchers.IO) {
        require(x in 0 until screenWidth && y in 0 until screenHeight) {
            "remote_adb_tap_out_of_bounds"
        }
        runShell("input tap $x $y")
        Unit
    }

    override suspend fun type(text: String) = withContext(Dispatchers.IO) {
        require(text.isNotEmpty() && text.length <= MAX_TYPE_CHARS) { "remote_adb_type_text_invalid" }
        // Android's input command maps %s to spaces. Split literal "%s" so it is typed literally.
        val flattened = text.replace("\r\n", "\n").replace('\r', '\n').replace('\n', ' ').replace('\t', ' ')
        var cursor = 0
        while (cursor < flattened.length) {
            val marker = flattened.indexOf("%s", cursor)
            val end = if (marker < 0) flattened.length else marker
            if (end > cursor) sendInputTextSegment(flattened.substring(cursor, end))
            if (marker < 0) break
            runShell("input text '%'")
            runShell("input text 's'")
            cursor = marker + 2
        }
        Unit
    }

    override suspend fun swipe(
        startX: Int,
        startY: Int,
        endX: Int,
        endY: Int,
        durationMs: Int
    ) = withContext(Dispatchers.IO) {
        require(startX in 0 until screenWidth && endX in 0 until screenWidth &&
            startY in 0 until screenHeight && endY in 0 until screenHeight &&
            durationMs in 80..5_000) { "remote_adb_swipe_out_of_bounds" }
        runShell("input swipe $startX $startY $endX $endY $durationMs")
        Unit
    }

    override suspend fun back() = withContext(Dispatchers.IO) {
        runShell("input keyevent 4")
        Unit
    }

    override fun close() {
        adb.close()
    }

    private fun sendInputTextSegment(segment: String) {
        val encoded = segment.replace(" ", "%s")
        var start = 0
        while (start < encoded.length) {
            var end = minOf(start + MAX_INPUT_TEXT_CHUNK, encoded.length)
            if (end < encoded.length && encoded[end - 1] == '%') end--
            if (end == start) end = minOf(start + MAX_INPUT_TEXT_CHUNK + 1, encoded.length)
            val chunk = encoded.substring(start, end)
            runShell("input text ${shellQuote(chunk)}")
            start = end
        }
    }

    private fun runShell(command: String): String {
        val response = adb.shell(command)
        check(response.exitCode == 0) { "remote_adb_shell_step_failed" }
        return response.allOutput
    }

    private fun compressScreenshot(original: Bitmap): ByteArray {
        for (maxWidth in SCREENSHOT_WIDTH_LIMITS) {
            val scale = minOf(1f, maxWidth.toFloat() / original.width.toFloat())
            val width = (original.width * scale).toInt().coerceAtLeast(1)
            val height = (original.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (width == original.width && height == original.height) {
                original
            } else {
                Bitmap.createScaledBitmap(original, width, height, true)
            }
            try {
                for (quality in JPEG_QUALITIES) {
                    val output = ByteArrayOutputStream()
                    if (scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        val bytes = output.toByteArray()
                        if (bytes.size <= MAX_COMPRESSED_SCREENSHOT_BYTES) return bytes
                    }
                }
            } finally {
                if (scaled !== original) scaled.recycle()
            }
        }
        throw IllegalStateException("remote_adb_screenshot_payload_too_large")
    }

    internal fun parseUiTree(
        xml: String,
        width: Int,
        height: Int
    ): RemoteAdbUiSnapshot {
        val parser = Xml.newPullParser()
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            parser.setInput(StringReader(xml))
        } catch (failure: Exception) {
            throw SecurityException("remote_adb_ui_xml_doctype_or_parser_rejected", failure)
        }
        val nodes = mutableListOf<RemoteAdbUiNode>()
        val visibleText = linkedSetOf<String>()
        var packageName = "unknown"
        var browserHost: String? = null
        var focusedEditableTextLength: Int? = null
        var passwordFieldPresent = false
        var index = 0

        while (true) {
            val event = try {
                parser.next()
            } catch (failure: Exception) {
                throw SecurityException("remote_adb_ui_xml_parse_rejected", failure)
            }
            if (event == XmlPullParser.END_DOCUMENT) break
            if (event == XmlPullParser.DOCDECL) {
                throw SecurityException("remote_adb_ui_doctype_rejected")
            }
            if (event != XmlPullParser.START_TAG || parser.name != "node") continue
            val password = parser.getAttributeValue(null, "password") == "true"
            if (password) passwordFieldPresent = true
            if (nodes.size >= MAX_UI_NODES) continue

            val className = parser.getAttributeValue(null, "class").orEmpty().take(MAX_NODE_FIELD_CHARS)
            val resourceId = parser.getAttributeValue(null, "resource-id")
                ?.take(MAX_RESOURCE_ID_CHARS)
            val rawText = parser.getAttributeValue(null, "text").orEmpty()
            val rawDescription = parser.getAttributeValue(null, "content-desc").orEmpty()
            if (browserHost == null && resourceId?.let(ADDRESS_BAR_PATTERN::containsMatchIn) == true) {
                browserHost = parseBrowserHost(rawText)
            }
            val editable = className.contains("EditText", ignoreCase = true) || password
            val focused = parser.getAttributeValue(null, "focused") == "true"
            val bounds = parseBounds(parser.getAttributeValue(null, "bounds")) ?: continue
            if (packageName == "unknown") {
                packageName = parser.getAttributeValue(null, "package")
                    ?.takeIf { it.isNotBlank() }
                    ?.take(MAX_PACKAGE_CHARS) ?: packageName
            }
            if (editable && focused) focusedEditableTextLength = rawText.length

            val safeText = if (editable) null else redactSensitive(rawText)
            val safeDescription = if (password) null else redactSensitive(rawDescription)
            safeText?.takeIf { it.isNotBlank() }?.let(visibleText::add)
            safeDescription?.takeIf { it.isNotBlank() }?.let(visibleText::add)

            nodes += RemoteAdbUiNode(
                index = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: index,
                className = className,
                resourceId = resourceId,
                text = safeText,
                contentDescription = safeDescription,
                left = bounds[0],
                top = bounds[1],
                right = bounds[2],
                bottom = bounds[3],
                clickable = parser.getAttributeValue(null, "clickable") == "true",
                editable = editable,
                enabled = parser.getAttributeValue(null, "enabled") != "false",
                scrollable = parser.getAttributeValue(null, "scrollable") == "true",
                focused = focused,
                password = password
            )
            index++
        }

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(xml.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return RemoteAdbUiSnapshot(
            packageName = packageName,
            treeSha256 = digest,
            visibleText = visibleText.take(MAX_UI_NODES).toSet(),
            focusedEditableTextLength = focusedEditableTextLength,
            nodes = nodes,
            screenWidth = width,
            screenHeight = height,
            browserHost = browserHost,
            passwordFieldPresent = passwordFieldPresent
        )
    }

    private fun parseBounds(value: String?): IntArray? {
        val match = BOUNDS_PATTERN.matchEntire(value.orEmpty()) ?: return null
        val values = (1..4).map { match.groupValues[it].toIntOrNull() ?: return null }
        if (values[0] < 0 || values[1] < 0 || values[2] < values[0] || values[3] < values[1]) return null
        return values.toIntArray()
    }

    private fun parseBrowserHost(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching {
            URI(if (trimmed.contains("://")) trimmed else "https://$trimmed")
        }.getOrNull() ?: return null
        return uri.host?.lowercase()?.takeIf { it.matches(HOST_PATTERN) }
    }

    private fun redactSensitive(value: String): String? {
        val text = value.trim()
        if (text.isEmpty() || text.length > MAX_NODE_FIELD_CHARS ||
            EMAIL_PATTERN.containsMatchIn(text) || PHONE_PATTERN.containsMatchIn(text)) return null
        return text
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    private companion object {
        const val UI_DUMP_COMMAND =
            "uiautomator dump /sdcard/friday-remote-window.xml >/dev/null 2>&1 && " +
                "cat /sdcard/friday-remote-window.xml && rm /sdcard/friday-remote-window.xml"
        const val MAX_UI_XML_CHARS = 512 * 1024
        const val MAX_RAW_SCREENSHOT_BYTES = 8 * 1024 * 1024
        const val MAX_COMPRESSED_SCREENSHOT_BYTES = 20 * 1024
        const val MAX_TYPE_CHARS = 20_000
        const val MAX_INPUT_TEXT_CHUNK = 120
        const val MAX_UI_NODES = 80
        const val MAX_NODE_FIELD_CHARS = 96
        const val MAX_RESOURCE_ID_CHARS = 128
        const val MAX_PACKAGE_CHARS = 255
        const val APPROVED_HOST = "aistudio.google.com"
        val HOST_PATTERN = Regex("^[A-Za-z0-9.-]{1,253}$")
        val ADDRESS_BAR_PATTERN = Regex("(url_bar|location_bar|omnibox)", RegexOption.IGNORE_CASE)
        val SCREENSHOT_WIDTH_LIMITS = listOf(480, 400, 320, 240, 180)
        val JPEG_QUALITIES = listOf(60, 50, 40, 30)
        val BOUNDS_PATTERN = Regex("^\\[(\\d+),(\\d+)]\\[(\\d+),(\\d+)]$")
        val EMAIL_PATTERN = Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE)
        val PHONE_PATTERN = Regex("(?:\\+?\\d[\\d ()-]{7,}\\d)")
    }
}
