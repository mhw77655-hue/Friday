package ai.friday.assistant.remoteadb

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteAdbBatchExecutorTest {
    private class FakeTransport : RemoteAdbTransport {
        val events = mutableListOf<String>()
        var current = snapshot("a", emptySet())
        var nextAfterTap: RemoteAdbUiSnapshot? = null
        var nextAfterType: RemoteAdbUiSnapshot? = null
        var failTap = false

        override suspend fun snapshot(): RemoteAdbUiSnapshot {
            events += "snapshot"
            return current
        }

        override suspend fun screenshot(): ByteArray {
            events += "screenshot"
            return byteArrayOf(1, 2, 3)
        }

        override suspend fun tap(x: Int, y: Int) {
            events += "tap:$x,$y"
            if (!failTap) nextAfterTap?.let { current = it }
        }

        override suspend fun type(text: String) {
            events += "type:$text"
            nextAfterType?.let { current = it }
        }

        override suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Int) {
            events += "swipe"
            current = snapshot("b", setOf("Scrolled"))
        }

        override suspend fun back() {
            events += "back"
            current = snapshot("c", setOf("Previous screen"))
        }
    }

    @Test fun batchRunsInOrderAndReturnsOnlyAfterAllStepsComplete() = runBlocking {
        val transport = FakeTransport()
        transport.nextAfterTap = snapshot("b", setOf("Prompt"))
        transport.nextAfterType = snapshot("c", setOf("Prompt"), focusedLength = 5)
        val executor = RemoteAdbBatchExecutor(transport)

        val result = executor.execute(listOf(
            RemoteAdbStep.Snapshot,
            RemoteAdbStep.Tap(20, 30, hash("a"), expectedVisibleTextAfter = "Prompt"),
            RemoteAdbStep.Type("hello", hash("b"), expectedFocusedInputLengthAfter = 5)
        ))

        assertEquals("completed", result.status)
        assertEquals(3, result.completedSteps)
        assertNull(result.failedStepIndex)
        assertEquals(listOf(
            "snapshot", "snapshot", "tap:20,30", "snapshot", "snapshot", "type:hello", "snapshot"
        ), transport.events)
    }

    @Test fun stopsAtFirstFailedPostconditionAndDoesNotRunLaterSteps() = runBlocking {
        val transport = FakeTransport().apply { failTap = true }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Tap(1, 2, hash("a"), expectedVisibleTextAfter = "Prompt"),
            RemoteAdbStep.Back(hash("a"), expectedVisibleTextAfter = "Previous screen")
        ))

        assertEquals("failed", result.status)
        assertEquals(0, result.completedSteps)
        assertEquals(0, result.failedStepIndex)
        assertEquals("remote_adb_visible_text_postcondition_failed", result.receipts.last().failureCode)
        assertEquals(0, transport.events.count { it == "back" })
    }

    @Test fun staleTreePreconditionPreventsTheTap() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Tap(1, 2, hash("stale"), expectedVisibleTextAfter = "Prompt")
        ))

        assertEquals("failed", result.status)
        assertEquals("remote_adb_tree_precondition_stale", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("tap:") })
    }

    @Test fun screenshotIsReturnedAsOneShotPayload() = runBlocking {
        val result = RemoteAdbBatchExecutor(FakeTransport()).execute(listOf(RemoteAdbStep.Screenshot))
        assertEquals("completed", result.status)
        assertNotNull(result.receipts.single().screenshotBase64)
    }

    @Test fun batchSizeAndMutationPostconditionsAreRequired() = runBlocking {
        val transport = FakeTransport()
        val tooMany = List(13) { RemoteAdbStep.Snapshot }
        assertEquals("remote_adb_batch_size_invalid",
            RemoteAdbBatchExecutor(transport).execute(tooMany).receipts.single().failureCode)
        assertEquals("remote_adb_postcondition_required",
            RemoteAdbBatchExecutor(transport).execute(listOf(
                RemoteAdbStep.Tap(1, 1, hash("a"))
            )).receipts.single().failureCode)
    }

    private companion object {
        fun hash(value: String): String = value.padEnd(64, '0')
        fun snapshot(
            value: String,
            text: Set<String>,
            focusedLength: Int? = null
        ) = RemoteAdbUiSnapshot("com.android.chrome", hash(value), text, focusedLength)
    }
}
