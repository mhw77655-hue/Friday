package ai.friday.assistant.remoteadb

/**
 * Tracks the stable ADB host identity that the tablet accepted during PAKE pairing.
 *
 * Friday separately pins the exact TLS certificate presented by the ADB connect
 * endpoint. The pairing endpoint's certificate is not reused for that pin. The
 * tablet also authenticates Friday's persistent Keystore-backed client key.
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
