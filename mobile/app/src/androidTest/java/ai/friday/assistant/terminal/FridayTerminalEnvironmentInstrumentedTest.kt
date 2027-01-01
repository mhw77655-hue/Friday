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
    fun managedProcessDrainsBeyondCaptureLimitAndReapsBackgroundChildren() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "terminal-managed-instrumented-test")
        root.deleteRecursively()
        val terminal = FridayTerminalEnvironment(rootDirectory = root)
        val runtime = File(root, "managed-runtime").apply { mkdirs() }
        val markerFile = File(runtime, "managed-child-survived")
        val pidFile = File(runtime, "managed-child.pid")
        val escapedMarker = "'" + markerFile.absolutePath.replace("'", "'\\''") + "'"
        val escapedPid = "'" + pidFile.absolutePath.replace("'", "'\\''") + "'"
        val script = "(sleep 1; printf orphan > $escapedMarker) & echo \$! > $escapedPid; " +
            "i=0; while [ \$i -lt 10000 ]; do printf 1234567890; i=\$((i+1)); done; wait"
        var session: ManagedTerminalProcess? = null
        try {
            val managed = terminal.startManaged(
                command = listOf("/system/bin/sh", "-c", script),
                workingDirectory = runtime,
                maxOutputBytes = 128
            )
            session = managed
            val deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5)
            while (!pidFile.isFile && System.nanoTime() < deadline) Thread.sleep(10)
            assertTrue("Managed child process did not start.", pidFile.isFile)
            assertTrue("Managed process exited when its bounded log buffer filled.", managed.isAlive)
            Thread.sleep(200)
            assertTrue("Managed process must remain alive while draining excess output.", managed.isAlive)
            managed.close()
            session = null
            val completed = managed.awaitExit()
            assertTrue("Managed output truncation must be reported without killing the process.", completed.outputLimitExceeded)
            Thread.sleep(1_300)
            assertFalse("Managed terminal left a background child alive after close.", markerFile.exists())
        } finally {
            session?.close()
            root.deleteRecursively()
        }
    }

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
                "i=0; while [ \"\$i\" -lt 10000 ]; do printf 1234567890; i=$((i+1)); done",
                maxOutputBytes = 128
            )
            assertTrue(noisy.outputLimitExceeded)
            assertTrue(noisy.output.toByteArray().size <= 128)
        } finally {
            root.deleteRecursively()
        }
    }
}
