package ai.friday.assistant.remoteadb

import android.content.Context

/** Encrypted-at-rest is not needed for a public-key fingerprint; the ADB private key remains Keystore-backed. */
internal class AndroidRemoteAdbHostIdentityStore(context: Context) : RemoteAdbHostIdentityStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun readFingerprint(): String? =
        preferences.getString(FINGERPRINT_KEY, null)?.takeIf(FINGERPRINT_PATTERN::matches)

    override fun saveFingerprint(fingerprint: String) {
        require(FINGERPRINT_PATTERN.matches(fingerprint)) {
            "remote_adb_host_identity_fingerprint_invalid"
        }
        check(preferences.edit().putString(FINGERPRINT_KEY, fingerprint).commit()) {
            "remote_adb_host_identity_store_write_failed"
        }
    }

    override fun clearFingerprint() {
        check(preferences.edit().remove(FINGERPRINT_KEY).commit()) {
            "remote_adb_host_identity_store_clear_failed"
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "friday_remote_adb_host_pairing_v1"
        const val FINGERPRINT_KEY = "paired_host_public_key_sha256"
        val FINGERPRINT_PATTERN = Regex("^[0-9a-f]{64}$")
    }
}
