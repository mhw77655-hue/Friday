package ai.friday.assistant.update

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files

class BsdiffApkPatcherTest {
    @Test
    fun reconstructsTargetWithoutChangingBase() {
        val dir = Files.createTempDirectory("friday-bsdiff-").toFile()
        try {
            val base = File(dir, "base.apk").apply { writeBytes("abc".toByteArray()) }
            val target = "axc!".toByteArray()
            val patch = File(dir, "delta.patch")
            writePatch(patch, control = Triple(3L, 1L, 0L), diff = byteArrayOf(0, 22, 0), extra = byteArrayOf('!'.code.toByte()))
            val output = File(dir, "target.apk")
            BsdiffApkPatcher.apply(base, patch, output)
            assertArrayEquals(target, output.readBytes())
            assertArrayEquals("abc".toByteArray(), base.readBytes())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun rejectsWrongPatchMagic() {
        val dir = Files.createTempDirectory("friday-bsdiff-").toFile()
        try {
            val base = File(dir, "base.apk").apply { writeBytes(byteArrayOf(1)) }
            val patch = File(dir, "bad.patch").apply { writeBytes(ByteArray(40)) }
            assertThrows(IllegalArgumentException::class.java) {
                BsdiffApkPatcher.apply(base, patch, File(dir, "out.apk"))
            }
        } finally { dir.deleteRecursively() }
    }

    private fun writePatch(file: File, control: Triple<Long, Long, Long>, diff: ByteArray, extra: ByteArray) {
        val ctrlBytes = ByteArrayOutputStream().also { stream ->
            stream.write(offset(control.first)); stream.write(offset(control.second)); stream.write(offset(control.third))
        }.toByteArray()
        val ctrlCompressed = ByteArrayOutputStream().also { stream -> BZip2CompressorOutputStream(stream).use { it.write(ctrlBytes) } }.toByteArray()
        val diffCompressed = ByteArrayOutputStream().also { stream -> BZip2CompressorOutputStream(stream).use { it.write(diff) } }.toByteArray()
        val extraCompressed = ByteArrayOutputStream().also { stream -> BZip2CompressorOutputStream(stream).use { it.write(extra) } }.toByteArray()
        RandomAccessFile(file, "rw").use { out ->
            out.write("BSDIFF40".toByteArray())
            out.write(offset(ctrlCompressed.size.toLong()))
            out.write(offset(diffCompressed.size.toLong()))
            out.write(offset(4L))
            out.write(ctrlCompressed); out.write(diffCompressed); out.write(extraCompressed)
        }
    }

    private fun offset(value: Long): ByteArray {
        var magnitude = kotlin.math.abs(value)
        val result = ByteArray(8)
        for (i in 0..7) { result[i] = (magnitude and 0xff).toByte(); magnitude = magnitude ushr 8 }
        if (value < 0) result[7] = (result[7].toInt() or 0x80).toByte()
        return result
    }
}
