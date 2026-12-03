package ai.friday.assistant.operations

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagedOperationControllerTest {
    @Test
    fun successRequiresIndependentVerificationAndCommit() = runBlocking {
        val controller = ManagedOperationController()
        val result = controller.execute("model.import", "fixture-1") {
            stage("COPYING")
            reportProgress(8L, 8L)
            verify("fixture digest mismatch") { true }
            commit { }
            "installed"
        }

        assertEquals("installed", result)
        assertEquals(ManagedOperationPhase.SUCCEEDED, controller.state.value.phase)
        assertFalse(controller.state.value.isActive)
        assertEquals(8L, controller.state.value.completedUnits)
    }

    @Test
    fun failedPostconditionNeverRunsCommit() = runBlocking {
        val controller = ManagedOperationController()
        var committed = false

        try {
            controller.execute("model.import", "fixture-2") {
                verify("digest mismatch") { false }
                commit { committed = true }
            }
            throw AssertionError("A failed postcondition must fail the operation.")
        } catch (expected: OperationVerificationException) {
            assertEquals("digest mismatch", expected.message)
        }

        assertFalse(committed)
        assertEquals(ManagedOperationPhase.FAILED, controller.state.value.phase)
        assertEquals("OperationVerificationException", controller.state.value.errorCode)
    }

    @Test
    fun commitCannotRunBeforeVerification() = runBlocking {
        val controller = ManagedOperationController()
        try {
            controller.execute("memory.write", "fixture-3") {
                commit { }
            }
            throw AssertionError("Commit without verification must fail.")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("postcondition"))
        }
        assertEquals(ManagedOperationPhase.FAILED, controller.state.value.phase)
    }

    @Test
    fun concurrentOperationIsRejectedInsteadOfRacingSharedState() = runBlocking {
        val controller = ManagedOperationController()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async {
            controller.execute("model.import", "first") {
                entered.complete(Unit)
                release.await()
                verify("first operation postcondition failed") { true }
                commit { }
            }
        }

        entered.await()
        try {
            controller.execute("model.import", "second") {
                verify("should not run") { true }
                commit { }
            }
            throw AssertionError("A concurrent operation must be rejected.")
        } catch (expected: OperationAlreadyRunningException) {
            // The first operation retains exclusive ownership.
        } finally {
            release.complete(Unit)
        }

        first.await()
        assertEquals(ManagedOperationPhase.SUCCEEDED, controller.state.value.phase)
        assertEquals("first", controller.state.value.operationId)
    }
}
