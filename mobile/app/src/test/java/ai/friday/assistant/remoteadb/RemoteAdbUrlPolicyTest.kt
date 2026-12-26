package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbUrlPolicyTest {
    @Test
    fun acceptsOrdinaryHttpsSites() {
        assertEquals("example.org", RemoteAdbUrlPolicy.validateHttps("https://example.org/path").host)
        assertEquals("example.org", RemoteAdbUrlPolicy.validateHttps("https://example.org:443/path").host)
    }

    @Test
    fun rejectsNonHttpsAndCredentialBearingUrls() {
        listOf(
            "http://example.org",
            "javascript:alert(1)",
            "https://user:pass@example.org/",
            "https://example.org:8443/"
        ).forEach { url ->
            assertThrows(IllegalArgumentException::class.java) {
                RemoteAdbUrlPolicy.validateHttps(url)
            }
        }
    }

    @Test
    fun blocksAiStudioAutomationUntilItsTermsAndAuthorizationAreConfirmed() {
        listOf(
            "https://aistudio.google.com/",
            "https://sub.aistudio.google.com/"
        ).forEach { url ->
            val error = assertThrows(IllegalArgumentException::class.java) {
                RemoteAdbUrlPolicy.validateHttps(url)
            }
            assertEquals("remote_adb_site_automation_not_authorized", error.message)
        }
        assertTrue(RemoteAdbUrlPolicy.isBlockedHost("aistudio.google.com"))
        assertTrue(RemoteAdbUrlPolicy.isBlockedHost("sub.aistudio.google.com"))
        assertFalse(RemoteAdbUrlPolicy.isBlockedHost("example.org"))
    }
}
