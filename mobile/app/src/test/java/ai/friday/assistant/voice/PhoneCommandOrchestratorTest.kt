package ai.friday.assistant.voice

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneCommandOrchestratorTest {
    private fun router(
        execute: suspend (PhoneControlCommand) -> PhoneControlResult,
        nowMs: () -> Long = { System.currentTimeMillis() },
        confirmationWindowMs: Long = 15_000L
    ) = PhoneCommandOrchestrator(
        decisionTool = { FridayPhoneDecisionTool() },
        execute = execute,
        nowMs = nowMs,
        confirmationWindowMs = confirmationWindowMs
    )

    @Test fun `recognized low risk command executes locally`() = runBlocking {
        var executions = 0
        val result = router({ executions++; PhoneControlResult.Success }).handle("go home")
        assertTrue(result is PhoneCommandOrchestrator.Outcome.ActionResult)
        assertEquals(1, executions)
    }

    @Test fun `arbitrary screen tap requires confirmation before execution`() = runBlocking {
        var executions = 0
        val commandRouter = router(execute = { executions++; PhoneControlResult.Success })
        val result = commandRouter.handle("tap Continue")
        assertTrue(result is PhoneCommandOrchestrator.Outcome.ConfirmationNeeded)
        assertEquals(0, executions)
        assertTrue(commandRouter.hasPendingConfirmation())
    }

    @Test fun `model planned action uses the same local confirmation gate`() = runBlocking {
        var executions = 0
        val commandRouter = router(execute = { executions++; PhoneControlResult.Success })
        val planned = commandRouter.handlePlanned("Please tap Send", PhoneControlCommand.TapText("Send"))
        assertTrue(planned is PhoneCommandOrchestrator.Outcome.ConfirmationNeeded)
        assertEquals(0, executions)
        val confirmed = commandRouter.handle("yes")
        assertTrue(confirmed is PhoneCommandOrchestrator.Outcome.ActionResult)
        assertEquals(1, executions)
    }

    @Test fun `confirmation is one shot and executes only after explicit yes`() = runBlocking {
        var executions = 0
        val commandRouter = router(execute = { executions++; PhoneControlResult.Success })
        commandRouter.handle("tap Send")
        val confirmed = commandRouter.handle("yes")
        assertTrue(confirmed is PhoneCommandOrchestrator.Outcome.ActionResult)
        assertEquals(1, executions)
        assertFalse(commandRouter.hasPendingConfirmation())
        assertNull(commandRouter.handle("yes"))
        assertEquals(1, executions)
    }

    @Test fun `cancel clears pending command without executing it`() = runBlocking {
        var executions = 0
        val commandRouter = router(execute = { executions++; PhoneControlResult.Success })
        commandRouter.handle("tap Send")
        val cancelled = commandRouter.handle("cancel")
        assertEquals(PhoneCommandOrchestrator.Outcome.Cancelled, cancelled)
        assertEquals(0, executions)
        assertFalse(commandRouter.hasPendingConfirmation())
    }

    @Test fun `unrelated utterance invalidates pending confirmation`() = runBlocking {
        var executions = 0
        val commandRouter = router(execute = { executions++; PhoneControlResult.Success })
        commandRouter.handle("tap Send")
        assertNull(commandRouter.handle("what time is it"))
        assertNull(commandRouter.handle("yes"))
        assertEquals(0, executions)
    }

    @Test fun `expired confirmation cannot authorize a later yes`() = runBlocking {
        var now = 100L
        var executions = 0
        val commandRouter = router(
            execute = { executions++; PhoneControlResult.Success },
            nowMs = { now },
            confirmationWindowMs = 500L
        )
        commandRouter.handle("tap Confirm")
        now = 601L
        assertFalse(commandRouter.hasPendingConfirmation())
        assertNull(commandRouter.handle("yes"))
        assertEquals(0, executions)
    }

    @Test fun `overlapping voice commands are serialized`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val commandRouter = router(execute = {
            started.complete(Unit)
            release.await()
            PhoneControlResult.Success
        })
        val first = async { commandRouter.handle("go home") }
        started.await()
        val second = commandRouter.handle("go back")
        assertTrue(second is PhoneCommandOrchestrator.Outcome.Unavailable)
        release.complete(Unit)
        assertTrue(first.await() is PhoneCommandOrchestrator.Outcome.ActionResult)
    }

    @Test fun `Android execution exception becomes a contained unavailable result`() = runBlocking {
        val commandRouter = router(execute = { throw IllegalStateException("platform bridge failure") })
        val result = commandRouter.handle("go home")
        assertTrue(result is PhoneCommandOrchestrator.Outcome.ActionResult)
        assertTrue((result as PhoneCommandOrchestrator.Outcome.ActionResult).result is PhoneControlResult.Unavailable)
    }
}
