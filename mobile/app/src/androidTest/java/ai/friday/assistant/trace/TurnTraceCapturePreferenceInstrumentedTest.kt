package ai.friday.assistant.trace

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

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
}
