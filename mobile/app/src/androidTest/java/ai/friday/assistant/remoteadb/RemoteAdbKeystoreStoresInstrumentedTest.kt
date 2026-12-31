package ai.friday.assistant.remoteadb

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.flyfishxu.kadb.cert.AndroidKadbPrivateKeyStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

            val preferences = context.getSharedPreferences(
                AndroidRemoteAdbCertificatePinStore.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val encrypted = preferences.getString("encrypted_pins", null).orEmpty()
            assertFalse(encrypted.contains(fingerprint))
            val firstPayload = Base64.decode(encrypted, Base64.NO_WRAP)
            assertEquals(12, firstPayload.copyOfRange(0, 12).size)
            assertTrue(store.removeFingerprint(deviceId))
            assertTrue(store.putFingerprintIfAbsent(deviceId, fingerprint))
            val reencrypted = preferences.getString("encrypted_pins", null).orEmpty()
            assertNotEquals(encrypted, reencrypted)
            assertEquals(fingerprint, AndroidRemoteAdbCertificatePinStore(context).getFingerprint(deviceId))
        } finally {
            store.removeFingerprint(deviceId)
        }
    }

    @Test
    fun legacyPairingEndpointPinIsNotReusedAsTheTransportCertificatePin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyPreferences = context.getSharedPreferences(
            "friday_remote_adb_pins_v1",
            Context.MODE_PRIVATE
        )
        val transportPreferences = context.getSharedPreferences(
            AndroidRemoteAdbCertificatePinStore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val deviceId = "legacy-tab-${System.nanoTime()}"
        legacyPreferences.edit().putString("encrypted_pins", "legacy-pairing-endpoint-pin").commit()
        transportPreferences.edit().clear().commit()
        try {
            val store = AndroidRemoteAdbCertificatePinStore(context)
            assertEquals(null, store.getFingerprint(deviceId))
            assertEquals(
                null,
                transportPreferences.getString(AndroidRemoteAdbCertificatePinStore.PAYLOAD_KEY, null)
            )
        } finally {
            legacyPreferences.edit().clear().commit()
            transportPreferences.edit().clear().commit()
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
            val preferences = context.getSharedPreferences(
                "friday_remote_adb_host_identity_v1",
                Context.MODE_PRIVATE
            )
            val encrypted = preferences.getString("encrypted_private_key_pem", null).orEmpty()
            assertFalse(encrypted.contains(String(keyMaterial, Charsets.UTF_8)))
            val payload = Base64.decode(encrypted, Base64.NO_WRAP)
            assertEquals(12, payload.copyOfRange(0, 12).size)
            store.writePrivateKeyPemAtomic(keyMaterial)
            val reencrypted = preferences.getString("encrypted_private_key_pem", null).orEmpty()
            assertNotEquals(encrypted, reencrypted)
            assertArrayEquals(keyMaterial, store.readPrivateKeyPem())
        } finally {
            store.clear()
        }
    }
    @Test
    fun pairedHostPublicKeyFingerprintPersistsAndCanBeForgotten() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AndroidRemoteAdbHostIdentityStore(context)
        val fingerprint = "c".repeat(64)
        try {
            store.saveFingerprint(fingerprint)
            assertEquals(fingerprint, AndroidRemoteAdbHostIdentityStore(context).readFingerprint())
            store.clearFingerprint()
            assertEquals(null, AndroidRemoteAdbHostIdentityStore(context).readFingerprint())
        } finally {
            store.clearFingerprint()
        }
    }

    @Test
    fun oldCertificateDerPinNamespaceIsNotReusedAsTheNewPublicKeyPin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val oldPreferences = context.getSharedPreferences(
            "friday_remote_adb_transport_pins_v2",
            Context.MODE_PRIVATE
        )
        oldPreferences.edit().putString("encrypted_pins", "old-certificate-der-pin-payload").commit()
        try {
            val store = AndroidRemoteAdbCertificatePinStore(context)
            assertEquals(null, store.getFingerprint("galaxy-tab-a7"))
            assertEquals("old-certificate-der-pin-payload", oldPreferences.getString("encrypted_pins", null))
        } finally {
            oldPreferences.edit().clear().commit()
        }
    }
}
