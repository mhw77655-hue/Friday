package ai.friday.assistant.remoteadb

import ai.friday.assistant.cloud.OmniRouteCredentialStore
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemoteTabletOmniRouteCredentialStoreTest {
    private lateinit var context: Context
    private lateinit var phoneStore: OmniRouteCredentialStore
    private lateinit var tabletStore: RemoteTabletOmniRouteCredentialStore

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        phoneStore = OmniRouteCredentialStore(context)
        tabletStore = RemoteTabletOmniRouteCredentialStore(context)
        phoneStore.clear()
        tabletStore.clear()
    }

    @After
    fun tearDown() {
        phoneStore.clear()
        tabletStore.clear()
    }

    @Test
    fun phoneAndTabletOmniRouteKeysUseIndependentEncryptedStores() {
        val phoneKey = "phone-omniroute-key-1234567890"
        val tabletKey = "tablet-omniroute-key-1234567890"
        phoneStore.save(OmniRouteCredentialStore.DEFAULT_BASE_URL, phoneKey)
        tabletStore.save(tabletKey)

        assertEquals(phoneKey, phoneStore.readApiKey())
        assertEquals(tabletKey, tabletStore.readApiKey())
        assertFalse(phoneStore.readApiKey() == tabletStore.readApiKey())

        val tabletPrefs = context.getSharedPreferences(
            "friday_tablet_omniroute_secure",
            Context.MODE_PRIVATE
        )
        assertFalse("Ephemeral forwarded ports must never be persisted", tabletPrefs.contains("base_url"))
    }
}
