package ai.friday.assistant.terminal

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FridayTerminalEnvironmentInstrumentedTest {
    @Test
    fun androidToyboxShellExecutesAndReapsTheWholeCommandProcessGroup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "terminal-instrumented-test")
        root.deleteRecursively()
        try {
            val terminal = FridayTerminalEnvironment(rootDirectory = root)
            val basic = terminal.execute("printf 'android-terminal-ready'")
            assertEquals("android-terminal-ready", basic.output)
            assertTrue(basic.succeeded)

            val marker = File(terminal.homeDirectory, "background-child-survived")
            val escaped = "'" + marker.absolutePath.replace("'", "'\\''") + "'"
            val completed = terminal.execute(
                script = "(sleep 1; printf orphan > $escaped) & exit 0"
            )
            assertEquals(0, completed.exitCode)
            Thread.sleep(1_300)
            assertFalse("Terminal left a background child running after command completion.", marker.exists())

            val timedOut = terminal.execute("sleep 5", timeoutMs = 100L)
            assertTrue(timedOut.timedOut)
            assertEquals(null, timedOut.exitCode)

            val noisy = terminal.execute(
                "i=0; while [ \"\\$i\" -lt 10000 ]; do printf 1234567890; i=$((i+1)); done",
                maxOutputBytes = 128
            )
            assertTrue(noisy.outputLimitExceeded)
            assertTrue(noisy.output.toByteArray().size <= 128)
        } finally {
            root.deleteRecursively()
        }
    }
}
