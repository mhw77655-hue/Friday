package ai.friday.assistant.update

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class Bsdiff40ApplierTest {
    @Test
    fun reconstructsModifiedAndAppendedBytes() {
        val old = "hello world".toByteArray()
        val expected = "hallo brave world!".toByteArray()
        val extra = expected.copyOfRange(old.size, expected.size)
        val diff = ByteArray(old.size) { index ->
            (expected[index].toInt() - old[index].toInt()).toByte()
        }
        val patch = makePatch(
            control = encodeOffset(old.size.toLong()) + encodeOffset(extra.size.toLong()) + encodeOffset(0),
            diff = diff,
            extra = extra,
            newSize = expected.size.toLong()
        )
        withFiles(old, patch) { oldFile, patchFile, output ->
            Bsdiff40Applier.apply(oldFile, patchFile, output)
            assertArrayEquals(expected, output.readBytes())
        }
    }

    @Test
    fun rejectsControlRecordsThatCannotAdvanceOutput() {
        val patch = makePatch(
            control = encodeOffset(0) + encodeOffset(0) + encodeOffset(0),
            diff = byteArrayOf(),
            extra = byteArrayOf(),
            newSize = 1L
        )
        withFiles(byteArrayOf(1), patch) { oldFile, patchFile, output ->
            assertThrows(IllegalArgumentException::class.java) {
                Bsdiff40Applier.apply(oldFile, patchFile, output)
            }
            assertFalse(output.exists())
        }
    }

    @Test
    fun rejectsInvalidMagicAndDoesNotLeaveOutput() {
        withFiles(byteArrayOf(1), ByteArray(32)) { oldFile, patchFile, output ->
            assertThrows(IllegalArgumentException::class.java) {
                Bsdiff40Applier.apply(oldFile, patchFile, output)
            }
            assertFalse(output.exists())
        }
    }

    private fun withFiles(old: ByteArray, patch: ByteArray, block: (File, File, File) -> Unit) {
        val directory = createTempDir(prefix = "friday-bsdiff-test")
        try {
            val oldFile = File(directory, "old.apk").apply { writeBytes(old) }
            val patchFile = File(directory, "update.patch").apply { writeBytes(patch) }
            block(oldFile, patchFile, File(directory, "new.apk"))
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun makePatch(control: ByteArray, diff: ByteArray, extra: ByteArray, newSize: Long): ByteArray {
        val controlBlock = bzip(control)
        val diffBlock = bzip(diff)
        val extraBlock = bzip(extra)
        return ByteArrayOutputStream().apply {
            write("BSDIFF40".toByteArray(Charsets.US_ASCII))
            write(encodeOffset(controlBlock.size.toLong()))
            write(encodeOffset(diffBlock.size.toLong()))
            write(encodeOffset(newSize))
            write(controlBlock)
            write(diffBlock)
            write(extraBlock)
        }.toByteArray()
    }

    private fun bzip(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { output ->
            BZip2CompressorOutputStream(output).use { it.write(bytes) }
        }.toByteArray()

    private fun encodeOffset(input: Long): ByteArray {
        var value = kotlin.math.abs(input)
        val bytes = ByteArray(8)
        for (index in 0..6) {
            bytes[index] = (value and 0xff).toByte()
            value = value ushr 8
        }
        bytes[7] = ((value and 0x7f) or if (input < 0) 0x80 else 0).toByte()
        return bytes
    }
}
