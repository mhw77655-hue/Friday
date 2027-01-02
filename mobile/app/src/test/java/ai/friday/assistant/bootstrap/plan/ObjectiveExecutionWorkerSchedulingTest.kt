package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Test

class ObjectiveExecutionWorkerSchedulingTest {
    @Test
    fun ownerKeepAliveUsesAndroidMinimumPeriodicCadence() {
        assertEquals(15L, ObjectiveExecutionWorker.periodicIntervalMinutes(ownerKeepAliveEnabled = true))
    }

    @Test
    fun withoutOwnerKeepAliveUsesBatteryFriendlySixHourCadence() {
        assertEquals(360L, ObjectiveExecutionWorker.periodicIntervalMinutes(ownerKeepAliveEnabled = false))
    }
}
