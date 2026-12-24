package ai.friday.assistant.remoteadb

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
    fun rejectsRawShellAndUnknownActionKinds() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(
                JSONObject().put("kind", "shell").put("command", "input tap 1 2")
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbClaudeOperations.parseStep(JSONObject().put("kind", "launch_app"))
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

}
