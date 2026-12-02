package ai.friday.assistant.cloud

import org.junit.Assert.assertTrue
import org.junit.Test

class StrataCloudProviderTest {
    @Test
    fun `public cleartext endpoint is rejected before any network request`() {
        val source = StrataConnectionSource {
            StrataConnectionConfig(
                endpoint = "http://inference.example.com/v1",
                model = "friday-model",
                apiKey = "test-key-12345678"
            )
        }
        val result = StrataCloudProvider(source).generate("hello")

        assertTrue(result is CloudResult.Failure)
        assertTrue((result as CloudResult.Failure).reason.contains("HTTPS"))
    }

    @Test
    fun `missing connection is reported as a typed failure`() {
        val result = StrataCloudProvider(StrataConnectionSource { null }).generate("hello")

        assertTrue(result is CloudResult.Failure)
        assertTrue((result as CloudResult.Failure).reason.contains("not configured"))
    }
    @Test
    fun `verified Strata identity allows a real chat completion request`() {
        FakeStrataServer(serviceName = "strata").use { server ->
            val source = StrataConnectionSource {
                StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            }
            val result = StrataCloudProvider(source).generate("hello Friday")

            assertTrue("a verified Strata host should return a successful completion: $result", result is CloudResult.Success)
            assertTrue("the completion endpoint is reached only after identity verification", server.chatRequests == 1)
        }
    }

    @Test
    fun `a generic OpenAI endpoint cannot impersonate Strata`() {
        FakeStrataServer(serviceName = "other-service").use { server ->
            val source = StrataConnectionSource {
                StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            }
            val result = StrataCloudProvider(source).generate("private context")

            assertTrue(result is CloudResult.Failure)
            assertTrue((result as CloudResult.Failure).reason.contains("did not identify itself"))
            assertTrue("user context must not be sent to an unverified host", server.chatRequests == 0)
        }
    }

    private class FakeStrataServer(private val serviceName: String) : AutoCloseable {
        private val socket = java.net.ServerSocket(0, 4, java.net.InetAddress.getByName("127.0.0.1"))
        private val running = java.util.concurrent.atomic.AtomicBoolean(true)
        @Volatile var chatRequests: Int = 0
            private set
        val endpoint: String = "http://127.0.0.1:${socket.localPort}/v1"

        init {
            kotlin.concurrent.thread(name = "fake-strata", isDaemon = true) {
                while (running.get()) {
                    val client = try { socket.accept() } catch (_: Exception) { return@thread }
                    try { handle(client) } catch (_: Exception) { /* isolated test server */ }
                    finally { runCatching { client.close() } }
                }
            }
        }

        private fun handle(client: java.net.Socket) {
            val input = java.io.BufferedInputStream(client.getInputStream())
            val output = java.io.BufferedOutputStream(client.getOutputStream())
            val requestLine = readLine(input) ?: return
            var contentLength = 0
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val split = line.indexOf(':')
                if (split > 0 && line.substring(0, split).equals("Content-Length", ignoreCase = true)) {
                    contentLength = line.substring(split + 1).trim().toIntOrNull() ?: 0
                }
            }
            repeat(contentLength) { if (input.read() < 0) return }
            val path = requestLine.split(' ').getOrNull(1).orEmpty()
            val body = when {
                path == "/v1/status" -> """{"service":"$serviceName","model":"friday-model"}"""
                path == "/v1/chat/completions" -> {
                    chatRequests++
                    """{"model":"friday-model","choices":[{"message":{"role":"assistant","content":"verified model response"}}]}"""
                }
                else -> """{"error":"not found"}"""
            }
            val status = if (path == "/v1/status" || path == "/v1/chat/completions") 200 else 404
            val bytes = body.toByteArray()
            val reason = if (status == 200) "OK" else "Not Found"
            output.write("HTTP/1.1 $status $reason\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            output.write(bytes)
            output.flush()
        }

        private fun readLine(input: java.io.BufferedInputStream): String? {
            val value = StringBuilder()
            while (true) {
                val next = input.read()
                if (next < 0) return if (value.isEmpty()) null else value.toString()
                if (next == '\\n'.code) {
                    if (value.isNotEmpty() && value.last() == '\\r') value.deleteCharAt(value.lastIndex)
                    return value.toString()
                }
                value.append(next.toChar())
            }
        }

        override fun close() {
            running.set(false)
            runCatching { socket.close() }
        }
    }

}
