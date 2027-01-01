package ai.friday.assistant.runtime

import ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayRuntimeControllerTest {

    @Test
    fun `owner keep alive selects Android minimum Builder reconciliation interval`() {
        assertEquals(15L, ObjectiveExecutionWorker.periodicIntervalMinutes(ownerKeepAliveEnabled = true))
        assertEquals(360L, ObjectiveExecutionWorker.periodicIntervalMinutes(ownerKeepAliveEnabled = false))
    }

    @Test
    fun `owner enabled keep alive holds the foreground service`() {
        assertTrue(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = true,
                liveControlEnabled = false
            )
        )
    }

    @Test
    fun `owner enabled live control holds the foreground service without microphone consent`() {
        assertTrue(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = false,
                liveControlEnabled = true
            )
        )
    }

    @Test
    fun `disabling every persistent owner releases the foreground service`() {
        assertFalse(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = false,
                liveControlEnabled = false
            )
        )
    }
    @Test
    fun `core reconnect preserves microphone only when owner keep alive and existing microphone ownership remain valid`() {
        assertTrue(
            FridayRuntimeController.shouldPreserveMicrophoneForCoreRequest(
                ownerKeepAlive = true,
                microphoneAlreadyOwned = true,
                microphonePermissionGranted = true
            )
        )
    }

    @Test
    fun `external connection cannot keep microphone running after owner disables keep alive`() {
        assertFalse(
            FridayRuntimeController.shouldPreserveMicrophoneForCoreRequest(
                ownerKeepAlive = false,
                microphoneAlreadyOwned = true,
                microphonePermissionGranted = true
            )
        )
    }

    @Test
    fun `core-only external connection never starts microphone without prior microphone ownership`() {
        assertFalse(
            FridayRuntimeController.shouldPreserveMicrophoneForCoreRequest(
                ownerKeepAlive = true,
                microphoneAlreadyOwned = false,
                microphonePermissionGranted = true
            )
        )
    }

    @Test
    fun `core reconnect stops microphone when its permission is no longer granted`() {
        assertFalse(
            FridayRuntimeController.shouldPreserveMicrophoneForCoreRequest(
                ownerKeepAlive = true,
                microphoneAlreadyOwned = true,
                microphonePermissionGranted = false
            )
        )
    }

}
