package ai.friday.assistant.remoteadb

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Narrow Live Control adapter. Pairing stays in the local owner-only settings UI. */
internal object RemoteTabletOperations {
    suspend fun execute(context: Context, operation: String, args: JSONObject): JSONObject =
        when (operation) {
            "remote_tablet.status" -> status(context, args)
            "remote_tablet.packages" -> packages(context, args)
            "remote_tablet.batch" -> batch(context, args)
            else -> throw IllegalArgumentException("remote_adb_operation_not_allowlisted")
        }

    private fun status(context: Context, args: JSONObject): JSONObject {
        require(args.length() == 0) { "remote_adb_status_arguments_invalid" }
        val value = RemoteAdbRuntime.get(context).status()
        return JSONObject()
            .put("connected", value.connected)
            .put("device_id", value.deviceId)
            .put("screen_width", value.screenWidth ?: JSONObject.NULL)
            .put("screen_height", value.screenHeight ?: JSONObject.NULL)
    }

    private suspend fun packages(context: Context, args: JSONObject): JSONObject {
        require(args.length() == 0) { "remote_adb_packages_arguments_invalid" }
        val packages = RemoteAdbRuntime.get(context).listInstalledPackages()
        return JSONObject()
            .put("device_id", "galaxy-tab-a7")
            .put("scope", "third_party_only")
            .put("package_count", packages.size)
            .put("packages", JSONArray().apply { packages.forEach { put(it) } })
    }

    private suspend fun batch(context: Context, args: JSONObject): JSONObject {
        require(args.length() == 1 && args.has("steps")) { "remote_adb_batch_arguments_invalid" }
        val raw = args.optJSONArray("steps") ?: throw IllegalArgumentException("remote_adb_batch_steps_invalid")
        require(raw.length() in 1..REMOTE_ADB_MAX_BATCH_STEPS) { "remote_adb_batch_size_invalid" }
        val steps = (0 until raw.length()).map { parseStep(raw.getJSONObject(it)) }
        val result = RemoteAdbRuntime.get(context).executeBatch(steps)
        val receipts = JSONArray()
        result.receipts.forEach { receipt ->
            val value = JSONObject()
                .put("index", receipt.index)
                .put("action", receipt.action)
                .put("status", receipt.status)
                .put("package_name", receipt.packageName ?: JSONObject.NULL)
                .put("tree_sha256", receipt.treeSha256 ?: JSONObject.NULL)
                .put("failure_code", receipt.failureCode ?: JSONObject.NULL)
                .put("elapsed_ms", receipt.elapsedMs)
                .put("screenshot_base64", receipt.screenshotBase64 ?: JSONObject.NULL)
                .put("screenshot_mime_type", receipt.screenshotMimeType ?: JSONObject.NULL)
                .put("screenshot_width", receipt.screenshotWidth ?: JSONObject.NULL)
                .put("screenshot_height", receipt.screenshotHeight ?: JSONObject.NULL)
            receipt.uiTree?.let { nodes ->
                val source = RemoteAdbUiSnapshot(
                    packageName = receipt.packageName ?: "unknown",
                    treeSha256 = receipt.treeSha256.orEmpty(),
                    visibleText = emptySet(),
                    nodes = nodes
                )
                val projection = RemoteAdbUiProjection.project(source)
                val controls = JSONArray()
                projection.controls.forEach { control ->
                    controls.put(JSONObject()
                        .put("index", control.index)
                        .put("label", control.label ?: JSONObject.NULL)
                        .put("resource_id", control.resourceId ?: JSONObject.NULL)
                        .put("class", control.className)
                        .put("bounds", JSONArray(control.bounds))
                        .put("clickable", control.clickable)
                        .put("editable", control.editable)
                        .put("scrollable", control.scrollable)
                        .put("enabled", control.enabled)
                        .put("focused", control.focused))
                }
                value.put("ui_tree_mode", projection.mode)
                    .put("ui_node_count", projection.sourceNodeCount)
                    .put("ui_omitted_control_count", projection.omittedControlCount)
                    .put("ui_controls", controls)
            }
            receipts.put(value)
        }
        return JSONObject()
            .put("status", result.status)
            .put("completed_steps", result.completedSteps)
            .put("failed_step_index", result.failedStepIndex ?: JSONObject.NULL)
            .put("receipts", receipts)
    }

    internal fun parseStep(value: JSONObject): RemoteAdbStep {
        val kind = value.optString("kind")
        fun exactKeys(vararg keys: String) {
            val expected = keys.toSet()
            val actual = value.keys().asSequence().toSet()
            require(actual == expected) { "remote_adb_step_arguments_invalid" }
        }
        fun string(key: String): String {
            val item = value.opt(key)
            require(item is String) { "remote_adb_step_arguments_invalid" }
            return item
        }
        fun integer(key: String): Int {
            val item = value.opt(key)
            require(item is Number) { "remote_adb_step_arguments_invalid" }
            val number = item.toDouble()
            require(number.isFinite() && number % 1.0 == 0.0 &&
                number >= Int.MIN_VALUE && number <= Int.MAX_VALUE) {
                "remote_adb_step_arguments_invalid"
            }
            return number.toInt()
        }
        fun optionalString(key: String): String? =
            if (!value.has(key)) null else string(key)
        fun optionalInteger(key: String): Int? =
            if (!value.has(key)) null else integer(key)
        return when (kind) {
            "snapshot" -> { exactKeys("kind"); RemoteAdbStep.Snapshot }
            "launch_app" -> {
                exactKeys("kind", "package_name")
                RemoteAdbStep.LaunchApp(RemoteAdbAppScopePolicy.validate(string("package_name")))
            }
            "screenshot" -> { exactKeys("kind"); RemoteAdbStep.Screenshot }
            "termux_type" -> { exactKeys("kind", "text"); RemoteAdbStep.TermuxType(string("text")) }
            "termux_submit" -> { exactKeys("kind"); RemoteAdbStep.TermuxSubmit }
            "open_url" -> {
                exactKeys("kind", "url", "expected_visible_text_after")
                RemoteAdbStep.OpenUrl(string("url"), string("expected_visible_text_after"))
            }
            "tap" -> {
                exactKeys("kind", "x", "y", "expected_tree_sha256", "expected_visible_text_after")
                RemoteAdbStep.Tap(integer("x"), integer("y"), string("expected_tree_sha256"),
                    string("expected_visible_text_after"))
            }
            "tap_node" -> {
                exactKeys("kind", "index", "expected_tree_sha256", "expected_visible_text_after")
                RemoteAdbStep.TapNode(integer("index"), string("expected_tree_sha256"),
                    string("expected_visible_text_after"))
            }
            "tap_label" -> {
                if (value.has("expected_visible_text_after")) {
                    exactKeys("kind", "label", "expected_visible_text_after")
                } else {
                    exactKeys("kind", "label")
                }
                RemoteAdbStep.TapLabel(string("label"), optionalString("expected_visible_text_after"))
            }
            "type" -> {
                exactKeys("kind", "text", "expected_tree_sha256", "expected_focused_input_length_after")
                RemoteAdbStep.Type(string("text"), string("expected_tree_sha256"),
                    integer("expected_focused_input_length_after"))
            }
            "type_focused" -> {
                if (value.has("expected_focused_input_length_after")) {
                    exactKeys("kind", "text", "expected_focused_input_length_after")
                } else {
                    exactKeys("kind", "text")
                }
                RemoteAdbStep.TypeFocused(string("text"), optionalInteger("expected_focused_input_length_after"))
            }
            "scroll_auto" -> {
                if (value.has("duration_ms")) exactKeys("kind", "direction", "duration_ms")
                else exactKeys("kind", "direction")
                RemoteAdbStep.ScrollAuto(string("direction"), optionalInteger("duration_ms") ?: 350)
            }
            "swipe_auto" -> {
                if (value.has("duration_ms")) exactKeys("kind", "direction", "duration_ms")
                else exactKeys("kind", "direction")
                RemoteAdbStep.SwipeAuto(string("direction"), optionalInteger("duration_ms") ?: 350)
            }
            "scroll" -> {
                exactKeys("kind", "index", "direction", "duration_ms", "expected_tree_sha256",
                    "expected_visible_text_after")
                RemoteAdbStep.Scroll(integer("index"), string("direction"), integer("duration_ms"),
                    string("expected_tree_sha256"), string("expected_visible_text_after"))
            }
            "swipe" -> {
                exactKeys("kind", "start_x", "start_y", "end_x", "end_y", "duration_ms",
                    "expected_tree_sha256", "expected_visible_text_after")
                RemoteAdbStep.Swipe(integer("start_x"), integer("start_y"), integer("end_x"),
                    integer("end_y"), integer("duration_ms"), string("expected_tree_sha256"),
                    string("expected_visible_text_after"))
            }
            "back" -> {
                if (value.has("expected_tree_sha256") || value.has("expected_visible_text_after")) {
                    exactKeys("kind", "expected_tree_sha256", "expected_visible_text_after")
                } else {
                    exactKeys("kind")
                }
                RemoteAdbStep.Back(
                    optionalString("expected_tree_sha256"),
                    optionalString("expected_visible_text_after")
                )
            }
            else -> throw IllegalArgumentException("remote_adb_step_kind_invalid")
        }
    }
}
