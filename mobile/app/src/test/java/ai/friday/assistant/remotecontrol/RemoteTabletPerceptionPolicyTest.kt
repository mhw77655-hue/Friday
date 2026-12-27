package ai.friday.assistant.remotecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteTabletPerceptionPolicyTest {
    private fun observation(nodes: List<RemoteTabletPerceptionPolicy.Node> = listOf(
        RemoteTabletPerceptionPolicy.Node(
            resourceId = "com.android.chrome:id/url_bar", text = "Search or type URL",
            contentDescription = null, className = "android.widget.EditText",
            bounds = RemoteTabletPerceptionPolicy.Bounds(10, 20, 490, 80),
            clickable = true, editable = true, password = false, enabled = true
        )
    )) = RemoteTabletPerceptionPolicy.Observation("obs-1", 1000L, 500, 900, nodes)

    @Test fun resolvesUniqueSemanticTargetAndBindsItToObservation() {
        val obs = observation()
        val target = RemoteTabletPerceptionPolicy.resolveUniqueTarget(
            obs,
            RemoteTabletPerceptionPolicy.Selector(resourceId = "com.android.chrome:id/url_bar"),
            1200L
        )
        assertEquals("obs-1", target.observationId)
        assertEquals(250, target.x)
        assertEquals(50, target.y)
        RemoteTabletPerceptionPolicy.requireFreshCoordinateTarget(target, obs, 1200L)
    }

    @Test fun rejectsAmbiguousAndMissingTargets() {
        val node = observation().nodes.single()
        val duplicated = observation(listOf(node, node.copy(bounds = RemoteTabletPerceptionPolicy.Bounds(10, 90, 490, 150))))
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletPerceptionPolicy.resolveUniqueTarget(
                duplicated, RemoteTabletPerceptionPolicy.Selector(resourceId = node.resourceId), 1200L
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletPerceptionPolicy.resolveUniqueTarget(
                observation(), RemoteTabletPerceptionPolicy.Selector(exactText = "Wrong"), 1200L
            )
        }
    }

    @Test fun rejectsStaleObservationAndReusedCoordinates() {
        val obs = observation()
        val target = RemoteTabletPerceptionPolicy.Target("obs-old", 200, 40)
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletPerceptionPolicy.validateObservation(obs, 7000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletPerceptionPolicy.requireFreshCoordinateTarget(target, obs, 1200L)
        }
    }

    @Test fun passwordNodeIsRedactedBeforeExport() {
        val secret = observation().nodes.single().copy(
            password = true, text = "secret", contentDescription = "password field"
        )
        val redacted = RemoteTabletPerceptionPolicy.redact(secret)
        assertNull(redacted.text)
        assertNull(redacted.contentDescription)
    }
}
