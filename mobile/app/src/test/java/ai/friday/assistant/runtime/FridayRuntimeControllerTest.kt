package ai.friday.assistant.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayRuntimeControllerTest {

    @Test
    fun `owner enabled keep alive holds the foreground service`() {
        assertTrue(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = true,
                inspectionEnabled = false,
                tunnelEnabled = false
            )
        )
    }

    @Test
    fun `owner enabled live inspection holds the foreground service without microphone consent`() {
        assertTrue(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = false,
                inspectionEnabled = true,
                tunnelEnabled = false
            )
        )
    }

    @Test
    fun `owner enabled direct tunnel holds the foreground service`() {
        assertTrue(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = false,
                inspectionEnabled = false,
                tunnelEnabled = true
            )
        )
    }

    @Test
    fun `disabling every persistent owner releases the foreground service`() {
        assertFalse(
            FridayRuntimeController.shouldKeepServiceAlive(
                ownerKeepAlive = false,
                inspectionEnabled = false,
                tunnelEnabled = false
            )
        )
    }
}
