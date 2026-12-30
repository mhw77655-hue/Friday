package ai.friday.assistant.remoteadb

/**
 * Tracks the stable ADB host identity that the tablet accepted during PAKE pairing.
 *
 * AOSP ADB Wi-Fi deliberately does not authenticate the server certificate to
 * the host: the device's TLS server certificate is ephemeral and may rotate
 * whenever Wireless debugging/adbd restarts. The tablet authenticates Friday's
 * persistent client key instead. Never persist-pin the tablet's transient cert.
 */
internal class RemoteAdbHostIdentityPolicy(
    private val store: RemoteAdbHostIdentityStore
) {
    fun markPaired(hostPublicKeyFingerprint: String, ownerApproved: Boolean) {
        require(ownerApproved) { "remote_adb_pairing_owner_approval_required" }
        require(FINGERPRINT_PATTERN.matches(hostPublicKeyFingerprint)) {
            "remote_adb_host_identity_fingerprint_invalid"
        }
        store.saveFingerprint(hostPublicKeyFingerprint)
    }

    fun isPaired(hostPublicKeyFingerprint: String): Boolean {
        if (!FINGERPRINT_PATTERN.matches(hostPublicKeyFingerprint)) return false
        return store.readFingerprint() == hostPublicKeyFingerprint
    }

    fun isPaired(): Boolean = store.readFingerprint()?.let(FINGERPRINT_PATTERN::matches) == true

    fun forget(ownerApproved: Boolean) {
        require(ownerApproved) { "remote_adb_pairing_revocation_owner_approval_required" }
        store.clearFingerprint()
    }

    companion object {
        private val FINGERPRINT_PATTERN = Regex("^[0-9a-f]{64}$")
    }
}

internal interface RemoteAdbHostIdentityStore {
    fun readFingerprint(): String?
    fun saveFingerprint(fingerprint: String)
    fun clearFingerprint()
}
