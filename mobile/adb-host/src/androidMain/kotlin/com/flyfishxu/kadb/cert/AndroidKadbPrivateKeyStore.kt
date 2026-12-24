package com.flyfishxu.kadb.cert

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore

/**
 * Persists the ADB host private key as AES-GCM ciphertext. The AES key never
 * leaves Android Keystore; a lost key fails closed instead of regenerating an
 * identity that would unexpectedly change the tablet's authorized host.
 */
class AndroidKadbPrivateKeyStore(context: Context) : KadbPrivateKeyStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readPrivateKeyPem(): ByteArray? = synchronized(lock) {
        val encoded = preferences.getString(PAYLOAD_KEY, null) ?: return@synchronized null
        val payload = runCatching { Base64.decode(encoded, Base64.NO_WRAP) }
            .getOrElse { throw IllegalStateException("adb_host_key_store_corrupt", it) }
        require(payload.size > IV_BYTES + TAG_BYTES) { "adb_host_key_store_corrupt" }
        val iv = payload.copyOfRange(0, IV_BYTES)
        val ciphertext = payload.copyOfRange(IV_BYTES, payload.size)
        try {
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
                updateAAD(AAD)
                doFinal(ciphertext)
            }
        } catch (failure: Throwable) {
            throw IllegalStateException("adb_host_key_store_authentication_failed", failure)
        }
    }

    override fun writePrivateKeyPemAtomic(privateKeyPem: ByteArray) = synchronized(lock) {
        require(privateKeyPem.isNotEmpty() && privateKeyPem.size <= MAX_PRIVATE_KEY_BYTES) {
            "adb_host_key_size_invalid"
        }
        // Android Keystore owns randomized GCM IV generation. Passing an IV
        // from the caller is forbidden when randomized encryption is required.
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv ?: throw IllegalStateException("adb_host_key_iv_unavailable")
        require(iv.size == IV_BYTES) { "adb_host_key_iv_invalid" }
        cipher.updateAAD(AAD)
        val ciphertext = cipher.doFinal(privateKeyPem)
        val encoded = Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
        check(preferences.edit().putString(PAYLOAD_KEY, encoded).commit()) {
            "adb_host_key_store_write_failed"
        }
    }

    override fun clear() = synchronized(lock) {
        check(preferences.edit().remove(PAYLOAD_KEY).commit()) { "adb_host_key_store_clear_failed" }
        Unit
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        val lock = Any()
        const val PREFS_NAME = "friday_remote_adb_host_identity_v1"
        const val PAYLOAD_KEY = "encrypted_private_key_pem"
        const val KEY_ALIAS = "friday.remote-adb-host-identity.v1"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = TAG_BITS / 8
        const val MAX_PRIVATE_KEY_BYTES = 16 * 1024
        val AAD = "Friday.RemoteAdb.HostIdentity.v1".toByteArray(Charsets.UTF_8)
    }
}
