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

    private fun candidate() = MechanismCandidate(
        id = "candidate-durable-1",
        name = "content-addressed evidence",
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
            id = "evidence-durable-1",
            status = EvidenceStatus.HYPOTHESIS,
            supportingFacts = listOf(
                SourceFact("fact-durable-1", "databases", "candidate is not yet verified", "test fixture", observed = false)
            ),
            confidence = 0.72,
            verifiedBy = "",
            caveats = listOf("requires held-out evaluation")
        ),
        createdMs = 123456789L
    )
}
