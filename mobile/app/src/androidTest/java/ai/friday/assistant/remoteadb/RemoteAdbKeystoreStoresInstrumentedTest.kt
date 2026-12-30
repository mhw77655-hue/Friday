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

}
