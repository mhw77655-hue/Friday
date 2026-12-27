package ai.friday.assistant.remoteadb

import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbClaudeOperationsTest {
    @Test
    fun parsesOnlyTheTypedSnapshotAndScreenshotSteps() {
        assertEquals(
            RemoteAdbStep.Snapshot,
            RemoteAdbClaudeOperations.parseStep(JSONObject().put("kind", "snapshot"))
        )
        assertEquals(
            RemoteAdbStep.Screenshot,
            RemoteAdbClaudeOperations.parseStep(JSONObject().put("kind", "screenshot"))
        )
    }

    @Test
    fun parsesMutationArgumentsWithoutAcceptingUnknownFields() {
        val tap = RemoteAdbClaudeOperations.parseStep(
            JSONObject()
                .put("kind", "tap")
                .put("x", 10)
                .put("y", 20)
                .put("expected_tree_sha256", "a".repeat(64))
                .put("expected_visible_text_after", "Continue")
        )
        assertEquals(
            RemoteAdbStep.Tap(10, 20, "a".repeat(64), "Continue"),
            tap
        )
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "tap").put("x", 10).put("y", 20)
                    .put("expected_tree_sha256", "a".repeat(64))
                    .put("expected_visible_text_after", "Continue")
                    .put("shell", "input tap 10 20")
            )
        }
    }

    @Test
    fun parsesAppLaunchOnlyForAValidPackageName() {
        assertEquals(
            RemoteAdbStep.LaunchApp("com.example.notes"),
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "launch_app").put("package_name", "com.example.notes")
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "launch_app").put("package_name", "com.example.notes;id")
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "launch_app").put("package_name", "com.android.systemui")
            )
        }
    }

    @Test
    fun rejectsRawShellAndUnknownActionKinds() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "shell").put("command", "input tap 1 2")
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(JSONObject().put("kind", "app_list"))
        }
    }

    @Test
    fun rejectsNonIntegerAndStringCoordinates() {
        val value = JSONObject()
            .put("kind", "tap")
            .put("x", "10")
            .put("y", 20)
            .put("expected_tree_sha256", "a".repeat(64))
            .put("expected_visible_text_after", "Continue")
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(value)
        }
    }
    @Test
    fun compactProjectionKeepsActionableControlsAndNeverExportsPasswordNodes() {
        val snapshot = RemoteAdbUiSnapshot(
            packageName = "com.android.chrome",
            treeSha256 = "a".repeat(64),
            visibleText = setOf("Continue"),
            nodes = listOf(
                RemoteAdbUiNode(0, "android.widget.TextView", text = "Static heading",
                    left = 0, top = 0, right = 300, bottom = 40),
                RemoteAdbUiNode(1, "android.widget.Button", text = "Continue",
                    left = 10, top = 50, right = 180, bottom = 110, clickable = true),
                RemoteAdbUiNode(2, "android.widget.EditText", text = null,
                    left = 10, top = 120, right = 280, bottom = 170, editable = true, focused = true),
                RemoteAdbUiNode(3, "android.widget.EditText", text = "do-not-export",
                    left = 10, top = 180, right = 280, bottom = 230, editable = true, password = true)
            )
        )
        val projected = RemoteAdbUiProjection.project(snapshot)
        assertEquals(4, projected.sourceNodeCount)
        assertEquals(2, projected.controls.size)
        assertEquals("Continue", projected.controls[0].label)
        assertEquals(1, projected.controls[0].index)
        assertEquals(true, projected.controls[1].editable)
        assertEquals(true, projected.controls[1].focused)
        assertEquals("actionable_compact", projected.mode)
        assertEquals(0, projected.omittedControlCount)
        assertEquals(false, projected.controls.any { it.label == "do-not-export" })
    }

    @Test
    fun compactProjectionFallsBackFromBlankAccessibilityLabelsToTextAndResourceId() {
        val snapshot = RemoteAdbUiSnapshot(
            packageName = "com.android.chrome",
            treeSha256 = "d".repeat(64),
            visibleText = emptySet(),
            nodes = listOf(
                RemoteAdbUiNode(
                    index = 1, className = "android.widget.Button",
                    resourceId = "com.android.chrome:id/continue",
                    text = "Continue", contentDescription = "",
                    left = 0, top = 0, right = 100, bottom = 40, clickable = true
                ),
                RemoteAdbUiNode(
                    index = 2, className = "android.widget.EditText",
                    resourceId = "com.android.chrome:id/url_bar",
                    text = "", contentDescription = "",
                    left = 0, top = 50, right = 200, bottom = 90, editable = true
                )
            )
        )
        val controls = RemoteAdbUiProjection.project(snapshot).controls
        assertEquals("Continue", controls[0].label)
        assertEquals("com.android.chrome:id/url_bar", controls[1].label)
    }

    @Test
    fun compactProjectionBoundsTheControlListAndReportsOmissions() {
        val nodes = (0..(RemoteAdbUiProjection.MAX_CONTROLS + 5)).map { index ->
            RemoteAdbUiNode(
                index = index,
                className = "android.widget.Button",
                text = "Button $index",
                left = 0, top = index, right = 100, bottom = index + 20,
                clickable = true
            )
        }
        val projected = RemoteAdbUiProjection.project(
            RemoteAdbUiSnapshot("com.android.chrome", "b".repeat(64), emptySet(), nodes = nodes)
        )
        assertEquals(RemoteAdbUiProjection.MAX_CONTROLS, projected.controls.size)
        assertEquals(6, projected.omittedControlCount)
    }

    @Test
    fun actionableProjectionUsesLessPayloadThanFullHierarchyForTypicalSettingsTree() {
        val nodes = (0 until 60).map { index ->
            val actionable = index % 10 == 0
            RemoteAdbUiNode(
                index = index,
                className = if (actionable) "android.widget.Button" else "android.widget.TextView",
                resourceId = "ai.friday.assistant:id/control_$index",
                text = if (actionable) "Action $index" else "Decorative descriptive text for row $index",
                contentDescription = null,
                left = 0, top = index * 24, right = 400, bottom = index * 24 + 24,
                clickable = actionable,
                editable = false,
                enabled = true,
                scrollable = false,
                focused = false,
                password = false
            )
        }
        val full = JSONArray()
        nodes.forEach { node ->
            full.put(JSONObject()
                .put("index", node.index)
                .put("class_name", node.className)
                .put("resource_id", node.resourceId)
                .put("text", node.text)
                .put("content_description", JSONObject.NULL)
                .put("left", node.left).put("top", node.top)
                .put("right", node.right).put("bottom", node.bottom)
                .put("clickable", node.clickable).put("editable", node.editable)
                .put("enabled", node.enabled).put("scrollable", node.scrollable)
                .put("focused", node.focused).put("password", node.password))
        }
        val compact = JSONArray()
        RemoteAdbUiProjection.project(
            RemoteAdbUiSnapshot("com.android.chrome", "c".repeat(64), emptySet(), nodes = nodes)
        ).controls.forEach { control ->
            compact.put(JSONObject()
                .put("index", control.index)
                .put("label", control.label)
                .put("resource_id", control.resourceId)
                .put("class", control.className)
                .put("bounds", JSONArray(control.bounds))
                .put("clickable", control.clickable)
                .put("editable", control.editable)
                .put("scrollable", control.scrollable)
                .put("enabled", control.enabled)
                .put("focused", control.focused))
        }
        val fullBytes = full.toString().toByteArray(Charsets.UTF_8).size
        val compactBytes = compact.toString().toByteArray(Charsets.UTF_8).size
        assertEquals(6, compact.length())
        assertTrue(compactBytes < fullBytes * 0.70)
    }

    @Test
    fun parsesHierarchyIndexTapWithoutAcceptingCoordinateOrShellOverrides() {
        val expected = RemoteAdbStep.TapNode(7, "b".repeat(64), "Continue")
        assertEquals(
            expected,
            RemoteAdbClaudeOperations.parseStep(
                JSONObject()
                    .put("kind", "tap_node")
                    .put("index", 7)
                    .put("expected_tree_sha256", "b".repeat(64))
                    .put("expected_visible_text_after", "Continue")
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject()
                    .put("kind", "tap_node")
                    .put("index", 7)
                    .put("expected_tree_sha256", "b".repeat(64))
                    .put("expected_visible_text_after", "Continue")
                    .put("x", 50)
            )
        }
    }

}
