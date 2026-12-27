package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayLiveControlTabletGrantTest {
    @Test
    fun remoteTabletGrantDefaultsOffAndRequiresLiveControlEnrollmentAndConnection() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), null, null)
        assertFalse(store.isRemoteTabletControlEnabled())
        assertFalse(store.setRemoteTabletControlEnabled(true))

        store.saveEnrollment("https://friday.example", "device-001")
        assertFalse(store.setRemoteTabletControlEnabled(true))
        assertTrue(store.setEnabled(true))
        assertTrue(store.setRemoteTabletControlEnabled(true))
        assertTrue(store.isRemoteTabletControlEnabled())
    }

    @Test
    fun disablingLiveControlRevokesTheSeparateTabletGrant() {
        val store = FridayLiveControlStore(FakeSharedPreferences(), null, null)
        store.saveEnrollment("https://friday.example", "device-001")
        store.setEnabled(true)
        store.setRemoteTabletControlEnabled(true)
        assertTrue(store.isRemoteTabletControlEnabled())

        store.setEnabled(false)

        assertFalse(store.isRemoteTabletControlEnabled())
        assertFalse(store.setRemoteTabletControlEnabled(true))
    }

    @Test
    fun tabletGrantDoesNotInheritLegacyEngineeringConsent() {
        val legacy = FakeSharedPreferences().apply {
            values["enabled"] = true
            values["engineering_control_enabled"] = true
        }
        val relay = FakeSharedPreferences().apply {
            values["server_url"] = "https://friday.example"
            values["device_id"] = "device-001"
            values["enrolled"] = true
        }
        val store = FridayLiveControlStore(FakeSharedPreferences(), relay, legacy)
        assertTrue(store.isEnabled())
        assertTrue(store.isEngineeringControlEnabled())
        assertFalse(store.isRemoteTabletControlEnabled())
    }
}
