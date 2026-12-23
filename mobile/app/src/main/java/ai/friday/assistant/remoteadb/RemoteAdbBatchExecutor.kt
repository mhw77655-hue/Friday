package ai.friday.assistant.remoteadb

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.Base64

/** Claude can request only these semantic actions; there is deliberately no shell step. */
internal sealed interface RemoteAdbStep {
    data object Snapshot : RemoteAdbStep
    data object Screenshot : RemoteAdbStep

    data class Tap(
        val x: Int,
        val y: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String? = null,
        val expectedPackageAfter: String? = null
    ) : RemoteAdbStep

    data class Type(
        val text: String,
        val expectedTreeSha256: String,
        val expectedFocusedInputLengthAfter: Int
    ) : RemoteAdbStep

    data class Swipe(
        val startX: Int,
        val startY: Int,
        val endX: Int,
        val endY: Int,
        val durationMs: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String? = null
    ) : RemoteAdbStep

    data class Back(
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String? = null,
        val expectedPackageAfter: String? = null
    ) : RemoteAdbStep
}

internal data class RemoteAdbUiNode(
    val index: Int,
    val className: String,
    val resourceId: String? = null,
    /** Already redacted by the platform adapter; editable values must never be populated. */
    val text: String? = null,
    val contentDescription: String? = null,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val clickable: Boolean = false,
    val editable: Boolean = false,
    val enabled: Boolean = true,
    val scrollable: Boolean = false
)

internal data class RemoteAdbUiSnapshot(
    val packageName: String,
    val treeSha256: String,
    val visibleText: Set<String>,
    val focusedEditableTextLength: Int? = null,
    val nodes: List<RemoteAdbUiNode> = emptyList(),
    val screenWidth: Int = 1,
    val screenHeight: Int = 1
)

internal data class RemoteAdbObservation(
    val snapshot: RemoteAdbUiSnapshot,
    /** One-shot screenshot bytes; never persisted by the batch executor. */
    val screenshotPng: ByteArray? = null
)

internal interface RemoteAdbTransport {
    val screenWidth: Int get() = 1
    val screenHeight: Int get() = 1
    suspend fun snapshot(): RemoteAdbUiSnapshot
    suspend fun screenshot(): ByteArray
    suspend fun tap(x: Int, y: Int)
    suspend fun type(text: String)
    suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Int)
    suspend fun back()
}

internal data class RemoteAdbStepReceipt(
    val index: Int,
    val action: String,
    val status: String,
    val packageName: String? = null,
    val treeSha256: String? = null,
    val screenshotBase64: String? = null,
    val screenshotMimeType: String? = null,
    val screenshotWidth: Int? = null,
    val screenshotHeight: Int? = null,
    val uiTree: List<RemoteAdbUiNode>? = null,
    val failureCode: String? = null
)

internal data class RemoteAdbBatchResult(
    val status: String,
    val completedSteps: Int,
    val failedStepIndex: Int?,
    val receipts: List<RemoteAdbStepReceipt>
)

/**
 * Runs a complete list as one serialized operation. It never continues after
 * a failed precondition, transport error, or failed postcondition.
 */
internal class RemoteAdbBatchExecutor(
    private val transport: RemoteAdbTransport
) {
    private val mutex = Mutex()

    suspend fun execute(steps: List<RemoteAdbStep>): RemoteAdbBatchResult = mutex.withLock {
        val receipts = mutableListOf<RemoteAdbStepReceipt>()
        try {
            validateBatch(steps)
        } catch (failure: Throwable) {
            val code = failure.message?.takeIf { it.matches(FAILURE_CODE_PATTERN) }
                ?: "remote_adb_batch_invalid"
            return@withLock RemoteAdbBatchResult(
                "failed", 0, 0,
                listOf(RemoteAdbStepReceipt(0, "batch_validation", "failed", failureCode = code))
            )
        }
        var current: RemoteAdbUiSnapshot? = null

        for ((index, step) in steps.withIndex()) {
            try {
                val receipt = withTimeout(STEP_TIMEOUT_MS) {
                    when (step) {
                        RemoteAdbStep.Snapshot -> {
                            val observed = transport.snapshot().also(::validateSnapshot)
                            current = observed
                            RemoteAdbStepReceipt(index, "snapshot", "completed",
                                observed.packageName, observed.treeSha256, uiTree = observed.nodes)
                        }
                        RemoteAdbStep.Screenshot -> {
                            val png = transport.screenshot()
                            require(png.isNotEmpty() && png.size <= MAX_SCREENSHOT_BYTES) {
                                "remote_adb_screenshot_size_invalid"
                            }
                            val observed = transport.snapshot().also(::validateSnapshot)
                            current = observed
                            RemoteAdbStepReceipt(index, "screenshot", "completed",
                                observed.packageName, observed.treeSha256,
                                Base64.getEncoder().encodeToString(png), "image/jpeg",
                                observed.screenWidth, observed.screenHeight, observed.nodes)
                        }
                        is RemoteAdbStep.Tap -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            transport.tap(step.x, step.y)
                            val after = transport.snapshot().also(::validateSnapshot)
                            requirePostcondition(after, step.expectedVisibleTextAfter, step.expectedPackageAfter, before)
                            current = after
                            RemoteAdbStepReceipt(index, "tap", "completed",
                                after.packageName, after.treeSha256, uiTree = after.nodes)
                        }
                        is RemoteAdbStep.Type -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            transport.type(step.text)
                            val after = transport.snapshot().also(::validateSnapshot)
                            require(after.focusedEditableTextLength == step.expectedFocusedInputLengthAfter &&
                                after.focusedEditableTextLength != before.focusedEditableTextLength) {
                                "remote_adb_type_postcondition_failed"
                            }
                            current = after
                            RemoteAdbStepReceipt(index, "type", "completed",
                                after.packageName, after.treeSha256, uiTree = after.nodes)
                        }
                        is RemoteAdbStep.Swipe -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            transport.swipe(step.startX, step.startY, step.endX, step.endY, step.durationMs)
                            val after = transport.snapshot().also(::validateSnapshot)
                            requirePostcondition(after, step.expectedVisibleTextAfter, null, before)
                            current = after
                            RemoteAdbStepReceipt(index, "swipe", "completed",
                                after.packageName, after.treeSha256, uiTree = after.nodes)
                        }
                        is RemoteAdbStep.Back -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            transport.back()
                            val after = transport.snapshot().also(::validateSnapshot)
                            requirePostcondition(after, step.expectedVisibleTextAfter, step.expectedPackageAfter, before)
                            current = after
                            RemoteAdbStepReceipt(index, "back", "completed",
                                after.packageName, after.treeSha256, uiTree = after.nodes)
                        }
                    }
                }
                if (receipt.uiTree != null) {
                    for (receiptIndex in receipts.indices) {
                        receipts[receiptIndex] = receipts[receiptIndex].copy(uiTree = null)
                    }
                }
                receipts += receipt
            } catch (failure: kotlinx.coroutines.TimeoutCancellationException) {
                receipts += RemoteAdbStepReceipt(index, actionName(step), "failed",
                    current?.packageName, current?.treeSha256, failureCode = "remote_adb_step_timeout")
                return@withLock RemoteAdbBatchResult("failed", receipts.count { it.status == "completed" }, index, receipts)
            } catch (failure: kotlinx.coroutines.CancellationException) {
                throw failure
            } catch (failure: Exception) {
                val code = failure.message?.takeIf { it.matches(FAILURE_CODE_PATTERN) }
                    ?: "remote_adb_step_failed"
                receipts += RemoteAdbStepReceipt(index, actionName(step), "failed",
                    current?.packageName, current?.treeSha256, failureCode = code)
                return@withLock RemoteAdbBatchResult("failed", receipts.count { it.status == "completed" }, index, receipts)
            }
        }
        RemoteAdbBatchResult("completed", receipts.size, null, receipts)
    }

    private suspend fun requireFreshSnapshot(expectedHash: String): RemoteAdbUiSnapshot {
        require(HASH_PATTERN.matches(expectedHash)) { "remote_adb_tree_hash_invalid" }
        val observed = transport.snapshot().also(::validateSnapshot)
        require(observed.treeSha256 == expectedHash) { "remote_adb_tree_precondition_stale" }
        return observed
    }

    private fun requirePostcondition(
        after: RemoteAdbUiSnapshot,
        expectedVisibleText: String?,
        expectedPackage: String?,
        before: RemoteAdbUiSnapshot
    ) {
        require(expectedVisibleText != null || expectedPackage != null) {
            "remote_adb_postcondition_required"
        }
        if (expectedVisibleText != null) {
            require(after.visibleText.any { it.equals(expectedVisibleText, ignoreCase = true) }) {
                "remote_adb_visible_text_postcondition_failed"
            }
        }
        if (expectedPackage != null) {
            require(after.packageName == expectedPackage) { "remote_adb_package_postcondition_failed" }
        }
        require(after.treeSha256 != before.treeSha256 || after.packageName != before.packageName) {
            "remote_adb_tree_did_not_change"
        }
    }

    private fun validateSnapshot(snapshot: RemoteAdbUiSnapshot) {
        require(snapshot.packageName.length in 1..255 && HASH_PATTERN.matches(snapshot.treeSha256) &&
            snapshot.screenWidth in 1..8192 && snapshot.screenHeight in 1..8192) {
            "remote_adb_snapshot_invalid"
        }
        require(snapshot.nodes.size <= MAX_UI_NODES && snapshot.visibleText.size <= MAX_UI_NODES) {
            "remote_adb_ui_tree_too_large"
        }
        snapshot.nodes.forEach { node ->
            require(node.index >= 0 && node.className.length <= 256 &&
                (node.resourceId?.length ?: 0) <= 512 &&
                (node.text?.length ?: 0) <= 256 &&
                (node.contentDescription?.length ?: 0) <= 256 &&
                node.left >= 0 && node.top >= 0 && node.right >= node.left && node.bottom >= node.top) {
                "remote_adb_ui_node_invalid"
            }
            require(!node.editable || node.text.isNullOrEmpty()) {
                "remote_adb_editable_text_must_be_redacted"
            }
        }
        require(snapshot.visibleText.all { it.length <= 96 }) { "remote_adb_visible_text_invalid" }
    }

    private fun validateBatch(steps: List<RemoteAdbStep>) {
        require(steps.isNotEmpty() && steps.size <= MAX_STEPS) { "remote_adb_batch_size_invalid" }
        var totalText = 0
        steps.forEach { step ->
            when (step) {
                RemoteAdbStep.Snapshot, RemoteAdbStep.Screenshot -> Unit
                is RemoteAdbStep.Tap -> {
                    require(step.x >= 0 && step.y >= 0 && HASH_PATTERN.matches(step.expectedTreeSha256)) {
                        "remote_adb_tap_arguments_invalid"
                    }
                    require(step.expectedVisibleTextAfter != null || step.expectedPackageAfter != null) {
                        "remote_adb_postcondition_required"
                    }
                }
                is RemoteAdbStep.Type -> {
                    require(step.text.isNotEmpty() && step.text.length <= MAX_TEXT_CHARS &&
                        step.text.none { it == '\u0000' || it.isISOControl() && it != '\n' && it != '\t' }) {
                        "remote_adb_type_text_invalid"
                    }
                    require(HASH_PATTERN.matches(step.expectedTreeSha256) &&
                        step.expectedFocusedInputLengthAfter in 0..MAX_TEXT_CHARS) {
                        "remote_adb_type_arguments_invalid"
                    }
                    totalText += step.text.length
                }
                is RemoteAdbStep.Swipe -> {
                    require(listOf(step.startX, step.startY, step.endX, step.endY).all { it >= 0 } &&
                        step.durationMs in 80..5_000 && HASH_PATTERN.matches(step.expectedTreeSha256)) {
                        "remote_adb_swipe_arguments_invalid"
                    }
                    require(step.expectedVisibleTextAfter != null) { "remote_adb_postcondition_required" }
                }
                is RemoteAdbStep.Back -> {
                    require(HASH_PATTERN.matches(step.expectedTreeSha256)) { "remote_adb_back_arguments_invalid" }
                    require(step.expectedVisibleTextAfter != null || step.expectedPackageAfter != null) {
                        "remote_adb_postcondition_required"
                    }
                }
            }
        }
        require(totalText <= MAX_BATCH_TEXT_CHARS) { "remote_adb_batch_text_limit_exceeded" }
        require(steps.count { it == RemoteAdbStep.Screenshot } <= 1) {
            "remote_adb_screenshot_count_exceeded"
        }
    }

    private fun actionName(step: RemoteAdbStep): String = when (step) {
        RemoteAdbStep.Snapshot -> "snapshot"
        RemoteAdbStep.Screenshot -> "screenshot"
        is RemoteAdbStep.Tap -> "tap"
        is RemoteAdbStep.Type -> "type"
        is RemoteAdbStep.Swipe -> "swipe"
        is RemoteAdbStep.Back -> "back"
    }

    private companion object {
        const val MAX_STEPS = 12
        const val MAX_TEXT_CHARS = 20_000
        const val MAX_BATCH_TEXT_CHARS = 24_000
        const val MAX_SCREENSHOT_BYTES = 20 * 1024
        const val MAX_UI_NODES = 80
        const val STEP_TIMEOUT_MS = 10_000L
        val HASH_PATTERN = Regex("^[0-9a-f]{64}$")
        val FAILURE_CODE_PATTERN = Regex("^[a-z][a-z0-9_]{1,63}$")
    }
}
