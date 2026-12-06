package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FridayEngineeringCommandCanonicalJsonTest {
    @Test
    fun matchesGoJsonEscapingAndAsciiKeyOrdering() {
        val args = JSONObject()
            .put("separator", "\u2028")
            .put("path", "a/b")
            .put("line", "one\ntwo")
            .put("nested", JSONObject().put("z", 2).put("a", true))
        assertEquals(
            """{"line":"one\ntwo","nested":{"a":true,"z":2},"path":"a/b","separator":"\u2028"}""",
            FridayEngineeringCommandBridge.canonicalJson(args)
        )
    }

    @Test
    fun preservesArrayOrderAndNormalizesSafeIntegerNumbers() {
        val args = JSONArray().put(3).put(JSONObject.NULL).put(JSONObject().put("limit", 10.0))
        assertEquals("""[3,null,{"limit":10}]""", FridayEngineeringCommandBridge.canonicalJson(args))
    }

    @Test
    fun rejectsFractionalAndUnsafeNumbers() {
        assertThrows(IllegalArgumentException::class.java) {
            FridayEngineeringCommandBridge.canonicalJson(JSONObject().put("limit", 1.25))
        }
        assertThrows(IllegalArgumentException::class.java) {
            FridayEngineeringCommandBridge.canonicalJson(JSONObject().put("limit", 9007199254740992L))
        }
    }

    @Test
    fun rejectsNonAsciiObjectKeys() {
        assertThrows(IllegalArgumentException::class.java) {
            FridayEngineeringCommandBridge.canonicalJson(JSONObject().put("😀", "value"))
        }
    }
}
