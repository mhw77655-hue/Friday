package ai.friday.assistant.voice

import android.content.ContextWrapper
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory

class VoiceModelManagerTest {
    @Test fun activeModelReusesItsAdmissionLeaseAndReferenceCountsCorrectly() = runBlocking {
        val root = createTempDirectory(prefix = "friday-voice-model-").toFile()
        val context = object : ContextWrapper(null) {
            override fun getFilesDir(): File = root
        }
        val entry = VoiceModelManifest.moonshineArabicV2
        val modelDir = File(root, "voice/models/${entry.id}").apply { mkdirs() }
        (listOf(entry.modelFile, entry.tokensFile) + entry.requiredFiles)
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { File(modelDir, it).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) } }
        val admissionCalls = AtomicInteger(0)
        val manager = VoiceModelManager(
            context = context,
            governor = null,
            scope = CoroutineScope(Dispatchers.Unconfined),
            admissionGate = { admissionCalls.incrementAndGet(); null }
        )

        try {
            assertTrue(manager.acquire(entry).isSuccess)
            assertEquals(1, manager.statusFlow(entry.id).value.activeRequests)
            assertTrue(manager.acquire(entry).isSuccess)
            assertEquals(1, admissionCalls.get())
            assertEquals(2, manager.statusFlow(entry.id).value.activeRequests)

            manager.release(entry)
            assertEquals(1, manager.statusFlow(entry.id).value.activeRequests)
            manager.release(entry)
            assertEquals(0, manager.statusFlow(entry.id).value.activeRequests)
            manager.unload(entry)
            assertEquals(0L, manager.statusFlow(entry.id).value.memoryMb)
        } finally {
            root.deleteRecursively()
        }
    }
}
