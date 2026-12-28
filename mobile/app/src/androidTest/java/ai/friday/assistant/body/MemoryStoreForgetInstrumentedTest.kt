package ai.friday.assistant.body

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.memory.provenance.JsonlTombstoneStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MemoryStoreForgetInstrumentedTest {
    @Test
    fun forgetRemovesFactsEpisodesAndPreventsRelearningFromDiskAndLiveWrites() = runBlocking {
        val base = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(base.cacheDir, "memory-store-forget-${System.nanoTime()}")
        assertTrue(
            "could not create isolated app-private test directory: ${root.absolutePath}",
            root.mkdirs() || root.isDirectory
        )
        val isolated = object : ContextWrapper(base) {
            override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val tombstones = JsonlTombstoneStore(File(root, "forget-tombstones.jsonl"))
        val store = MemoryStore(isolated, scope)
        try {
            store.attachTombstoneStore(tombstones)
            store.awaitReady()
            store.storeFact("locker_code", "4471")
            store.storeEpisodic("Sara's locker code is 4471")
            store.storePreference("locker_code", "4471")

            tombstones.tombstone("memory-locker-code", "Sara's locker code is 4471")
            val removed = store.purgeContaining("Sara's locker code is 4471")
            store.awaitPersisted()
            assertTrue("all matching memory carriers are removed", removed >= 3)
            assertTrue(store.queryMemories("4471", limit = 20).isEmpty())
            assertNull(store.getFact("locker_code"))
            assertNull(store.getPreference("locker_code"))

            store.storeFact("locker_code", "4471")
            store.storeEpisodic("The locker code is 4471")
            assertTrue("tombstoned facts cannot be re-learned", store.queryMemories("4471", limit = 20).isEmpty())
            store.awaitPersisted()

            val restarted = MemoryStore(isolated, scope)
            restarted.attachTombstoneStore(tombstones)
            restarted.awaitReady()
            assertTrue("forgotten plaintext must not return after restart", restarted.queryMemories("4471", limit = 20).isEmpty())
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            root.deleteRecursively()
        }
    }
}
