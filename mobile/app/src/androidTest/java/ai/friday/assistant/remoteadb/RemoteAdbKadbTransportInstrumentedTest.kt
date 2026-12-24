package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.Kadb
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbKadbTransportInstrumentedTest {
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
}
