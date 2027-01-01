package ai.friday.assistant.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

class FridayTerminalEnvironmentTest {
    private fun environment(): FridayTerminalEnvironment {
        val root = Files.createTempDirectory("friday-terminal-test").toFile()
        val hostBins = listOf(File("/usr/bin"), File("/bin"))
        val groupSignaler = TerminalProcessGroupSignaler { processGroupId ->
            val killer = ProcessBuilder(
                "/bin/kill", "-KILL", "--", "-$processGroupId"
            ).start()
            check(killer.waitFor(2, TimeUnit.SECONDS) && killer.exitValue() == 0) {
                "Host test could not terminate the isolated process group."
            }
        }
        return FridayTerminalEnvironment(
            rootDirectory = root,
            shellExecutable = File("/bin/sh"),
            setsidExecutable = File("/usr/bin/setsid"),
            sleepExecutable = File("/usr/bin/sleep"),
            systemBinDirectories = hostBins,
            processGroupSignaler = groupSignaler
        )
    }

    @Test
    fun executesCommandInsidePrivateWorkspaceAndCapturesExitCode() {
        val terminal = environment()

        val result = terminal.execute("printf 'Friday terminal ready'; exit 7")

        assertEquals("Friday terminal ready", result.output)
        assertEquals(7, result.exitCode)
        assertFalse(result.timedOut)
        assertFalse(result.outputLimitExceeded)
    }

    @Test
    fun rejectsWorkingDirectoryTraversal() {
        val terminal = environment()

        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("pwd", workingDirectory = "../")
        }
    }

    @Test
    fun rejectsSymlinkThatEscapesPrivateWorkspace() {
        val terminal = environment()
        val outside = Files.createTempDirectory("friday-terminal-outside")
        val link = File(terminal.workspaceDirectory, "outside")
        Files.createSymbolicLink(link.toPath(), outside)

        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("pwd", workingDirectory = "outside")
        }
    }

    @Test
    fun terminatesTimedOutCommandAndItsProcessGroup() {
        val terminal = environment()

        val result = terminal.execute(
            script = "sleep 5",
            timeoutMs = TimeUnit.MILLISECONDS.toMillis(100)
        )

        assertTrue(result.timedOut)
        assertEquals(null, result.exitCode)
    }

    @Test
    fun reapsBackgroundChildrenWhenTheForegroundShellExits() {
        val terminal = environment()
        val marker = File(terminal.homeDirectory, "orphan-marker")
        val quotedMarker = "'" + marker.absolutePath.replace("'", "'\\''") + "'"

        val result = terminal.execute(
            script = "(sleep 1; printf orphan > $quotedMarker) & exit 0"
        )

        assertEquals(0, result.exitCode)
        Thread.sleep(1_300)
        assertFalse("Background command survived its Builder task.", marker.exists())
    }

    @Test
    fun capsCapturedOutputAndTerminatesNoisyCommand() {
        val terminal = environment()

        val result = terminal.execute(
            script = "i=0; while [ \"\\$i\" -lt 10000 ]; do printf 1234567890; i=$((i+1)); done",
            maxOutputBytes = 128
        )

        assertTrue(result.outputLimitExceeded)
        assertTrue(result.output.toByteArray().size <= 128)
    }

    @Test
    fun suppliesFridayOwnedHomeAndPrefixWithoutInheritingCallerEnvironment() {
        val terminal = environment()

        val result = terminal.execute(
            script = "printf '%s|%s|%s' \"\\$HOME\" \"\\$PREFIX\" \"\\$PATH\""
        )

        assertEquals(
            "${terminal.homeDirectory.absolutePath}|${terminal.prefixDirectory.absolutePath}|" +
                "${terminal.binDirectory.absolutePath}:/usr/bin:/bin",
            result.output
        )
        assertEquals(0, result.exitCode)
    }

    @Test
    fun rejectsOverridesOfProtectedExecutionEnvironment() {
        val terminal = environment()

        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("true", environment = mapOf("PATH" to "/tmp/attacker-bin"))
        }
    }
}
