package ai.friday.assistant.livecontrol

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Base64
import ai.friday.assistant.ScreenBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Owner-authorized, Shizuku-backed second screen for Friday itself.
 *
 * The virtual display is created by the shell-UID UserService, with OWN_CONTENT_ONLY
 * (never mirror the phone's main display). Its ImageReader surface stays in this app
 * process and is drained continuously so frame production cannot stall.
 */
internal object FridayVirtualScreenRuntime {
    private const val WIDTH = 540
    private const val HEIGHT = 1200
    private const val DENSITY_DPI = 240
    private const val MAX_SCREENSHOT_BYTES = 40 * 1024

    private data class Session(
        val displayId: Int,
        val reader: ImageReader,
        val thread: HandlerThread,
        val latestFrame: AtomicReference<Bitmap?>,
        val lastConvertAt: AtomicLong,
        val acceptingFrames: AtomicBoolean
    )

    @Volatile private var session: Session? = null
    private val lifecycleMutex = Mutex()

    suspend fun start(): JSONObject = lifecycleMutex.withLock {
        session?.let { active ->
            return@withLock JSONObject()
                .put("status", "already_running")
                .put("display_id", active.displayId)
                .put("width", WIDTH)
                .put("height", HEIGHT)
                .put("main_display_untouched", true)
        }

        val reader = runCatching {
            ImageReader.newInstance(WIDTH, HEIGHT, PixelFormat.RGBA_8888, 2)
        }.getOrElse { throw IllegalStateException("virtual_screen_surface_unavailable") }
        val thread = HandlerThread("FridayVirtualScreenFrames").apply { start() }
        val frame = AtomicReference<Bitmap?>(null)
        val lastConvertAt = AtomicLong(0L)
        val acceptingFrames = AtomicBoolean(true)

        reader.setOnImageAvailableListener({ source ->
            val image = runCatching { source.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.elapsedRealtime()
                val previous = lastConvertAt.get()
                if (now - previous < 400L || !lastConvertAt.compareAndSet(previous, now)) return@setOnImageAvailableListener
                val converted = image.toBitmapOrNull() ?: return@setOnImageAvailableListener
                if (!converted.hasVisibleContent()) {
                    converted.recycle()
                    return@setOnImageAvailableListener
                }
                synchronized(frame) {
                    if (acceptingFrames.get()) frame.getAndSet(converted)?.recycle()
                    else converted.recycle()
                }
            } finally {
                image.close()
            }
        }, Handler(thread.looper))

        val created = ScreenBridge.createFridayVirtualDisplay(WIDTH, HEIGHT, DENSITY_DPI, reader.surface)
        val response = created ?: run {
            acceptingFrames.set(false)
            reader.setOnImageAvailableListener(null, null)
            reader.close()
            thread.quitSafely()
            synchronized(frame) { frame.getAndSet(null)?.recycle() }
            throw IllegalStateException("shizuku_service_unavailable")
        }
        val id = Regex("display_id=(\\d+)").find(response)?.groupValues?.get(1)?.toIntOrNull()
        if (!response.startsWith("status=verified") || id == null || id <= 0) {
            acceptingFrames.set(false)
            id?.takeIf { it > 0 }?.let { runCatching { ScreenBridge.releaseFridayVirtualDisplay(it) } }
            reader.setOnImageAvailableListener(null, null)
            reader.close()
            thread.quitSafely()
            synchronized(frame) { frame.getAndSet(null)?.recycle() }
            throw IllegalStateException(response.take(180))
        }

        val active = Session(id, reader, thread, frame, lastConvertAt, acceptingFrames)
        session = active
        val launch = ScreenBridge.launchFridayOnVirtualDisplay(id)
        if (launch == null || !launch.startsWith("status=requested")) {
            val release = runCatching { ScreenBridge.releaseFridayVirtualDisplay(id) }.getOrNull()
            if (release?.startsWith("status=verified") == true ||
                release?.contains("reason=unknown_display") == true) {
                session = null
                acceptingFrames.set(false)
                reader.setOnImageAvailableListener(null, null)
                reader.close()
                thread.quitSafely()
                synchronized(frame) { frame.getAndSet(null)?.recycle() }
            }
            throw IllegalStateException(
                "friday_virtual_display_launch_failed; display_id=" + id + "; release=" + (release ?: "unavailable")
            )
        }

        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (frame.get() == null && SystemClock.elapsedRealtime() < deadline) delay(100L)
        JSONObject()
            .put("status", if (frame.get() != null) "frame_ready" else "created_waiting_for_first_frame")
            .put("display_id", id)
            .put("width", WIDTH)
            .put("height", HEIGHT)
            .put("density_dpi", DENSITY_DPI)
            .put("launch", launch)
            .put("first_frame_ready", frame.get() != null)
            .put("main_display_untouched", true)
            .put("mirrors_main_display", false)
    }

    suspend fun screenshot(): JSONObject {
        val (displayId, copy) = lifecycleMutex.withLock {
            val active = session ?: throw IllegalStateException("virtual_screen_not_running")
            var bitmap = active.latestFrame.get()
            val deadline = SystemClock.elapsedRealtime() + 3_000L
            while (bitmap == null && SystemClock.elapsedRealtime() < deadline) {
                delay(100L)
                bitmap = active.latestFrame.get()
            }
            if (bitmap == null) throw IllegalStateException("virtual_screen_frame_not_ready")
            val stableCopy = synchronized(active.latestFrame) {
                (active.latestFrame.get() ?: throw IllegalStateException("virtual_screen_frame_not_ready"))
                    .copy(Bitmap.Config.ARGB_8888, false)
            } ?: throw IllegalStateException("virtual_screen_frame_copy_failed")
            active.displayId to stableCopy
        }
        val capturedWidth = copy.width
        val capturedHeight = copy.height
        val encoded = try { encodeBoundedJpeg(copy) } finally { copy.recycle() }
        return JSONObject()
            .put("status", "captured")
            .put("display_id", displayId)
            .put("mime_type", "image/jpeg")
            .put("display_width", capturedWidth)
            .put("display_height", capturedHeight)
            .put("image_width", encoded.width)
            .put("image_height", encoded.height)
            .put("coordinate_scale_x", capturedWidth.toDouble() / encoded.width)
            .put("coordinate_scale_y", capturedHeight.toDouble() / encoded.height)
            .put("image_base64", Base64.encodeToString(encoded.bytes, Base64.NO_WRAP))
            .put("main_display_untouched", true)
    }

    suspend fun tap(displayId: Int, x: Int, y: Int): JSONObject = lifecycleMutex.withLock {
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(x in 0 until WIDTH && y in 0 until HEIGHT) { "virtual_screen_coordinates_out_of_range" }
        val result = ScreenBridge.tapFridayVirtualDisplay(displayId, x, y)
            ?: throw IllegalStateException("shizuku_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("x", x).put("y", y)
    }

    suspend fun swipe(
        displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
    ): JSONObject = lifecycleMutex.withLock {
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(x1 in 0 until WIDTH && x2 in 0 until WIDTH &&
            y1 in 0 until HEIGHT && y2 in 0 until HEIGHT && durationMs in 100..2_000) {
            "virtual_screen_swipe_out_of_range"
        }
        val result = ScreenBridge.swipeFridayVirtualDisplay(displayId, x1, y1, x2, y2, durationMs)
            ?: throw IllegalStateException("shizuku_swipe_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("duration_ms", durationMs)
    }

    suspend fun key(displayId: Int, keyCode: Int): JSONObject = lifecycleMutex.withLock {
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(keyCode in setOf(4, 19, 20, 21, 22, 61, 62, 66, 67, 82)) {
            "virtual_screen_key_not_allowlisted"
        }
        val result = ScreenBridge.keyFridayVirtualDisplay(displayId, keyCode)
            ?: throw IllegalStateException("shizuku_key_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("key_code", keyCode)
    }

    suspend fun type(displayId: Int, text: String): JSONObject = lifecycleMutex.withLock {
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(text.length in 1..200 && text.all { it.code in 0x20..0x7e }) {
            "virtual_screen_text_out_of_range_or_unsupported"
        }
        val result = ScreenBridge.typeFridayVirtualDisplay(displayId, text)
            ?: throw IllegalStateException("shizuku_text_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("character_count", text.length)
    }

    suspend fun stop(): JSONObject = lifecycleMutex.withLock {
        val active = session ?: return@withLock JSONObject().put("status", "already_stopped")
        val release = ScreenBridge.releaseFridayVirtualDisplay(active.displayId)
        val released = release?.startsWith("status=verified") == true
        val alreadyGone = release?.contains("reason=unknown_display") == true
        if (!released && !alreadyGone) {
            return@withLock JSONObject()
                .put("status", "release_failed")
                .put("display_id", active.displayId)
                .put("release", release ?: "shizuku_service_unavailable")
                .put("retryable", true)
        }
        session = null
        active.acceptingFrames.set(false)
        active.reader.setOnImageAvailableListener(null, null)
        active.reader.close()
        active.thread.quitSafely()
        synchronized(active.latestFrame) { active.latestFrame.getAndSet(null)?.recycle() }
        JSONObject()
            .put("status", if (released) "stopped" else "already_released")
            .put("display_id", active.displayId)
            .put("release", release)
    }

    fun status(): JSONObject {
        val active = session
        return JSONObject()
            .put("running", active != null)
            .put("display_id", active?.displayId ?: JSONObject.NULL)
            .put("frame_ready", active?.latestFrame?.get() != null)
    }

    private fun Image.toBitmapOrNull(): Bitmap? = runCatching {
        val plane = planes.firstOrNull() ?: return null
        val pixelStride = plane.pixelStride
        val rowPadding = plane.rowStride - pixelStride * width
        val paddedWidth = width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        val result = if (paddedWidth == width) padded else Bitmap.createBitmap(padded, 0, 0, width, height)
        if (result !== padded) padded.recycle()
        result
    }.getOrNull()

    /**
     * Ignore the blank initial frames a newly-created VirtualDisplay emits before
     * Android has placed Friday's activity on it. A ready frame must contain
     * multiple distinct visible pixels, not just a non-null ImageReader buffer.
     */
    private fun Bitmap.hasVisibleContent(): Boolean {
        val colors = HashSet<Int>()
        var visibleSamples = 0
        for (row in 0..6) {
            val y = (height - 1) * row / 6
            for (column in 0..6) {
                val x = (width - 1) * column / 6
                val pixel = getPixel(x, y)
                val rgb = pixel and 0x00ffffff
                colors.add(rgb)
                val red = (rgb shr 16) and 0xff
                val green = (rgb shr 8) and 0xff
                val blue = rgb and 0xff
                val luminance = (red * 299 + green * 587 + blue * 114) / 1000
                if ((pixel ushr 24) > 0 && luminance > 8) visibleSamples++
            }
        }
        return visibleSamples >= 3 && colors.size >= 3
    }

    private data class EncodedScreenshot(val bytes: ByteArray, val width: Int, val height: Int)

    private fun encodeBoundedJpeg(source: Bitmap): EncodedScreenshot {
        for (quality in intArrayOf(55, 45, 35, 25)) {
            val output = ByteArrayOutputStream()
            source.compress(Bitmap.CompressFormat.JPEG, quality, output)
            val bytes = output.toByteArray()
            if (bytes.size <= MAX_SCREENSHOT_BYTES) {
                return EncodedScreenshot(bytes, source.width, source.height)
            }
        }
        for (targetWidth in intArrayOf(360, 270, 180)) {
            val targetHeight = (source.height.toDouble() * targetWidth / source.width).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
            try {
                for (quality in intArrayOf(45, 35, 25)) {
                    val output = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
                    val bytes = output.toByteArray()
                    if (bytes.size <= MAX_SCREENSHOT_BYTES) {
                        return EncodedScreenshot(bytes, scaled.width, scaled.height)
                    }
                }
            } finally {
                if (scaled !== source) scaled.recycle()
            }
        }
        throw IllegalStateException("virtual_screen_screenshot_too_large")
    }
}
