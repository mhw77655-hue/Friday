package ai.friday.assistant.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class FridayUpdateResumableDownloadTest {
    @Test
    fun resumesExistingPartialWithRangeAndIfRangeValidator() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = MockWebServer()
        val payload = ByteArray(48 * 1024) { (it % 251).toByte() }
        val offset = 12 * 1024
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes $offset-${payload.lastIndex}/${payload.size}")
                .setHeader("Content-Length", payload.size - offset)
                .setHeader("ETag", "\"stable-v1\"")
                .setBody(Buffer().write(payload, offset, payload.size - offset))
        )
        server.start()

        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val destination = File(staging, "resume-instrumented.apk")
        val partial = File(staging, destination.name + ".part")
        val metadata = File(staging, destination.name + ".part.json")
        partial.writeBytes(payload.copyOfRange(0, offset))
        val url = server.url("/friday.apk").toString()
        metadata.writeText(
            JSONObject()
                .put("url", url)
                .put("validator", "\"stable-v1\"")
                .put("validator_header", "ETag")
                .toString()
        )

        try {
            val client = FridayUpdateClient(
                context,
                OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(5, TimeUnit.SECONDS)
                    .callTimeout(0, TimeUnit.MILLISECONDS)
                    .build()
            )
            client.download(url, destination) { _, _ -> }

            val request = server.takeRequest()
            assertEquals("bytes=$offset-", request.getHeader("Range"))
            assertEquals("\"stable-v1\"", request.getHeader("If-Range"))
            assertArrayEquals(payload, destination.readBytes())
            assertFalse(partial.exists())
            assertFalse(metadata.exists())
        } finally {
            server.shutdown()
            destination.delete()
            partial.delete()
            metadata.delete()
        }
    }

    @Test
    fun serverReturningFullBodyAfterRangeRestartsInsteadOfAppending() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = MockWebServer()
        val original = ByteArray(8 * 1024) { 1 }
        val replacement = ByteArray(10 * 1024) { (it % 127).toByte() }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", replacement.size)
                .setHeader("ETag", "\"replacement-v2\"")
                .setBody(Buffer().write(replacement))
        )
        server.start()

        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val destination = File(staging, "restart-instrumented.apk")
        val partial = File(staging, destination.name + ".part")
        val metadata = File(staging, destination.name + ".part.json")
        partial.writeBytes(original)
        val url = server.url("/friday.apk").toString()
        metadata.writeText(
            JSONObject()
                .put("url", url)
                .put("validator", "\"stable-v1\"")
                .put("validator_header", "ETag")
                .toString()
        )

        try {
            val client = FridayUpdateClient(
                context,
                OkHttpClient.Builder().callTimeout(0, TimeUnit.MILLISECONDS).build()
            )
            client.download(url, destination) { _, _ -> }

            val request = server.takeRequest()
            assertEquals("bytes=${original.size}-", request.getHeader("Range"))
            assertArrayEquals(replacement, destination.readBytes())
        } finally {
            server.shutdown()
            destination.delete()
            partial.delete()
            metadata.delete()
        }
    }
}
