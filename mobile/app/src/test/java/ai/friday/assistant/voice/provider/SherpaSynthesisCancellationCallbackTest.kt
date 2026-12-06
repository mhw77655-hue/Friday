package ai.friday.assistant.voice.provider

import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Test

class SherpaSynthesisCancellationCallbackTest {
    @Test
    fun `native callback continues until cancellation is requested`() {
        val cancelled = AtomicBoolean(false)
        val callback = SherpaSynthesisCancellationCallback(cancelled)

        assertEquals(1, callback.invoke(floatArrayOf(0.1f, -0.1f)))
        cancelled.set(true)
        assertEquals(0, callback.invoke(floatArrayOf(0.1f, -0.1f)))
    }
}
