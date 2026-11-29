package ai.friday.assistant.tunnel

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TunnelNativeSmokeInstrumentedTest {
    @Test
    fun nativeLibraryLoadsAndExposesSafeStoppedState() {
        assertEquals(0, TunnelNative.nativeStatus())
        assertTrue(TunnelNative.nativeLastError().isEmpty())
        assertEquals(0, TunnelNative.nativeStop())
        assertEquals(0, TunnelNative.nativeStatus())
    }
}
