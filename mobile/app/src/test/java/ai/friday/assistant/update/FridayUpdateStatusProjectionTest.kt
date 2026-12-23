package ai.friday.assistant.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayUpdateStatusProjectionTest {
    @Test
    fun staleUpToDateMessageCannotOverrideInstalledPackageManagerIdentity() {
        val projection = FridayUpdateStatusProjection.project(
            lastRecordedStatus = "Friday is up to date (version code 2587).",
            installedVersionCode = 2590L
        )

        assertTrue(projection.isStale)
        assertEquals(2587L, projection.reportedVersionCode)
        assertEquals(
            "Stored update check reports version code 2587, but PackageManager reports installed version code 2590. The stored status is stale.",
            projection.status
        )
    }

    @Test
    fun matchingUpToDateMessageRemainsUnchanged() {
        val original = "Friday is up to date (version code 2590)."
        val projection = FridayUpdateStatusProjection.project(original, 2590L)

        assertFalse(projection.isStale)
        assertEquals(original, projection.status)
        assertEquals(2590L, projection.reportedVersionCode)
    }

    @Test
    fun nonVersionStatusIsPreservedWithoutInventingAComparison() {
        val original = "Post-update health check passed."
        val projection = FridayUpdateStatusProjection.project(original, 2590L)

        assertFalse(projection.isStale)
        assertEquals(original, projection.status)
        assertNull(projection.reportedVersionCode)
    }

    @Test
    fun unavailableInstalledIdentityDoesNotRewriteHistoricalStatus() {
        val original = "Friday is up to date (version code 2587)."
        val projection = FridayUpdateStatusProjection.project(original, null)

        assertFalse(projection.isStale)
        assertEquals(original, projection.status)
        assertEquals(2587L, projection.reportedVersionCode)
    }
}
