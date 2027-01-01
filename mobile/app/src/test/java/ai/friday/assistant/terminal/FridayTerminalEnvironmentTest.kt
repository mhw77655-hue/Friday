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
        return FridayTerminalEnvironment(
            rootDirectory = root,
            shellExecutable = File("/bin/sh")
        )
    }

    @Test
    fun executesCommandInsidePrivateWorkspaceAndCapturesExitCode() {
        val terminal = environment()

        val result = terminal.execute(
            script = "printf 'Friday terminal ready'; exit 7"
        )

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
    fun terminatesTimedOutCommand() {
        val terminal = environment()

        val result = terminal.execute(
            script = "exec sleep 5",
            timeoutMs = TimeUnit.MILLISECONDS.toMillis(100)
        )

        assertTrue(result.timedOut)
        assertEquals(null, result.exitCode)
    }

    @Test
    fun capsCapturedOutputAndTerminatesNoisyCommand() {
        val terminal = environment()

        val result = terminal.execute(
            script = "i=0; while [ \"$i\" -lt 10000 ]; do printf 1234567890; i=$((i+1)); done",
            maxOutputBytes = 128
        )

        assertTrue(result.outputLimitExceeded)
        assertTrue(result.output.toByteArray().size <= 128)
    }

    @Test
    fun suppliesFridayOwnedHomeAndPrefixWithoutInheritingCallerEnvironment() {
        val terminal = environment()

        val result = terminal.execute(
            script = "printf '%s|%s|%s' \"$HOME\" \"$PREFIX\" \"$PATH\""
        )

        assertEquals(
            "${terminal.homeDirectory.absolutePath}|${terminal.prefixDirectory.absolutePath}|" +
                "${terminal.binDirectory.absolutePath}:/system/bin:/system/xbin",
            result.output
        )
        assertEquals(0, result.exitCode)
    }
}
