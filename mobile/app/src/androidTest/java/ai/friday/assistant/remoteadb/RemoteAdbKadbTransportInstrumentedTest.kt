package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.AdbPairingPeerCertificateVerifier
import com.flyfishxu.kadb.Kadb
import android.os.Build
import javax.net.ssl.SSLSocket
import java.lang.reflect.Modifier
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbKadbTransportInstrumentedTest {
    @Test
    fun uiHierarchyDumpUsesPrivateTempStorageAndAlwaysCleansUp() {
        assertTrue(REMOTE_ADB_UI_DUMP_COMMAND.contains("/data/local/tmp/friday-remote-window.xml"))
        assertTrue(REMOTE_ADB_UI_DUMP_COMMAND.contains("rm -f /data/local/tmp/friday-remote-window.xml"))
        org.junit.Assert.assertFalse(REMOTE_ADB_UI_DUMP_COMMAND.contains("/sdcard/"))
    }

    @Test
    fun api31PlusExposesTlsExporterThroughPublicPlatformApi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val api = Class.forName("android.net.ssl.SSLSockets")
            val method = api.getMethod(
                "exportKeyingMaterial",
                SSLSocket::class.java,
                String::class.java,
                ByteArray::class.java,
                Int::class.javaPrimitiveType!!
            )
            assertTrue(Modifier.isPublic(method.modifiers))
            assertTrue(Modifier.isStatic(method.modifiers))
        }
    }

    @Test
    fun pairingHandshakeTimesOutWhenPeerAcceptsButNeverSendsTls() = runBlocking {
        ServerSocket(0).use { server ->
            val accepted = CountDownLatch(1)
            val peerClosed = CountDownLatch(1)
            val peer = Thread {
                runCatching {
                    server.accept().use { socket ->
                        accepted.countDown()
                        try {
                            while (socket.getInputStream().read() != -1) { }
                        } finally {
                            peerClosed.countDown()
                        }
                    }
                }
            }
            peer.start()
            val started = System.nanoTime()
            val failure = runCatching {
                Kadb.pair(
                    host = "127.0.0.1",
                    port = server.localPort,
                    pairingCode = "123456",
                    peerCertificateVerifier = AdbPairingPeerCertificateVerifier { _, _, _ -> true },
                    connectTimeoutMs = 1_000,
                    socketTimeoutMs = 750
                )
            }.exceptionOrNull()
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            assertTrue(accepted.await(1, TimeUnit.SECONDS))
            assertNotNull(failure)
            assertTrue("Pairing TLS handshake exceeded its deadline: ${elapsedMs}ms", elapsedMs < 5_000)
            assertTrue("Pairing timeout did not close the peer socket", peerClosed.await(2, TimeUnit.SECONDS))
            peer.interrupt()
        }
    }

    @Test
    fun passwordNodeIsClassifiedAndItsTextAndDescriptionAreRedacted() {
        val transport = RemoteAdbKadbTransport(
            adb = Kadb("127.0.0.1", 1234),
            screenWidth = 500,
            screenHeight = 900
        )
        val xml = """
            <hierarchy>
              <node index="0"
                    text="do-not-export"
                    resource-id="com.android.chrome:id/password"
                    class="android.widget.EditText"
                    package="com.android.chrome"
                    content-desc="password entry"
                    bounds="[0,0][100,50]"
                    clickable="true"
                    enabled="true"
                    password="true"
                    focused="true"
                    scrollable="false" />
            </hierarchy>
        """.trimIndent()

        val snapshot = transport.parseUiTree(xml, width = 500, height = 900)
        val password = snapshot.nodes.single()

        assertTrue(password.password)
        assertTrue(password.editable)
        assertNull(password.text)
        assertNull(password.contentDescription)
    }
    @Test
    fun passwordFieldBeyondExportedNodeLimitStillBlocksSensitiveCapture() {
        val transport = RemoteAdbKadbTransport(
            adb = Kadb("127.0.0.1", 1234),
            screenWidth = 500,
            screenHeight = 900
        )
        val xml = buildString {
            append("<hierarchy>")
            repeat(80) { index ->
                append("""<node index="$index" class="android.widget.TextView" package="com.android.chrome" bounds="[0,0][10,10]" enabled="true" />""")
            }
            append("""<node index="80" class="android.widget.EditText" package="com.android.chrome" password="true" focused="true" text="must-not-export" content-desc="password" bounds="[0,0][100,50]" enabled="true" />""")
            append("</hierarchy>")
        }

        val snapshot = transport.parseUiTree(xml, width = 500, height = 900)
        assertTrue(snapshot.nodes.size == 80)
        assertTrue(snapshot.passwordFieldPresent)
    }

    @Test
    fun doctypeAndExternalEntityHierarchyIsRejectedBeforeNodeProjection() {
        val transport = RemoteAdbKadbTransport(
            adb = Kadb("127.0.0.1", 1234),
            screenWidth = 500,
            screenHeight = 900
        )
        val xml = """
            <!DOCTYPE hierarchy [<!ENTITY secret SYSTEM "file:///etc/passwd">]>
            <hierarchy>
              <node index="0" text="&secret;" class="android.widget.TextView"
                    package="com.android.chrome" bounds="[0,0][100,50]" enabled="true" />
            </hierarchy>
        """.trimIndent()

        assertThrows(SecurityException::class.java) {
            transport.parseUiTree(xml, width = 500, height = 900)
        }
    }

}
