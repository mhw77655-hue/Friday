package ai.friday.assistant.tunnel

import android.content.Context
import ai.friday.assistant.voice.FridayAccessibilityService
import ai.friday.assistant.voice.FridayEngineeringUiPolicy
import ai.friday.assistant.voice.PhoneCommandInterpreter
import ai.friday.assistant.voice.PhoneControlCommand
import ai.friday.assistant.voice.PhoneControlResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Narrow semantic operator for Friday's own foreground UI.
 *
 * It cannot target another package, issue arbitrary gestures, or report an
 * action as successful without a caller-supplied precondition and postcondition.
 */
internal object FridayEngineeringUiOperator {
    suspend fun snapshot(context: Context): JSONObject {
        require(FridayAccessibilityService.isEnabled()) { "accessibility_service_unavailable" }
        val result = withContext(Dispatchers.Main.immediate) {
            FridayAccessibilityService.engineeringUiSnapshot()
        }
        require(result.optBoolean("available")) { "accessibility_window_unavailable" }
        require(result.optString("package") == context.packageName) { "ui_scope_mismatch" }
        return result
    }

    suspend fun act(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf(
            "action", "target", "text", "expected_package", "expected_tree_sha256",
            "expected_label", "expected_resource_id", "expected_input_length", "timeout_ms"
        ))
        val packageName = args.optString("expected_package")
        require(packageName == context.packageName) { "ui_scope_mismatch" }
        val action = args.optString("action")
        require(action in ACTIONS) { "ui_action_not_allowlisted" }
        val before = snapshot(context)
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
                require(before.optInt("focused_editable_count") > 0) { "ui_no_focused_editable_field" }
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

        val actionResult = withContext(Dispatchers.Main.immediate) {
            val current = FridayAccessibilityService.engineeringUiSnapshot()
            require(current.optBoolean("available") && current.optString("package") == packageName) {
                "ui_scope_changed_before_action"
            }
            require(current.optString("tree_sha256") == expectedTreeHash) { "ui_precondition_changed_before_action" }
            FridayAccessibilityService.execute(command)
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
        var after = snapshot(context)
        var inputMatches = if (action == "type_text") withContext(Dispatchers.Main.immediate) {
            FridayAccessibilityService.focusedEditableTextMatches(packageName, text)
        } else false
        fun postconditionSatisfied(): Boolean =
            if (action == "type_text") inputMatches
            else postconditionMatches(action, after, before, expectedLabel, expectedResourceId, expectedInputLength)
        while (!postconditionSatisfied() && System.currentTimeMillis() < deadline) {
            delay(POLL_INTERVAL_MS)
            after = snapshot(context)
            if (action == "type_text") {
                inputMatches = withContext(Dispatchers.Main.immediate) {
                    FridayAccessibilityService.focusedEditableTextMatches(packageName, text)
                }
            }
        }
        val verified = postconditionSatisfied()
        return JSONObject()
            .put("verified", verified)
            .put("action", action)
            .put("package", packageName)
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

    internal fun postconditionMatches(
        action: String,
        after: JSONObject,
        before: JSONObject,
        expectedLabel: String,
        expectedResourceId: String,
        expectedInputLength: Int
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
            "type_text" -> false // The caller must use the local exact-text comparison, never a length-only proxy.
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
}
