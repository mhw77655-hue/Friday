package ai.friday.assistant.update

import org.junit.Assert.assertEquals
import org.junit.Test

class PendingUpdateVersionRelationTest {
    @Test
    fun olderInstalledVersionMeansCandidateWasNotInstalled() {
        assertEquals(
            PendingUpdateVersionRelation.NOT_INSTALLED,
            classifyPendingUpdateVersion(actualVersion = 10L, expectedVersion = 11L)
        )
    }

    @Test
    fun exactVersionRequiresIdentityVerification() {
        assertEquals(
            PendingUpdateVersionRelation.EXACT,
            classifyPendingUpdateVersion(actualVersion = 11L, expectedVersion = 11L)
        )
    }

    @Test
    fun newerInstalledVersionSupersedesPendingCandidate() {
        assertEquals(
            PendingUpdateVersionRelation.SUPERSEDED,
            classifyPendingUpdateVersion(actualVersion = 12L, expectedVersion = 11L)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroIsNotAValidAndroidVersionCode() {
        classifyPendingUpdateVersion(actualVersion = 1L, expectedVersion = 0L)
    }
}
