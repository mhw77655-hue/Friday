package ai.friday.assistant.livecontrol

import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class FridayVirtualScreenRuntimeTest {
    @Test
    fun `idle stop triggers exactly at the configured elapsed time boundary`() {
        assertFalse(hasVirtualScreenIdleExpired(1_000L, 1_000L, 60_000L))
        assertFalse(hasVirtualScreenIdleExpired(1_000L, 60_999L, 60_000L))
        assertTrue(hasVirtualScreenIdleExpired(1_000L, 61_000L, 60_000L))
    }

    @Test
    fun `monotonic clock moving backwards never expires a session`() {
        assertFalse(hasVirtualScreenIdleExpired(5_000L, 4_999L, 1_000L))
    }
}
