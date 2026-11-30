package ai.friday.assistant.tunnel

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FridayEngineeringAuthorizationInstrumentedTest {
    @Test
    fun engineeringControlIsOffByDefaultAndCannotEnableWithoutConnectedTunnel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayTunnelCredentialStore(context)
        assertFalse(store.isEngineeringControlEnabled())
        assertFalse(store.setEngineeringControlEnabled(true))
        assertFalse(store.isEngineeringControlEnabled())
    }
}
