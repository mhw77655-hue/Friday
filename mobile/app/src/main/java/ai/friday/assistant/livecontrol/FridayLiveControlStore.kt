package ai.friday.assistant.livecontrol

import android.content.Context
import android.content.SharedPreferences
import java.net.URI
import java.util.UUID

/**
 * Durable Live Control state: non-secret enrollment metadata, the owner's
 * connection grant, the separate engineering-control grant, and the last
 * redacted status code. The device's private identity key stays in Android
 * Keystore ([FridayLiveControlDeviceKeyStore]) and is never stored here.
 *
 * Both grants default to OFF. Migration preserves custom relay enrollments and
 * owner consent, but clears the known offline Railway endpoint and all stale
 * remote grants. On-device capabilities remain independent of this relay.
 */
class FridayLiveControlStore internal constructor(
    private val prefs: SharedPreferences,
    private val legacyRelay: SharedPreferences?,
    private val legacyTunnel: SharedPreferences?,
    private val afterMigration: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE),
        context.applicationContext.getSharedPreferences(LEGACY_RELAY_PREFERENCES, Context.MODE_PRIVATE),
        context.applicationContext.getSharedPreferences(LEGACY_TUNNEL_PREFERENCES, Context.MODE_PRIVATE),
        { FridayLiveControlLegacyCleanup.run(context.applicationContext) }
    )

    init {
        migrateOnce()
    }

    fun serverUrl(): String? = prefs.getString(KEY_SERVER_URL, null)?.takeIf { it.isNotBlank() }

    /** The enrolled device ID, or null before pairing. Never generated implicitly for a paired phone. */
    fun deviceId(): String? = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.isNotBlank() }

    fun isEnrolled(): Boolean = prefs.getBoolean(KEY_ENROLLED, false) && serverUrl() != null && deviceId() != null

    /** Owner grant for the single outbound Live Control connection. Independent of enrollment health. */
    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    /** Standing grant for typed engineering operations; meaningless unless the connection grant is on. */
    fun isEngineeringControlEnabled(): Boolean =
        prefs.getBoolean(KEY_ENGINEERING_CONTROL, false) && isEnabled()

    /** Independent owner grant for ChatGPT tablet operations; disabled whenever Live Control is off. */
    fun isRemoteTabletControlEnabled(): Boolean =
        prefs.getBoolean(KEY_REMOTE_TABLET_CONTROL, false) && isEnabled()

    /** Separate local voice grant for spoken commands routed to the paired tablet. */
    fun isVoiceRemoteTabletControlEnabled(): Boolean =
        prefs.getBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false) && isEnabled()

    /** An owner can authorize only a paired phone. Returns the resulting state. */
    fun setEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnrolled()
        check(
            prefs.edit()
                .putBoolean(KEY_ENABLED, allowed)
                .putBoolean(KEY_ENGINEERING_CONTROL, allowed && prefs.getBoolean(KEY_ENGINEERING_CONTROL, false))
                .putBoolean(KEY_REMOTE_TABLET_CONTROL, allowed && prefs.getBoolean(KEY_REMOTE_TABLET_CONTROL, false))
                .putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, allowed && prefs.getBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false))
                .putBoolean(KEY_SHARED_VAULT_READ, allowed && prefs.getBoolean(KEY_SHARED_VAULT_READ, false))
                .putBoolean(KEY_SHARED_VAULT_WRITE, allowed && prefs.getBoolean(KEY_SHARED_VAULT_WRITE, false))
                .putBoolean(KEY_ANTIGRAVITY_VAULT_READ, allowed && prefs.getBoolean(KEY_ANTIGRAVITY_VAULT_READ, false))
                .putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, allowed && prefs.getBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false))
                .putBoolean(KEY_GEMINI_VAULT_READ, allowed && prefs.getBoolean(KEY_GEMINI_VAULT_READ, false))
                .putBoolean(KEY_GEMINI_VAULT_WRITE, allowed && prefs.getBoolean(KEY_GEMINI_VAULT_WRITE, false))
                .putLong(KEY_CONSENTED_AT, if (allowed) clock() else 0L)
                .putString(KEY_STATUS, (if (allowed) FridayLiveControlStatus.NOT_STARTED else FridayLiveControlStatus.DISABLED).code)
                .putInt(KEY_STATUS_DETAIL, 0)
                .commit()
        ) { "Could not persist the Live Control authorization." }
        return allowed
    }

    fun setEngineeringControlEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        val editor = prefs.edit().putBoolean(KEY_ENGINEERING_CONTROL, allowed)
        if (!allowed) {
            editor.putBoolean(KEY_SHARED_VAULT_WRITE, false)
            editor.putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
            editor.putBoolean(KEY_GEMINI_VAULT_WRITE, false)
        }
        check(editor.commit()) { "Could not persist Friday engineering authorization." }
        return allowed
    }

    fun setRemoteTabletControlEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        check(prefs.edit().putBoolean(KEY_REMOTE_TABLET_CONTROL, allowed).commit()) {
            "Could not persist Friday remote-tablet authorization."
        }
        return allowed
    }

    fun setVoiceRemoteTabletControlEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        check(prefs.edit().putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, allowed).commit()) {
            "Could not persist Friday voice remote-tablet authorization."
        }
        return allowed
    }

    /** Independent ChatGPT/Friday-vault grants; they are not inherited from Claude's companion consent. */
    fun isSharedVaultReadEnabled(): Boolean =
        prefs.getBoolean(KEY_SHARED_VAULT_READ, false) && isEnabled()

    fun isSharedVaultWriteEnabled(): Boolean =
        prefs.getBoolean(KEY_SHARED_VAULT_WRITE, false) &&
            isSharedVaultReadEnabled() && isEngineeringControlEnabled()

    fun setSharedVaultReadEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        val editor = prefs.edit().putBoolean(KEY_SHARED_VAULT_READ, allowed)
        if (!allowed) editor.putBoolean(KEY_SHARED_VAULT_WRITE, false)
        check(editor.commit()) { "Could not persist ChatGPT shared-vault read authorization." }
        return allowed
    }

    fun setSharedVaultWriteEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled() && isEngineeringControlEnabled() && isSharedVaultReadEnabled()
        check(prefs.edit().putBoolean(KEY_SHARED_VAULT_WRITE, allowed).commit()) {
            "Could not persist ChatGPT shared-vault write authorization."
        }
        return allowed
    }

    /** Separate Antigravity vault grants; never inherit ChatGPT or Claude consent. */
    fun isAntigravityVaultReadEnabled(): Boolean =
        prefs.getBoolean(KEY_ANTIGRAVITY_VAULT_READ, false) && isEnabled()

    fun isAntigravityVaultWriteEnabled(): Boolean =
        prefs.getBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false) &&
            isAntigravityVaultReadEnabled() && isEngineeringControlEnabled()

    fun setAntigravityVaultReadEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        val editor = prefs.edit().putBoolean(KEY_ANTIGRAVITY_VAULT_READ, allowed)
        if (!allowed) editor.putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
        check(editor.commit()) { "Could not persist Antigravity shared-vault read authorization." }
        return allowed
    }

    fun setAntigravityVaultWriteEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled() && isEngineeringControlEnabled() &&
            isAntigravityVaultReadEnabled()
        check(prefs.edit().putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, allowed).commit()) {
            "Could not persist Antigravity shared-vault write authorization."
        }
        return allowed
    }

    /** Separate Gemini vault grants; never inherit ChatGPT, Claude or Antigravity consent. */
    fun isGeminiVaultReadEnabled(): Boolean =
        prefs.getBoolean(KEY_GEMINI_VAULT_READ, false) && isEnabled()

    fun isGeminiVaultWriteEnabled(): Boolean =
        prefs.getBoolean(KEY_GEMINI_VAULT_WRITE, false) &&
            isGeminiVaultReadEnabled() && isEngineeringControlEnabled()

    fun setGeminiVaultReadEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        val editor = prefs.edit().putBoolean(KEY_GEMINI_VAULT_READ, allowed)
        if (!allowed) editor.putBoolean(KEY_GEMINI_VAULT_WRITE, false)
        check(editor.commit()) { "Could not persist Gemini shared-vault read authorization." }
        return allowed
    }

    fun setGeminiVaultWriteEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled() && isEngineeringControlEnabled() &&
            isGeminiVaultReadEnabled()
        check(prefs.edit().putBoolean(KEY_GEMINI_VAULT_WRITE, allowed).commit()) {
            "Could not persist Gemini shared-vault write authorization."
        }
        return allowed
    }

    /** Persist a brand-new pairing. Authorization stays OFF until the owner enables it. */
    fun saveEnrollment(serverUrl: String, deviceId: String) {
        check(
            prefs.edit()
                .putString(KEY_SERVER_URL, serverUrl)
                .putString(KEY_DEVICE_ID, deviceId)
                .putBoolean(KEY_ENROLLED, true)
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_ENGINEERING_CONTROL, false)
                .putBoolean(KEY_REMOTE_TABLET_CONTROL, false)
                .putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false)
                .putBoolean(KEY_SHARED_VAULT_READ, false)
                .putBoolean(KEY_SHARED_VAULT_WRITE, false)
                .putBoolean(KEY_ANTIGRAVITY_VAULT_READ, false)
                .putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
                .putBoolean(KEY_GEMINI_VAULT_READ, false)
                .putBoolean(KEY_GEMINI_VAULT_WRITE, false)
                .putLong(KEY_CONSENTED_AT, 0L)
                .putString(KEY_STATUS, FridayLiveControlStatus.DISABLED.code)
                .putInt(KEY_STATUS_DETAIL, 0)
                .commit()
        ) { "Could not persist the Live Control enrollment." }
    }

    /** The device ID to enroll with: an existing one is reused, else a new random one. */
    fun deviceIdForEnrollment(): String = deviceId() ?: UUID.randomUUID().toString()

    /** The server revoked this device. Keep the identity key and ID so a fresh pairing can reuse them. */
    fun markRevokedByServer(): Unit = synchronized(STATUS_LOCK) {
        prefs.edit()
            .putBoolean(KEY_ENROLLED, false)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_ENGINEERING_CONTROL, false)
            .putBoolean(KEY_REMOTE_TABLET_CONTROL, false)
            .putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false)
            .putBoolean(KEY_SHARED_VAULT_READ, false)
            .putBoolean(KEY_SHARED_VAULT_WRITE, false)
            .putBoolean(KEY_ANTIGRAVITY_VAULT_READ, false)
            .putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
            .putBoolean(KEY_GEMINI_VAULT_READ, false)
            .putBoolean(KEY_GEMINI_VAULT_WRITE, false)
            .putLong(KEY_CONSENTED_AT, 0L)
            .putString(KEY_STATUS, FridayLiveControlStatus.REVOKED.code)
            .putInt(KEY_STATUS_DETAIL, 0)
            .commit()
        Unit
    }

    /** Owner-initiated local revocation. */
    fun clearEnrollment() {
        prefs.edit()
            .remove(KEY_SERVER_URL)
            .remove(KEY_DEVICE_ID)
            .putBoolean(KEY_ENROLLED, false)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_ENGINEERING_CONTROL, false)
            .putBoolean(KEY_REMOTE_TABLET_CONTROL, false)
            .putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false)
            .putBoolean(KEY_SHARED_VAULT_READ, false)
            .putBoolean(KEY_SHARED_VAULT_WRITE, false)
            .putBoolean(KEY_ANTIGRAVITY_VAULT_READ, false)
            .putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
            .putBoolean(KEY_GEMINI_VAULT_READ, false)
            .putBoolean(KEY_GEMINI_VAULT_WRITE, false)
            .putLong(KEY_CONSENTED_AT, 0L)
            .putString(KEY_STATUS, FridayLiveControlStatus.MISSING_ENROLLMENT.code)
            .putInt(KEY_STATUS_DETAIL, 0)
            .commit()
    }

    fun setStatus(status: FridayLiveControlStatus, detail: Int = 0): Unit = synchronized(STATUS_LOCK) {
        // Server revocation is terminal for the current enrollment. A stale
        // runLoop callback can arrive after the transport has been detached;
        // it must not replace the owner's actionable REVOKED state with an
        // earlier CONNECTING/MISSING_DEVICE_KEY/DISABLED observation.
        if (status != FridayLiveControlStatus.REVOKED &&
            prefs.getString(KEY_STATUS, null) == FridayLiveControlStatus.REVOKED.code
        ) return@synchronized
        prefs.edit()
            .putString(KEY_STATUS, status.code)
            .putInt(KEY_STATUS_DETAIL, detail.coerceIn(0, 999))
            .putLong(KEY_STATUS_AT, clock())
            .commit()
        Unit
    }

    fun status(): FridayLiveControlStatus =
        FridayLiveControlStatus.fromCode(prefs.getString(KEY_STATUS, null))
            ?: if (isEnabled()) FridayLiveControlStatus.NOT_STARTED else FridayLiveControlStatus.DISABLED

    fun statusDetail(): Int = prefs.getInt(KEY_STATUS_DETAIL, 0)
    fun statusAtEpochMs(): Long = prefs.getLong(KEY_STATUS_AT, 0L)

    /** Redacted one-line description, safe to display and to include in diagnostics. */
    fun statusLine(): String {
        val status = status()
        val detail = statusDetail()
        return status.code + (if (detail > 0) "($detail)" else "") + ": " + status.label
    }

    fun migrationVersion(): Int = prefs.getInt(KEY_MIGRATION_VERSION, 0)

    private fun migrateOnce() {
        if (prefs.getInt(KEY_MIGRATION_VERSION, 0) >= MIGRATION_VERSION) return
        val relayUrl = legacyRelay?.getString("server_url", null)?.takeIf { it.isNotBlank() }
        val savedUrl = prefs.getString(KEY_SERVER_URL, null)?.takeIf { it.isNotBlank() } ?: relayUrl
        val editor = prefs.edit()
        if (isKnownOfflineRailwayRelay(savedUrl)) {
            // This exact Railway service has no running deployment. Do not
            // preserve a dead remote endpoint or its standing grants.
            editor.remove(KEY_SERVER_URL)
                .remove(KEY_DEVICE_ID)
                .putBoolean(KEY_ENROLLED, false)
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_ENGINEERING_CONTROL, false)
                .putBoolean(KEY_REMOTE_TABLET_CONTROL, false)
                .putBoolean(KEY_VOICE_REMOTE_TABLET_CONTROL, false)
                .putBoolean(KEY_SHARED_VAULT_READ, false)
                .putBoolean(KEY_SHARED_VAULT_WRITE, false)
                .putBoolean(KEY_ANTIGRAVITY_VAULT_READ, false)
                .putBoolean(KEY_ANTIGRAVITY_VAULT_WRITE, false)
                .putBoolean(KEY_GEMINI_VAULT_READ, false)
                .putBoolean(KEY_GEMINI_VAULT_WRITE, false)
                .putLong(KEY_CONSENTED_AT, 0L)
                .putString(KEY_STATUS, FridayLiveControlStatus.DISABLED.code)
                .putInt(KEY_STATUS_DETAIL, 0)
                .putInt(KEY_MIGRATION_VERSION, MIGRATION_VERSION)
            if (editor.commit()) afterMigration()
            return
        }
        val relayId = legacyRelay?.getString("device_id", null)?.takeIf { it.isNotBlank() }
        val relayEnrolled = legacyRelay?.getBoolean("enrolled", false) == true
        val hasEnrollment = prefs.getBoolean(KEY_ENROLLED, false) || (relayEnrolled && relayUrl != null && relayId != null)
        if (!prefs.getBoolean(KEY_ENROLLED, false) && relayEnrolled && relayUrl != null && relayId != null) {
            editor.putString(KEY_SERVER_URL, relayUrl).putString(KEY_DEVICE_ID, relayId).putBoolean(KEY_ENROLLED, true)
        }
        // Existing owner consent carries over only for a paired phone, and the
        // engineering grant carries over only when the connection grant did.
        val legacyEnabled = legacyTunnel?.getBoolean("enabled", false) == true
        val legacyEngineering = legacyTunnel?.getBoolean("engineering_control_enabled", false) == true
        val enabled = hasEnrollment && (legacyEnabled || prefs.getBoolean(KEY_ENABLED, false))
        editor.putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_ENGINEERING_CONTROL, enabled && (legacyEngineering || prefs.getBoolean(KEY_ENGINEERING_CONTROL, false)))
        if (enabled && prefs.getLong(KEY_CONSENTED_AT, 0L) == 0L) editor.putLong(KEY_CONSENTED_AT, clock())
        editor.putString(
            KEY_STATUS,
            (if (enabled) FridayLiveControlStatus.NOT_STARTED else FridayLiveControlStatus.DISABLED).code
        ).putInt(KEY_MIGRATION_VERSION, MIGRATION_VERSION)
        if (editor.commit()) afterMigration()
    }

    private fun isKnownOfflineRailwayRelay(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching {
            URI(value).host.equals(LEGACY_OFFLINE_RAILWAY_HOST, ignoreCase = true)
        }.getOrDefault(false)
    }

    companion object {
        private val STATUS_LOCK = Any()
        const val PREFERENCES = "friday_live_control"
        const val LEGACY_RELAY_PREFERENCES = "friday_live_inspection"
        const val LEGACY_TUNNEL_PREFERENCES = "friday_openai_tunnel_secure"
        private const val MIGRATION_VERSION = 2
        private const val LEGACY_OFFLINE_RAILWAY_HOST = "friday-inspection-production.up.railway.app"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_ENROLLED = "enrolled"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ENGINEERING_CONTROL = "engineering_control_enabled"
        private const val KEY_REMOTE_TABLET_CONTROL = "remote_tablet_control_enabled"
        private const val KEY_VOICE_REMOTE_TABLET_CONTROL = "voice_remote_tablet_control_enabled"
        private const val KEY_SHARED_VAULT_READ = "shared_vault_read_enabled"
        private const val KEY_SHARED_VAULT_WRITE = "shared_vault_write_enabled"
        private const val KEY_ANTIGRAVITY_VAULT_READ = "antigravity_vault_read_enabled"
        private const val KEY_ANTIGRAVITY_VAULT_WRITE = "antigravity_vault_write_enabled"
        private const val KEY_GEMINI_VAULT_READ = "gemini_vault_read_enabled"
        private const val KEY_GEMINI_VAULT_WRITE = "gemini_vault_write_enabled"
        private const val KEY_CONSENTED_AT = "consented_at_epoch_ms"
        private const val KEY_STATUS = "status_code"
        private const val KEY_STATUS_DETAIL = "status_detail"
        private const val KEY_STATUS_AT = "status_at_epoch_ms"
        private const val KEY_MIGRATION_VERSION = "migration_version"
    }
}

/**
 * One-time removal of the retired OpenAI tunnel's encrypted API credentials
 * and workspace association. This never touches the Live Control device
 * identity key (a different Keystore alias).
 */
internal object FridayLiveControlLegacyCleanup {
    private const val LEGACY_AES_ALIAS = "friday.openai.secure.tunnel.credentials"

    fun run(context: Context) {
        runCatching {
            context.getSharedPreferences(FridayLiveControlStore.LEGACY_TUNNEL_PREFERENCES, Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
        runCatching {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(LEGACY_AES_ALIAS)) keyStore.deleteEntry(LEGACY_AES_ALIAS)
        }
    }
}
