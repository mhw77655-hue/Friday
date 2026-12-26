package ai.friday.assistant.remoteadb

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbEndpointStoreInstrumentedTest {
    @Test
    fun endpointSurvivesStoreRecreationWithoutPersistingPairingCode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_remote_adb_connection", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            RemoteAdbEndpointStore(context).save("192.168.1.42", 37123)

            val restored = RemoteAdbEndpointStore(context).read()
            assertEquals(RemoteAdbSavedEndpoint("192.168.1.42", 37123), restored)
            assertEquals(setOf("host", "connect_port"), preferences.all.keys)
            assertFalse(preferences.contains("pairing_code"))
            assertFalse(preferences.contains("pairing_code_hash"))
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun invalidSavedEndpointIsNotReturned() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("friday_remote_adb_connection", Context.MODE_PRIVATE)
        preferences.edit().clear().putString("host", "8.8.8.8").putInt("connect_port", 37123).commit()
        try {
            assertNull(RemoteAdbEndpointStore(context).read())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun savingPublicHostsAndLegacyAdbPortIsRejected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = RemoteAdbEndpointStore(context)
        assertThrows(IllegalArgumentException::class.java) { store.save("8.8.8.8", 37123) }
        assertThrows(IllegalArgumentException::class.java) { store.save("192.168.1.42", 5555) }
    }
}
