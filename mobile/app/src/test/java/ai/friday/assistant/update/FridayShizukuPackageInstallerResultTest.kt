package ai.friday.assistant.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShizukuPackageInstallerResultTest {
    @Test
    fun lostBinderReplyAfterCommitIsAmbiguousNotPreCommitUnavailable() {
        val result = classifyShizukuCommitResult(null, 2000)
        assertTrue(result is FridayShizukuPackageInstaller.Result.Ambiguous)
    }

    @Test
    fun exactPackageManagerSuccessIsInstalled() {
        val result = classifyShizukuCommitResult(
            "status=installed;package=ai.friday.assistant;version=1876",
            2000
        )
        assertTrue(result is FridayShizukuPackageInstaller.Result.Installed)
        assertEquals(2000, (result as FridayShizukuPackageInstaller.Result.Installed).uid)
    }

    @Test
    fun nonSuccessPackageManagerResponseIsRejected() {
        val result = classifyShizukuCommitResult(
            "status=failure;package=ai.friday.assistant;reason=INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            2000
        )
        assertTrue(result is FridayShizukuPackageInstaller.Result.Rejected)
    }
}
