package ai.friday.assistant.remoteadb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbHostIdentityPolicyTest {
    private class MemoryStore : RemoteAdbHostIdentityStore {
        var fingerprint: String? = null
        override fun readFingerprint() = fingerprint
        override fun saveFingerprint(fingerprint: String) { this.fingerprint = fingerprint }
        override fun clearFingerprint() { fingerprint = null }
    }

    @Test fun successfulOwnerApprovedPairingRemembersTheStableHostIdentity() {
        val store = MemoryStore()
        val policy = RemoteAdbHostIdentityPolicy(store)
        val identity = "a".repeat(64)
        policy.markPaired(identity, ownerApproved = true)
        assertTrue(policy.isPaired())
        assertTrue(policy.isPaired(identity))
    }

    @Test fun reconnectRejectsAChangedOrMissingHostIdentity() {
        val policy = RemoteAdbHostIdentityPolicy(MemoryStore())
        policy.markPaired("a".repeat(64), ownerApproved = true)
        assertFalse(policy.isPaired("b".repeat(64)))
        assertFalse(policy.isPaired("not-a-fingerprint"))
    }

    @Test fun explicitPairingCanReplaceAStaleHostIdentityAfterKeyRotation() {
        val policy = RemoteAdbHostIdentityPolicy(MemoryStore())
        policy.markPaired("a".repeat(64), ownerApproved = true)
        policy.markPaired("b".repeat(64), ownerApproved = true)
        assertFalse(policy.isPaired("a".repeat(64)))
        assertTrue(policy.isPaired("b".repeat(64)))
    }

    @Test fun ownerApprovalIsRequiredToEnrollOrForget() {
        val policy = RemoteAdbHostIdentityPolicy(MemoryStore())
        assertThrows(IllegalArgumentException::class.java) {
            policy.markPaired("a".repeat(64), ownerApproved = false)
        }
        policy.markPaired("a".repeat(64), ownerApproved = true)
        assertThrows(IllegalArgumentException::class.java) { policy.forget(ownerApproved = false) }
        assertTrue(policy.isPaired())
        policy.forget(ownerApproved = true)
        assertFalse(policy.isPaired())
    }
}
