package ai.friday.assistant.tunnel

import ai.friday.assistant.BuildConfig
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TunnelNativeSmokeInstrumentedTest {
    @Test
    fun inspectionSnapshotIsPrivateAtomicAndSourceBound() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = FridayTunnelSnapshotStore.refresh(context)
        assertTrue(file.isFile)
        assertTrue(file.length() in 1L..(64L * 1024L))
        val snapshot = JSONObject(file.readText())
        assertEquals(FridayTunnelSnapshotStore.DIRECT_SCHEMA, snapshot.getString("schema"))
        assertEquals(BuildConfig.SOURCE_REVISION.lowercase(), snapshot.getString("source_revision"))
        val inspection = snapshot.getJSONObject("inspection")
        assertEquals("friday-live-inspection-v1", inspection.getString("schema"))
        val update = snapshot.getJSONObject("update")
        assertTrue(update.getString("status") in setOf("checking", "downloading", "current", "staged", "transferring", "installing", "awaiting_approval", "awaiting_health", "healthy", "failed", "unknown"))
        assertTrue(update.getInt("progress_percent") in -1..100)
        val privacy = inspection.getJSONObject("privacy")
        assertEquals(false, privacy.getBoolean("conversation_content_included"))
        assertEquals(false, privacy.getBoolean("transcripts_or_audio_included"))
        assertEquals(false, privacy.getBoolean("screen_or_notification_content_included"))
        assertEquals(false, privacy.getBoolean("personal_files_or_memory_included"))
        assertEquals(false, privacy.getBoolean("credentials_or_tokens_included"))
        assertEquals(false, privacy.getBoolean("raw_events_or_failure_messages_included"))
    }

    @Test
    fun inspectionSnapshotIncludesPersistedUpdaterPhaseAndByteProgress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updateStore = ai.friday.assistant.update.FridayUpdateStateStore(context)
        updateStore.clearProgress()
        try {
            updateStore.recordProgress("downloading", completedBytes = 40L, totalBytes = 100L)
            val snapshot = JSONObject(FridayTunnelSnapshotStore.refresh(context).readText())
            val update = snapshot.getJSONObject("update")
            assertEquals("downloading", update.getString("status"))
            assertEquals(40, update.getInt("progress_percent"))
        } finally {
            updateStore.clearProgress()
        }
    }

    @Test
    fun tunnelRuntimeCredentialIsEncryptedAndCanBeRevoked() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayTunnelCredentialStore(context)
        store.clear()
        val tunnelId = "tunnel_0123456789abcdef0123456789abcdef"
        val key = "sk-test-placeholder-runtime-key-012345"
        val organizationId = "org-WBHny2fx55kAfLt1W8tnt5Aw"
        store.save(tunnelId, key, organizationId)
        assertTrue("Saving credentials must never implicitly enable the tunnel.", !store.isEnabled())
        assertTrue("Tunnel cannot be enabled before its ChatGPT workspace is associated.", !store.setEnabled(true))

        val preferences = context.getSharedPreferences("friday_openai_tunnel_secure", Context.MODE_PRIVATE)
        val ciphertext = preferences.getString("credentials_ciphertext", null).orEmpty()
        assertTrue(ciphertext.isNotBlank())
        assertTrue("The runtime key must never be stored as plaintext.", !ciphertext.contains(key))
        assertEquals(FridayTunnelCredentialStore.Credentials(tunnelId, key, organizationId), store.read())
        val replacementOrganizationId = "org-Tkxfm8owx4zIPaJGNDVrPs6m"
        store.updateOrganizationId(replacementOrganizationId)
        assertEquals(
            FridayTunnelCredentialStore.Credentials(tunnelId, key, replacementOrganizationId),
            store.read()
        )
        assertTrue("Organization migration must preserve the encrypted runtime key.", store.read()?.apiKey == key)
        store.setWorkspaceId("ws_0123456789abcdef")
        assertEquals("ws_0123456789abcdef", store.workspaceId())
        store.setLastError("tunnel access denied; Authorization: Bearer $key")
        assertEquals(
            "tunnel access denied; Authorization: Bearer [redacted]",
            store.lastError()
        )
        assertTrue("Diagnostics must never expose the runtime API key.", !store.lastError().contains(key))
        store.setStatus("ready")
        assertEquals("A successful connection clears stale native errors.", "", store.lastError())
        assertTrue(store.setEnabled(true))
        assertTrue(store.isEnabled())

        store.setLastError("temporary failure")
        store.clear()
        assertEquals("Credential removal also clears diagnostics.", "", store.lastError())
        assertEquals("Credential removal also clears workspace association.", "", store.workspaceId())
        assertEquals(null, store.read())
        assertTrue(!store.isEnabled())
    }

    @Test
    fun tunnelCredentialStoreAcceptsOnlyOfficialLegacyAndNamespacedIds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayTunnelCredentialStore(context)
        val key = "sk-test-placeholder-runtime-key-012345"
        val organizationId = "org-WBHny2fx55kAfLt1W8tnt5Aw"
        val accepted = listOf(
            "tunnel_0123456789abcdef0123456789abcdef",
            "tunnel_ab12_0123456789abcdef0123456789abcdef"
        )
        accepted.forEach { id ->
            store.save(id, key, organizationId)
            assertEquals(id, store.read()?.tunnelId)
            store.clear()
        }
        val rejected = listOf(
            "12345678-1234-1234-1234-123456789abc",
            "tunnel_0123456789abcdef",
            "tunnel_ABCD_0123456789abcdef0123456789abcdef",
            "tunnel_abc_0123456789abcdef0123456789abcdef",
            "tunnel_abcde_0123456789abcdef0123456789abcdef"
        )
        rejected.forEach { id ->
            try {
                store.save(id, key, organizationId)
                throw AssertionError("Malformed OpenAI tunnel ID was accepted: $id")
            } catch (_: IllegalArgumentException) {
                // Expected: reject malformed IDs before persisting credentials.
            } finally {
                store.clear()
            }
        }
        try {
            store.save("tunnel_0123456789abcdef0123456789abcdef", key, "not-an-org")
            throw AssertionError("Malformed OpenAI organization ID was accepted.")
        } catch (_: IllegalArgumentException) {
            // Organization context is required before the tunnel can start.
        } finally {
            store.clear()
        }
    }

    @Test
    fun nativeStartJniAcceptsSnapshotPathAndRejectsInvalidCredentialWithoutStarting() {
        assertTrue("The disposable phone gate must build with the embedded tunnel enabled.", BuildConfig.FRIDAY_TUNNEL_BRIDGE_ENABLED)
        assertTrue("The embedded tunnel JNI library must load on the emulator ABI.", TunnelNative.isAvailable())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = FridayTunnelSnapshotStore.refresh(context)
        val result = TunnelNative.nativeStart(
            "tunnel_0123456789abcdef0123456789abcdef",
            "short",
            "org-WBHny2fx55kAfLt1W8tnt5Aw",
            BuildConfig.SOURCE_REVISION.lowercase(),
            snapshot.absolutePath
        )
        assertEquals(1, result)
        assertEquals(0, TunnelNative.nativeStatus())
    }

    @Test
    fun nativeLibraryLoadsAndExposesSafeStoppedState() {
        assertTrue("The disposable phone gate must build with the embedded tunnel enabled.", BuildConfig.FRIDAY_TUNNEL_BRIDGE_ENABLED)
        assertTrue("The embedded tunnel JNI library must load on the emulator ABI.", TunnelNative.isAvailable())
        assertEquals(0, TunnelNative.nativeStatus())
        assertTrue(TunnelNative.nativeLastError().isEmpty())
        assertEquals(0, TunnelNative.nativeStop())
        assertEquals(0, TunnelNative.nativeStatus())
    }
}
