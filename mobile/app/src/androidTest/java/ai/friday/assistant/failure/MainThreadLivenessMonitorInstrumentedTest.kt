package ai.friday.assistant.failure

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainThreadLivenessMonitorInstrumentedTest {

    /** Named frame makes the deliberately blocked call site observable in the watchdog snapshot. */
    private fun blockMainLooperForWatchdog() {
        Thread.sleep(650)
    }

    @Test
    fun reportsMainLooperStallAndClosesIncidentAfterItResponds() {
        val surface = FailureSurface()
        val monitor = MainThreadLivenessMonitor(
            surface = surface,
            intervalMs = 40,
            timeoutMs = 180,
            mainHandler = Handler(Looper.getMainLooper())
        )
        monitor.start()
        try {
            // Deliberately block only the disposable emulator's UI thread.
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                blockMainLooperForWatchdog()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            assertTrue(
                "watchdog must record a stalled main looper",
                surface.recentFailures.value.any {
                    it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                        it.operation == MainThreadLivenessMonitor.OPERATION
                }
            )
            val stall = surface.recentFailures.value.first {
                it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                    it.operation == MainThreadLivenessMonitor.OPERATION
            }
            val capturedStack = stall.metadata["main_thread_stack_frames"].orEmpty()
            assertTrue(
                "the report must preserve the deliberately blocked source frame; captured=$capturedStack",
                capturedStack.contains("blockMainLooperForWatchdog")
            )
            assertFalse("the captured main-thread stack must not be blank", capturedStack.isBlank())

            // Recovery is asynchronous: the main looper acknowledges the
            // queued heartbeat, then the watchdog scheduler closes the
            // incident on its next tick. Allow a bounded scheduling window
            // rather than assuming the emulator scheduler runs within 160ms.
            val recoveryDeadline = SystemClock.elapsedRealtime() + 2_000L
            while (
                (
                    surface.currentFailures.value.any {
                        it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                            it.operation == MainThreadLivenessMonitor.OPERATION
                    } ||
                    surface.recentRecoveryEvents.value.none {
                        it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                            it.operation == MainThreadLivenessMonitor.OPERATION &&
                            it.result == RecoveryResult.SUCCESS
                    }
                ) &&
                SystemClock.elapsedRealtime() < recoveryDeadline
            ) {
                Thread.sleep(20)
            }

            assertFalse(
                "incident must close after the main looper acknowledges a later heartbeat",
                surface.currentFailures.value.any {
                    it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                        it.operation == MainThreadLivenessMonitor.OPERATION
                }
            )
            assertTrue(
                "recovery must be recorded as a successful watchdog recovery",
                surface.recentRecoveryEvents.value.any {
                    it.subsystem == MainThreadLivenessMonitor.SUBSYSTEM &&
                        it.operation == MainThreadLivenessMonitor.OPERATION &&
                        it.result == RecoveryResult.SUCCESS
                }
            )
        } finally {
            monitor.close()
        }
    }
}
