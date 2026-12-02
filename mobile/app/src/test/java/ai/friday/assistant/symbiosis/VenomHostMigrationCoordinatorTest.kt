package ai.friday.assistant.symbiosis

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VenomHostMigrationCoordinatorTest {
    private class Host(
        override val hostId: String,
        private val checkpoints: MutableMap<String, ByteArray> = mutableMapOf(),
        var allowPrepare: Boolean = true,
        var allowImport: Boolean = true,
        var allowVerify: Boolean = true,
        var allowQuiesce: Boolean = true,
        var allowActivate: Boolean = true,
        var allowDeactivate: Boolean = true,
        var throwOnDeactivate: Boolean = false
    ) : VenomMigrationHost {
        var prepared = false
        var quiesced = false
        var active = hostId == "source"
        var aborted = false
        var resumed = false

        override suspend fun prepare(entityId: String, continuity: VenomContinuityCapsule): Boolean {
            prepared = allowPrepare
            return allowPrepare
        }
        override suspend fun exportCheckpoint(reference: String): ByteArray? = checkpoints[reference]?.copyOf()
        override suspend fun importCheckpoint(reference: String, bytes: ByteArray, sha256: String): Boolean {
            val actual = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            if (!allowImport || actual != sha256) return false
            checkpoints[reference] = bytes.copyOf()
            return true
        }
        override suspend fun verifyImported(entityId: String, continuity: VenomContinuityCapsule) =
            allowVerify && continuity.checkpointReferences.values.all { it in checkpoints }
        override suspend fun quiesce(entityId: String): Boolean {
            quiesced = allowQuiesce
            if (quiesced) active = false
            return quiesced
        }
        override suspend fun activate(entityId: String, continuity: VenomContinuityCapsule): Boolean {
            active = allowActivate
            return allowActivate
        }
        override suspend fun resume(entityId: String) {
            resumed = true
            active = true
            quiesced = false
        }
        override suspend fun deactivate(entityId: String): Boolean {
            if (throwOnDeactivate) error("simulated source retirement failure")
            if (!allowDeactivate) return false
            active = false
            return true
        }
        override suspend fun abort(entityId: String) {
            aborted = true
            prepared = false
        }
    }

    private val capsule = VenomContinuityCapsule(
        activeTaskIds = setOf("task-1"),
        checkpointReferences = mapOf("task-1" to "checkpoint://task-1"),
        memoryRevision = 7,
        identityRevision = 3
    )

    @Test fun commitsOnlyAfterDestinationImportsAndVerifiesContinuity() = runBlocking {
        val source = Host("source", mutableMapOf("checkpoint://task-1" to "state".toByteArray()))
        val destination = Host("destination")
        val result = VenomHostMigrationCoordinator().migrate("friday-id", capsule, source, destination)
        assertEquals(VenomMigrationStatus.COMMITTED, result.status)
        assertEquals(1, result.transferredCheckpointCount)
        assertFalse(source.active)
        assertTrue(destination.active)
    }

    @Test fun failedDestinationActivationResumesOriginalHost() = runBlocking {
        val source = Host("source", mutableMapOf("checkpoint://task-1" to "state".toByteArray()))
        val destination = Host("destination", allowActivate = false)
        val result = VenomHostMigrationCoordinator().migrate("friday-id", capsule, source, destination)
        assertEquals(VenomMigrationStatus.DESTINATION_ACTIVATION_FAILED, result.status)
        assertTrue(source.active)
        assertTrue(source.resumed)
        assertFalse(destination.active)
        assertTrue(destination.aborted)
    }

    @Test fun failedCheckpointVerificationNeverQuiescesSource() = runBlocking {
        val source = Host("source", mutableMapOf("checkpoint://task-1" to "state".toByteArray()))
        val destination = Host("destination", allowVerify = false)
        val result = VenomHostMigrationCoordinator().migrate("friday-id", capsule, source, destination)
        assertEquals(VenomMigrationStatus.DESTINATION_VERIFY_FAILED, result.status)
        assertTrue(source.active)
        assertFalse(source.quiesced)
        assertTrue(destination.aborted)
    }


    @Test fun thrownSourceCleanupNeverReactivatesOldHostAlongsideDestination() = runBlocking {
        val source = Host(
            "source",
            mutableMapOf("checkpoint://task-1" to "state".toByteArray()),
            throwOnDeactivate = true
        )
        val destination = Host("destination")
        val result = VenomHostMigrationCoordinator().migrate("friday-id", capsule, source, destination)
        assertEquals(VenomMigrationStatus.COMMITTED_SOURCE_CLEANUP_PENDING, result.status)
        assertFalse(source.active)
        assertTrue(destination.active)
        assertFalse(source.resumed)
    }

    @Test fun sourceCleanupFailureIsReportedWithoutClaimingMigrationFailed() = runBlocking {
        val source = Host(
            "source",
            mutableMapOf("checkpoint://task-1" to "state".toByteArray()),
            allowDeactivate = false
        )
        val destination = Host("destination")
        val result = VenomHostMigrationCoordinator().migrate("friday-id", capsule, source, destination)
        assertEquals(VenomMigrationStatus.COMMITTED_SOURCE_CLEANUP_PENDING, result.status)
        assertFalse(source.active)
        assertTrue(destination.active)
    }
}
