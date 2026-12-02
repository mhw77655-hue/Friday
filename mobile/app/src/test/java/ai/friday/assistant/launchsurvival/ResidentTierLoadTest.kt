package ai.friday.assistant.launchsurvival

import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionSource
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.StrataModelBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Historical test location retained to guard the resident-tier boundary:
 * machine-side Strata must never be injected into the offline human runtime.
 */
class ResidentTierLoadTest {
    @Test
    fun `Strata backend is rejected by the offline human ModelManager`() {
        val backend = StrataModelBackend(
            StrataCloudProvider(StrataConnectionSource { null })
        )

        val failure = runCatching {
            ModelManager(
                context = null,
                scope = CoroutineScope(Dispatchers.Default),
                backend = backend
            )
        }.exceptionOrNull()

        assertTrue(
            "machine-side inference must remain outside the human conversation runtime",
            failure is IllegalArgumentException
        )
    }
}
