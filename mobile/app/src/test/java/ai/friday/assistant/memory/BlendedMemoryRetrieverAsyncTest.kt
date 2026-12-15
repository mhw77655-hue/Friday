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
        override var modelId: String = "friday.point.v1:test-model:d=8"
        var calls = 0
        var lastBatch: List<String> = emptyList()
        val batches = mutableListOf<List<String>>()

        override fun embed(text: String): FloatArray =
            throw IllegalStateException("sync embedding must not be used by retrieveAsync")

        override suspend fun embedBatchAsync(texts: List<String>): List<FloatArray> {
            calls++
            lastBatch = texts
            batches += texts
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
        assertEquals("query/context and missing memory vectors use bounded batches", 2, provider.calls)
        assertEquals(
            listOf(
                listOf("brief answers", "current project"),
                listOf("concise answers", "Kotlin and Android")
            ),
            provider.batches
        )
        val stored = store.allNodes()
        assertTrue(stored.all { it.embeddingModelId == provider.modelId })
        assertTrue(stored.all { it.embedding?.size == provider.dimension })

        retriever.retrieveAsync(
            query = "brief answers",
            context = "current project",
            now = 1_000L
        )
        assertEquals("the next turn reuses persisted memory vectors", 3, provider.calls)
        assertEquals(listOf("brief answers", "current project"), provider.lastBatch)

        provider.modelId = "friday.point.v1:replacement-model:d=8"
        retriever.retrieveAsync(
            query = "brief answers",
            context = "current project",
            now = 1_000L
        )
        assertEquals("a model identity change refreshes every candidate vector", 5, provider.calls)
        assertEquals(listOf("concise answers", "Kotlin and Android"), provider.lastBatch)
        assertTrue(store.allNodes().all { it.embeddingModelId == provider.modelId })
    }

    @Test
    fun `async retrieval caps new native memory vectors per turn`() = runBlocking {
        val store = FakeMemoryGraphStore { 1_000L }
        repeat(40) { index ->
            store.addFact("subject-$index", "uses", "memory item $index", "test")
        }
        val provider = BatchProvider()
        val retriever = BlendedMemoryRetriever(
            graphStore = store,
            embeddingProvider = provider,
            scorer = MemoryImportanceScorer(provider, salienceFloor = 0.1f),
            seedCount = 4,
            maxHops = 1
        )

        retriever.retrieveAsync("memory item 17", now = 1_000L)

        assertEquals(2, provider.calls)
        assertEquals("query is embedded separately", listOf("memory item 17"), provider.batches[0])
        assertEquals("at most 32 candidate memories are embedded in one turn", 32, provider.batches[1].size)
        assertEquals(32, store.allNodes().count { it.embeddingModelId == provider.modelId })
    }

    @Test
    fun `async retrieval remains usable when optional vector persistence fails`() = runBlocking {
        val backing = FakeMemoryGraphStore { 1_000L }
        backing.addFact("user", "prefers", "concise answers", "test")
        val store = object : MemoryGraphStore by backing {
            override fun updateEmbedding(id: String, modelId: String, embedding: FloatArray): Boolean {
                throw IllegalStateException("simulated SQLite write failure")
            }
        }
        val provider = BatchProvider()
        val retriever = BlendedMemoryRetriever(
            graphStore = store,
            embeddingProvider = provider,
            scorer = MemoryImportanceScorer(provider, salienceFloor = 0.1f),
            seedCount = 1,
            maxHops = 0
        )

        val results = retriever.retrieveAsync("concise answers", now = 1_000L)

        assertEquals("the current turn uses its in-memory vector despite the failed write", "concise answers", results.single().node.`object`)
        assertEquals(2, provider.calls)
        assertEquals(null, backing.allNodes().single().embeddingModelId)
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
