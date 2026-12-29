package ai.friday.assistant.research.universal

import ai.friday.assistant.research.ResearchDomain
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FileMechanismsStoreTest {

    @Test
    fun `candidate survives store recreation with complete evidence provenance`() {
        val directory = Files.createTempDirectory("friday-mechanisms").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            val candidate = candidate()
            assertTrue(FileMechanismsStore(file).write(candidate))

            val reopened = FileMechanismsStore(file)
            assertEquals(1, reopened.count())
            assertEquals(candidate, reopened.readById(candidate.id))
            assertEquals(listOf(candidate), reopened.readWhere { it.source == CandidateSource.LOCAL_CATALOG })
            assertFalse(reopened.readById(candidate.id)!!.evidence.supportingFacts.single().observed)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `batch writes accept candidates and identical replays are idempotent`() {
        val directory = Files.createTempDirectory("friday-mechanisms-batch").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            val candidates = listOf(candidate("candidate-batch-a"), candidate("candidate-batch-b"))
            val store = FileMechanismsStore(file)

            assertEquals(2, store.writeAll(candidates))
            assertEquals(2, store.writeAll(candidates))
            assertEquals(2, FileMechanismsStore(file).count())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `identical candidate replay with a new timestamp is idempotent`() {
        val directory = Files.createTempDirectory("friday-mechanisms-replay").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            val original = candidate()
            val store = FileMechanismsStore(file)
            store.write(original)

            assertTrue(store.write(original.copy(createdMs = original.createdMs + 60_000L)))
            val reopened = FileMechanismsStore(file)
            assertEquals(1, reopened.count())
            assertEquals(original, reopened.readById(original.id))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `candidate ids are immutable and cannot overwrite prior evidence`() {
        val directory = Files.createTempDirectory("friday-mechanisms-immutable").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            val original = candidate()
            val store = FileMechanismsStore(file)
            store.write(original)

            assertThrows(java.io.IOException::class.java) {
                store.write(original.copy(name = "silently changed evidence"))
            }
            assertEquals(original, FileMechanismsStore(file).readById(original.id))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `invalid persisted confidence fails closed and is not rewritten`() {
        val directory = Files.createTempDirectory("friday-mechanisms-invalid").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            FileMechanismsStore(file).write(candidate())
            val root = org.json.JSONObject(file.readText())
            root.getJSONArray("candidates").getJSONObject(0).put("confidence", 2.0)
            val invalid = root.toString()
            file.writeText(invalid)

            assertThrows(java.io.IOException::class.java) {
                FileMechanismsStore(file).readAll()
            }
            assertEquals(invalid, file.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `corrupt store fails closed and is not overwritten by a new write`() {
        val directory = Files.createTempDirectory("friday-mechanisms-corrupt").toFile()
        try {
            val file = File(directory, "mechanisms.json")
            val original = """{"schema_version":99,"candidates":[]}"""
            file.writeText(original)

            val store = FileMechanismsStore(file)
            assertThrows(java.io.IOException::class.java) { store.write(candidate()) }
            assertEquals(original, file.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun candidate(id: String = "candidate-durable-1") = MechanismCandidate(
        id = id,
        name = id,
        description = "Persist provenance without changing its evidence class.",
        structure = "hash-linked durable record",
        inputs = listOf("research gap"),
        outputs = listOf("reusable mechanism"),
        constraints = listOf("must be independently tested"),
        confidence = 0.72,
        source = CandidateSource.LOCAL_CATALOG,
        targetDomain = ResearchDomain.DATABASES,
        principle = "retain provenance with the mechanism",
        implementationSketch = "store an immutable evidence-linked candidate",
        evidence = ResearchEvidence(
            id = "evidence-$id",
            status = EvidenceStatus.HYPOTHESIS,
            supportingFacts = listOf(
                SourceFact("fact-$id", "databases", "candidate is not yet verified", "test fixture", observed = false)
            ),
            confidence = 0.72,
            verifiedBy = "",
            caveats = listOf("requires held-out evaluation")
        ),
        createdMs = 123456789L
    )
}
