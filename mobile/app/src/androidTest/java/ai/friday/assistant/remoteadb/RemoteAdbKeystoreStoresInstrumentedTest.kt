package ai.friday.assistant.remoteadb

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.flyfishxu.kadb.cert.AndroidKadbPrivateKeyStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbKeystoreStoresInstrumentedTest {
    @Test
    fun certificatePinIsEncryptedPersistentAndWriteOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AndroidRemoteAdbCertificatePinStore(context)
        val deviceId = "test-tab-${System.nanoTime()}"
        val fingerprint = "a".repeat(64)
        try {
            assertTrue(store.putFingerprintIfAbsent(deviceId, fingerprint))
            assertFalse(store.putFingerprintIfAbsent(deviceId, "b".repeat(64)))
            assertEquals(fingerprint, AndroidRemoteAdbCertificatePinStore(context).getFingerprint(deviceId))

            val encrypted = context.getSharedPreferences(
                "friday_remote_adb_pins_v1",
                Context.MODE_PRIVATE
            ).getString("encrypted_pins", null).orEmpty()
            assertFalse(encrypted.contains(fingerprint))
        } finally {
            store.removeFingerprint(deviceId)
        }
    }

    @Test
    fun adbHostPrivateKeyIsEncryptedPersistentAndClearable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AndroidKadbPrivateKeyStore(context)
        val keyMaterial = "test-private-key-material".toByteArray(Charsets.UTF_8)
        try {
            store.writePrivateKeyPemAtomic(keyMaterial)
            assertArrayEquals(keyMaterial, AndroidKadbPrivateKeyStore(context).readPrivateKeyPem())
            val encrypted = context.getSharedPreferences(
                "friday_remote_adb_host_identity_v1",
                Context.MODE_PRIVATE
            ).getString("encrypted_private_key_pem", null).orEmpty()
            assertFalse(encrypted.contains(String(keyMaterial, Charsets.UTF_8)))
        } finally {
            store.clear()
        }
    }
}
