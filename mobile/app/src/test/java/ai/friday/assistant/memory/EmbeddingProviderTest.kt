package ai.friday.assistant.memory

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.Arrays

/**
 * Contract tests for Galaxy Memory's embedding storage and ranking primitives.
 *
 * The JVM suite uses [TestEmbeddingProvider], a deterministic reference double,
 * to validate vector dimensions, quantization, persistence and nearest-neighbour
 * ordering. It does NOT prove that Friday ships a learned embedding model.
 *
 * Production currently uses [UnavailableEmbeddingProvider] because the former
 * localhost llama-server endpoint is not packaged. The app therefore fails
 * fast and uses lexical memory retrieval. Learned semantic embeddings remain
 * explicitly unavailable until a real Friday-owned on-device backend is added
 * and verified.
 */
@RunWith(JUnit4::class)
class EmbeddingProviderTest {

    private val provider = TestEmbeddingProvider(dimension = 256)

    @Test
    fun `embed returns a real fixed dimension vector that is not a stub`() {
        val v = provider.embed("FRIDAY remembers the user prefers concise replies.")
        assertEquals(256, v.size)
        assertEquals(256, provider.dimension)
        var mag = 0f
        for (x in v) mag += x * x
        assertTrue("embedding must be a real non-zero vector", mag > 0f)
    }

    @Test
    fun `embed is deterministic across calls`() {
        val a = provider.embed("stable deterministic embedding")
        val b = provider.embed("stable deterministic embedding")
        assertTrue("same input must yield identical vector", Arrays.equals(a, b))
    }

    @Test
    fun `binaryQuantize packs one bit per dimension into dimension over 8 bytes`() {
        val v = provider.embed("binary quantization check")
        assertEquals(256, v.size)
        val blob = EmbeddingMath.binaryQuantize(v)
        assertEquals("stored BLOB length must equal dimension/8", 256 / 8, blob.size)
        // Sign-of-value: every float contributes exactly one bit.
        for (i in v.indices) {
            val expectedBit = if (v[i] >= 0f) 1 else 0
            val packedBit = (blob[i / 8].toInt() shr (7 - (i % 8))) and 1
            assertEquals("bit $i must mirror the sign of component $i", expectedBit, packedBit)
        }
    }

    @Test
    fun `similar sentences have measurably lower Hamming distance than unrelated sentences`() {
        val similarA = provider.embed("A cat sat on the mat")
        val similarB = provider.embed("a cat sat on a mat")
        val unrelatedB = provider.embed("the train left the station at noon")

        val simBlobA = EmbeddingMath.binaryQuantize(similarA)
        val simBlobB = EmbeddingMath.binaryQuantize(similarB)
        val unrelBlobB = EmbeddingMath.binaryQuantize(unrelatedB)

        val similarDist = EmbeddingMath.hammingDistance(simBlobA, simBlobB)
        val unrelatedDist = EmbeddingMath.hammingDistance(simBlobA, unrelBlobB)

        assertTrue(
            "similar pair Hamming ($similarDist) must be measurably lower than unrelated ($unrelatedDist)",
            similarDist < unrelatedDist
        )
    }

    @Test
    fun `embedding model is dedicated small and decoupled from stage 4`() {
        // A stable, dedicated embedding model id — not an alias for whatever
        // Stage 4 will later pick as the reasoning backbone.
        assertTrue(provider.modelId.startsWith("friday-test-embed-v1:"))
        assertEquals(256, provider.dimension)
        // Deterministic + offline: identical output with zero external state.
        val first = provider.embed("offline deterministic check")
        val second = provider.embed("offline deterministic check")
        assertTrue(Arrays.equals(first, second))
    }

    @Test
    fun `real persisted binary BLOB rows retrieved via genuine Hamming nearest neighbour query`() {
        val store = KotlinVectorStore(dimension = provider.dimension, modelId = provider.modelId)
        try {
            // Stored BLOBs are dimension/8 bytes, from the real vector output.
            val target = "A cat sat on the mat"
            val query = "a cat sat on a mat" // paraphrase, shares cat/sat/on/mat
            val distractor1 = "the train left the station at noon"
            val distractor2 = "quantum particles behave strangely"

            val targetVec = provider.embed(target)
            store.upsert("t1", target, targetVec, mapOf("kind" to "memory"))
            store.upsert("d1", distractor1, provider.embed(distractor1))
            store.upsert("d2", distractor2, provider.embed(distractor2))

            // Querying with the target's own vector returns itself at distance 0
            // via Hamming over the persisted rows.
            val top = store.nearest(targetVec, k = 1)
            assertEquals(1, top.size)
            assertEquals("t1", top[0].id)
            assertEquals(0, top[0].distance)
            assertEquals("memory", top[0].metadata["kind"])

            // Querying with a paraphrase NOT stored verbatim surfaces the
            // semantically-close target ahead of the unrelated distractors —
            // genuine Hamming KNN over stored BLOBs, not an exact-text match.
            val near = store.nearest(provider.embed(query), k = 3)
            assertEquals("t1", near[0].id)
            val targetDist = near.first { it.id == "t1" }.distance
            val minDistractorDist = near.filter { it.id != "t1" }.minOf { it.distance }
            assertTrue(
                "semantic target (Hamming $targetDist) must rank closer than distractors ($minDistractorDist)",
                targetDist < minDistractorDist
            )
        } finally {
            store.close()
        }
    }

    @Test
    fun `nearest neighbours are returned in ascending Hamming distance order`() {
        val store = KotlinVectorStore(dimension = provider.dimension, modelId = provider.modelId)
        try {
            store.upsert("a", "alpha cat sat mat", provider.embed("alpha cat sat mat"))
            store.upsert("b", "beta dog ran park", provider.embed("beta dog ran park"))
            store.upsert("c", "gamma sun moon star", provider.embed("gamma sun moon star"))

            val results = store.nearest(provider.embed("cat sat mat"), k = 3)
            assertEquals(3, results.size)
            for (i in 1 until results.size) {
                assertTrue(
                    "results must be ordered by ascending Hamming distance",
                    results[i - 1].distance <= results[i].distance
                )
            }
            assertEquals("a", results[0].id)
        } finally {
            store.close()
        }
    }

    @Test
    fun `unavailable embedding capability is reported once across repeated retrieval attempts`() {
        var reports = 0
        val provider = UnavailableEmbeddingProvider(onUnavailable = { reports++ })

        repeat(3) {
            assertThrows(EmbeddingUnavailableException::class.java) {
                provider.embed("semantic retrieval request")
            }
        }

        assertEquals("one diagnostic per provider instance, not one per turn", 1, reports)
    }

    @Test
    fun `missing local embedding backend fails immediately without probing localhost`() {
        val provider = UnavailableEmbeddingProvider()
        assertEquals(256, provider.dimension)
        assertEquals("friday-embedding-unavailable-v1:d=256", provider.modelId)
        assertThrows(EmbeddingUnavailableException::class.java) {
            provider.embed("memory retrieval must remain available")
        }
        // Legacy callers are source-compatible but no longer issue HTTP requests.
        assertThrows(EmbeddingUnavailableException::class.java) {
            NeuralEmbeddingProvider().embed("no server is installed")
        }
        val blob = EmbeddingMath.binaryQuantize(FloatArray(256))
        assertEquals(32, blob.size)
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingMath.binaryQuantize(FloatArray(7))
        }
    }
}
