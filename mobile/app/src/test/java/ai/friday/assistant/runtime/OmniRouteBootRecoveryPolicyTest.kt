package ai.friday.assistant.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniRouteBootRecoveryPolicyTest {
    @Test
    fun `configured OmniRoute resumes when Friday persistent runtime is enabled`() {
        assertTrue(shouldResumeOmniRouteAfterBoot(
            ownerKeepAliveEnabled = true,
            omniRouteConfigured = true
        ))
    }

    @Test
    fun `OmniRoute does not resume when persistent runtime is disabled`() {
        assertFalse(shouldResumeOmniRouteAfterBoot(
            ownerKeepAliveEnabled = false,
            omniRouteConfigured = true
        ))
    }

    @Test
    fun `unconfigured OmniRoute does not start during boot`() {
        assertFalse(shouldResumeOmniRouteAfterBoot(
            ownerKeepAliveEnabled = true,
            omniRouteConfigured = false
        ))
    }
}
