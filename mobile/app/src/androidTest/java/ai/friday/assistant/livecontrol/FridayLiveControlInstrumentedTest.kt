package ai.friday.assistant.livecontrol

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Replaces the retired OpenAI tunnel smoke test with on-device Live Control checks. */
@RunWith(AndroidJUnit4::class)
class FridayLiveControlInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences(FridayLiveControlStore.PREFERENCES, Context.MODE_PRIVATE)
    private val legacyRelay get() = context.getSharedPreferences(FridayLiveControlStore.LEGACY_RELAY_PREFERENCES, Context.MODE_PRIVATE)
    private val legacyTunnel get() = context.getSharedPreferences(FridayLiveControlStore.LEGACY_TUNNEL_PREFERENCES, Context.MODE_PRIVATE)

    @Before fun clean() { FridayLiveControlRuntime.stop(context); prefs.edit().clear().commit(); legacyRelay.edit().clear().commit(); legacyTunnel.edit().clear().commit() }
    @After fun cleanAfter() { FridayLiveControlRuntime.stop(context); prefs.edit().clear().commit(); legacyRelay.edit().clear().commit(); legacyTunnel.edit().clear().commit() }

    @Test
    fun grantsDefaultOffAndEngineeringControlNeedsConnectionGrant() {
        val store = FridayLiveControlStore(context)
        assertFalse(store.isEnabled())
        assertFalse("cannot authorize an unpaired phone", store.setEnabled(true))
        store.saveEnrollment("https://example.invalid", "00000000-0000-4000-8000-000000000002")
        assertFalse("pairing alone never authorizes", store.isEnabled())
        assertFalse(store.setEngineeringControlEnabled(true))
        assertTrue(store.setEnabled(true))
        assertTrue(store.setEngineeringControlEnabled(true))
        assertTrue(store.isEngineeringControlEnabled())
        store.setEnabled(false)
        assertFalse("disabling the connection drops the engineering grant", FridayLiveControlStore(context).isEngineeringControlEnabled())
    }

    @Test
    fun migrationKeepsDeviceIdAndOwnerConsentWithoutWideningIt() {
        legacyRelay.edit().putString("server_url", "https://example.invalid").putString("device_id", "11111111-1111-4111-8111-111111111111").putBoolean("enrolled", true).commit()
        legacyTunnel.edit().putBoolean("enabled", true).putBoolean("engineering_control_enabled", false).commit()
        val store = FridayLiveControlStore(context)
        assertTrue(store.isEnrolled())
        assertEquals("11111111-1111-4111-8111-111111111111", store.deviceId())
        assertEquals("https://example.invalid", store.serverUrl())
        assertTrue(store.isEnabled())
        assertFalse("engineering control was not granted and must stay off", store.isEngineeringControlEnabled())
    }

    @Test
    fun runtimeWithoutOwnerGrantNeverStarts() {
        FridayLiveControlStore(context).saveEnrollment("https://example.invalid", "00000000-0000-4000-8000-000000000003")
        assertFalse(FridayLiveControlRuntime.start(context))
        assertFalse(FridayLiveControlRuntime.isRunning(context))
        assertEquals("disabled", FridayLiveControlRuntime.statusCode(context))
    }

    @Test
    fun serverRevocationDetachesTheCachedTransport() {
        val store = FridayLiveControlStore(context)
        store.saveEnrollment("https://127.0.0.1:1", "00000000-0000-4000-8000-000000000005")
        assertTrue(store.setEnabled(true))
        assertTrue(FridayLiveControlRuntime.start(context))
        assertTrue(FridayLiveControlRuntime.hasClientInstance())

        AndroidFridayLiveControlHost(context).onRevokedByServer()
        // Let any already-dispatched startup continuation drain. A stale
        // DISABLED callback must never overwrite the terminal revocation.
        Thread.sleep(100)

        assertFalse("server revocation must detach the cached transport", FridayLiveControlRuntime.hasClientInstance())
        assertFalse(FridayLiveControlRuntime.isRunning(context))
        assertFalse(store.isEnabled())
        assertEquals("revoked", FridayLiveControlRuntime.statusCode(context))
    }

    @Test
    fun keystoreIdentitySignsChallengeVerifiableWithItsPublicKey() {
        val keys = FridayLiveControlDeviceKeyStore()
        val message = FridayLiveControlClient.signedChallenge("nonce", "00000000-0000-4000-8000-000000000004", 123L)
        val publicKey = KeyFactory.getInstance("EC").generatePublic(
            X509EncodedKeySpec(Base64.decode(keys.publicKeyDerBase64(), Base64.NO_WRAP))
        )
        val verifier = Signature.getInstance("SHA256withECDSA").apply {
            initVerify(publicKey); update(message.toByteArray(Charsets.UTF_8))
        }
        assertTrue(verifier.verify(Base64.decode(keys.sign(message), Base64.NO_WRAP)))
        assertTrue("signing must reuse the existing identity", keys.hasKey())
    }

    @Test
    fun packagedManifestFitsServerEnvelope() {
        val text = context.assets.open("capability_manifest.json").bufferedReader().use { it.readText() }
        assertNotNull(JSONObject(text).getJSONObject("capabilities"))
        assertTrue(text.toByteArray().size <= 12 * 1024)
    }
}
