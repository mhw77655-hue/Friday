package ai.friday.assistant.symbiosis

import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

enum class VenomMigrationStatus {
    COMMITTED,
    COMMITTED_SOURCE_CLEANUP_PENDING,
    REJECTED_IDENTITY,
    REJECTED_REVISION,
    PREPARE_FAILED,
    CHECKPOINT_TRANSFER_FAILED,
    DESTINATION_VERIFY_FAILED,
    SOURCE_QUIESCE_FAILED,
    DESTINATION_ACTIVATION_FAILED,
    FAILED
}

data class VenomMigrationResult(
    val status: VenomMigrationStatus,
    val sourceHostId: String,
    val destinationHostId: String,
    val transferredCheckpointCount: Int = 0,
    val message: String
)

interface VenomMigrationHost {
    val hostId: String
    suspend fun prepare(entityId: String, continuity: VenomContinuityCapsule): Boolean
    suspend fun exportCheckpoint(reference: String): ByteArray?
    suspend fun importCheckpoint(reference: String, bytes: ByteArray, sha256: String): Boolean
    suspend fun verifyImported(entityId: String, continuity: VenomContinuityCapsule): Boolean
    /** Stop accepting new work while preserving the source's recoverable state. */
    suspend fun quiesce(entityId: String): Boolean
    suspend fun activate(entityId: String, continuity: VenomContinuityCapsule): Boolean
    suspend fun resume(entityId: String)
    suspend fun deactivate(entityId: String): Boolean
    suspend fun abort(entityId: String)
}

/**
 * Two-phase Venom host handoff.
 *
 * Destination preparation and checkpoint verification happen before the
 * source is quiesced. The source remains the active host until the destination
 * has accepted the same identity and continuity revisions. If destination
 * activation fails, the source is resumed. A failed source cleanup after a
 * successful destination activation is reported distinctly; it is never
 * misreported as a failed migration or silently ignored.
 */
class VenomHostMigrationCoordinator {
    suspend fun migrate(
        entityId: String,
        continuity: VenomContinuityCapsule,
        source: VenomMigrationHost,
        destination: VenomMigrationHost
    ): VenomMigrationResult {
        fun result(status: VenomMigrationStatus, count: Int = 0, message: String) =
            VenomMigrationResult(status, source.hostId, destination.hostId, count, message)

        if (entityId.isBlank() || source.hostId == destination.hostId) {
            return result(VenomMigrationStatus.REJECTED_IDENTITY, message = "Entity and distinct host identities are required")
        }
        if (continuity.identityRevision < 0L || continuity.memoryRevision < 0L) {
            return result(VenomMigrationStatus.REJECTED_REVISION, message = "Continuity revisions must be non-negative")
        }

        var sourceQuiesced = false
        var destinationPrepared = false
        var destinationActivated = false
        var transferred = 0
        try {
            if (!destination.prepare(entityId, continuity)) {
                return result(VenomMigrationStatus.PREPARE_FAILED, message = "Destination refused preparation")
            }
            destinationPrepared = true

            val references = continuity.checkpointReferences.values.distinct()
            for (reference in references) {
                val bytes = source.exportCheckpoint(reference)
                    ?: return abortBeforeCommit(destination, entityId, result(
                        VenomMigrationStatus.CHECKPOINT_TRANSFER_FAILED, transferred,
                        "Source could not export checkpoint $reference"
                    ))
                val digest = sha256(bytes)
                if (!destination.importCheckpoint(reference, bytes, digest)) {
                    return abortBeforeCommit(destination, entityId, result(
                        VenomMigrationStatus.CHECKPOINT_TRANSFER_FAILED, transferred,
                        "Destination rejected checkpoint $reference"
                    ))
                }
                transferred++
            }

            if (!destination.verifyImported(entityId, continuity)) {
                return abortBeforeCommit(destination, entityId, result(
                    VenomMigrationStatus.DESTINATION_VERIFY_FAILED, transferred,
                    "Destination did not verify identity and imported checkpoints"
                ))
            }
            if (!source.quiesce(entityId)) {
                return abortBeforeCommit(destination, entityId, result(
                    VenomMigrationStatus.SOURCE_QUIESCE_FAILED, transferred,
                    "Source could not safely quiesce"
                ))
            }
            sourceQuiesced = true

            if (!destination.activate(entityId, continuity)) {
                source.resume(entityId)
                sourceQuiesced = false
                destination.abort(entityId)
                destinationPrepared = false
                return result(
                    VenomMigrationStatus.DESTINATION_ACTIVATION_FAILED, transferred,
                    "Destination activation failed; source resumed and remains authoritative"
                )
            }

            destinationActivated = true
            if (!source.deactivate(entityId)) {
                // Source is already quiesced, so it cannot accept concurrent
                // work. Destination is authoritative; report cleanup explicitly.
                return result(
                    VenomMigrationStatus.COMMITTED_SOURCE_CLEANUP_PENDING, transferred,
                    "Destination is active; source remains quiesced pending cleanup"
                )
            }
            sourceQuiesced = false
            destinationPrepared = false
            return result(
                VenomMigrationStatus.COMMITTED, transferred,
                "Identity-preserving host migration committed"
            )
        } catch (cancelled: CancellationException) {
            if (sourceQuiesced && !destinationActivated) runCatching { source.resume(entityId) }
            if (destinationPrepared && !destinationActivated) runCatching { destination.abort(entityId) }
            throw cancelled
        } catch (failure: Exception) {
            if (destinationActivated) {
                // Destination is already authoritative. Never resume a second
                // active host merely because source retirement threw.
                return result(
                    VenomMigrationStatus.COMMITTED_SOURCE_CLEANUP_PENDING, transferred,
                    "Destination is active; source remains quiesced after cleanup error"
                )
            }
            if (sourceQuiesced) runCatching { source.resume(entityId) }
            if (destinationPrepared) runCatching { destination.abort(entityId) }
            return result(
                VenomMigrationStatus.FAILED, transferred,
                "Migration failed safely: ${failure::class.simpleName}"
            )
        }
    }

    private suspend fun abortBeforeCommit(
        destination: VenomMigrationHost,
        entityId: String,
        result: VenomMigrationResult
    ): VenomMigrationResult {
        runCatching { destination.abort(entityId) }
        return result
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
