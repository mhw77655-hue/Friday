package ai.friday.assistant.update

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkDeltaCodecTest {
    @Test
    fun reconstructsTargetAndPreservesExactBytes() {
        val dir = createTempDir(prefix = "friday-delta-")
        try {
            val base = File(dir, "base.apk").apply { writeBytes(ByteArray(24_000) { (it % 251).toByte() }) }
            val targetBytes = base.readBytes().also {
                it[5000] = 77
                it[18000] = 42
            } + "new-dex-section".toByteArray()
            val target = File(dir, "target.apk").apply { writeBytes(targetBytes) }
            val patch = File(dir, "update.fad")
            val output = File(dir, "reconstructed.apk")
            val created = ApkDeltaCodec.create(base, target, patch)
            val applied = ApkDeltaCodec.apply(base, patch, output)
            assertArrayEquals(targetBytes, output.readBytes())
            assertEquals(target.length(), applied.targetBytes)
            assertTrue(created.patchBytes > 0)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongBaseWithoutProducingOutput() {
        val dir = createTempDir(prefix = "friday-delta-wrong-base-")
        try {
            val base = File(dir, "base.apk").apply { writeBytes("base-data".toByteArray()) }
            val target = File(dir, "target.apk").apply { writeBytes("target-data".toByteArray()) }
            val wrong = File(dir, "wrong.apk").apply { writeBytes("different-base".toByteArray()) }
            val patch = File(dir, "update.fad")
            val output = File(dir, "output.apk")
            ApkDeltaCodec.create(base, target, patch)
            val error = assertThrows(IllegalArgumentException::class.java) {
                ApkDeltaCodec.apply(wrong, patch, output)
            }
            assertEquals("apk_delta_wrong_base", error.message)
            assertTrue(!output.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun rejectsCorruptedPatch() {
        val dir = createTempDir(prefix = "friday-delta-corrupt-")
        try {
            val base = File(dir, "base.apk").apply { writeBytes(ByteArray(8192) { 7 }) }
            val target = File(dir, "target.apk").apply { writeBytes(ByteArray(8192) { 8 }) }
            val patch = File(dir, "update.fad")
            val output = File(dir, "output.apk")
            ApkDeltaCodec.create(base, target, patch)
            patch.writeBytes(patch.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 0x55).toByte() })
            assertThrows(Exception::class.java) { ApkDeltaCodec.apply(base, patch, output) }
        } finally {
            dir.deleteRecursively()
        }
    }
}
