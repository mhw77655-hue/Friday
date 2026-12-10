package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoShareSummaryTest {
    @Test
    fun mediaImportDoesNotDirectOwnersToTheHiddenVideoExperience() {
        val summary = videoShareSummary(mediaCount = 2, linkCount = 0)

        assertTrue(summary.contains("private storage"))
        assertTrue(summary.contains("browsing and visual model interpretation are not available yet"))
        assertFalse(summary.contains("Video Experience"))
    }

    @Test
    fun linkImportDisclosesThatFridayDoesNotDownloadCreatorMedia() {
        val summary = videoShareSummary(mediaCount = 0, linkCount = 3)

        assertTrue(summary.contains("Saved 3 video link(s)"))
        assertTrue(summary.contains("does not download creator media"))
        assertFalse(summary.contains("analyze it"))
    }

    @Test
    fun emptyImportHasAnHonestFallbackMessage() {
        assertEquals("No supported video content was imported.", videoShareSummary(0, 0))
    }

    @Test
    fun mixedImportReportsBothMediaAndLinks() {
        val summary = videoShareSummary(mediaCount = 1, linkCount = 2)

        assertTrue(summary.contains("Imported 1 video(s)"))
        assertTrue(summary.contains("Saved 2 video link(s)"))
    }
}
