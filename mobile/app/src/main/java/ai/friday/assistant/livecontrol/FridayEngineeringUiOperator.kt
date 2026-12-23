package ai.friday.assistant.livecontrol

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.voice.FridayAccessibilityService
import ai.friday.assistant.voice.FridayEngineeringUiPolicy
import ai.friday.assistant.voice.PhoneCommandInterpreter
import ai.friday.assistant.voice.PhoneControlCommand
import ai.friday.assistant.voice.PhoneControlResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Narrow semantic operator for Friday's own foreground UI.
 *
 * It cannot target another package, issue arbitrary gestures, or report an
 * action as successful without a caller-supplied precondition and postcondition.
 */
internal object FridayEngineeringUiOperator {
    suspend fun snapshot(context: Context): JSONObject = snapshot(context, includeScreenshot = true)

    private suspend fun snapshot(context: Context, includeScreenshot: Boolean): JSONObject {
        require(ScreenBridge.isVerifiedBound) { "shizuku_helper_unavailable" }
        val accessibilityConnected = withTimeoutOrNull(5_000) {
            while (!FridayAccessibilityService.isEnabled()) delay(100)
            true
        } == true
        if (!accessibilityConnected) {
            throw IllegalStateException(
                "accessibility_service_${FridayAccessibilityService.connectionState(context)}"
            )
        }
        val screen = FridayVirtualScreenRuntime.status()
        require(screen.optBoolean("running")) { "virtual_screen_not_running" }
        val displayId = screen.optInt("display_id", -1)
        require(displayId > 0) { "virtual_screen_display_invalid" }
        val result = withContext(Dispatchers.Main.immediate) {
            FridayAccessibilityService.engineeringUiSnapshotForDisplay(displayId)
        }
        require(result.optBoolean("available")) {
            result.optString("reason").ifBlank { "accessibility_window_unavailable_on_virtual_display" }
        }
        require(FridayEngineeringUiScopeStore(context).isApproved(result.optString("package"))) { "ui_scope_mismatch" }
        result.put("display_id", displayId)
            .put("source", "friday_virtual_display")
            .put("mirrors_main_display", false)
        if (includeScreenshot && result.optString("package") == context.packageName) {
            val image = FridayVirtualScreenRuntime.screenshot(maxBytes = 20 * 1024)
            result.put("screenshot_mime_type", image.optString("mime_type"))
                .put("screenshot_base64", image.optString("image_base64"))
                .put("screenshot_width", image.optInt("image_width"))
                .put("screenshot_height", image.optInt("image_height"))
                .put("screenshot_ephemeral", true)
                .put("ephemeral_image", true)
        } else if (includeScreenshot) {
            result.put("screenshot_suppressed", true)
                .put("screenshot_suppressed_reason", "external_app_screenshots_are_not_shared_with_claude")
        }
        return result
    }

    suspend fun act(context: Context, args: JSONObject): JSONObject {
        val action = args.optString("action")
        if (action == "launch_app") return launchApprovedApp(context, args)
        if (action in EXTENDED_ACTIONS) return extendedAct(context, args, action)
        requireOnlyKeys(args, setOf(
            "action", "target", "text", "expected_package", "expected_tree_sha256",
            "expected_label", "expected_resource_id", "expected_input_length", "timeout_ms"
        ))
        val packageName = args.optString("expected_package")
        require(FridayEngineeringUiScopeStore(context).isApproved(packageName)) { "ui_scope_mismatch" }
        require(action in ACTIONS) { "ui_action_not_allowlisted" }
        val before = snapshot(context, includeScreenshot = false)
        val displayId = before.optInt("display_id", -1)
        require(displayId > 0) { "virtual_screen_display_invalid" }
        val expectedTreeHash = args.optString("expected_tree_sha256")
        require(expectedTreeHash.matches(HASH) && expectedTreeHash == before.optString("tree_sha256")) {
            "ui_precondition_stale"
        }

        val target = args.optString("target").trim()
        val text = args.optString("text")
        val expectedLabel = args.optString("expected_label").trim()
        val expectedResourceId = args.optString("expected_resource_id").trim()
        val expectedInputLength = args.optInt("expected_input_length", -1)
        val timeoutMs = args.optInt("timeout_ms", DEFAULT_TIMEOUT_MS)
        require(timeoutMs in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS) { "ui_timeout_invalid" }

        val command = when (action) {
            "tap_text" -> {
                require(target.isNotBlank() && target.length <= MAX_TARGET_LENGTH) { "ui_target_invalid" }
                require(controlExists(before, target)) { "ui_target_not_in_snapshot" }
                val tap = PhoneControlCommand.TapText(target)
                require(!PhoneCommandInterpreter.requiresExplicitConfirmation(tap)) {
                    "ui_action_requires_separate_owner_confirmation"
                }
                require(expectedLabel.isNotBlank() || expectedResourceId.isNotBlank()) {
                    "ui_postcondition_required"
                }
                tap
            }
            "type_text" -> {
                require(text.isNotBlank() && text.length <= MAX_TEXT_LENGTH) { "ui_text_invalid" }
                require(!PhoneCommandInterpreter.requiresExplicitConfirmation(PhoneControlCommand.TypeText(text))) {
                    "ui_sensitive_text_blocked"
                }
                require(before.optInt("focused_editable_count") == 1) { "ui_focused_editable_missing_or_ambiguous" }
                require(before.optInt("focused_password_count") == 0) { "ui_password_field_blocked" }
                require(expectedInputLength == text.length) { "ui_input_length_postcondition_required" }
                PhoneControlCommand.TypeText(text)
            }
            "scroll_forward" -> {
                require(expectedLabel.isBlank() && expectedResourceId.isBlank() && expectedInputLength < 0) {
                    "ui_scroll_postcondition_invalid"
                }
                PhoneControlCommand.ScrollForward
            }
            "scroll_backward" -> {
                require(expectedLabel.isBlank() && expectedResourceId.isBlank() && expectedInputLength < 0) {
                    "ui_scroll_postcondition_invalid"
                }
                PhoneControlCommand.ScrollBackward
            }
            else -> error("ui_action_not_allowlisted")
        }

        FridayVirtualScreenRuntime.noteActivity()
        val actionResult = withContext(Dispatchers.Main.immediate) {
            val current = snapshot(context, includeScreenshot = false)
            require(current.optBoolean("available") &&
                current.optString("package") == packageName &&
                current.optInt("display_id", -1) == displayId
            ) { "ui_scope_changed_before_action" }
            require(current.optString("tree_sha256") == expectedTreeHash) {
                "ui_precondition_changed_before_action"
            }
            FridayAccessibilityService.executeOnDisplay(displayId, command)
        }
        require(actionResult == PhoneControlResult.Success) {
            when (actionResult) {
                is PhoneControlResult.NotFound -> "ui_target_not_found"
                is PhoneControlResult.Ambiguous -> "ui_target_ambiguous"
                is PhoneControlResult.UserActionRequired -> "ui_action_requires_owner_action"
                is PhoneControlResult.Unavailable -> "ui_action_unavailable"
                PhoneControlResult.Success -> "ui_action_unavailable"
            }
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        var after = snapshot(context, includeScreenshot = false)
        var inputMatches = if (action == "type_text") withContext(Dispatchers.Main.immediate) {
            FridayAccessibilityService.focusedEditableTextMatchesForDisplay(displayId, packageName, text)
        } else false
        fun postconditionSatisfied(): Boolean =
            postconditionMatches(action, after, before, expectedLabel, expectedResourceId, inputMatches)
        while (!postconditionSatisfied() && System.currentTimeMillis() < deadline) {
            delay(POLL_INTERVAL_MS)
            after = snapshot(context, includeScreenshot = false)
            if (action == "type_text") {
                inputMatches = withContext(Dispatchers.Main.immediate) {
                    FridayAccessibilityService.focusedEditableTextMatchesForDisplay(displayId, packageName, text)
                }
            }
        }
        val verified = postconditionSatisfied()
        return JSONObject()
            .put("verified", verified)
            .put("action", action)
            .put("package", packageName)
            .put("display_id", displayId)
            .put("source", "friday_virtual_display")
            .put("action_result", "SUCCESS")
            .put("postcondition", when (action) {
                "tap_text" -> if (expectedLabel.isNotBlank()) "label_visible" else "resource_id_present"
                "type_text" -> "focused_editable_length_matches"
                else -> "screen_tree_changed"
            })
            .put("before_tree_sha256", before.optString("tree_sha256"))
            .put("after_tree_sha256", after.optString("tree_sha256"))
            .put("before_controls", before.optJSONArray("controls") ?: JSONArray())
            .put("after_controls", after.optJSONArray("controls") ?: JSONArray())
            .put("changed_control_count", changedControlCount(before, after))
            .put("focused_editable_text_length", after.optInt("focused_editable_text_length", -1))
    }

    private suspend fun launchApprovedApp(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("action", "expected_package"))
        val packageName = args.optString("expected_package")
        require(packageName != context.packageName &&
            FridayEngineeringUiScopeStore(context).isApproved(packageName)) {
            "ui_scope_mismatch"
        }
        require(ScreenBridge.isVerifiedBound) { "shizuku_helper_unavailable" }
        val screen = FridayVirtualScreenRuntime.status()
        require(screen.optBoolean("running")) { "virtual_screen_not_running" }
        val displayId = screen.optInt("display_id", -1)
        require(displayId > 0) { "virtual_screen_display_invalid" }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: throw IllegalArgumentException("ui_approved_app_has_no_launcher")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
        context.startActivity(launchIntent, options.toBundle())
        val deadline = System.currentTimeMillis() + MAX_TIMEOUT_MS
        var after = snapshot(context, includeScreenshot = false)
        while (after.optString("package") != packageName &&
            System.currentTimeMillis() < deadline) {
            delay(POLL_INTERVAL_MS)
            after = snapshot(context, includeScreenshot = false)
        }
        val verified = after.optString("package") == packageName &&
            after.optInt("display_id", -1) == displayId
        return JSONObject()
            .put("verified", verified)
            .put("action", "launch_app")
            .put("package", after.optString("package"))
            .put("expected_package", packageName)
            .put("display_id", displayId)
            .put("source", "friday_virtual_display")
            .put("postcondition", "approved_package_foreground_on_virtual_display")
    }

    private suspend fun extendedAct(context: Context, args: JSONObject, action: String): JSONObject {
        val packageName = args.optString("expected_package")
        require(packageName == context.packageName) { "ui_scope_mismatch" }
        return when (action) {
            "enable_accessibility" -> {
                requireOnlyKeys(args, setOf("action", "expected_package", "allow_existing_services"))
                require(args.has("allow_existing_services") &&
                    args.get("allow_existing_services") is Boolean) {
                    "accessibility_consent_argument_required"
                }
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                val result = ScreenBridge.enableFridayAccessibilityService(args.getBoolean("allow_existing_services"))
                    ?: throw IllegalStateException("shizuku_service_unavailable")
                val settingsStatus = result.substringBefore(';').removePrefix("status=")
                if (settingsStatus == "confirmation_required") {
                    JSONObject()
                        .put("status", settingsStatus)
                        .put("details", result)
                        .put("accessibility_running", false)
                } else {
                    withTimeoutOrNull(5_000L) {
                        while (!FridayAccessibilityService.isEnabled()) delay(100L)
                    }
                    val running = FridayAccessibilityService.isEnabled()
                    val connectionState = FridayAccessibilityService.connectionState(context)
                    JSONObject()
                        .put("status", if (settingsStatus == "verified" && running) "verified"
                            else if (settingsStatus == "verified") "settings_verified_$connectionState"
                            else settingsStatus)
                        .put("details", result)
                        .put("accessibility_running", running)
                        .put("accessibility_connection_state", connectionState)
                }
            }
            "second_screen_start" -> {
                requireOnlyKeys(args, setOf("action", "expected_package"))
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                val started = ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.start()
                val firstFrameReady = started.optBoolean("first_frame_ready") ||
                    started.optBoolean("new_frame_after_launch")
                started.put("verified", firstFrameReady)
                if (!firstFrameReady) started.put("reason", "virtual_screen_first_frame_not_observed")
                started
            }
            "second_screen_status" -> {
                requireOnlyKeys(args, setOf("action", "expected_package"))
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.status()
            }
            "second_screen_screenshot" -> {
                requireOnlyKeys(args, setOf("action", "expected_package"))
                snapshot(context, includeScreenshot = true)
                    .put("status", "captured")
                    .put("ephemeral_image", true)
            }
            "second_screen_tap" -> {
                requireOnlyKeys(args, setOf("action", "expected_package", "display_id", "x", "y"))
                require(args.has("display_id") && args.has("x") && args.has("y")) {
                    "virtual_screen_tap_arguments_required"
                }
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.tap(
                    args.getInt("display_id"), args.getInt("x"), args.getInt("y")
                )
            }
            "second_screen_swipe" -> {
                requireOnlyKeys(args, setOf(
                    "action", "expected_package", "display_id", "x1", "y1", "x2", "y2", "duration_ms"
                ))
                require(args.has("display_id") && args.has("x1") && args.has("y1") &&
                    args.has("x2") && args.has("y2") && args.has("duration_ms")) {
                    "virtual_screen_swipe_arguments_required"
                }
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.swipe(
                    args.getInt("display_id"), args.getInt("x1"), args.getInt("y1"),
                    args.getInt("x2"), args.getInt("y2"), args.getInt("duration_ms")
                )
            }
            "second_screen_type" -> {
                requireOnlyKeys(args, setOf("action", "expected_package", "display_id", "text"))
                require(args.has("display_id") && args.has("text")) { "virtual_screen_type_arguments_required" }
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.type(
                    args.getInt("display_id"), args.getString("text")
                )
            }
            "second_screen_key" -> {
                requireOnlyKeys(args, setOf("action", "expected_package", "display_id", "key_code"))
                require(args.has("display_id") && args.has("key_code")) { "virtual_screen_key_arguments_required" }
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                require(binding.startsWith("bound · verified Shizuku uid=")) { "shizuku_service_unavailable" }
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.key(
                    args.getInt("display_id"), args.getInt("key_code")
                )
            }
            "second_screen_stop" -> {
                requireOnlyKeys(args, setOf("action", "expected_package"))
                val binding = ScreenBridge.ensureVerifiedBinding(context)
                if (!binding.startsWith("bound · verified Shizuku uid=")) {
                    return ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.status()
                        .put("status", "release_failed")
                        .put("reason", binding)
                        .put("retryable", true)
                }
                ai.friday.assistant.livecontrol.FridayVirtualScreenRuntime.stop()
            }
            else -> error("ui_action_not_allowlisted")
        }
    }

    internal fun postconditionMatches(
        action: String,
        after: JSONObject,
        before: JSONObject,
        expectedLabel: String,
        expectedResourceId: String,
        expectedInputMatches: Boolean = false
    ): Boolean {
        if (!after.optBoolean("available") || !before.optBoolean("available")) return false
        return when (action) {
            "tap_text" -> {
                // A control already visible before the tap cannot prove the tap worked.
                // Require a newly visible expected postcondition in the resulting tree.
                val existedBefore = containsExpectedControl(before, expectedLabel, expectedResourceId)
                val existsAfter = containsExpectedControl(after, expectedLabel, expectedResourceId)
                !existedBefore && existsAfter &&
                    after.optString("tree_sha256") != before.optString("tree_sha256")
            }
            "type_text" -> expectedInputMatches
            "scroll_forward", "scroll_backward" ->
                after.optString("tree_sha256") != before.optString("tree_sha256")
            else -> false
        }
    }

    private fun containsExpectedControl(
        snapshot: JSONObject,
        expectedLabel: String,
        expectedResourceId: String
    ): Boolean {
        val controls = snapshot.optJSONArray("controls") ?: return false
        return (0 until controls.length()).any { index ->
            val control = controls.optJSONObject(index) ?: return@any false
            (expectedLabel.isNotBlank() &&
                control.optString("label").equals(expectedLabel, ignoreCase = true)) ||
                (expectedResourceId.isNotBlank() &&
                    control.optString("resource_id").equals(expectedResourceId, ignoreCase = true))
        }
    }

    private fun controlExists(snapshot: JSONObject, target: String): Boolean {
        val controls = snapshot.optJSONArray("controls") ?: return false
        return (0 until controls.length()).any { index ->
            val control = controls.optJSONObject(index) ?: return@any false
            control.optString("label").equals(target, ignoreCase = true) ||
                control.optString("resource_id").equals(target, ignoreCase = true)
        }
    }

    private fun changedControlCount(before: JSONObject, after: JSONObject): Int {
        fun keys(snapshot: JSONObject): Set<String> {
            val controls = snapshot.optJSONArray("controls") ?: return emptySet()
            return (0 until controls.length()).mapNotNull { index ->
                val control = controls.optJSONObject(index) ?: return@mapNotNull null
                listOf(
                    control.optString("node_id"),
                    control.optString("resource_id"),
                    control.optString("label"),
                    control.optString("class_name"),
                    control.optString("bounds")
                ).joinToString("|")
            }.toSet()
        }
        return (keys(before) - keys(after)).size + (keys(after) - keys(before)).size
    }

    private fun requireOnlyKeys(args: JSONObject, allowed: Set<String>) {
        require(args.keys().asSequence().all { it in allowed }) { "ui_arguments_invalid" }
    }

    private const val DEFAULT_TIMEOUT_MS = 3000
    private const val MIN_TIMEOUT_MS = 500
    private const val MAX_TIMEOUT_MS = 5000
    private const val MAX_TARGET_LENGTH = 180
    private const val MAX_TEXT_LENGTH = 1000
    private const val POLL_INTERVAL_MS = 150L
    private val HASH = Regex("^[0-9a-f]{64}$")
    private val ACTIONS = setOf("tap_text", "type_text", "scroll_forward", "scroll_backward")
    private val EXTENDED_ACTIONS = setOf(
        "enable_accessibility", "second_screen_start", "second_screen_status",
        "second_screen_screenshot", "second_screen_tap", "second_screen_swipe",
        "second_screen_type", "second_screen_key", "second_screen_stop"
    )
}
