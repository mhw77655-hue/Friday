package ai.friday.assistant.model

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Non-ARM Android targets must still bind the isolated service and receive an
 * honest degraded runtime status. Missing architecture-specific executables
 * are a capability gap, never a reason to crash the service process.
 */
@RunWith(AndroidJUnit4::class)
class InferenceServiceAbiFallbackInstrumentedTest {

    @Test
    fun nonArm64TargetBindsAndReportsDegradedRuntimeInsteadOfCrashing() {
        assumeTrue(
            "This fallback test is specifically for non-ARM64 targets.",
            Build.SUPPORTED_ABIS.firstOrNull() != "arm64-v8a"
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val connected = CountDownLatch(1)
        val responseReceived = CountDownLatch(1)
        val response = AtomicReference<Bundle?>()
        val reply = Messenger(Handler(Looper.getMainLooper()) { message ->
            if (message.what == InferenceService.MSG_RESPONSE) {
                response.set(Bundle(message.data))
                responseReceived.countDown()
            }
            true
        })
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                if (service != null) {
                    val request = Message.obtain(null, InferenceService.MSG_INSPECT_RUNTIME).apply {
                        arg1 = 7001
                        replyTo = reply
                        data = Bundle()
                    }
                    Messenger(service).send(request)
                }
                connected.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }

        assertTrue(
            "InferenceService should bind even when its native worker ABI is unsupported.",
            context.bindService(Intent(context, InferenceService::class.java), connection, Context.BIND_AUTO_CREATE)
        )
        try {
            assertTrue("InferenceService did not bind.", connected.await(15, TimeUnit.SECONDS))
            assertTrue("InferenceService did not answer its runtime inspection request.", responseReceived.await(15, TimeUnit.SECONDS))
            val result = response.get()
            assertNotNull("Runtime inspection response is missing.", result)
            assertTrue("Runtime inspection should succeed as a diagnostic operation.", result!!.getBoolean(InferenceService.KEY_OK))
            assertTrue(
                "Unsupported ABI must be reported as degraded, not ready.",
                result.getString(InferenceService.KEY_RUNTIME_STATE) == ModelBackendRuntimeState.SERVICE_DEGRADED.name
            )
            assertTrue(
                "The reason for unavailable native inference must be explicit.",
                !result.getString(InferenceService.KEY_ERROR).isNullOrBlank()
            )
        } finally {
            runCatching { context.unbindService(connection) }
        }
    }
}
