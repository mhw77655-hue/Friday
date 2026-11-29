package ai.friday.assistant.tunnel

import ai.friday.assistant.BuildConfig
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TunnelNativeSmokeInstrumentedTest {
    @Test
    fun nativeLibraryLoadsAndExposesSafeStoppedState() {
        assumeTrue("Only run when the disposable tunnel bridge is packaged", BuildConfig.FRIDAY_TUNNEL_BRIDGE_ENABLED)
        assertEquals(0, TunnelNative.nativeStatus())
        assertTrue(TunnelNative.nativeLastError().isEmpty())
        assertEquals(0, TunnelNative.nativeStop())
        assertEquals(0, TunnelNative.nativeStatus())
    }
}
