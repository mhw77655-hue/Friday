package ai.friday.assistant.model

import ai.friday.assistant.cloud.MutableStrataConnectionSource
import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.env.ModelProviderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The human conversation model manager is an offline boundary.
 *
 * Strata belongs to CloudModelRouter for machine-side work. Passing a Strata
 * backend into this manager is an architecture error, not a recoverable
 * provider outage. Machine-side Strata connectivity is covered by the cloud
 * provider/router tests.
 */
class OfflineHumanModelBoundaryTest {
    @Test
    fun `human model manager rejects machine-side Strata backend`() {
        val source = MutableStrataConnectionSource()
        val result = runCatching {
            ModelManager(
                context = null,
                scope = CoroutineScope(Dispatchers.IO),
                backend = StrataModelBackend(StrataCloudProvider(source)),
                resourceGovernor = ResourceGovernor(),
                autoSweep = false
            )
        }

        assertTrue(
            "Strata must remain outside Friday's offline human conversation runtime",
            result.exceptionOrNull() is IllegalArgumentException
        )
    }

    @Test
    fun `offline manager exposes no cloud provider profile`() {
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.IO),
            resourceGovernor = ResourceGovernor(),
            autoSweep = false
        )

        assertTrue(
            manager.availableProviders.value.all {
                it.providerType != ModelProviderType.CLOUD &&
                    it.providerType != ModelProviderType.REMOTE_FRIDAY
            }
        )
    }
}
