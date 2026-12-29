package ai.friday.assistant.security

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

@RunWith(AndroidJUnit4::class)
class PrivateVaultBackupPolicyTest {
    private val expectedDomains = setOf("root", "file", "database", "sharedpref", "external")

    @Test
    fun platformAutoBackupIsDisabledUntilOwnerControlledEncryptedBackupExists() {
        val applicationInfo = InstrumentationRegistry.getInstrumentation().targetContext.applicationInfo
        assertEquals(0, applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun cloudBackupAndDeviceTransferBothExcludeEveryPrivateAppDomain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rulesId = context.resources.getIdentifier(
            "friday_data_extraction_rules", "xml", context.packageName
        )
        assertNotEquals("Android 12+ dataExtractionRules resource must exist", 0, rulesId)

        val parser = context.resources.getXml(rulesId)
        val exclusions = mutableMapOf<String, MutableSet<String>>()
        var section: String? = null
        try {
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "cloud-backup", "device-transfer" -> section = parser.name
                        "exclude" -> {
                            val active = section
                            if (active != null) {
                                val domain = parser.getAttributeValue(null, "domain")
                                val path = parser.getAttributeValue(null, "path")
                                if (domain != null && path != null) {
                                    exclusions.getOrPut(active) { mutableSetOf() }.add("$domain:$path")
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> if (parser.name == section) section = null
                }
                parser.next()
            }
        } finally {
            parser.close()
        }

        for (sectionName in setOf("cloud-backup", "device-transfer")) {
            val actual = exclusions[sectionName].orEmpty()
            for (domain in expectedDomains) {
                assertTrue(
                    "$sectionName must exclude all of $domain",
                    "$domain:." in actual
                )
            }
        }
    }

    @Test
    fun legacyFullBackupRulesExcludeEveryPrivateAppDomain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rulesId = context.resources.getIdentifier(
            "friday_backup_rules", "xml", context.packageName
        )
        assertNotEquals("Legacy fullBackupContent resource must exist", 0, rulesId)

        val parser = context.resources.getXml(rulesId)
        val exclusions = mutableSetOf<String>()
        try {
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "exclude") {
                    val domain = parser.getAttributeValue(null, "domain")
                    val path = parser.getAttributeValue(null, "path")
                    if (domain != null && path != null) exclusions += "$domain:$path"
                }
                parser.next()
            }
        } finally {
            parser.close()
        }

        for (domain in expectedDomains) {
            assertTrue("Legacy backup must exclude all of $domain", "$domain:." in exclusions)
        }
    }
}
