package ai.friday.assistant.integration.antigem

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores AntiGem's framed HTTP header as a secret; the raw 12-character token is never needed. */
class AntiGemCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveFramedHeader(header: String) = synchronized(lock) {
        require(isValidFramedHeader(header)) {
            "AntiGem header must be the 20-character x-ag……_9qx header copied from AntiGem."
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(header.trim().toByteArray(Charsets.UTF_8))
        check(prefs.edit()
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()) { "AntiGem pairing could not be saved." }
    }

    fun readFramedHeader(): String? = synchronized(lock) {
        runCatching {
            val ciphertext = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
            val iv = prefs.getString(KEY_IV, null) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)), Charsets.UTF_8)
                .takeIf(::isValidFramedHeader)
        }.getOrNull()
    }

    fun isConfigured(): Boolean = readFramedHeader() != null

    fun clear() = synchronized(lock) {
        check(prefs.edit().remove(KEY_CIPHERTEXT).remove(KEY_IV).commit()) {
            "AntiGem pairing could not be cleared."
        }
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    companion object {
        private val lock = Any()
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "friday.antigem.bridge"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "friday_antigem_secure"
        private const val KEY_CIPHERTEXT = "framed_header_ciphertext"
        private const val KEY_IV = "framed_header_iv"

        internal fun isValidFramedHeader(value: String): Boolean =
            Regex("(?i)^x-ag[a-z0-9]{12}_9qx$").matches(value.trim())
    }
}
