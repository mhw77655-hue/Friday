package ai.friday.assistant.memory

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidMemoryGraphStoreForgetInstrumentedTest {
    @Test
    fun forgettingRedactsCurrentAndSupersededRowsWithoutDeletingHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "forget-redaction-${UUID.randomUUID()}.db"
        val store = AndroidMemoryGraphStore(context, databaseName)
        try {
            store.addFact(
                subject = "Sara",
                predicate = "locker_code",
                `object` = "4471",
                source = "user-memory"
            )
            // Supersede the first row so the test proves forget sweeps history,
            // not merely the current query projection.
            store.addFact(
                subject = "Sara",
                predicate = "locker_code",
                `object` = "replacement",
                source = "correction"
            )
            assertEquals(2L, store.nodeCount())
            assertEquals(1, store.removeContaining("4471"))

            val allRows = store.allNodes()
            assertEquals("forget preserves graph row identity/history", 2, allRows.size)
            assertTrue(
                "no current or superseded graph field retains forgotten plaintext",
                allRows.none { node ->
                    listOf(node.subject, node.predicate, node.`object`, node.source)
                        .any { it.contains("4471") }
                }
            )
            assertFalse(store.query().any { it.`object`.contains("4471") })
        } finally {
            store.close()
            context.deleteDatabase(databaseName)
        }
    }
}
