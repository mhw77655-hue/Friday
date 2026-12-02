package ai.friday.assistant.cloud

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

internal class MutableStrataConnectionSource : StrataConnectionSource {
    @Volatile var config: StrataConnectionConfig? = null
    override fun read(): StrataConnectionConfig? = config
}

/** Minimal loopback HTTP server that implements Strata's documented identity and completion routes. */
internal class FakeStrataServer(
    private val serviceName: String = "strata",
    private val modelName: String = "friday-model",
    port: Int = 0
) : java.io.Closeable {
    private val server = ServerSocket(port, 4, java.net.InetAddress.getByName("127.0.0.1"))
    private val running = AtomicBoolean(true)
    @Volatile var chatRequests: Int = 0
        private set
    @Volatile var lastChatModel: String? = null
        private set
    val endpoint: String = "http://127.0.0.1:${server.localPort}/v1"

    init {
        thread(name = "fake-strata", isDaemon = true) {
            while (running.get()) {
                val client = try { server.accept() } catch (_: Exception) { return@thread }
                try { handle(client) } catch (_: Exception) { /* keep the fixture alive */ }
                finally { runCatching { client.close() } }
            }
        }
    }

    private fun handle(client: Socket) {
        val input = BufferedInputStream(client.getInputStream())
        val output = BufferedOutputStream(client.getOutputStream())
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
        val requestBody = ByteArray(contentLength)
        var bodyRead = 0
        while (bodyRead < contentLength) {
            val count = input.read(requestBody, bodyRead, contentLength - bodyRead)
            if (count < 0) return
            bodyRead += count
        }
        val requestText = requestBody.toString(Charsets.UTF_8)
        val path = requestLine.split(' ').getOrNull(1).orEmpty()
        val body = when (path) {
            "/v1/status" -> """{"service":"$serviceName","model":"$modelName","loaded":true}"""
            "/v1/chat/completions" -> {
                chatRequests++
                lastChatModel = extractJsonString(requestText, "model")
                """{"model":"$modelName","choices":[{"message":{"role":"assistant","content":"verified Strata response"}}]}"""
            }
            else -> """{"error":{"message":"not found"}}"""
        }
        val status = if (path == "/v1/status" || path == "/v1/chat/completions") 200 else 404
        val bytes = body.toByteArray()
        val reason = if (status == 200) "OK" else "Not Found"
        output.write(
            "HTTP/1.1 $status $reason\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray()
        )
        output.write(bytes)
        output.flush()
    }

    private fun extractJsonString(json: String, key: String): String? {
        val keyStart = json.indexOf(34.toChar() + key + 34.toChar())
        if (keyStart < 0) return null
        val colon = json.indexOf(':', keyStart)
        if (colon < 0) return null
        val valueStart = json.indexOf('"', colon + 1)
        if (valueStart < 0) return null
        val valueEnd = json.indexOf('"', valueStart + 1)
        if (valueEnd < 0) return null
        return json.substring(valueStart + 1, valueEnd)
    }

    private fun readLine(input: BufferedInputStream): String? {
        val value = StringBuilder()
        while (true) {
            val next = input.read()
            if (next < 0) return if (value.isEmpty()) null else value.toString()
            if (next == '\n'.code) {
                if (value.isNotEmpty() && value.last() == '\r') value.deleteCharAt(value.lastIndex)
                return value.toString()
            }
            value.append(next.toChar())
        }
    }

    override fun close() {
        running.set(false)
        runCatching { server.close() }
    }
}
