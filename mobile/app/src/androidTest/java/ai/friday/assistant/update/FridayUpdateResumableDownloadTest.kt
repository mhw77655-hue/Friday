package ai.friday.assistant.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    @Test
    fun interruptedFirstAttemptKeepsBytesAndNextAttemptResumesThem() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = MockWebServer()
        val payload = ByteArray(96 * 1024) { (it % 239).toByte() }
        val validator = "\"resumable-v1\""
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", payload.size)
                .setHeader("ETag", validator)
                .setBody(Buffer().write(payload))
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
        )
        server.start()

        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val destination = File(staging, "interrupted-instrumented.apk")
        val partial = File(staging, destination.name + ".part")
        val metadata = File(staging, destination.name + ".part.json")
        val url = server.url("/friday.apk").toString()
        val client = FridayUpdateClient(
            context,
            OkHttpClient.Builder()
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .build()
        )

        try {
            runCatching { client.download(url, destination) { _, _ -> } }
            val retainedBytes = partial.length()
            assertTrue("An interrupted transfer must retain a non-empty partial APK.", retainedBytes > 0L)
            assertTrue("Resume metadata must survive the failed attempt.", metadata.isFile)
            server.takeRequest()

            server.enqueue(
                MockResponse()
                    .setResponseCode(206)
                    .setHeader("Content-Range", "bytes $retainedBytes-${payload.lastIndex}/${payload.size}")
                    .setHeader("Content-Length", payload.size - retainedBytes)
                    .setHeader("ETag", validator)
                    .setBody(Buffer().write(payload, retainedBytes.toInt(), payload.size - retainedBytes.toInt()))
            )
            client.download(url, destination) { _, _ -> }

            val resumedRequest = server.takeRequest()
            assertEquals("bytes=$retainedBytes-", resumedRequest.getHeader("Range"))
            assertEquals(validator, resumedRequest.getHeader("If-Range"))
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            server.shutdown()
            destination.delete()
            partial.delete()
            metadata.delete()
        }
    }


    @Test
    fun partialWithoutRepresentationValidatorIsDiscardedBeforeFreshDownload() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = MockWebServer()
        val payload = ByteArray(16 * 1024) { (it % 239).toByte() }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", payload.size)
                .setBody(Buffer().write(payload))
        )
        server.start()

        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val destination = File(staging, "no-validator-instrumented.apk")
        val partial = File(staging, destination.name + ".part")
        val metadata = File(staging, destination.name + ".part.json")
        partial.writeBytes(ByteArray(4096) { 7 })
        val url = server.url("/friday.apk").toString()
        metadata.writeText(
            JSONObject()
                .put("url", url)
                .put("validator", "")
                .put("validator_header", "")
                .toString()
        )

        try {
            val client = FridayUpdateClient(
                context,
                OkHttpClient.Builder().callTimeout(0, TimeUnit.MILLISECONDS).build()
            )
            client.download(url, destination) { _, _ -> }

            val request = server.takeRequest()
            assertEquals(null, request.getHeader("Range"))
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            server.shutdown()
            destination.delete()
            partial.delete()
            metadata.delete()
        }
    }
    @Test
    fun resumedPartialIsRejectedWhenServerOmitsTheRepresentationValidator() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = MockWebServer()
        val payload = ByteArray(12 * 1024) { (it % 173).toByte() }
        val offset = 4 * 1024
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes $offset-${payload.lastIndex}/${payload.size}")
                .setHeader("Content-Length", payload.size - offset)
                .setBody(Buffer().write(payload, offset, payload.size - offset))
        )
        server.start()

        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val destination = File(staging, "missing-validator-instrumented.apk")
        val partial = File(staging, destination.name + ".part")
        val metadata = File(staging, destination.name + ".part.json")
        val url = server.url("/friday.apk").toString()
        partial.writeBytes(payload.copyOfRange(0, offset))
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
            val result = runCatching { client.download(url, destination) { _, _ -> } }

            assertTrue("a 206 response without the matching validator is unsafe", result.isFailure)
            assertFalse("unsafe partial bytes must be discarded", partial.exists())
            assertFalse("the matching validator metadata must be discarded", metadata.exists())
            assertFalse("an unverified APK must never be staged", destination.exists())
        } finally {
            server.shutdown()
            destination.delete()
            partial.delete()
            metadata.delete()
        }
    }

}
