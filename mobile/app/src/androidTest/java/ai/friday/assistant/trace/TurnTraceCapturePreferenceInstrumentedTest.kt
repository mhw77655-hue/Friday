package ai.friday.assistant.trace

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class TurnTraceCapturePreferenceInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences(
        TurnTraceCapturePreference.PREFERENCES_NAME,
        android.content.Context.MODE_PRIVATE
    )

    @After
    fun tearDown() {
        preferences.edit().remove(TurnTraceCapturePreference.KEY_ENABLED).commit()
    }

    @Test
    fun absentConsentDefaultsOffAndExplicitChoiceSurvivesNewInstance() {
        preferences.edit().remove(TurnTraceCapturePreference.KEY_ENABLED).commit()
        val initial = TurnTraceCapturePreference(context)
        assertFalse("no owner choice means no raw turn capture", initial.isEnabled())

        initial.setEnabled(true)
        assertTrue("explicit enable is persisted", TurnTraceCapturePreference(context).isEnabled())

        TurnTraceCapturePreference(context).setEnabled(false)
        assertFalse("explicit revocation is persisted", TurnTraceCapturePreference(context).isEnabled())
    }

    @Test
    fun productionStoreFactoryAppliesConsentBeforeAnyTurnIsRecorded() {
        preferences.edit().remove(TurnTraceCapturePreference.KEY_ENABLED).commit()
        val file = File(context.cacheDir, "turn-trace-consent-${System.nanoTime()}.jsonl")
        try {
            val preference = TurnTraceCapturePreference(context)
            val record = TurnTrace.TurnTraceRecord(
                id = "consent-test",
                turnIndex = 1,
                timestampMs = 1,
                inputText = "private test input",
                decision = "DIRECT_REPLY",
                retrievedMemoryIds = emptyList(),
                predictions = emptyList(),
                promptSections = emptyList(),
                outputText = null,
                generationPayload = null,
                crossSessionMemories = emptyList(),
                stageTimingsMs = emptyMap()
            )

            val denied = preference.createStore(file)
            assertFalse("the production factory must default to no capture", denied.enabled)
            denied.append(record)
            assertFalse("no file should be created without consent", file.exists())

            preference.setEnabled(true)
            val consented = preference.createStore(file)
            assertTrue("the production factory must apply explicit consent", consented.enabled)
            consented.append(record)
            assertTrue("explicitly consented capture writes a trace", file.isFile && file.length() > 0L)

            preference.setEnabled(false)
            consented.setEnabled(preference.isEnabled())
            val lengthAfterRevocation = file.length()
            consented.append(record.copy(id = "after-revocation", turnIndex = 2))
            assertEquals("revocation immediately stops future writes", lengthAfterRevocation, file.length())
        } finally {
            file.delete()
        }
    }
}
