package ai.friday.assistant.remotecontrol

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTabletBatchExecutorTest {
    private class FakeClock(var now: Long = 100L) : RemoteTabletBatchExecutor.Clock {
        override fun elapsedRealtime(): Long = now
    }

    private class FakePort(
        private val clock: FakeClock,
        private val failVerificationAt: Int? = null
    ) : RemoteTabletBatchExecutor.Port {
        val executed = mutableListOf<RemoteTabletActionPolicy.Kind>()
        val verified = mutableListOf<RemoteTabletActionPolicy.Kind>()
        var observationsAfterMutation = 0

        override suspend fun execute(step: RemoteTabletActionPolicy.Step): RemoteTabletBatchExecutor.Execution {
            executed += step.kind
            clock.now += 1
            return RemoteTabletBatchExecutor.Execution(true, "accepted")
        }

        override suspend fun verify(
            step: RemoteTabletActionPolicy.Step,
            execution: RemoteTabletBatchExecutor.Execution
        ): RemoteTabletBatchExecutor.Verification {
            verified += step.kind
            val satisfied = failVerificationAt != verified.size
            clock.now += 1
            return RemoteTabletBatchExecutor.Verification(
                satisfied, if (satisfied) "postcondition satisfied" else "postcondition missing",
                if (satisfied) "evidence://${verified.size}" else null
            )
        }

        override suspend fun observeAfterMutation() {
            observationsAfterMutation++
            clock.now += 1
        }
    }

    @Test fun executesSequentiallyAndVerifiesEveryStep() = runBlocking {
        val clock = FakeClock()
        val port = FakePort(clock)
        val receipt = RemoteTabletBatchExecutor(clock).execute(
            listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.SNAPSHOT),
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TAP, x = 10, y = 20),
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.UI_TREE)
            ), port
        )
        assertTrue(receipt.complete)
        assertEquals(3, receipt.receipts.size)
        assertTrue(receipt.receipts.all { it.verified })
        assertEquals(1, port.observationsAfterMutation)
    }

    @Test fun stopsAtFirstFailedPostcondition() = runBlocking {
        val clock = FakeClock()
        val port = FakePort(clock, failVerificationAt = 2)
        val receipt = RemoteTabletBatchExecutor(clock).execute(
            listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TAP, x = 10, y = 20),
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TYPE, text = "hello"),
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.BACK)
            ), port
        )
        assertFalse(receipt.complete)
        assertEquals("remote_postcondition_failed", receipt.failureCode)
        assertEquals(2, port.executed.size)
        assertEquals(2, receipt.receipts.size)
    }

    @Test fun rejectsBatchThatExceedsActionPolicyBeforeCallingPort() = runBlocking {
        val clock = FakeClock()
        val port = FakePort(clock)
        val oversized = List(33) { RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.BACK) }
        val error = runCatching { RemoteTabletBatchExecutor(clock).execute(oversized, port) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(port.executed.isEmpty())
    }

    @Test fun enforcesGlobalDeadlineAndDoesNotContinue() = runBlocking {
        val clock = FakeClock()
        val port = object : RemoteTabletBatchExecutor.Port {
            var calls = 0
            override suspend fun execute(step: RemoteTabletActionPolicy.Step): RemoteTabletBatchExecutor.Execution {
                calls++
                clock.now = 500L
                return RemoteTabletBatchExecutor.Execution(true, "accepted")
            }
            override suspend fun verify(
                step: RemoteTabletActionPolicy.Step,
                execution: RemoteTabletBatchExecutor.Execution
            ) = RemoteTabletBatchExecutor.Verification(true, "ok")
            override suspend fun observeAfterMutation() {}
        }
        val receipt = RemoteTabletBatchExecutor(clock, maxBatchDurationMs = 100L).execute(
            listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.SNAPSHOT),
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.BACK)
            ), port
        )
        assertFalse(receipt.complete)
        assertEquals("remote_batch_deadline_exceeded", receipt.failureCode)
        assertEquals(1, port.calls)
    }

    @Test fun refusesSuccessWithoutEvidenceReference() = runBlocking {
        val clock = FakeClock()
        val port = object : RemoteTabletBatchExecutor.Port {
            override suspend fun execute(step: RemoteTabletActionPolicy.Step) =
                RemoteTabletBatchExecutor.Execution(true, "command accepted")
            override suspend fun verify(
                step: RemoteTabletActionPolicy.Step,
                execution: RemoteTabletBatchExecutor.Execution
            ) = RemoteTabletBatchExecutor.Verification(true, "claimed verified", null)
            override suspend fun observeAfterMutation() {}
        }
        val receipt = RemoteTabletBatchExecutor(clock).execute(
            listOf(RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.SNAPSHOT)), port
        )
        assertFalse(receipt.complete)
        assertFalse(receipt.receipts.single().verified)
        assertEquals("remote_postcondition_failed", receipt.failureCode)
    }


    @Test fun enforcesTimeoutWhileTransportActionIsStillBlockedAndMarksOutcomeUnknown() = runBlocking {
        val clock = FakeClock()
        val port = object : RemoteTabletBatchExecutor.Port {
            override suspend fun execute(step: RemoteTabletActionPolicy.Step): RemoteTabletBatchExecutor.Execution {
                kotlinx.coroutines.delay(250)
                return RemoteTabletBatchExecutor.Execution(true, "late")
            }
            override suspend fun verify(
                step: RemoteTabletActionPolicy.Step,
                execution: RemoteTabletBatchExecutor.Execution
            ) = RemoteTabletBatchExecutor.Verification(true, "ok", "evidence://late")
            override suspend fun observeAfterMutation() {}
        }
        val receipt = RemoteTabletBatchExecutor(clock, maxBatchDurationMs = 20L).execute(
            listOf(RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TAP, x = 1, y = 1)), port
        )
        assertFalse(receipt.complete)
        assertEquals("remote_batch_deadline_exceeded", receipt.failureCode)
        assertTrue(receipt.receipts.single().outcomeUnknown)
        assertFalse(receipt.receipts.single().verified)
    }

    @Test fun enforcesTimeoutDuringPostMutationObservation() = runBlocking {
        val clock = FakeClock()
        val port = object : RemoteTabletBatchExecutor.Port {
            override suspend fun execute(step: RemoteTabletActionPolicy.Step) =
                RemoteTabletBatchExecutor.Execution(true, "accepted")
            override suspend fun verify(
                step: RemoteTabletActionPolicy.Step,
                execution: RemoteTabletBatchExecutor.Execution
            ) = RemoteTabletBatchExecutor.Verification(true, "ok", "evidence://should-not-run")
            override suspend fun observeAfterMutation() {
                kotlinx.coroutines.delay(250)
            }
        }
        val receipt = RemoteTabletBatchExecutor(clock, maxBatchDurationMs = 20L).execute(
            listOf(RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TAP, x = 1, y = 1)), port
        )
        assertFalse(receipt.complete)
        assertEquals("remote_batch_deadline_exceeded", receipt.failureCode)
        assertTrue(receipt.receipts.single().executed)
        assertTrue(receipt.receipts.single().outcomeUnknown)
        assertFalse(receipt.receipts.single().verified)
    }


    @Test fun executorUsesItsOwnerApprovedPackageSnapshot() = runBlocking {
        val clock = FakeClock()
        val mutableAllowlist = mutableSetOf("com.android.chrome")
        val port = FakePort(clock)
        val executor = RemoteTabletBatchExecutor(clock, allowedPackages = mutableAllowlist)
        mutableAllowlist.clear()
        val receipt = executor.execute(
            listOf(RemoteTabletActionPolicy.Step(
                RemoteTabletActionPolicy.Kind.OPEN_APP, packageName = "com.android.chrome"
            )), port
        )
        assertTrue(receipt.complete)
        assertEquals(listOf(RemoteTabletActionPolicy.Kind.OPEN_APP), port.executed)
    }

    @Test fun executorRejectsAppLaunchWhenNoOwnerAllowlistWasConfigured() = runBlocking {
        val clock = FakeClock()
        val port = FakePort(clock)
        val error = runCatching {
            RemoteTabletBatchExecutor(clock).execute(
                listOf(RemoteTabletActionPolicy.Step(
                    RemoteTabletActionPolicy.Kind.OPEN_APP, packageName = "com.android.chrome"
                )), port
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(port.executed.isEmpty())
    }


    @Test fun enforcesTimeoutDuringPostconditionVerification() = runBlocking {
        val clock = FakeClock()
        val port = object : RemoteTabletBatchExecutor.Port {
            override suspend fun execute(step: RemoteTabletActionPolicy.Step) =
                RemoteTabletBatchExecutor.Execution(true, "accepted")
            override suspend fun verify(
                step: RemoteTabletActionPolicy.Step,
                execution: RemoteTabletBatchExecutor.Execution
            ): RemoteTabletBatchExecutor.Verification {
                kotlinx.coroutines.delay(250)
                return RemoteTabletBatchExecutor.Verification(true, "late", "evidence://late")
            }
            override suspend fun observeAfterMutation() {}
        }
        val receipt = RemoteTabletBatchExecutor(clock, maxBatchDurationMs = 20L).execute(
            listOf(RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.SNAPSHOT)), port
        )
        assertFalse(receipt.complete)
        assertEquals("remote_batch_deadline_exceeded", receipt.failureCode)
        assertTrue(receipt.receipts.single().outcomeUnknown)
        assertFalse(receipt.receipts.single().verified)
    }

}
