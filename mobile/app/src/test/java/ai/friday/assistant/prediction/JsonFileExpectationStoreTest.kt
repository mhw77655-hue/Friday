package ai.friday.assistant.prediction

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonFileExpectationStoreTest {

    @Test
    fun `legacy plaintext person identifiers migrate to stable pseudonyms`() {
        val directory = Files.createTempDirectory("friday-expectation-migration").toFile()
        val file = File(directory, "expectation_state.json")
        file.writeText(
            """{"transitions":[{"person":"Venon","before":{"channel":"android_app"},"after":{"channel":"telegram"},"at":123}],"calibration":{"legacy-key":{"n":9,"predictor":0.9,"baseline":0.2}}}""",
            Charsets.UTF_8
        )

        val store = JsonFileExpectationStore(file)
        val migrated = store.loadTransitions()
        val expectedPersonKey = ExpectationStateOrgan.stableExpectationPersonKey("Venon")

        assertEquals(1, migrated.size)
        assertEquals(expectedPersonKey, migrated.single().personKey)
        assertEquals(0, store.loadCalibration(expectedPersonKey).settledSamples)

        val persisted = file.readText(Charsets.UTF_8)
        assertFalse(persisted.contains("Venon"))
        assertTrue(persisted.contains("\"schemaVersion\":2"))
        assertTrue(persisted.contains(expectedPersonKey))
    }

    @Test
    fun `version two person pseudonyms are not hashed a second time`() {
        val directory = Files.createTempDirectory("friday-expectation-v2").toFile()
        val file = File(directory, "expectation_state.json")
        val personKey = ExpectationStateOrgan.stableExpectationPersonKey("Venon")
        file.writeText(
            """{"schemaVersion":2,"transitions":[{"person":"$personKey","before":{"channel":"android_app"},"after":{"channel":"telegram"},"at":123}],"calibration":{}}""",
            Charsets.UTF_8
        )

        val transitions = JsonFileExpectationStore(file).loadTransitions()

        assertEquals(personKey, transitions.single().personKey)
    }
}
