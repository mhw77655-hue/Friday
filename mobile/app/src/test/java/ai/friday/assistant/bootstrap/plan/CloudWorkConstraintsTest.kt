package ai.friday.assistant.bootstrap.plan

import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudWorkConstraintsTest {
    @Test
    fun cloudWorkWaitsForConnectivityInsteadOfFailingOffline() {
        assertEquals(NetworkType.CONNECTED, cloudNetworkConstraints().requiredNetworkType)
    }
}
