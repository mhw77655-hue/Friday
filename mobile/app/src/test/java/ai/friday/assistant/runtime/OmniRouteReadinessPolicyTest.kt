package ai.friday.assistant.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniRouteReadinessPolicyTest {
    @Test
    fun `running marker is insufficient when endpoint is unhealthy`() {
        assertFalse(isOmniRouteReadyState("running", endpointHealthy = false))
    }

    @Test
    fun `ready requires running state and healthy endpoint`() {
        assertTrue(isOmniRouteReadyState("running", endpointHealthy = true))
    }

    @Test
    fun `healthy endpoint does not override non-running service state`() {
        assertFalse(isOmniRouteReadyState("starting", endpointHealthy = true))
        assertFalse(isOmniRouteReadyState("error", endpointHealthy = true))
    }
}
