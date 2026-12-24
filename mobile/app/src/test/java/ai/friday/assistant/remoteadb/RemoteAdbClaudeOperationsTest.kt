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
