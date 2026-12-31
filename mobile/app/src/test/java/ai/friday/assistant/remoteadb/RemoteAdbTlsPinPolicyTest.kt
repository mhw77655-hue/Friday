package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbTlsPinPolicyTest {
    private class MemoryPinStore : RemoteAdbCertificatePinStore {
        private val pins = mutableMapOf<String, String>()
        override fun getFingerprint(deviceId: String): String? = pins[deviceId]
        override fun putFingerprintIfAbsent(deviceId: String, fingerprint: String): Boolean {
            if (pins.containsKey(deviceId)) return false
            pins[deviceId] = fingerprint
            return true
        }
        override fun removeFingerprint(deviceId: String): Boolean = pins.remove(deviceId) != null
    }

    @Test fun unpinnedPeerIsRejectedOutsideExplicitPairing() {
        val policy = RemoteAdbTlsPinPolicy(MemoryPinStore())
        assertFalse(policy.verifyPinnedPeer("galaxy-tab-a7", byteArrayOf(1, 2, 3)))
    }

    @Test fun ownerApprovedPairingPinsOnlyAfterSuccessfulPakeCompletion() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val attempt = policy.beginPairing("galaxy-tab-a7", "192.168.1.42", ownerApproved = true)
        val fingerprint = policy.observeTransportPeer(attempt, "192.168.1.42", byteArrayOf(1, 2, 3))
        assertEquals(null, store.getFingerprint("galaxy-tab-a7"))
        assertEquals(fingerprint, policy.completePairing(attempt))
        assertTrue(policy.verifyPinnedPeer("galaxy-tab-a7", byteArrayOf(1, 2, 3)))
    }

    @Test fun pairingRequiresExplicitOwnerApprovalAndExactHost() {
        val policy = RemoteAdbTlsPinPolicy(MemoryPinStore())
        assertThrows(IllegalArgumentException::class.java) {
            policy.beginPairing("galaxy-tab-a7", "192.168.1.42", ownerApproved = false)
        }
        val attempt = policy.beginPairing("galaxy-tab-a7", "192.168.1.42", ownerApproved = true)
        assertThrows(IllegalArgumentException::class.java) {
            policy.observeTransportPeer(attempt, "192.168.1.43", byteArrayOf(1))
        }
    }

    @Test fun abortedPairingNeverPersistsCandidatePin() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val attempt = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        policy.observeTransportPeer(attempt, "tablet.local", byteArrayOf(7, 8, 9))
        policy.abortPairing(attempt)
        assertEquals(null, store.getFingerprint("galaxy-tab-a7"))
        assertThrows(IllegalStateException::class.java) { policy.completePairing(attempt) }
    }

    @Test fun certificateChangeCannotSilentlyRotateExistingPin() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val first = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        policy.observeTransportPeer(first, "tablet.local", byteArrayOf(1, 2, 3))
        val original = policy.completePairing(first)
        assertFalse(policy.verifyPinnedPeer("galaxy-tab-a7", byteArrayOf(3, 2, 1)))
        val second = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        assertThrows(SecurityException::class.java) {
            policy.observeTransportPeer(second, "tablet.local", byteArrayOf(3, 2, 1))
        }
        assertEquals(original, store.getFingerprint("galaxy-tab-a7"))
    }

    @Test fun samePairingSessionCannotObserveTwoDifferentCertificates() {
        val policy = RemoteAdbTlsPinPolicy(MemoryPinStore())
        val attempt = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        policy.observeTransportPeer(attempt, "tablet.local", byteArrayOf(1))
        assertThrows(SecurityException::class.java) {
            policy.observeTransportPeer(attempt, "tablet.local", byteArrayOf(2))
        }
    }

    @Test fun pinRevocationRequiresOwnerApproval() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val attempt = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        policy.observeTransportPeer(attempt, "tablet.local", byteArrayOf(1))
        policy.completePairing(attempt)
        assertThrows(IllegalArgumentException::class.java) {
            policy.revokePin("galaxy-tab-a7", ownerApproved = false)
        }
        policy.revokePin("galaxy-tab-a7", ownerApproved = true)
        assertFalse(policy.verifyPinnedPeer("galaxy-tab-a7", byteArrayOf(1)))
    }
    @Test fun hasPinReportsOnlyPersistedValidFingerprints() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        assertFalse(policy.hasPin("galaxy-tab-a7"))
        val attempt = policy.beginPairing("galaxy-tab-a7", "192.168.1.42", ownerApproved = true)
        policy.observeTransportPeer(attempt, "192.168.1.42", byteArrayOf(4, 5, 6))
        assertFalse(policy.hasPin("galaxy-tab-a7"))
        policy.completePairing(attempt)
        assertTrue(policy.hasPin("galaxy-tab-a7"))
    }

    @Test fun persistedPinMustRepresentThePostPairingTransportPeer() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val attempt = policy.beginPairing("galaxy-tab-a7", "192.168.1.42", ownerApproved = true)
        val pairingEndpointCertificate = byteArrayOf(1, 2, 3)
        val transportEndpointCertificate = byteArrayOf(9, 8, 7)

        // The pairing TLS certificate only protects the PAKE exchange. The
        // persistent pin must be enrolled from the separate ADB transport TLS
        // endpoint after PAKE succeeds and the transport is verified.
        policy.observeTransportPeer(attempt, "192.168.1.42", transportEndpointCertificate)
        policy.completePairing(attempt)

        assertTrue(policy.verifyPinnedPeer("galaxy-tab-a7", transportEndpointCertificate))
        assertFalse(policy.verifyPinnedPeer("galaxy-tab-a7", pairingEndpointCertificate))
    }


    @Test fun reissuedTlsCertificateWithSameAdbdPublicKeyKeepsThePinValid() {
        val store = MemoryPinStore()
        val policy = RemoteAdbTlsPinPolicy(store)
        val keyPair = java.security.KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048)
        }.generateKeyPair()
        val stableSubjectPublicKeyInfo = keyPair.public.encoded

        val firstPairing = policy.beginPairing("galaxy-tab-a7", "tablet.local", ownerApproved = true)
        policy.observeTransportPeer(firstPairing, "tablet.local", stableSubjectPublicKeyInfo)
        policy.completePairing(firstPairing)

        // AOSP can issue a new self-signed X.509 wrapper around the same
        // process-wide adbd RSA key on a later TLS handshake. Certificate
        // metadata changes, but the public-key identity does not.
        assertTrue(policy.verifyPinnedPeer("galaxy-tab-a7", keyPair.public.encoded.copyOf()))

        val rotatedKey = java.security.KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048)
        }.generateKeyPair()
        assertFalse(policy.verifyPinnedPeer("galaxy-tab-a7", rotatedKey.public.encoded))
    }

}
