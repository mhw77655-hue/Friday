package ai.friday.assistant.remoteadb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.net.URI
import java.util.Base64

internal const val REMOTE_ADB_MAX_BATCH_STEPS = 12

/** Remote-control clients can request only these semantic actions; there is deliberately no shell step. */
internal sealed interface RemoteAdbStep {
    data object Snapshot : RemoteAdbStep
    data class LaunchApp(val packageName: String) : RemoteAdbStep
    data object Screenshot : RemoteAdbStep
    /** Type only into the focused Termux terminal/Builder surface under its separate owner grant. */
    data class TermuxType(val text: String) : RemoteAdbStep
    /** Submit the focused Termux terminal/Builder prompt; never a generic app Enter key. */
    data object TermuxSubmit : RemoteAdbStep
    data class OpenUrl(
        val url: String,
        val expectedVisibleTextAfter: String
    ) : RemoteAdbStep
    data class Tap(
        val x: Int,
        val y: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String
    ) : RemoteAdbStep
    data class TapNode(
        val index: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String
    ) : RemoteAdbStep
    data class TapLabel(
        val label: String,
        val expectedVisibleTextAfter: String? = null
    ) : RemoteAdbStep
    data class Type(
        val text: String,
        val expectedTreeSha256: String,
        val expectedFocusedInputLengthAfter: Int
    ) : RemoteAdbStep
    data class TypeFocused(
        val text: String,
        val expectedFocusedInputLengthAfter: Int? = null
    ) : RemoteAdbStep
    data class ScrollAuto(
        val direction: String,
        val durationMs: Int = 350
    ) : RemoteAdbStep
    data class SwipeAuto(
        val direction: String,
        val durationMs: Int = 350
    ) : RemoteAdbStep
    data class Scroll(
        val index: Int,
        /** "down" moves the viewport down; the finger therefore swipes upward. */
        val direction: String,
        val durationMs: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String
    ) : RemoteAdbStep
    data class Swipe(
        val startX: Int,
        val startY: Int,
        val endX: Int,
        val endY: Int,
        val durationMs: Int,
        val expectedTreeSha256: String,
        val expectedVisibleTextAfter: String
    ) : RemoteAdbStep
    data class Back(
        val expectedTreeSha256: String? = null,
        val expectedVisibleTextAfter: String? = null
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
    val scrollable: Boolean = false,
    val focused: Boolean = false,
    val password: Boolean = false
)

internal data class RemoteAdbUiSnapshot(
    val packageName: String,
    val treeSha256: String,
    val visibleText: Set<String>,
    val focusedEditableTextLength: Int? = null,
    val nodes: List<RemoteAdbUiNode> = emptyList(),
    val screenWidth: Int = 1,
    val screenHeight: Int = 1,
    /** Host only; never expose the full URL or query string to a remote-control client. */
    val browserHost: String? = null,
    /** True even when a password node falls beyond the bounded exported-node list. */
    val passwordFieldPresent: Boolean = false
)

internal interface RemoteAdbTransport {
    val screenWidth: Int get() = 1
    val screenHeight: Int get() = 1
    suspend fun snapshot(): RemoteAdbUiSnapshot
    suspend fun launchApp(packageName: String)
    suspend fun screenshot(): ByteArray
    suspend fun openUrl(url: String)
    suspend fun tap(x: Int, y: Int)
    suspend fun type(text: String)
    suspend fun pressEnter() { throw UnsupportedOperationException("remote_adb_termux_submit_unsupported") }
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
    val failureCode: String? = null,
    /** Local elapsed time for this action, including UI verification. */
    val elapsedMs: Long = 0
)

internal data class RemoteAdbBatchResult(
    val status: String,
    val completedSteps: Int,
    val failedStepIndex: Int?,
    val receipts: List<RemoteAdbStepReceipt>
)

/**
 * Runs one serialized list as one bounded remote-tablet operation. It is restricted to
 * owner-approved foreground apps, requires fresh-tree preconditions, blocks
 * high-impact owner taps, and stops on the first failure.
 */
internal class RemoteAdbBatchExecutor(
    private val transport: RemoteAdbTransport,
    private val approvedPackages: Set<String> = setOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE),
    private val termuxCommandExecutionEnabled: Boolean = false
) {
    private val mutex = Mutex()

    suspend fun execute(steps: List<RemoteAdbStep>): RemoteAdbBatchResult = mutex.withLock {
        val receipts = mutableListOf<RemoteAdbStepReceipt>()
        try {
            validateBatch(steps)
        } catch (failure: Exception) {
            val code = failure.message?.takeIf { it.matches(FAILURE_CODE_PATTERN) }
                ?: "remote_adb_batch_invalid"
            return@withLock RemoteAdbBatchResult(
                "failed", 0, 0,
                listOf(RemoteAdbStepReceipt(0, "batch_validation", "failed", failureCode = code))
            )
        }

        var current: RemoteAdbUiSnapshot? = null
        var screenshotIncluded = false
        for ((index, step) in steps.withIndex()) {
            val stepStartedNanos = System.nanoTime()
            try {
                var receipt = withTimeout(STEP_TIMEOUT_MS) {
                    when (step) {
                        is RemoteAdbStep.LaunchApp -> {
                            val packageName = RemoteAdbAppScopePolicy.validate(step.packageName)
                            require(RemoteAdbAppScopePolicy.isAllowed(packageName, approvedPackages)) {
                                "remote_adb_app_not_owner_approved"
                            }
                            transport.launchApp(packageName)
                            val observed = waitForAppPackage(packageName)
                            current = observed
                            RemoteAdbStepReceipt(index, "launch_app", "completed",
                                observed.packageName, observed.treeSha256)
                        }
                        RemoteAdbStep.Snapshot -> {
                            val observed = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(observed)
                            current = observed
                            RemoteAdbStepReceipt(index, "snapshot", "completed",
                                observed.packageName, observed.treeSha256, uiTree = observed.nodes)
                        }
                        RemoteAdbStep.TermuxSubmit -> {
                            require(termuxCommandExecutionEnabled) {
                                "remote_adb_termux_command_execution_not_owner_approved"
                            }
                            require(RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages) {
                                "remote_adb_app_not_owner_approved"
                            }
                            val before = transport.snapshot().also(::validateSnapshot)
                            require(before.packageName == RemoteAdbAppScopePolicy.TERMUX_PACKAGE) {
                                "remote_adb_termux_not_foreground"
                            }
                            requireApprovedContext(before)
                            require(before.nodes.any { it.focused && it.className.endsWith("TerminalView") }) {
                                "remote_adb_termux_terminal_not_focused"
                            }
                            transport.pressEnter()
                            val after = transport.snapshot().also(::validateSnapshot)
                            require(after.packageName == RemoteAdbAppScopePolicy.TERMUX_PACKAGE) {
                                "remote_adb_termux_left_foreground_after_submit"
                            }
                            requireApprovedContext(after)
                            current = after
                            // This verifies key injection and the foreground app, not that the Builder accepted or completed its task.
                            RemoteAdbStepReceipt(index, "termux_submit", "submitted_unverified",
                                after.packageName, after.treeSha256)
                        }
                        RemoteAdbStep.Screenshot -> {
                            val before = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            require(!before.passwordFieldPresent && before.nodes.none { it.password }) {
                                "remote_adb_sensitive_screen_screenshot_blocked"
                            }
                            val image = transport.screenshot()
                            require(image.isNotEmpty() && image.size <= MAX_SCREENSHOT_BYTES) {
                                "remote_adb_screenshot_size_invalid"
                            }
                            val observed = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(observed)
                            require(observed.treeSha256 == before.treeSha256 && !observed.passwordFieldPresent &&
                                observed.nodes.none { it.password }) {
                                "remote_adb_sensitive_screen_screenshot_blocked"
                            }
                            current = observed
                            RemoteAdbStepReceipt(
                                index, "screenshot", "completed",
                                observed.packageName, observed.treeSha256,
                                Base64.getEncoder().encodeToString(image),
                                "image/jpeg", observed.screenWidth, observed.screenHeight
                            )
                        }
                        is RemoteAdbStep.OpenUrl -> {
                            require(CHROME_PACKAGE in approvedPackages) { "remote_adb_app_not_owner_approved" }
                            val uri = validateHttpsUrl(step.url)
                            transport.openUrl(step.url)
                            val observed = waitForBrowserPage(uri.host.lowercase(), step.expectedVisibleTextAfter)
                            current = observed
                            RemoteAdbStepReceipt(index, "open_url", "completed",
                                observed.packageName, observed.treeSha256)
                        }
                        is RemoteAdbStep.Tap -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            requireApprovedContext(before)
                            requireSafeTapTarget(before, step.x, step.y)
                            transport.tap(step.x, step.y)
                            val after = waitForPostcondition(before, step.expectedVisibleTextAfter)
                            current = after
                            RemoteAdbStepReceipt(index, "tap", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.TapNode -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            requireApprovedContext(before)
                            val point = resolveSafeTapNode(before, step.index)
                            transport.tap(point.first, point.second)
                            val after = waitForPostcondition(before, step.expectedVisibleTextAfter)
                            current = after
                            RemoteAdbStepReceipt(index, "tap_node", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.TapLabel -> {
                            val before = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            val point = resolveUniqueActionableLabel(before, step.label)
                            transport.tap(point.first, point.second)
                            val after = step.expectedVisibleTextAfter?.let {
                                waitForPostcondition(before, it)
                            } ?: waitForTreeChange(before)
                            current = after
                            RemoteAdbStepReceipt(index, "tap_label", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.Type -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            requireApprovedContext(before)
                            val focused = before.nodes.firstOrNull { it.editable && it.focused }
                                ?: throw IllegalStateException("remote_adb_focused_input_not_found")
                            require(!focused.password) { "remote_adb_password_input_blocked" }
                            require(!ADDRESS_BAR_PATTERN.containsMatchIn(focused.resourceId.orEmpty())) {
                                "remote_adb_address_bar_control_blocked"
                            }
                            transport.type(step.text)
                            val after = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(after)
                            require(after.focusedEditableTextLength == step.expectedFocusedInputLengthAfter &&
                                after.focusedEditableTextLength != before.focusedEditableTextLength) {
                                "remote_adb_type_postcondition_failed"
                            }
                            current = after
                            RemoteAdbStepReceipt(index, "type", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.TermuxType -> {
                            require(termuxCommandExecutionEnabled) {
                                "remote_adb_termux_command_execution_not_owner_approved"
                            }
                            require(RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages) {
                                "remote_adb_app_not_owner_approved"
                            }
                            val before = transport.snapshot().also(::validateSnapshot)
                            require(before.packageName == RemoteAdbAppScopePolicy.TERMUX_PACKAGE) {
                                "remote_adb_termux_not_foreground"
                            }
                            requireApprovedContext(before)
                            require(before.nodes.any { it.focused && it.className.endsWith("TerminalView") }) {
                                "remote_adb_termux_terminal_not_focused"
                            }
                            transport.type(step.text)
                            val after = transport.snapshot().also(::validateSnapshot)
                            require(after.packageName == RemoteAdbAppScopePolicy.TERMUX_PACKAGE) {
                                "remote_adb_termux_left_foreground_after_type"
                            }
                            requireApprovedContext(after)
                            current = after
                            RemoteAdbStepReceipt(index, "termux_type", "typed_unverified",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.TypeFocused -> {
                            val before = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            val focusedNodes = before.nodes.filter { it.editable && it.focused }
                            require(focusedNodes.size == 1) {
                                if (focusedNodes.isEmpty()) "remote_adb_focused_input_not_found"
                                else "remote_adb_focused_input_ambiguous"
                            }
                            val focused = focusedNodes.single()
                            require(!focused.password) { "remote_adb_password_input_blocked" }
                            require(!ADDRESS_BAR_PATTERN.containsMatchIn(focused.resourceId.orEmpty())) {
                                "remote_adb_address_bar_control_blocked"
                            }
                            val expectedLength = step.expectedFocusedInputLengthAfter
                                ?: ((before.focusedEditableTextLength
                                    ?: throw IllegalStateException("remote_adb_focused_input_length_unavailable")) + step.text.length)
                            require(expectedLength in 0..MAX_TEXT_CHARS) { "remote_adb_type_arguments_invalid" }
                            transport.type(step.text)
                            val after = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(after)
                            require(after.focusedEditableTextLength == expectedLength &&
                                after.focusedEditableTextLength != before.focusedEditableTextLength) {
                                "remote_adb_type_postcondition_failed"
                            }
                            current = after
                            RemoteAdbStepReceipt(index, "type_focused", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.Scroll -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            requireApprovedContext(before)
                            val gesture = resolveScrollGesture(before, step.index, step.direction)
                            transport.swipe(
                                gesture[0], gesture[1], gesture[2], gesture[3], step.durationMs
                            )
                            val after = waitForPostcondition(before, step.expectedVisibleTextAfter)
                            current = after
                            RemoteAdbStepReceipt(index, "scroll", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.ScrollAuto -> {
                            val before = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            val scrollables = before.nodes.filter { it.scrollable && it.enabled }
                            require(scrollables.size == 1) {
                                if (scrollables.isEmpty()) "remote_adb_scroll_target_not_scrollable"
                                else "remote_adb_scroll_target_ambiguous"
                            }
                            val gesture = resolveScrollGesture(before, scrollables.single().index, step.direction)
                            transport.swipe(gesture[0], gesture[1], gesture[2], gesture[3], step.durationMs)
                            val after = waitForTreeChange(before)
                            current = after
                            RemoteAdbStepReceipt(index, "scroll_auto", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.SwipeAuto -> {
                            val before = transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            val width = before.screenWidth
                            val height = before.screenHeight
                            require(width in 5..8192 && height in 5..8192) { "remote_adb_screen_size_invalid" }
                            val midX = width / 2
                            val midY = height / 2
                            val insetX = (width * 0.2f).toInt().coerceIn(1, width - 1)
                            val insetY = (height * 0.2f).toInt().coerceIn(1, height - 1)
                            val gesture = when (step.direction) {
                                "left" -> intArrayOf(width - insetX, midY, insetX, midY)
                                "right" -> intArrayOf(insetX, midY, width - insetX, midY)
                                "up" -> intArrayOf(midX, height - insetY, midX, insetY)
                                "down" -> intArrayOf(midX, insetY, midX, height - insetY)
                                else -> throw IllegalArgumentException("remote_adb_swipe_direction_invalid")
                            }
                            transport.swipe(gesture[0], gesture[1], gesture[2], gesture[3], step.durationMs)
                            val after = waitForTreeChange(before)
                            current = after
                            RemoteAdbStepReceipt(index, "swipe_auto", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.Swipe -> {
                            val before = requireFreshSnapshot(step.expectedTreeSha256)
                            requireApprovedContext(before)
                            transport.swipe(step.startX, step.startY, step.endX, step.endY, step.durationMs)
                            val after = waitForPostcondition(before, step.expectedVisibleTextAfter)
                            current = after
                            RemoteAdbStepReceipt(index, "swipe", "completed",
                                after.packageName, after.treeSha256)
                        }
                        is RemoteAdbStep.Back -> {
                            val before = step.expectedTreeSha256?.let { requireFreshSnapshot(it) }
                                ?: transport.snapshot().also(::validateSnapshot)
                            requireApprovedContext(before)
                            transport.back()
                            val after = step.expectedVisibleTextAfter?.let {
                                waitForPostcondition(before, it)
                            } ?: waitForTreeChange(before)
                            current = after
                            RemoteAdbStepReceipt(index, "back", "completed",
                                after.packageName, after.treeSha256)
                        }
                    }
                }
                receipt = receipt.copy(elapsedMs = elapsedMillisSince(stepStartedNanos))
                if (receipt.screenshotBase64 != null) {
                    screenshotIncluded = true
                    for (receiptIndex in receipts.indices) {
                        receipts[receiptIndex] = receipts[receiptIndex].copy(uiTree = null)
                    }
                } else if (receipt.uiTree != null) {
                    if (screenshotIncluded) {
                        receipt = receipt.copy(uiTree = null)
                    } else {
                        for (receiptIndex in receipts.indices) {
                            receipts[receiptIndex] = receipts[receiptIndex].copy(uiTree = null)
                        }
                    }
                }
                receipts += receipt
            } catch (failure: TimeoutCancellationException) {
                receipts += RemoteAdbStepReceipt(index, actionName(step), "failed",
                    current?.packageName, current?.treeSha256, failureCode = "remote_adb_step_timeout",
                    elapsedMs = elapsedMillisSince(stepStartedNanos))
                return@withLock RemoteAdbBatchResult("failed", receipts.count { it.status == "completed" }, index, receipts)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                val code = failure.message?.takeIf { it.matches(FAILURE_CODE_PATTERN) }
                    ?: "remote_adb_step_failed"
                receipts += RemoteAdbStepReceipt(index, actionName(step), "failed",
                    current?.packageName, current?.treeSha256, failureCode = code,
                    elapsedMs = elapsedMillisSince(stepStartedNanos))
                return@withLock RemoteAdbBatchResult("failed", receipts.count { it.status == "completed" }, index, receipts)
            }
        }
        RemoteAdbBatchResult("completed", receipts.size, null, receipts)
    }

    private fun elapsedMillisSince(startedNanos: Long): Long =
        ((System.nanoTime() - startedNanos).coerceAtLeast(0L) / 1_000_000L)

    private suspend fun requireFreshSnapshot(expectedHash: String): RemoteAdbUiSnapshot {
        require(HASH_PATTERN.matches(expectedHash)) { "remote_adb_tree_hash_invalid" }
        val observed = transport.snapshot().also(::validateSnapshot)
        require(observed.treeSha256 == expectedHash) { "remote_adb_tree_precondition_stale" }
        return observed
    }

    private suspend fun waitForTreeChange(before: RemoteAdbUiSnapshot): RemoteAdbUiSnapshot {
        repeat(16) {
            val after = transport.snapshot().also(::validateSnapshot)
            requireApprovedContext(after)
            if (after.treeSha256 != before.treeSha256) return after
            delay(250)
        }
        throw IllegalStateException("remote_adb_tree_change_postcondition_failed")
    }

    private suspend fun waitForPostcondition(
        before: RemoteAdbUiSnapshot,
        expectedVisibleText: String
    ): RemoteAdbUiSnapshot {
        repeat(16) {
            val after = transport.snapshot().also(::validateSnapshot)
            requireApprovedContext(after)
            if (after.treeSha256 != before.treeSha256 &&
                after.visibleText.any { it.equals(expectedVisibleText, ignoreCase = true) }) return after
            delay(250)
        }
        throw IllegalStateException("remote_adb_visible_text_postcondition_failed")
    }

    private suspend fun waitForAppPackage(expectedPackage: String): RemoteAdbUiSnapshot {
        repeat(16) {
            val after = transport.snapshot().also(::validateSnapshot)
            requireApprovedContext(after)
            if (after.packageName == expectedPackage) return after
            delay(250)
        }
        throw IllegalStateException("remote_adb_app_launch_not_verified")
    }

    private suspend fun waitForBrowserPage(
        expectedHost: String,
        expectedVisibleText: String
    ): RemoteAdbUiSnapshot {
        repeat(24) {
            val after = transport.snapshot().also(::validateSnapshot)
            requireApprovedContext(after)
            if (after.packageName == CHROME_PACKAGE &&
                RemoteAdbAppScopePolicy.isAllowed(after.packageName, approvedPackages) &&
                after.browserHost.equals(expectedHost, ignoreCase = true) &&
                after.visibleText.any { it.equals(expectedVisibleText, ignoreCase = true) }) return after
            delay(250)
        }
        throw IllegalStateException("remote_adb_browser_page_not_verified")
    }

    private fun requireApprovedContext(snapshot: RemoteAdbUiSnapshot) {
        require(RemoteAdbAppScopePolicy.isAllowed(snapshot.packageName, approvedPackages)) {
            "remote_adb_app_not_owner_approved"
        }
        if (snapshot.packageName == CHROME_PACKAGE && !snapshot.browserHost.isNullOrBlank()) {
            require(!RemoteAdbUrlPolicy.isBlockedHost(snapshot.browserHost)) {
                "remote_adb_site_automation_not_authorized"
            }
        }
    }

    private fun resolveUniqueActionableLabel(
        snapshot: RemoteAdbUiSnapshot,
        label: String
    ): Pair<Int, Int> {
        val matches = snapshot.nodes.filter { node ->
            node.enabled && (node.clickable || node.editable) && !node.password &&
                listOfNotNull(node.text, node.contentDescription, node.resourceId)
                    .any { it.equals(label, ignoreCase = true) }
        }
        require(matches.isNotEmpty()) { "remote_adb_semantic_target_not_found" }
        require(matches.size == 1) { "remote_adb_semantic_target_ambiguous" }
        return resolveSafeTapNode(snapshot, matches.single().index)
    }

    private fun resolveSafeTapNode(snapshot: RemoteAdbUiSnapshot, index: Int): Pair<Int, Int> {
        val matches = snapshot.nodes.filter { it.index == index }
        require(matches.size == 1) { "remote_adb_tap_node_not_found_or_ambiguous" }
        val target = matches.single()
        require(target.enabled && (target.clickable || target.editable)) {
            "remote_adb_tap_target_not_actionable"
        }
        require(!target.password) { "remote_adb_password_tap_blocked" }
        require(!ADDRESS_BAR_PATTERN.containsMatchIn(target.resourceId.orEmpty())) {
            "remote_adb_address_bar_control_blocked"
        }
        val label = listOfNotNull(target.text, target.contentDescription, target.resourceId).joinToString(" ")
        require(!OWNER_TAP_REQUIRED_PATTERN.containsMatchIn(label)) {
            "remote_adb_owner_approval_required"
        }
        require(target.left < target.right && target.top < target.bottom &&
            target.right <= snapshot.screenWidth && target.bottom <= snapshot.screenHeight) {
            "remote_adb_tap_node_bounds_invalid"
        }
        return ((target.left + target.right) / 2) to ((target.top + target.bottom) / 2)
    }

    private fun resolveScrollGesture(
        snapshot: RemoteAdbUiSnapshot,
        index: Int,
        direction: String
    ): List<Int> {
        require(direction == "up" || direction == "down") { "remote_adb_scroll_direction_invalid" }
        val matches = snapshot.nodes.filter { it.index == index }
        require(matches.size == 1) { "remote_adb_scroll_target_not_found_or_ambiguous" }
        val target = matches.single()
        require(target.enabled && target.scrollable && !target.password) {
            "remote_adb_scroll_target_not_scrollable"
        }
        require(target.left >= 0 && target.top >= 0 &&
            target.right <= snapshot.screenWidth && target.bottom <= snapshot.screenHeight &&
            target.right - target.left >= 4 && target.bottom - target.top >= 4) {
            "remote_adb_scroll_target_bounds_invalid"
        }
        val x = target.left + (target.right - target.left) / 2
        val top = target.top + (target.bottom - target.top) / 4
        val bottom = target.bottom - (target.bottom - target.top) / 4
        return if (direction == "down") listOf(x, bottom, x, top)
        else listOf(x, top, x, bottom)
    }

    private fun requireSafeTapTarget(snapshot: RemoteAdbUiSnapshot, x: Int, y: Int) {
        val target = snapshot.nodes
            .filter { x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }
            .minByOrNull { (it.right - it.left).toLong() * (it.bottom - it.top).toLong() }
            ?: throw IllegalArgumentException("remote_adb_tap_target_not_in_ui_tree")
        require(target.enabled && (target.clickable || target.editable)) {
            "remote_adb_tap_target_not_actionable"
        }
        require(!target.password) { "remote_adb_password_tap_blocked" }
        require(!ADDRESS_BAR_PATTERN.containsMatchIn(target.resourceId.orEmpty())) {
            "remote_adb_address_bar_control_blocked"
        }
        val label = listOfNotNull(target.text, target.contentDescription, target.resourceId).joinToString(" ")
        require(!OWNER_TAP_REQUIRED_PATTERN.containsMatchIn(label)) {
            "remote_adb_owner_approval_required"
        }
    }

    private fun validateHttpsUrl(value: String): URI =
        RemoteAdbUrlPolicy.validateHttps(value)

    private fun validateSnapshot(snapshot: RemoteAdbUiSnapshot) {
        require(snapshot.packageName.length in 1..255 && HASH_PATTERN.matches(snapshot.treeSha256) &&
            snapshot.screenWidth in 1..8192 && snapshot.screenHeight in 1..8192) {
            "remote_adb_snapshot_invalid"
        }
        require(snapshot.browserHost == null || HOST_PATTERN.matches(snapshot.browserHost)) {
            "remote_adb_browser_host_invalid"
        }
        require(snapshot.nodes.size <= MAX_UI_NODES && snapshot.visibleText.size <= MAX_UI_NODES) {
            "remote_adb_ui_tree_too_large"
        }
        snapshot.nodes.forEach { node ->
            require(node.index >= 0 && node.className.length <= 96 &&
                (node.resourceId?.length ?: 0) <= 128 &&
                (node.text?.length ?: 0) <= 96 &&
                (node.contentDescription?.length ?: 0) <= 96 &&
                node.left >= 0 && node.top >= 0 && node.right >= node.left && node.bottom >= node.top) {
                "remote_adb_ui_node_invalid"
            }
            require(!node.editable || node.text.isNullOrEmpty()) {
                "remote_adb_editable_text_must_be_redacted"
            }
            require(!node.password || (node.text.isNullOrEmpty() && node.contentDescription.isNullOrEmpty())) {
                "remote_adb_password_node_must_be_redacted"
            }
        }
        require(snapshot.visibleText.all { it.length <= 96 }) { "remote_adb_visible_text_invalid" }
    }

    private fun validateBatch(steps: List<RemoteAdbStep>) {
        require(steps.isNotEmpty() && steps.size <= REMOTE_ADB_MAX_BATCH_STEPS) { "remote_adb_batch_size_invalid" }
        var totalText = 0
        steps.forEachIndexed { stepIndex, step ->
            when (step) {
                RemoteAdbStep.Snapshot, RemoteAdbStep.Screenshot -> Unit
                is RemoteAdbStep.TermuxType -> {
                    require(termuxCommandExecutionEnabled) {
                        "remote_adb_termux_command_execution_not_owner_approved"
                    }
                    require(RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages) {
                        "remote_adb_app_not_owner_approved"
                    }
                    require(step.text.isNotEmpty() && step.text.length <= MAX_TEXT_CHARS &&
                        step.text.none { it == '\u0000' || Character.isISOControl(it) && it != '\n' && it != '\t' }) {
                        "remote_adb_termux_text_invalid"
                    }
                    require(stepIndex == steps.lastIndex - 1 && steps.last() == RemoteAdbStep.TermuxSubmit) {
                        "remote_adb_termux_type_must_precede_submit"
                    }
                    totalText += step.text.length
                }
                RemoteAdbStep.TermuxSubmit -> {
                    require(termuxCommandExecutionEnabled) {
                        "remote_adb_termux_command_execution_not_owner_approved"
                    }
                    require(RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages) {
                        "remote_adb_app_not_owner_approved"
                    }
                    require(stepIndex == steps.lastIndex && stepIndex > 0 &&
                        steps[stepIndex - 1] is RemoteAdbStep.TermuxType) {
                        "remote_adb_termux_submit_requires_focused_text"
                    }
                }
                is RemoteAdbStep.LaunchApp -> {
                    val packageName = RemoteAdbAppScopePolicy.validate(step.packageName)
                    require(RemoteAdbAppScopePolicy.isAllowed(packageName, approvedPackages)) {
                        "remote_adb_app_not_owner_approved"
                    }
                }
                is RemoteAdbStep.OpenUrl -> {
                    validateHttpsUrl(step.url)
                    require(step.expectedVisibleTextAfter.isNotBlank() &&
                        step.expectedVisibleTextAfter.length <= 96) {
                        "remote_adb_open_url_arguments_invalid"
                    }
                }
                is RemoteAdbStep.Tap -> require(
                    step.x >= 0 && step.y >= 0 && HASH_PATTERN.matches(step.expectedTreeSha256) &&
                        step.expectedVisibleTextAfter.isNotBlank()
                ) { "remote_adb_tap_arguments_invalid" }
                is RemoteAdbStep.TapNode -> require(
                    step.index >= 0 && HASH_PATTERN.matches(step.expectedTreeSha256) &&
                        step.expectedVisibleTextAfter.isNotBlank() &&
                        step.expectedVisibleTextAfter.length <= 96
                ) { "remote_adb_tap_node_arguments_invalid" }
                is RemoteAdbStep.TapLabel -> require(
                    step.label.isNotBlank() && step.label.length <= 96 &&
                        (step.expectedVisibleTextAfter == null ||
                            step.expectedVisibleTextAfter.isNotBlank() && step.expectedVisibleTextAfter.length <= 96)
                ) { "remote_adb_tap_label_arguments_invalid" }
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
                is RemoteAdbStep.TypeFocused -> {
                    require(step.text.isNotEmpty() && step.text.length <= MAX_TEXT_CHARS &&
                        step.text.none { it == '\u0000' || it.isISOControl() && it != '\n' && it != '\t' }) {
                        "remote_adb_type_text_invalid"
                    }
                    require(step.expectedFocusedInputLengthAfter == null ||
                        step.expectedFocusedInputLengthAfter in 0..MAX_TEXT_CHARS) {
                        "remote_adb_type_arguments_invalid"
                    }
                    totalText += step.text.length
                }
                is RemoteAdbStep.Scroll -> require(
                    step.index >= 0 && step.direction in setOf("up", "down") &&
                        step.durationMs in 80..5_000 && HASH_PATTERN.matches(step.expectedTreeSha256) &&
                        step.expectedVisibleTextAfter.isNotBlank() && step.expectedVisibleTextAfter.length <= 96
                ) { "remote_adb_scroll_arguments_invalid" }
                is RemoteAdbStep.ScrollAuto -> require(
                    step.direction in setOf("up", "down") && step.durationMs in 80..5_000
                ) { "remote_adb_scroll_arguments_invalid" }
                is RemoteAdbStep.SwipeAuto -> require(
                    step.direction in setOf("left", "right", "up", "down") && step.durationMs in 80..5_000
                ) { "remote_adb_swipe_arguments_invalid" }
                is RemoteAdbStep.Swipe -> require(
                    listOf(step.startX, step.startY, step.endX, step.endY).all { it >= 0 } &&
                        step.durationMs in 80..5_000 && HASH_PATTERN.matches(step.expectedTreeSha256) &&
                        step.expectedVisibleTextAfter.isNotBlank()
                ) { "remote_adb_swipe_arguments_invalid" }
                is RemoteAdbStep.Back -> require(
                    (step.expectedTreeSha256 == null || HASH_PATTERN.matches(step.expectedTreeSha256)) &&
                        (step.expectedVisibleTextAfter == null || step.expectedVisibleTextAfter.isNotBlank() &&
                            step.expectedVisibleTextAfter.length <= 96)
                ) { "remote_adb_back_arguments_invalid" }
            }
        }
        require(totalText <= MAX_BATCH_TEXT_CHARS) { "remote_adb_batch_text_limit_exceeded" }
        require(steps.count { it == RemoteAdbStep.Screenshot } <= 1) {
            "remote_adb_screenshot_count_exceeded"
        }
    }

    private fun actionName(step: RemoteAdbStep): String = when (step) {
        RemoteAdbStep.Snapshot -> "snapshot"
        is RemoteAdbStep.LaunchApp -> "launch_app"
        RemoteAdbStep.Screenshot -> "screenshot"
        is RemoteAdbStep.TermuxType -> "termux_type"
        RemoteAdbStep.TermuxSubmit -> "termux_submit"
        is RemoteAdbStep.OpenUrl -> "open_url"
        is RemoteAdbStep.Tap -> "tap"
        is RemoteAdbStep.TapNode -> "tap_node"
        is RemoteAdbStep.TapLabel -> "tap_label"
        is RemoteAdbStep.Type -> "type"
        is RemoteAdbStep.TypeFocused -> "type_focused"
        is RemoteAdbStep.Scroll -> "scroll"
        is RemoteAdbStep.ScrollAuto -> "scroll_auto"
        is RemoteAdbStep.Swipe -> "swipe"
        is RemoteAdbStep.SwipeAuto -> "swipe_auto"
        is RemoteAdbStep.Back -> "back"
    }

    private companion object {
        const val MAX_TEXT_CHARS = 20_000
        const val MAX_BATCH_TEXT_CHARS = 24_000
        const val MAX_SCREENSHOT_BYTES = 20 * 1024
        const val MAX_UI_NODES = 80
        const val STEP_TIMEOUT_MS = 10_000L
        const val CHROME_PACKAGE = "com.android.chrome"
        val HASH_PATTERN = Regex("^[0-9a-f]{64}$")
        val HOST_PATTERN = Regex("^[A-Za-z0-9.-]{1,253}$")
        val FAILURE_CODE_PATTERN = Regex("^[a-z][a-z0-9_]{1,63}$")
        val ADDRESS_BAR_PATTERN = Regex("(url_bar|location_bar|omnibox)", RegexOption.IGNORE_CASE)
        val OWNER_TAP_REQUIRED_PATTERN = Regex(
            "\\b(send|pay|delete|remove|purchase|buy|publish|submit|generate|run|install|merge|confirm)\\b",
            RegexOption.IGNORE_CASE
        )
    }
}
