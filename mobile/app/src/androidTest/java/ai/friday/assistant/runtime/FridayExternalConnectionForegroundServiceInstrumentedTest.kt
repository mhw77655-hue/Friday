package ai.friday.assistant.runtime

import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.MainActivity
import ai.friday.assistant.diagnostics.FridayInspectionRelayRuntime
import ai.friday.assistant.diagnostics.FridayInspectionRelayStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FridayExternalConnectionForegroundServiceInstrumentedTest {

    @Test
    fun ownerEnabledInspectionKeepsMicrophoneFreeForegroundHostAliveAfterAppBackgrounds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_live_inspection", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val scenario = ActivityScenario.launch(MainActivity::class.java)

        try {
            scenario.onActivity { activity ->
                val store = FridayInspectionRelayStore(activity)
                store.saveEnrollment("https://example.invalid")
                FridayInspectionRelayRuntime.enable(activity)

                assertTrue(
                    "an explicit owner-enabled inspection session must start the foreground host",
                    FridayRuntimeController.startForExternalConnection(activity)
                )
            }

            assertTrue(
                "the foreground service should be running after the visible owner action",
                waitUntil(10_000L) { FridayRuntimeController.isServiceRunning(context) }
            )
            assertFalse(
                "inspection-only background hosting must never start microphone capture",
                FridayRuntimeController.isMicrophoneServiceActive(context)
            )

            // Leaving Friday for ChatGPT is the exact lifecycle transition that
            // previously stopped the relay. The owner-enabled foreground host
            // must survive it without requiring the general Keep Friday Alive
            // setting to be enabled.
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            assertTrue(
                "the inspection host must survive Friday entering the background",
                waitUntil(3_000L) { FridayRuntimeController.isServiceRunning(context) }
            )
            assertTrue(
                "the inspection consent lease remains active while the service owns the relay",
                FridayInspectionRelayStore(context).isEnabled()
            )
        } finally {
            runCatching { FridayInspectionRelayRuntime.disable(context) }
            runCatching { FridayRuntimeController.stopIfNoPersistentOwner(context) }
            waitUntil(5_000L) { !FridayRuntimeController.isServiceRunning(context) }
            scenario.close()
            preferences.edit().clear().commit()
        }
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return true
            SystemClock.sleep(100L)
        }
        return condition()
    }
}
