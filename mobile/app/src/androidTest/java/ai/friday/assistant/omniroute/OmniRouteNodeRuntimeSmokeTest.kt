package ai.friday.assistant.omniroute

import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Device proof for the embedded Node 24 runtime foundation.
 *
 * This is deliberately a real Android process test: Node runs in
 * :omniroute_smoke, binds loopback, opens built-in SQLite and uses Friday's
 * private HOME/TMPDIR/DATA_DIR. It is not a mock and does not use Termux,
 * Docker, a downloaded runtime or a remote server.
 */
@RunWith(AndroidJUnit4::class)
class OmniRouteNodeRuntimeSmokeTest {
    @Test
    fun embeddedNode24RunsLoopbackHttpAndBuiltinSqliteInIsolatedProcess() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val runtimeRoot = File(context.noBackupFilesDir, "omniroute-smoke")
        val home = File(runtimeRoot, "home")
        val temporary = File(context.cacheDir, "omniroute-smoke/tmp")
        val intent = Intent(context, OmniRouteNodeSmokeService::class.java)

        context.startForegroundService(intent)

        val client = OkHttpClient.Builder()
            .connectTimeout(500, TimeUnit.MILLISECONDS)
            .readTimeout(500, TimeUnit.MILLISECONDS)
            .callTimeout(1, TimeUnit.SECONDS)
            .build()
        val deadline = SystemClock.elapsedRealtime() + 30_000L
        var payload: JSONObject? = null
        var lastFailure: Throwable? = null

        while (SystemClock.elapsedRealtime() < deadline && payload == null) {
            try {
                client.newCall(
                    Request.Builder().url("http://127.0.0.1:20128/health").build()
                ).execute().use { response ->
                    if (response.isSuccessful) {
                        payload = JSONObject(response.body?.string().orEmpty())
                    }
                }
            } catch (failure: Throwable) {
                lastFailure = failure
            }
            if (payload == null) SystemClock.sleep(100L)
        }

        assertNotNull("embedded Node did not expose its health endpoint; last failure=$lastFailure", payload)
        val result = requireNotNull(payload)
        assertEquals("android", result.getString("platform"))
        assertTrue("unexpected embedded Node version: ${result.getString("version")}",
            result.getString("version").startsWith("v24.22.1"))
        assertTrue("Node Mobile build marker is missing", result.optString("mobile").isNotBlank())
        assertEquals("sqlite-ok", result.getString("sqlite"))
        assertEquals(runtimeRoot.absolutePath, result.getString("cwd"))
        assertEquals(home.absolutePath, result.getString("home"))
        assertEquals(temporary.absolutePath, result.getString("tmp"))

        // Stop only the isolated smoke process. The main Friday test process
        // must remain alive while Node handles SIGTERM and closes its listener.
        context.startService(
            Intent(context, OmniRouteNodeSmokeService::class.java)
                .setAction(OmniRouteNodeSmokeService.ACTION_STOP)
        )
        val stopDeadline = SystemClock.elapsedRealtime() + 5_000L
        var stopped = false
        while (SystemClock.elapsedRealtime() < stopDeadline && !stopped) {
            try {
                client.newCall(
                    Request.Builder().url("http://127.0.0.1:20128/health").build()
                ).execute().use { }
            } catch (_: Throwable) {
                stopped = true
            }
            if (!stopped) SystemClock.sleep(100L)
        }
        assertTrue("isolated Node process did not release its loopback listener", stopped)
    }
}
