package ai.friday.assistant.cloud

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OmniRouteCredentialMigrationTest {
    private lateinit var store: OmniRouteCredentialStore
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        store = OmniRouteCredentialStore(context)
        store.clear()
    }

    @After
    fun tearDown() {
        store.clear()
    }

    @Test
    fun legacyRemoteGatewayCredentialIsDiscardedOnEmbeddedRuntimeMigration() {
        store.save(
            OmniRouteCredentialStore.DEFAULT_BASE_URL,
            "omni-test-api-key-1234567890"
        )
        context.getSharedPreferences("friday_omniroute_secure", Context.MODE_PRIVATE)
            .edit()
            .putString("base_url", "https://friday-omniroute-production.up.railway.app")
            .commit()

        assertFalse("Remote credentials must not be reused by the embedded server", store.isConfigured())
        assertNull(store.readApiKey())
        assertEquals(OmniRouteCredentialStore.DEFAULT_BASE_URL, store.readBaseUrl())
    }
}
