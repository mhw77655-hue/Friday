package ai.friday.assistant.livecontrol

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Base64
import ai.friday.assistant.ScreenBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal fun hasVirtualScreenIdleExpired(
    lastUsedAtElapsedMs: Long,
    nowElapsedMs: Long,
    timeoutMs: Long
): Boolean {
    require(timeoutMs > 0L)
    return nowElapsedMs >= lastUsedAtElapsedMs &&
        nowElapsedMs - lastUsedAtElapsedMs >= timeoutMs
}

/**
 * Owner-authorized, Shizuku-backed second screen for Friday itself.
 *
 * The shell helper owns the VirtualDisplay. Frames stay as ImageReader Images
 * between screenshots; full-size Bitmaps are allocated only for a requested
 * screenshot, keeping steady-state CPU and heap use low.
 */
internal object FridayVirtualScreenRuntime {
    private const val WIDTH = 540
    private const val HEIGHT = 1200
    private const val DENSITY_DPI = 240
    private const val MAX_SCREENSHOT_BYTES = 40 * 1024
    private const val IDLE_STOP_TIMEOUT_MS = 10 * 60 * 1_000L
    private const val IDLE_STOP_RETRY_MS = 30 * 1_000L

    private data class Session(
        var displayId: Int,
        val reader: ImageReader,
        val thread: HandlerThread,
        val latestFrame: AtomicReference<Image?>,
        val frameCount: AtomicLong,
        val acceptingFrames: AtomicBoolean,
        var displayAwake: Boolean
    )

    @Volatile private var session: Session? = null
    private val lifecycleMutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var lastFailure: String? = null
    @Volatile private var lastStopReason: String? = null
    @Volatile private var idleStopJob: Job? = null
    @Volatile private var lastUsedAtElapsedMs: Long = 0L

    private fun markUsed() {
        lastUsedAtElapsedMs = SystemClock.elapsedRealtime()
        scheduleIdleStop()
    }

    /** Refreshes the bounded lifetime for accessibility-node actions on the virtual display. */
    suspend fun noteActivity() = lifecycleMutex.withLock {
        if (session != null) markUsed()
    }

    private fun scheduleIdleStop(delayMs: Long = IDLE_STOP_TIMEOUT_MS) {
        idleStopJob?.cancel()
        idleStopJob = cleanupScope.launch {
            delay(delayMs.coerceAtLeast(1_000L))
            // Run cleanup in a separate coroutine so a successful stop can cancel
            // this timer without cancelling its own release operation.
            cleanupScope.launch { stopIfIdle() }
        }
    }

    private suspend fun stopIfIdle() = lifecycleMutex.withLock {
        val active = session ?: return@withLock
        val now = SystemClock.elapsedRealtime()
        if (!hasVirtualScreenIdleExpired(lastUsedAtElapsedMs, now, IDLE_STOP_TIMEOUT_MS)) {
            val idleFor = (now - lastUsedAtElapsedMs).coerceAtLeast(0L)
            scheduleIdleStop(IDLE_STOP_TIMEOUT_MS - idleFor)
            return@withLock
        }
        val release = runCatching {
            ensureHelperOwner()
            ScreenBridge.releaseFridayVirtualDisplay(active.displayId)
        }.getOrNull()
        val released = release?.startsWith("status=verified") == true
        val alreadyGone = release?.contains("reason=unknown_display") == true
        if (released || alreadyGone) {
            session = null
            closeReader(active.reader, active.thread, active.latestFrame, active.acceptingFrames)
            idleStopJob = null
            lastFailure = null
            lastStopReason = "idle_timeout"
        } else {
            lastFailure = "virtual_screen_idle_release_failed"
            scheduleIdleStop(IDLE_STOP_RETRY_MS)
        }
    }

    private suspend fun ensureHelperOwner() {
        val result = ScreenBridge.ensureFridayHelperLifetime()
            ?: throw IllegalStateException("shizuku_service_unavailable")
        require(result.startsWith("status=verified")) { result }
    }

    suspend fun start(): JSONObject = lifecycleMutex.withLock {
        lastFailure = null
        ensureHelperOwner()
        session?.let { active ->
            val previousId = active.displayId
            val createResult = ScreenBridge.createFridayVirtualDisplay(
                WIDTH, HEIGHT, DENSITY_DPI, active.reader.surface
            ) ?: throw IllegalStateException("shizuku_service_unavailable")
            val id = Regex("display_id=(\\d+)").find(createResult)?.groupValues?.get(1)?.toIntOrNull()
            require(
                (createResult.startsWith("status=verified") ||
                    createResult.startsWith("status=already_running")) &&
                    id != null && id > 0
            ) { createResult.take(180) }

            if (id != previousId || createResult.startsWith("status=verified")) {
                synchronized(active.latestFrame) { active.latestFrame.getAndSet(null)?.close() }
                active.frameCount.set(0L)
            }
            active.displayId = id
            active.displayAwake = Regex("display_awake=(true|false)")
                .find(createResult)?.groupValues?.get(1) == "true"
            val baseline = active.frameCount.get()
            val launch = ScreenBridge.launchFridayOnVirtualDisplay(id)
                ?: throw IllegalStateException("friday_virtual_display_launch_unavailable")
            require(launch.startsWith("status=verified")) { launch }
            val ready = awaitFrameAfter(active, baseline)
            markUsed()
            return@withLock JSONObject()
                .put("status", if (ready) "already_running" else "running_waiting_for_frame")
                .put("display_id", id)
                .put("width", WIDTH)
                .put("height", HEIGHT)
                .put("launch", launch)
                .put("new_frame_after_launch", ready)
                .put("display_awake", active.displayAwake)
                .put("idle_timeout_ms", IDLE_STOP_TIMEOUT_MS)
                .put("mirrors_main_display", false)
                .put("other_app_tasks_untouched", true)
                .put("friday_task_isolated", true)
        }

        val reader = runCatching {
            ImageReader.newInstance(WIDTH, HEIGHT, PixelFormat.RGBA_8888, 2)
        }.getOrElse { throw IllegalStateException("virtual_screen_surface_unavailable") }
        val thread = HandlerThread("FridayVirtualScreenFrames").apply { start() }
        val frame = AtomicReference<Image?>(null)
        val frameCount = AtomicLong(0L)
        val acceptingFrames = AtomicBoolean(true)

        reader.setOnImageAvailableListener({ source ->
            val image = runCatching { source.acquireLatestImage() }.getOrNull()
                ?: return@setOnImageAvailableListener
            synchronized(frame) {
                if (acceptingFrames.get()) {
                    frame.getAndSet(image)?.close()
                    frameCount.incrementAndGet()
                } else {
                    image.close()
                }
            }
        }, Handler(thread.looper))

        val created = ScreenBridge.createFridayVirtualDisplay(WIDTH, HEIGHT, DENSITY_DPI, reader.surface)
        val response = created ?: run {
            closeReader(reader, thread, frame, acceptingFrames)
            throw IllegalStateException("shizuku_service_unavailable")
        }
        val id = Regex("display_id=(\\d+)").find(response)?.groupValues?.get(1)?.toIntOrNull()
        if (!response.startsWith("status=verified") || id == null || id <= 0) {
            id?.takeIf { it > 0 }?.let { runCatching { ScreenBridge.releaseFridayVirtualDisplay(it) } }
            closeReader(reader, thread, frame, acceptingFrames)
            throw IllegalStateException(response.take(180))
        }

        val displayAwake = Regex("display_awake=(true|false)")
            .find(response)?.groupValues?.get(1) == "true"
        val active = Session(id, reader, thread, frame, frameCount, acceptingFrames, displayAwake)
        session = active
        lastFailure = null
        lastStopReason = null
        markUsed()
        val baseline = active.frameCount.get()
        val launch = ScreenBridge.launchFridayOnVirtualDisplay(id)
        if (launch == null || !launch.startsWith("status=verified")) {
            val release = runCatching { ScreenBridge.releaseFridayVirtualDisplay(id) }.getOrNull()
            if (release?.startsWith("status=verified") == true ||
                release?.contains("reason=unknown_display") == true) {
                session = null
                closeReader(reader, thread, frame, acceptingFrames)
            }
            throw IllegalStateException(
                "friday_virtual_display_launch_failed; display_id=" + id +
                    "; launch=" + (launch ?: "unavailable") +
                    "; release=" + (release ?: "unavailable")
            )
        }

        val ready = awaitFrameAfter(active, baseline)
        JSONObject()
            .put("status", if (ready) "frame_ready" else "created_waiting_for_first_frame")
            .put("display_id", id)
            .put("width", WIDTH)
            .put("height", HEIGHT)
            .put("density_dpi", DENSITY_DPI)
            .put("launch", launch)
            .put("first_frame_ready", ready)
            .put("display_awake", displayAwake)
            .put("idle_timeout_ms", IDLE_STOP_TIMEOUT_MS)
            .put("mirrors_main_display", false)
            .put("other_app_tasks_untouched", true)
            .put("friday_task_isolated", true)
    }

    private suspend fun awaitFrameAfter(active: Session, baseline: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (active.frameCount.get() <= baseline && SystemClock.elapsedRealtime() < deadline) {
            delay(100L)
        }
        return active.frameCount.get() > baseline
    }

    private fun closeReader(
        reader: ImageReader,
        thread: HandlerThread,
        frame: AtomicReference<Image?>,
        acceptingFrames: AtomicBoolean
    ) {
        acceptingFrames.set(false)
        reader.setOnImageAvailableListener(null, null)
        // Release the outstanding Image before closing its parent reader so
        // the producer can reclaim the acquired buffer deterministically.
        synchronized(frame) { frame.getAndSet(null)?.close() }
        runCatching { reader.close() }
        thread.quitSafely()
    }

    suspend fun screenshot(maxBytes: Int = MAX_SCREENSHOT_BYTES): JSONObject {
        require(maxBytes in 8 * 1024..MAX_SCREENSHOT_BYTES) { "virtual_screen_screenshot_limit_invalid" }
        require(ScreenBridge.isVerifiedBound) { "shizuku_helper_unavailable" }
        val (displayId, bitmap, displayAwake) = lifecycleMutex.withLock {
            val active = session ?: throw IllegalStateException("virtual_screen_not_running")
            markUsed()
            var image = active.latestFrame.get()
            val deadline = SystemClock.elapsedRealtime() + 3_000L
            while (image == null && SystemClock.elapsedRealtime() < deadline) {
                delay(100L)
                image = active.latestFrame.get()
            }
            if (image == null) throw IllegalStateException("virtual_screen_frame_not_ready")
            val copy = synchronized(active.latestFrame) {
                (active.latestFrame.get() ?: throw IllegalStateException("virtual_screen_frame_not_ready"))
                    .toBitmapOrNull()
            } ?: throw IllegalStateException("virtual_screen_frame_copy_failed")
            Triple(active.displayId, copy, active.displayAwake)
        }
        val capturedWidth = bitmap.width
        val capturedHeight = bitmap.height
        val encoded = try { encodeBoundedJpeg(bitmap, maxBytes) } finally { bitmap.recycle() }
        return JSONObject()
            .put("status", "captured")
            .put("display_id", displayId)
            .put("display_awake", displayAwake)
            .put("mime_type", "image/jpeg")
            .put("display_width", capturedWidth)
            .put("display_height", capturedHeight)
            .put("image_width", encoded.width)
            .put("image_height", encoded.height)
            .put("coordinate_scale_x", capturedWidth.toDouble() / encoded.width)
            .put("coordinate_scale_y", capturedHeight.toDouble() / encoded.height)
            .put("image_base64", Base64.encodeToString(encoded.bytes, Base64.NO_WRAP))
            .put("main_display_mirrored", false)
            .put("other_app_tasks_untouched", true)
            .put("ephemeral_image", true)
    }

    suspend fun tap(displayId: Int, x: Int, y: Int): JSONObject = lifecycleMutex.withLock {
        ensureHelperOwner()
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(x in 0 until WIDTH && y in 0 until HEIGHT) { "virtual_screen_coordinates_out_of_range" }
        val result = ScreenBridge.tapFridayVirtualDisplay(displayId, x, y)
            ?: throw IllegalStateException("shizuku_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        markUsed()
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("x", x).put("y", y)
    }

    suspend fun swipe(
        displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
    ): JSONObject = lifecycleMutex.withLock {
        ensureHelperOwner()
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(x1 in 0 until WIDTH && x2 in 0 until WIDTH &&
            y1 in 0 until HEIGHT && y2 in 0 until HEIGHT && durationMs in 100..2_000) {
            "virtual_screen_swipe_out_of_range"
        }
        val result = ScreenBridge.swipeFridayVirtualDisplay(displayId, x1, y1, x2, y2, durationMs)
            ?: throw IllegalStateException("shizuku_swipe_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        markUsed()
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("duration_ms", durationMs)
    }

    suspend fun key(displayId: Int, keyCode: Int): JSONObject = lifecycleMutex.withLock {
        ensureHelperOwner()
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(keyCode in setOf(4, 19, 20, 21, 22, 61, 62, 66, 67, 82)) {
            "virtual_screen_key_not_allowlisted"
        }
        val result = ScreenBridge.keyFridayVirtualDisplay(displayId, keyCode)
            ?: throw IllegalStateException("shizuku_key_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        markUsed()
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("key_code", keyCode)
    }

    suspend fun type(displayId: Int, text: String): JSONObject = lifecycleMutex.withLock {
        ensureHelperOwner()
        val active = session ?: throw IllegalStateException("virtual_screen_not_running")
        require(displayId == active.displayId && displayId > 0) { "virtual_screen_display_mismatch" }
        require(text.length in 1..200 && text.all { it.code in 0x20..0x7e }) {
            "virtual_screen_text_out_of_range_or_unsupported"
        }
        val result = ScreenBridge.typeFridayVirtualDisplay(displayId, text)
            ?: throw IllegalStateException("shizuku_text_input_unavailable")
        require(result.startsWith("status=dispatched")) { result }
        markUsed()
        JSONObject().put("status", "dispatched").put("display_id", displayId).put("character_count", text.length)
    }

    suspend fun stop(): JSONObject = lifecycleMutex.withLock {
        val active = session ?: return@withLock JSONObject().put("status", "already_stopped")
        ensureHelperOwner()
        val release = ScreenBridge.releaseFridayVirtualDisplay(active.displayId)
        val released = release?.startsWith("status=verified") == true
        val alreadyGone = release?.contains("reason=unknown_display") == true
        if (!released && !alreadyGone) {
            scheduleIdleStop(IDLE_STOP_RETRY_MS)
            return@withLock JSONObject()
                .put("status", "release_failed")
                .put("display_id", active.displayId)
                .put("release", release ?: "shizuku_service_unavailable")
                .put("retryable", true)
        }
        session = null
        idleStopJob?.cancel()
        idleStopJob = null
        closeReader(active.reader, active.thread, active.latestFrame, active.acceptingFrames)
        lastFailure = null
        lastStopReason = "owner_requested"
        JSONObject()
            .put("status", if (released) "stopped" else "already_released")
            .put("display_id", active.displayId)
            .put("release", release)
    }

    /** Called when Shizuku reports that its helper Binder died; no remote release is possible then. */
    fun onHelperDied() {
        cleanupScope.launch {
            lifecycleMutex.withLock {
                // A replacement helper may already be connected by the time
                // this old Binder's death callback reaches the cleanup lane.
                if (ScreenBridge.isVerifiedBound) return@withLock
                val active = session ?: return@withLock
                session = null
                idleStopJob?.cancel()
                idleStopJob = null
                closeReader(active.reader, active.thread, active.latestFrame, active.acceptingFrames)
                lastFailure = "shizuku_helper_died"
                lastStopReason = "helper_died"
            }
        }
    }

    fun status(): JSONObject {
        val active = session
        if (active != null && !ScreenBridge.isVerifiedBound) {
            onHelperDied()
            return JSONObject()
                .put("running", false)
                .put("display_id", JSONObject.NULL)
                .put("frame_ready", false)
                .put("frame_count", 0L)
                .put("last_failure", "shizuku_helper_unavailable")
        }
        return JSONObject()
            .put("running", active != null)
            .put("display_id", active?.displayId ?: JSONObject.NULL)
            .put("frame_ready", active?.latestFrame?.get() != null)
            .put("frame_count", active?.frameCount?.get() ?: 0L)
            .put("display_awake", active?.displayAwake ?: false)
            .put("idle_timeout_ms", if (active != null) IDLE_STOP_TIMEOUT_MS else JSONObject.NULL)
            .put("last_failure", lastFailure ?: JSONObject.NULL)
            .put("last_stop_reason", lastStopReason ?: JSONObject.NULL)
    }

    private fun Image.toBitmapOrNull(): Bitmap? = runCatching {
        val plane = planes.firstOrNull() ?: return null
        val pixelStride = plane.pixelStride
        require(pixelStride == 4) { "unexpected_image_pixel_stride" }
        val rowPadding = plane.rowStride - pixelStride * width
        val paddedWidth = width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        val buffer = plane.buffer.duplicate().apply { rewind() }
        padded.copyPixelsFromBuffer(buffer)
        val result = if (paddedWidth == width) padded else Bitmap.createBitmap(padded, 0, 0, width, height)
        if (result !== padded) padded.recycle()
        result
    }.getOrNull()

    private data class EncodedScreenshot(val bytes: ByteArray, val width: Int, val height: Int)

    private fun encodeBoundedJpeg(source: Bitmap, maxBytes: Int): EncodedScreenshot {
        for (quality in intArrayOf(55, 45, 35, 25)) {
            val output = ByteArrayOutputStream()
            source.compress(Bitmap.CompressFormat.JPEG, quality, output)
            val bytes = output.toByteArray()
            if (bytes.size <= maxBytes) {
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
                    if (bytes.size <= maxBytes) {
                        return EncodedScreenshot(bytes, scaled.width, scaled.height)
                    }
                }
            } finally {
                scaled.recycle()
            }
        }
        throw IllegalStateException("virtual_screen_screenshot_too_large")
    }
}
