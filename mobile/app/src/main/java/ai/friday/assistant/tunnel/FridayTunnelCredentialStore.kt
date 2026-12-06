package ai.friday.assistant.tunnel

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Persists the owner grant for Live Control. Legacy direct-tunnel credentials remain encrypted for rollback only. */
class FridayTunnelCredentialStore(context: Context) {
    data class Credentials(val tunnelId: String, val apiKey: String, val organizationId: String)

    private val prefs = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun save(tunnelId: String, apiKey: String, organizationId: String) = synchronized(credentialLock) {
        val id = tunnelId.trim()
        val key = apiKey.trim()
        val organization = organizationId.trim()
        require(TUNNEL_ID.matches(id)) { "Enter the tunnel ID created in OpenAI Platform." }
        require(key.length in 16..512) { "The OpenAI runtime API key is missing or malformed." }
        require(ORGANIZATION_ID.matches(organization)) { "Enter the OpenAI Platform organization ID that owns this tunnel (org-…)."}
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val payload = JSONObject().put("tunnel_id", id).put("api_key", key).put("organization_id", organization)
        val encrypted = cipher.doFinal(payload.toString().toByteArray(Charsets.UTF_8))
        check(
            prefs.edit()
                .putString(KEY_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_ENGINEERING_CONTROL_ENABLED, false)
                .putString(KEY_STATUS, "configured_disabled")
                .remove(KEY_LAST_ERROR)
                .remove(KEY_WORKSPACE_ID)
                .commit()
        ) { "Could not durably save the encrypted OpenAI tunnel credentials." }
    }

    fun read(): Credentials? = synchronized(credentialLock) {
        runCatching {
            val encrypted = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
            val iv = prefs.getString(KEY_IV, null) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            val json = JSONObject(String(
                cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)),
                Charsets.UTF_8
            ))
            val id = json.getString("tunnel_id")
            val key = json.getString("api_key")
            val organization = json.optString("organization_id", "")
            Credentials(id, key, organization).takeIf {
                TUNNEL_ID.matches(id) && key.length in 16..512 &&
                    (organization.isEmpty() || ORGANIZATION_ID.matches(organization))
            }
        }.getOrNull()
    }

    fun clear() = synchronized(credentialLock) {
        val hadCredential = prefs.contains(KEY_CIPHERTEXT) || prefs.contains(KEY_IV)
        check(
            prefs.edit()
                .remove(KEY_CIPHERTEXT)
                .remove(KEY_IV)
                .remove(KEY_LAST_ERROR)
                .remove(KEY_WORKSPACE_ID)
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_ENGINEERING_CONTROL_ENABLED, false)
                .putString(KEY_STATUS, "credentials_removed")
                .commit()
        ) { "Could not durably remove the OpenAI tunnel credentials." }
        if (hadCredential) runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
    }

    fun isConfigured(): Boolean =
        read()?.organizationId?.let(ORGANIZATION_ID::matches) == true

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    /** Owner-granted standing scope for typed Friday-only engineering operations. */
    fun isEngineeringControlEnabled(): Boolean =
        prefs.getBoolean(KEY_ENGINEERING_CONTROL_ENABLED, false) && isEnabled()

    fun setEngineeringControlEnabled(enabled: Boolean): Boolean {
        val allowed = enabled && isEnabled()
        check(prefs.edit().putBoolean(KEY_ENGINEERING_CONTROL_ENABLED, allowed).commit()) {
            "Could not persist Friday engineering authorization."
        }
        return allowed
    }

    /** Upgrade existing encrypted credentials without asking the owner to re-enter the API key. */
    fun updateOrganizationId(organizationId: String) = synchronized(credentialLock) {
        val existing = read() ?: error("Existing encrypted OpenAI tunnel credentials are unavailable.")
        save(existing.tunnelId, existing.apiKey, organizationId)
    }

    fun setEnabled(enabled: Boolean): Boolean {
        // This is now the explicit owner grant for the replacement Live Control
        // channel. It no longer depends on credentials for the retired direct
        // OpenAI tunnel transport.
        val allowed = enabled
        check(
            prefs.edit()
                .putBoolean(KEY_ENABLED, allowed)
                .putBoolean(KEY_ENGINEERING_CONTROL_ENABLED, allowed && prefs.getBoolean(KEY_ENGINEERING_CONTROL_ENABLED, false))
                .putString(KEY_STATUS, if (allowed) "starting" else "disabled")
                .commit()
        ) { "Could not persist the Live Control authorization." }
        return allowed
    }

    fun workspaceId(): String = prefs.getString(KEY_WORKSPACE_ID, "").orEmpty()

    fun setWorkspaceId(workspaceId: String) {
        val id = workspaceId.trim()
        require(WORKSPACE_ID.matches(id)) { "Enter a valid ChatGPT workspace ID." }
        check(prefs.edit().putString(KEY_WORKSPACE_ID, id).commit()) {
            "Could not save the ChatGPT workspace association."
        }
    }

    fun status(): String = prefs.getString(KEY_STATUS, "not_configured") ?: "not_configured"

    /** Last redacted native tunnel error, retained across automatic reconnect attempts. */
    fun lastError(): String = prefs.getString(KEY_LAST_ERROR, "").orEmpty()

    /** Redact the exact runtime key before any diagnostic is persisted or displayed. */
    fun redactDiagnostic(error: String): String {
        val apiKey = read()?.apiKey
        val redacted = if (!apiKey.isNullOrBlank()) error.replace(apiKey, "[redacted]") else error
        return redacted.trim()
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .take(MAX_LAST_ERROR_LENGTH)
    }

    fun setLastError(error: String) {
        prefs.edit().putString(KEY_LAST_ERROR, redactDiagnostic(error)).apply()
    }

    fun setStatus(status: String) {
        require(status in ALLOWED_STATUSES)
        val editor = prefs.edit().putString(KEY_STATUS, status)
        if (status == "ready") editor.remove(KEY_LAST_ERROR)
        editor.apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private val credentialLock = Any()
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "friday.openai.secure.tunnel.credentials"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFERENCES = "friday_openai_tunnel_secure"
        private const val KEY_CIPHERTEXT = "credentials_ciphertext"
        private const val KEY_IV = "credentials_iv"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ENGINEERING_CONTROL_ENABLED = "engineering_control_enabled"
        private const val KEY_STATUS = "status"
        private const val KEY_LAST_ERROR = "last_native_error"
        private const val KEY_WORKSPACE_ID = "chatgpt_workspace_id"
        private const val MAX_LAST_ERROR_LENGTH = 600
        private val TUNNEL_ID = Regex("^tunnel_([a-z0-9]{4}_)?[a-z0-9]{32}$")
        private val ORGANIZATION_ID = Regex("^org-[A-Za-z0-9_-]{8,120}$")
        private val WORKSPACE_ID = Regex("^[A-Za-z0-9_-]{4,256}$")
        private val ALLOWED_STATUSES = setOf(
            "not_configured", "configured_disabled", "disabled", "paused", "starting", "ready",
            "failed", "native_library_unavailable", "credentials_removed"
        )
    }
}
