package ai.friday.assistant.symbiosis

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class VenomContinuityStoreTest {
    @Test fun persistsIdentityTasksAndCheckpointReferencesAcrossStoreInstances() {
        val directory = Files.createTempDirectory("venom-continuity").toFile()
        try {
            val file = File(directory, "continuity.properties")
            val expected = VenomContinuityCapsule(
                activeTaskIds = setOf("task,one", "task:two"),
                checkpointReferences = mapOf(
                    "task,one" to "checkpoint://host-a/path:with,delimiters",
                    "task:two" to "checkpoint://host-b/second"
                ),
                memoryRevision = 42,
                identityRevision = 9
            )
            VenomContinuityStore(file).save("friday-identity", expected)

            val restored = VenomContinuityStore(file).load("friday-identity")
            assertEquals(expected, restored)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun refusesToLoadContinuityForAnotherIdentity() {
        val directory = Files.createTempDirectory("venom-identity").toFile()
        try {
            val store = VenomContinuityStore(File(directory, "continuity.properties"))
            store.save("friday-a", VenomContinuityCapsule(identityRevision = 2))
            try {
                store.load("friday-b")
                fail("Continuity must never be silently attached to a different identity")
            } catch (_: IllegalStateException) {
                // Expected: identity mismatch fails closed.
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun refusesRevisionRollback() {
        val directory = Files.createTempDirectory("venom-revision").toFile()
        try {
            val store = VenomContinuityStore(File(directory, "continuity.properties"))
            store.save("friday", VenomContinuityCapsule(memoryRevision = 10, identityRevision = 4))
            try {
                store.save("friday", VenomContinuityCapsule(memoryRevision = 9, identityRevision = 4))
                fail("Memory revision rollback must be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun corruptSchemaFailsClosedInsteadOfResettingIdentity() {
        val directory = Files.createTempDirectory("venom-corrupt").toFile()
        try {
            val file = File(directory, "continuity.properties")
            file.writeText("schema=999\nentity=ZnJpZGF5\n")
            try {
                VenomContinuityStore(file).load("friday")
                fail("Unknown schema must not be treated as an empty identity")
            } catch (_: IllegalStateException) {
                // Expected.
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
