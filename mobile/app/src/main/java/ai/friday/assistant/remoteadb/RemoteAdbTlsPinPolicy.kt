package ai.friday.assistant.remoteadb

import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/**
 * Stores and verifies the tablet's ADB TLS peer public-key pin (X.509 SubjectPublicKeyInfo).
 *
 * Pairing is the only trust-on-first-use path: the caller must have obtained
 * explicit owner approval and the ADB PAKE pairing exchange must complete
 * before [completePairing] persists the observed public-key fingerprint.
 * Normal connections fail closed when no pin exists.
 */
internal class RemoteAdbTlsPinPolicy(
    private val store: RemoteAdbCertificatePinStore
) {
    private val lock = Any()
    private val attempts = mutableMapOf<String, AttemptState>()

    fun beginPairing(
        deviceId: String,
        expectedHost: String,
        ownerApproved: Boolean
    ): PairingAttempt = synchronized(lock) {
        require(ownerApproved) { "remote_adb_pairing_owner_approval_required" }
        val id = validateDeviceId(deviceId)
        val host = normalizeHost(expectedHost)
        require(attempts.values.none { it.deviceId == id }) { "remote_adb_pairing_already_active" }
        val token = UUID.randomUUID().toString()
        attempts[token] = AttemptState(id, host, null)
        PairingAttempt(token, id, host)
    }

    /**
     * Called by the TLS trust manager during the first post-PAKE ADB transport TLS handshake.
     * A new certificate may be observed only for the explicitly approved host.
     * If a pin already exists, pairing cannot silently rotate it.
     */
    fun observeTransportPeer(
        attempt: PairingAttempt,
        peerHost: String,
        publicKeyDer: ByteArray
    ): String = synchronized(lock) {
        val state = requireAttempt(attempt)
        require(normalizeHost(peerHost) == state.expectedHost) {
            "remote_adb_pairing_peer_host_mismatch"
        }
        val fingerprint = fingerprintPublicKeySha256(publicKeyDer)
        val existing = store.getFingerprint(state.deviceId)
        if (existing != null && !constantTimeHexEquals(existing, fingerprint)) {
            throw SecurityException("remote_adb_certificate_pin_mismatch")
        }
        val previous = state.observedFingerprint
        if (previous != null && !constantTimeHexEquals(previous, fingerprint)) {
            throw SecurityException("remote_adb_pairing_certificate_changed")
        }
        state.observedFingerprint = fingerprint
        fingerprint
    }

    /**
     * Persist the candidate only after the caller confirms that ADB's PAKE
     * pairing protocol completed successfully.
     */
    fun completePairing(attempt: PairingAttempt): String = synchronized(lock) {
        val state = requireAttempt(attempt)
        val candidate = state.observedFingerprint
            ?: throw IllegalStateException("remote_adb_pairing_certificate_not_observed")
        val existing = store.getFingerprint(state.deviceId)
        if (existing != null) {
            if (!constantTimeHexEquals(existing, candidate)) {
                throw SecurityException("remote_adb_certificate_pin_mismatch")
            }
        } else if (!store.putFingerprintIfAbsent(state.deviceId, candidate)) {
            val raced = store.getFingerprint(state.deviceId)
            if (raced == null || !constantTimeHexEquals(raced, candidate)) {
                throw SecurityException("remote_adb_certificate_pin_race")
            }
        }
        attempts.remove(attempt.token)
        candidate
    }

    fun abortPairing(attempt: PairingAttempt) = synchronized(lock) {
        requireAttempt(attempt)
        attempts.remove(attempt.token)
        Unit
    }

    fun hasPin(deviceId: String): Boolean =
        store.getFingerprint(validateDeviceId(deviceId))?.let(PIN_PATTERN::matches) == true

    /** Normal ADB transports are never allowed to trust an unpinned peer. */
    fun verifyPinnedPeer(deviceId: String, publicKeyDer: ByteArray): Boolean {
        val id = validateDeviceId(deviceId)
        val expected = store.getFingerprint(id) ?: return false
        val actual = fingerprintPublicKeySha256(publicKeyDer)
        return constantTimeHexEquals(expected, actual)
    }

    /** Explicit owner action only; never call this on a TLS mismatch/reconnect. */
    fun revokePin(deviceId: String, ownerApproved: Boolean) = synchronized(lock) {
        require(ownerApproved) { "remote_adb_pin_revocation_owner_approval_required" }
        store.removeFingerprint(validateDeviceId(deviceId))
        Unit
    }

    private fun requireAttempt(attempt: PairingAttempt): AttemptState {
        val state = attempts[attempt.token]
            ?: throw IllegalStateException("remote_adb_pairing_attempt_unknown")
        require(state.deviceId == attempt.deviceId && state.expectedHost == attempt.expectedHost) {
            "remote_adb_pairing_attempt_mismatch"
        }
        return state
    }

    private data class AttemptState(
        val deviceId: String,
        val expectedHost: String,
        var observedFingerprint: String?
    )

    companion object {
        internal fun fingerprintPublicKeySha256(publicKeyDer: ByteArray): String {
            require(publicKeyDer.isNotEmpty() && publicKeyDer.size <= MAX_PUBLIC_KEY_BYTES) {
                "remote_adb_public_key_size_invalid"
            }
            return MessageDigest.getInstance("SHA-256")
                .digest(publicKeyDer)
                .joinToString("") { "%02x".format(Locale.ROOT, it) }
        }

        internal fun constantTimeHexEquals(expected: String, actual: String): Boolean {
            if (!PIN_PATTERN.matches(expected) || !PIN_PATTERN.matches(actual)) return false
            return MessageDigest.isEqual(
                decodeHex(expected),
                decodeHex(actual)
            )
        }

        private fun decodeHex(value: String): ByteArray =
            ByteArray(value.length / 2) { index ->
                value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }

        private fun validateDeviceId(value: String): String {
            require(DEVICE_ID_PATTERN.matches(value)) { "remote_adb_device_id_invalid" }
            return value
        }

        private fun normalizeHost(value: String): String {
            val host = value.trim().lowercase(Locale.ROOT)
            require(host.isNotEmpty() && host.length <= 253 && host.none { it.isWhitespace() }) {
                "remote_adb_host_invalid"
            }
            return host
        }

        private const val MAX_PUBLIC_KEY_BYTES = 16 * 1024
        private val PIN_PATTERN = Regex("^[0-9a-f]{64}$")
        private val DEVICE_ID_PATTERN = Regex("^[A-Za-z0-9._:-]{1,64}$")
    }
}

internal data class PairingAttempt internal constructor(
    internal val token: String,
    internal val deviceId: String,
    internal val expectedHost: String
)

internal interface RemoteAdbCertificatePinStore {
    fun getFingerprint(deviceId: String): String?
    fun putFingerprintIfAbsent(deviceId: String, fingerprint: String): Boolean
    fun removeFingerprint(deviceId: String): Boolean
}
