package ai.friday.assistant.tunnel

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringUiPostconditionTest {
    private fun snapshot(hash: String, vararg controls: Pair<String, String>, inputLength: Int = -1) =
        JSONObject()
            .put("available", true)
            .put("tree_sha256", hash)
            .put("focused_editable_text_length", inputLength)
            .put("controls", JSONArray().apply {
                controls.forEach { (label, resourceId) ->
                    put(JSONObject().put("label", label).put("resource_id", resourceId))
                }
            })

    @Test
    fun tapRequiresNewlyVisiblePostconditionAndChangedTree() {
        val before = snapshot("a".repeat(64), "Settings" to "app:id/settings")
        val afterSameScreen = snapshot("a".repeat(64), "Settings" to "app:id/settings")
        val afterTransition = snapshot("b".repeat(64), "Advanced" to "app:id/advanced")

        assertFalse(FridayEngineeringUiOperator.postconditionMatches(
            "tap_text", afterSameScreen, before, "Settings", "", -1
        ))
        assertTrue(FridayEngineeringUiOperator.postconditionMatches(
            "tap_text", afterTransition, before, "Advanced", "", -1
        ))
    }

    @Test
    fun typingRequiresAnObservableLengthTransition() {
        val before = snapshot("a".repeat(64), inputLength = 4)
        val after = snapshot("b".repeat(64), inputLength = 9)
        val unchanged = snapshot("b".repeat(64), inputLength = 4)

        assertTrue(FridayEngineeringUiOperator.postconditionMatches(
            "type_text", after, before, "", "", 9
        ))
        assertFalse(FridayEngineeringUiOperator.postconditionMatches(
            "type_text", unchanged, before, "", "", 4
        ))
    }

    @Test
    fun scrollRequiresTreeChange() {
        val before = snapshot("a".repeat(64))
        val unchanged = snapshot("a".repeat(64))
        val changed = snapshot("b".repeat(64))

        assertFalse(FridayEngineeringUiOperator.postconditionMatches(
            "scroll_forward", unchanged, before, "", "", -1
        ))
        assertTrue(FridayEngineeringUiOperator.postconditionMatches(
            "scroll_forward", changed, before, "", "", -1
        ))
    }
}
