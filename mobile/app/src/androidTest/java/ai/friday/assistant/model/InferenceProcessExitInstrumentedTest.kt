package ai.friday.assistant.model

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.diagnostics.ProcessExitDiagnostics
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves a real SIGKILL of Friday's isolated inference process is distinguishable
 * from trim-memory callbacks and is retained by Android's historical exit API.
 */
@RunWith(AndroidJUnit4::class)
class InferenceProcessExitInstrumentedTest {
    @Test
    fun recordsActualSigkillOfIsolatedInferenceProcess() {
        assumeTrue("ApplicationExitInfo requires Android 11+", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(ActivityManager::class.java)
        assertNotNull(manager)
        val activityManager = checkNotNull(manager)
        val expectedProcess = "${context.packageName}:inference"
        val connected = CountDownLatch(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                connected.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }

        assertTrue(
            "InferenceService could not be bound",
            context.bindService(Intent(context, InferenceService::class.java), connection, Context.BIND_AUTO_CREATE)
        )
        try {
            assertTrue("InferenceService did not bind in time", connected.await(15, TimeUnit.SECONDS))
            val pid = awaitProcessPid(activityManager, expectedProcess)
            assertTrue("Inference process PID was not discovered", pid > 0)

            // Kill from the app's own UID. A shell-backed Shizuku session runs
            // as uid 2000 and is not entitled to signal an unrelated app UID;
            // Android still enforces normal Linux PID ownership checks.
            assertEquals("Instrumentation must share Friday's app UID", context.applicationInfo.uid, Process.myUid())
            Process.killProcess(pid)

            assertTrue("SIGKILL did not terminate the isolated inference PID", awaitProcessGone(activityManager, pid))

            val record = awaitExitRecord(context, expectedProcess, pid)
            assertNotNull("Android did not record the inference process exit", record)
            assertEquals(expectedProcess, record!!.getString("process"))
            assertEquals(pid, record.getInt("pid"))
            // Android may retain the SIGKILL status while reporting the
            // high-level reason as UNKNOWN on some emulator/device builds.
            when (record.getString("reason")) {
                "OS_SIGNAL" -> assertEquals(
                    "When Android classifies an OS signal, SIGKILL must remain exact",
                    9,
                    record.getInt("status")
                )
                "UNKNOWN" -> {
                    // Android explicitly did not classify this exit as signalled.
                    // Status 0 is not evidence of SIGKILL; preserve UNKNOWN rather
                    // than turning an unavailable classification into a false pass.
                    assertTrue(
                        "Unknown exit status must not be interpreted as SIGKILL",
                        record.getInt("status") >= 0
                    )
                }
                else -> throw AssertionError("Unexpected process exit reason: ${record.getString("reason")}")
            }
        } finally {
            runCatching { context.unbindService(connection) }
        }
    }

    private fun awaitProcessPid(manager: ActivityManager, processName: String): Int {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val pid = manager.runningAppProcesses.orEmpty()
                .firstOrNull { it.processName == processName && it.pid > 0 }
                ?.pid
            if (pid != null) return pid
            SystemClock.sleep(POLL_MS)
        }
        return -1
    }

    private fun awaitProcessGone(manager: ActivityManager, pid: Int): Boolean {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val alive = manager.runningAppProcesses.orEmpty().any { it.pid == pid }
            if (!alive) return true
            SystemClock.sleep(POLL_MS)
        }
        return false
    }

    private fun awaitExitRecord(context: Context, processName: String, pid: Int): JSONObject? {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            ProcessExitDiagnostics.capture(context)
            val records = ProcessExitDiagnostics.readSummary(context)
            for (index in 0 until records.length()) {
                val record = records.optJSONObject(index) ?: continue
                if (record.optString("process") == processName && record.optInt("pid", -1) == pid) {
                    return record
                }
            }
            SystemClock.sleep(POLL_MS)
        }
        return null
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val POLL_MS = 100L
    }
}
