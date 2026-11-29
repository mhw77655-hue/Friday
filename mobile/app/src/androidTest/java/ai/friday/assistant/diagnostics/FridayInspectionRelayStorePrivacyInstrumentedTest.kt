package ai.friday.assistant.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FridayInspectionRelayStorePrivacyInstrumentedTest {
    @Test
    fun pairingDoesNotEnableExternalInspectionAndOwnerCanPauseIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_live_inspection", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val store = FridayInspectionRelayStore(context)
            assertFalse("new installs must start with external inspection off", store.isEnabled())
            assertFalse("task intake must be independently default-off", store.isTaskIntakeEnabled())

            store.saveEnrollment("https://example.invalid")
            assertTrue("pairing metadata may be retained", store.isEnrolled())
            assertFalse("pairing must not silently enable a remote connection", store.isEnabled())

            store.setEnabled(true)
            assertTrue("only the explicit owner action enables the session", store.isEnabled())
            assertFalse("inspection consent must not imply task intake consent", store.isTaskIntakeEnabled())
            store.setTaskIntakeEnabled(true)
            assertTrue("separate owner action enables bounded task proposals", store.isTaskIntakeEnabled())
            assertTrue("consented sessions have a finite expiry", store.remainingSessionMs() in 1L..(15L * 60L * 1000L))

            FridayInspectionRelayStore(context).setEnabled(false)
            assertFalse("pause must persist across store instances", FridayInspectionRelayStore(context).isEnabled())
            assertFalse("pausing inspection also disables task intake", FridayInspectionRelayStore(context).isTaskIntakeEnabled())
            assertTrue("pausing does not require deleting the pairing", FridayInspectionRelayStore(context).isEnrolled())
            FridayInspectionRelayStore(context).setEnabled(true)
            assertFalse("a new inspection session requires fresh task intake consent", FridayInspectionRelayStore(context).isTaskIntakeEnabled())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun inspectionSessionExpiresWithoutAnotherOwnerAction() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_live_inspection", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val store = FridayInspectionRelayStore(context)
            store.saveEnrollment("https://example.invalid")
            store.setEnabled(true)
            preferences.edit().putLong("enabled_until_epoch_ms", System.currentTimeMillis() - 1L).commit()

            assertFalse("expired session must not reconnect after process restart", FridayInspectionRelayStore(context).isEnabled())
            assertFalse("expiry also disables task intake", FridayInspectionRelayStore(context).isTaskIntakeEnabled())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun privacyMigrationTurnsOffPreviouslyEnabledPairedInstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_live_inspection", Context.MODE_PRIVATE)
        preferences.edit().clear()
            .putString("server_url", "https://example.invalid")
            .putBoolean("enrolled", true)
            .putBoolean("enabled", true)
            .commit()
        try {
            val migrated = FridayInspectionRelayStore(context)
            assertTrue("existing pairing is preserved", migrated.isEnrolled())
            assertFalse("old always-on preference is not silently carried forward", migrated.isEnabled())
            assertFalse("migration never enables task intake", migrated.isTaskIntakeEnabled())
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
