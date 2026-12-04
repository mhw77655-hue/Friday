package ai.friday.assistant.symbiosis

import java.io.File
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtomicPropertiesFileTest {
    @Test
    fun `replaces a committed snapshot without leaving temporary files`() {
        val directory = File.createTempFile("friday-atomic-properties-", ".dir").apply {
            delete()
            mkdirs()
        }
        val target = File(directory, "evidence.properties")

        AtomicPropertiesFile.write(target, Properties().apply {
            setProperty("samples", "1")
        }, "first")
        AtomicPropertiesFile.write(target, Properties().apply {
            setProperty("samples", "2")
        }, "second")

        val restored = Properties().apply { target.inputStream().use(::load) }
        assertEquals("2", restored.getProperty("samples"))
        assertEquals(listOf("evidence.properties"), directory.list()?.toList())
        directory.deleteRecursively()
    }

    @Test
    fun `failed replacement never deletes the previous target entry`() {
        val directory = File.createTempFile("friday-atomic-properties-failure-", ".dir").apply {
            delete()
            mkdirs()
        }
        val target = File(directory, "evidence.properties")
        target.mkdirs()
        val sentinel = File(target, "previous-commit.txt")
        sentinel.writeText("preserve-me")

        try {
            AtomicPropertiesFile.write(target, Properties().apply {
                setProperty("samples", "99")
            }, "must fail")
            throw AssertionError("Expected replacement of a directory to fail")
        } catch (_: Exception) {
            assertTrue(sentinel.isFile)
            assertEquals("preserve-me", sentinel.readText())
        }
        assertFalse(File(directory, "evidence.properties.tmp").exists())
        directory.deleteRecursively()
    }
}
