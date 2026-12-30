package ai.friday.assistant.livecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayLiveControlStoreTest {
    private val deviceId = "11111111-1111-4111-8111-111111111111"

    private fun legacyRelay(enrolled: Boolean = true) = FakeSharedPreferences().apply {
        values["server_url"] = "https://relay.example.invalid"
        values["device_id"] = deviceId
        values["enrolled"] = enrolled
        values["enabled"] = true // an old inspection lease must never carry over
    }

    private fun legacyTunnel(enabled: Boolean, engineering: Boolean) = FakeSharedPreferences().apply {
        values["enabled"] = enabled
        values["engineering_control_enabled"] = engineering
    }

    @Test
    fun migrationPreservesDeviceIdServerAndOwnerConsent() {
        var cleaned = 0
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true), { cleaned++ })
        assertTrue(store.isEnrolled())
        assertEquals(deviceId, store.deviceId())
        assertEquals("https://relay.example.invalid", store.serverUrl())
        assertTrue(store.isEnabled())
        assertTrue(store.isEngineeringControlEnabled())
        assertEquals(1, cleaned)
    }

    @Test
    fun migrationClearsKnownOfflineRailwayEndpointAndEveryRemoteGrant() {
        val prefs = FakeSharedPreferences().apply {
            values["server_url"] = "https://friday-inspection-production.up.railway.app"
            values["device_id"] = deviceId
            values["enrolled"] = true
            values["enabled"] = true
            values["engineering_control_enabled"] = true
            values["remote_tablet_control_enabled"] = true
            values["voice_remote_tablet_control_enabled"] = true
            values["shared_vault_read_enabled"] = true
            values["shared_vault_write_enabled"] = true
            values["antigravity_vault_read_enabled"] = true
            values["antigravity_vault_write_enabled"] = true
            values["gemini_vault_read_enabled"] = true
            values["gemini_vault_write_enabled"] = true
            values["consented_at_epoch_ms"] = 123L
            values["migration_version"] = 1
        }
        var cleaned = 0
        val store = FridayLiveControlStore(prefs, null, null, { cleaned++ })

        assertNull(store.serverUrl())
        assertNull(store.deviceId())
        assertFalse(store.isEnrolled())
        assertFalse(store.isEnabled())
        assertFalse(store.isEngineeringControlEnabled())
        assertFalse(store.isRemoteTabletControlEnabled())
        assertFalse(store.isVoiceRemoteTabletControlEnabled())
        assertFalse(store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())
        assertFalse(store.isAntigravityVaultReadEnabled())
        assertFalse(store.isAntigravityVaultWriteEnabled())
        assertFalse(store.isGeminiVaultReadEnabled())
        assertFalse(store.isGeminiVaultWriteEnabled())
        assertEquals(false, prefs.values["remote_tablet_control_enabled"])
        assertEquals(false, prefs.values["voice_remote_tablet_control_enabled"])
        assertEquals(false, prefs.values["shared_vault_read_enabled"])
        assertEquals(false, prefs.values["shared_vault_write_enabled"])
        assertEquals(false, prefs.values["antigravity_vault_read_enabled"])
        assertEquals(false, prefs.values["antigravity_vault_write_enabled"])
        assertEquals(false, prefs.values["gemini_vault_read_enabled"])
        assertEquals(false, prefs.values["gemini_vault_write_enabled"])
        assertEquals(0L, prefs.values["consented_at_epoch_ms"])
        assertEquals(2, store.migrationVersion())
        assertEquals(1, cleaned)
    }

    @Test
    fun migrationDoesNotWidenConsent() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, false))
        assertTrue(store.isEnabled())
        assertFalse(store.isEngineeringControlEnabled())
        val off = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(false, true))
        assertFalse(off.isEnabled())
        assertFalse("engineering grant needs the connection grant", off.isEngineeringControlEnabled())
        val unpaired = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(enrolled = false), legacyTunnel(true, true))
        assertFalse(unpaired.isEnabled())
        assertFalse(unpaired.isEnrolled())
    }

    @Test
    fun migrationRunsOnceAndDoesNotOverwriteLaterOwnerChoices() {
        val prefs = FakeSharedPreferences()
        val relay = legacyRelay()
        val tunnel = legacyTunnel(true, true)
        FridayLiveControlStore(prefs, relay, tunnel).setEnabled(false)
        val again = FridayLiveControlStore(prefs, relay, tunnel)
        assertFalse(again.isEnabled())
        assertEquals(deviceId, again.deviceId())
    }

    @Test
    fun freshInstallDefaultsOffAndNeverInventsDeviceId() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), null, null)
        assertFalse(store.isEnabled())
        assertFalse(store.isEnrolled())
        assertNull(store.deviceId())
        assertFalse(store.setEnabled(true))
        store.saveEnrollment("https://example.invalid", deviceId)
        assertFalse("pairing alone does not authorize", store.isEnabled())
        assertTrue(store.setEnabled(true))
        assertEquals(FridayLiveControlStatus.NOT_STARTED, store.status())
    }

    @Test
    fun sharedVaultGrantsDefaultOffAndWriteRequiresRead() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.isEnabled())
        assertFalse(store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())
        assertFalse("write cannot be enabled without read consent", store.setSharedVaultWriteEnabled(true))

        assertTrue(store.setSharedVaultReadEnabled(true))
        assertTrue(store.isSharedVaultReadEnabled())
        assertTrue(store.setSharedVaultWriteEnabled(true))
        assertTrue(store.isSharedVaultWriteEnabled())

        assertFalse("revoking read must revoke write too", store.setSharedVaultReadEnabled(false))
        assertFalse(store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())
    }

    @Test
    fun geminiVaultGrantsAreIndependentDefaultOffAndRevocable() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertFalse(store.isGeminiVaultReadEnabled())
        assertFalse(store.isGeminiVaultWriteEnabled())
        assertFalse(store.setGeminiVaultWriteEnabled(true))
        assertTrue(store.setGeminiVaultReadEnabled(true))
        assertTrue(store.isGeminiVaultReadEnabled())
        assertTrue(store.setGeminiVaultWriteEnabled(true))
        assertTrue(store.isGeminiVaultWriteEnabled())

        assertFalse("ChatGPT grants remain independent", store.isSharedVaultReadEnabled())
        assertFalse("Antigravity grants remain independent", store.isAntigravityVaultReadEnabled())

        assertFalse(store.setGeminiVaultReadEnabled(false))
        assertFalse(store.isGeminiVaultReadEnabled())
        assertFalse(store.isGeminiVaultWriteEnabled())
    }

    @Test
    fun geminiWriteRequiresEngineeringAndConnectionRevokesItsGrants() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.setGeminiVaultReadEnabled(true))
        assertTrue(store.setGeminiVaultWriteEnabled(true))
        assertFalse(store.setEngineeringControlEnabled(false))
        assertFalse(store.isGeminiVaultWriteEnabled())
        assertTrue(store.setEngineeringControlEnabled(true))
        assertTrue(store.setGeminiVaultWriteEnabled(true))
        assertFalse(store.setEnabled(false))
        assertFalse(store.isGeminiVaultReadEnabled())
        assertFalse(store.isGeminiVaultWriteEnabled())
    }

    @Test
    fun antigravityVaultGrantsAreIndependentDefaultOffAndRevocable() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertFalse(store.isAntigravityVaultReadEnabled())
        assertFalse(store.isAntigravityVaultWriteEnabled())
        assertFalse(store.setAntigravityVaultWriteEnabled(true))
        assertTrue(store.setAntigravityVaultReadEnabled(true))
        assertTrue(store.isAntigravityVaultReadEnabled())
        assertTrue(store.setAntigravityVaultWriteEnabled(true))
        assertTrue(store.isAntigravityVaultWriteEnabled())

        assertFalse("ChatGPT grants remain independent", store.isSharedVaultReadEnabled())

        assertFalse(store.setAntigravityVaultReadEnabled(false))
        assertFalse(store.isAntigravityVaultReadEnabled())
        assertFalse(store.isAntigravityVaultWriteEnabled())
    }

    @Test
    fun antigravityWriteRequiresEngineeringAndConnectionRevokesItsGrants() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.setAntigravityVaultReadEnabled(true))
        assertTrue(store.setAntigravityVaultWriteEnabled(true))
        assertFalse(store.setEngineeringControlEnabled(false))
        assertFalse(store.isAntigravityVaultWriteEnabled())

        assertTrue(store.setEngineeringControlEnabled(true))
        assertTrue(store.setAntigravityVaultWriteEnabled(true))
        assertFalse(store.setEnabled(false))
        assertFalse(store.isAntigravityVaultReadEnabled())
        assertFalse(store.isAntigravityVaultWriteEnabled())
    }

    @Test
    fun sharedVaultWriteRequiresAndLosesTheEngineeringGrant() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.setSharedVaultReadEnabled(true))
        assertTrue(store.setSharedVaultWriteEnabled(true))
        assertTrue(store.isSharedVaultWriteEnabled())

        assertFalse(store.setEngineeringControlEnabled(false))
        assertFalse(store.isSharedVaultWriteEnabled())
        assertFalse("write cannot be re-enabled without the engineering grant", store.setSharedVaultWriteEnabled(true))
    }

    @Test
    fun sharedVaultGrantsAreRevokedWhenLiveControlIsDisabled() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.setSharedVaultReadEnabled(true))
        assertTrue(store.setSharedVaultWriteEnabled(true))

        assertFalse(store.setEnabled(false))
        assertFalse(store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())

        assertTrue(store.setEnabled(true))
        assertFalse("re-enabling the connection must not restore old vault consent", store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())
    }

    @Test
    fun serverRevocationKeepsIdentityButDropsGrants() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        store.setSharedVaultReadEnabled(true)
        store.setSharedVaultWriteEnabled(true)
        store.setAntigravityVaultReadEnabled(true)
        store.setAntigravityVaultWriteEnabled(true)
        store.setGeminiVaultReadEnabled(true)
        store.setGeminiVaultWriteEnabled(true)
        store.markRevokedByServer()
        assertFalse(store.isEnabled())
        assertFalse(store.isSharedVaultReadEnabled())
        assertFalse(store.isSharedVaultWriteEnabled())
        assertFalse(store.isAntigravityVaultReadEnabled())
        assertFalse(store.isAntigravityVaultWriteEnabled())
        assertFalse(store.isGeminiVaultReadEnabled())
        assertFalse(store.isGeminiVaultWriteEnabled())
        assertFalse(store.isEnrolled())
        assertEquals(deviceId, store.deviceId())
        assertEquals(FridayLiveControlStatus.REVOKED, store.status())
    }

    @Test
    fun staleTransportStatusCannotOverwriteServerRevocation() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), legacyRelay(), legacyTunnel(true, true))
        store.markRevokedByServer()

        store.setStatus(FridayLiveControlStatus.MISSING_DEVICE_KEY)
        store.setStatus(FridayLiveControlStatus.CONNECTING)
        store.setStatus(FridayLiveControlStatus.DISABLED)

        assertEquals(FridayLiveControlStatus.REVOKED, store.status())

        // A deliberate fresh enrollment is the only operation that clears
        // the terminal state for a new pairing lifecycle.
        store.saveEnrollment("https://example.invalid", deviceId)
        assertEquals(FridayLiveControlStatus.DISABLED, store.status())
    }

    @Test
    fun statusLineIsRedactedCodeAndDetailOnly() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), null, null)
        store.setStatus(FridayLiveControlStatus.HANDSHAKE_REJECTED, 403)
        assertEquals("websocket_http_rejected(403): Live Control server rejected the WebSocket handshake", store.statusLine())
    }

    @Test
    fun clearEnrollmentErasesEveryProviderVaultGrant() {
        val prefs = FakeSharedPreferences()
        val store = FridayLiveControlStore(prefs, legacyRelay(), legacyTunnel(true, true))
        assertTrue(store.setAntigravityVaultReadEnabled(true))
        assertTrue(store.setAntigravityVaultWriteEnabled(true))
        assertTrue(store.setGeminiVaultReadEnabled(true))
        assertTrue(store.setGeminiVaultWriteEnabled(true))

        store.clearEnrollment()

        assertEquals(false, prefs.values["antigravity_vault_read_enabled"])
        assertEquals(false, prefs.values["antigravity_vault_write_enabled"])
        assertEquals(false, prefs.values["gemini_vault_read_enabled"])
        assertEquals(false, prefs.values["gemini_vault_write_enabled"])
    }
}
