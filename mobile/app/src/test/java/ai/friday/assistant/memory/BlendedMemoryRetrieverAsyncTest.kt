package ai.friday.assistant.memory

import ai.friday.assistant.onefriday.FakeMemoryGraphStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlendedMemoryRetrieverAsyncTest {
    private class BatchProvider : EmbeddingProvider {
        override val dimension: Int = 8
        override val modelId: String = "friday.point.v1:test-model:d=8"
        var calls = 0
        var lastBatch: List<String> = emptyList()

        override fun embed(text: String): FloatArray =
            throw IllegalStateException("sync embedding must not be used by retrieveAsync")

        override suspend fun embedBatchAsync(texts: List<String>): List<FloatArray> {
            calls++
            lastBatch = texts
            return texts.mapIndexed { index, text ->
                FloatArray(dimension) { bit ->
                    if ((text.length + index + bit) % 2 == 0) 1f else -1f
                }
            }
        }
    }

    @Test
    fun `async retrieval batches query context and memory vectors then persists model identity`() = runBlocking {
        val store = FakeMemoryGraphStore { 1_000L }
        store.addFact("user", "prefers", "concise answers", "test")
        store.addFact("project", "uses", "Kotlin and Android", "test")
        val provider = BatchProvider()
        val scorer = MemoryImportanceScorer(provider, salienceFloor = 0.1f)
        val retriever = BlendedMemoryRetriever(
            graphStore = store,
            embeddingProvider = provider,
            scorer = scorer,
            seedCount = 2,
            maxHops = 1
        )

        val results = retriever.retrieveAsync(
            query = "brief answers",
            context = "current project",
            now = 1_000L
        )

        assertTrue(results.isNotEmpty())
        assertEquals("one native batch is used for the complete retrieval", 1, provider.calls)
        assertEquals(
            listOf("brief answers", "current project", "concise answers", "Kotlin and Android"),
            provider.lastBatch
        )
        val stored = store.allNodes()
        assertTrue(stored.all { it.embeddingModelId == provider.modelId })
        assertTrue(stored.all { it.embedding?.size == provider.dimension })
    }

    @Test
    fun `async retrieval keeps lexical fallback when no native model is warm`() = runBlocking {
        val store = FakeMemoryGraphStore { 1_000L }
        store.addFact("user", "prefers", "concise direct answers", "test")
        val unavailable = object : EmbeddingProvider {
            override val dimension: Int = 8
            override val modelId: String = "friday.point.pending"
            var calls = 0
            override fun embed(text: String): FloatArray =
                throw IllegalStateException("no warm native model")
            override suspend fun embedBatchAsync(texts: List<String>): List<FloatArray> {
                calls++
                throw IllegalStateException("no warm native model")
            }
        }
        val retriever = BlendedMemoryRetriever(
            graphStore = store,
            embeddingProvider = unavailable,
            scorer = MemoryImportanceScorer(unavailable, salienceFloor = 0.1f),
            seedCount = 1,
            maxHops = 0
        )

        val result = retriever.retrieveAsync("concise direct answers", now = 1_000L)

        assertEquals("lexical retrieval remains available", "concise direct answers", result.single().node.`object`)
        assertFalse("failed embedding is not persisted", store.allNodes().single().embeddingModelId == unavailable.modelId)
        assertNotNull(result.single())
    }
}
