package ai.friday.assistant.remotecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteUiHierarchyParserTest {
    private fun xml(extra: String = "") = """
        <?xml version="1.0" encoding="UTF-8"?>
        <hierarchy rotation="0">
          <node index="0" text="" resource-id="" class="android.widget.FrameLayout"
            package="com.android.chrome" content-desc="" checkable="false" checked="false"
            clickable="false" enabled="true" focusable="false" focused="false"
            scrollable="false" long-clickable="false" password="false" selected="false"
            bounds="[0,0][800,1280]">
            <node index="1" text="Search or type URL" resource-id="com.android.chrome:id/url_bar"
              class="android.widget.EditText" content-desc="" clickable="true" enabled="true"
              focusable="true" password="false" bounds="[20,30][780,100]" />
            <node index="2" text="secret text" resource-id="com.example:id/password"
              class="android.widget.EditText" content-desc="Password" clickable="true"
              enabled="true" focusable="true" password="true" bounds="[20,120][780,190]" />
            $extra
          </node>
        </hierarchy>
    """.trimIndent()

    @Test fun parsesSemanticControlsAndRedactsPasswordNodes() {
        val observation = RemoteUiHierarchyParser.parse(xml(), "obs-1", 100L, 800, 1280)
        assertEquals(3, observation.nodes.size)
        val url = observation.nodes.first { it.resourceId?.endsWith("url_bar") == true }
        assertTrue(url.editable)
        assertTrue(url.clickable)
        val password = observation.nodes.first { it.password }
        assertNull(password.text)
        assertNull(password.contentDescription)
    }

    @Test fun rejectsDoctypeAndExternalEntityPayloads() {
        val hostile = """<!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><hierarchy>&xxe;</hierarchy>"""
        assertThrows(Exception::class.java) {
            RemoteUiHierarchyParser.parse(hostile, "obs-x", 100L, 800, 1280)
        }
    }

    @Test fun rejectsOversizedXmlAndInvalidDisplay() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteUiHierarchyParser.parse("x".repeat(RemoteUiHierarchyParser.MAX_XML_CHARS + 1), "obs", 1L, 800, 1280)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteUiHierarchyParser.parse(xml(), "obs", 1L, 0, 1280)
        }
    }

    @Test fun compactViewOnlyIncludesEnabledActionableControls() {
        val observation = RemoteUiHierarchyParser.parse(xml(), "obs-1", 100L, 800, 1280)
        val rows = RemoteUiCompactView.actionableRows(observation)
        assertEquals(1, rows.size)
        assertEquals("Search or type URL", rows.single().label)
        val rendered = RemoteUiCompactView.render(observation)
        assertTrue(rendered.contains("ACTIONABLE 1"))
        assertFalse(rendered.contains("secret text"))
        assertFalse(rendered.contains("Password"))
    }

    @Test fun compactViewHonorsHardOutputBudget() {
        val observation = RemoteUiHierarchyParser.parse(xml(), "obs-1", 100L, 800, 1280)
        assertTrue(RemoteUiCompactView.render(observation, 128).length <= 128)
    }

    @Test fun deltaCacheReportsOnlyChangesAndInvalidationForcesFullDelta() {
        val first = RemoteUiHierarchyParser.parse(xml(), "obs-1", 100L, 800, 1280)
        val second = RemoteUiHierarchyParser.parse(xml(), "obs-2", 200L, 800, 1280)
        val cache = RemoteUiDeltaCache()
        val initial = cache.update(first)
        assertFalse(initial.unchanged)
        assertEquals(1, initial.changed.size)
        assertTrue(cache.update(second).unchanged)
        cache.invalidate()
        assertFalse(cache.update(second).unchanged)
    }

    @Test fun rejectsOutOfBoundsNodesInsteadOfProducingUnsafeTargets() {
        val extra = """<node index="3" text="outside" resource-id="x" class="android.widget.Button"
            content-desc="" clickable="true" enabled="true" focusable="false"
            password="false" bounds="[790,10][810,50]" />"""
        val observation = RemoteUiHierarchyParser.parse(xml(extra), "obs-1", 100L, 800, 1280)
        assertFalse(observation.nodes.any { it.text == "outside" })
    }

    @Test fun compactViewHardCapsHeaderForMaximumLengthObservationId() {
        val observation = RemoteUiHierarchyParser.parse(xml(), "o".repeat(128), 100L, 800, 1280)
        val rendered = RemoteUiCompactView.render(observation, 128)
        assertTrue(rendered.length <= 128)
    }


    @Test fun compactViewTruncationMarkerNeverExceedsOutputBudget() {
        val observation = RemoteUiHierarchyParser.parse(xml(), "o".repeat(64), 100L, 800, 1280)
        val rendered = RemoteUiCompactView.render(observation, 128)
        assertTrue("rendered ${rendered.length} chars for 128-char budget", rendered.length <= 128)
        assertTrue(rendered.endsWith("TRUNCATED\\n"))
    }


    @Test fun deltaCacheInvalidatesWhenDisplayDimensionsChange() {
        val first = RemoteUiHierarchyParser.parse(xml(), "obs-1", 100L, 800, 1280)
        val resized = RemoteUiHierarchyParser.parse(xml(), "obs-2", 200L, 900, 1280)
        val cache = RemoteUiDeltaCache()
        assertFalse(cache.update(first).unchanged)
        val delta = cache.update(resized)
        assertFalse("resize must force a full actionable refresh", delta.unchanged)
        assertEquals(1, delta.changed.size)
    }

}
