package ai.friday.assistant.remoteadb

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Private app storage for ADB peer-certificate pins, encrypted by Android Keystore. */
internal class AndroidRemoteAdbCertificatePinStore(context: Context) :
    RemoteAdbCertificatePinStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getFingerprint(deviceId: String): String? = synchronized(lock) {
        readPins()[deviceId]
    }

    override fun putFingerprintIfAbsent(deviceId: String, fingerprint: String): Boolean =
        synchronized(lock) {
            require(PIN_PATTERN.matches(fingerprint)) { "remote_adb_pin_format_invalid" }
            val pins = readPins()
            if (pins.containsKey(deviceId)) return@synchronized false
            pins[deviceId] = fingerprint
            writePins(pins)
            true
        }

    override fun removeFingerprint(deviceId: String): Boolean = synchronized(lock) {
        val pins = readPins()
        if (pins.remove(deviceId) == null) return@synchronized false
        writePins(pins)
        true
    }

    private fun readPins(): MutableMap<String, String> {
        val encoded = preferences.getString(PAYLOAD_KEY, null) ?: return mutableMapOf()
        val bytes = runCatching { Base64.decode(encoded, Base64.NO_WRAP) }
            .getOrElse { throw IllegalStateException("remote_adb_pin_store_corrupt", it) }
        require(bytes.size > IV_BYTES + TAG_BYTES) { "remote_adb_pin_store_corrupt" }
        val iv = bytes.copyOfRange(0, IV_BYTES)
        val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
        val plaintext = try {
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
                updateAAD(AAD)
                doFinal(ciphertext)
            }
        } catch (failure: Throwable) {
            throw IllegalStateException("remote_adb_pin_store_authentication_failed", failure)
        }
        val json = JSONObject(String(plaintext, Charsets.UTF_8))
        val pins = mutableMapOf<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val id = keys.next()
            val fingerprint = json.optString(id)
            require(DEVICE_ID_PATTERN.matches(id) && PIN_PATTERN.matches(fingerprint)) {
                "remote_adb_pin_store_corrupt"
            }
            pins[id] = fingerprint
        }
        return pins
    }

    private fun writePins(pins: Map<String, String>) {
        val json = JSONObject()
        pins.toSortedMap().forEach { (id, fingerprint) ->
            require(DEVICE_ID_PATTERN.matches(id) && PIN_PATTERN.matches(fingerprint)) {
                "remote_adb_pin_store_value_invalid"
            }
            json.put(id, fingerprint)
        }
        // Android Keystore enforces randomized encryption and must generate the
        // GCM IV itself. Supplying a caller-created GCMParameterSpec is rejected
        // by AndroidKeyStore ("Caller-provided IV not permitted").
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv ?: throw IllegalStateException("remote_adb_pin_iv_unavailable")
        require(iv.size == IV_BYTES) { "remote_adb_pin_iv_invalid" }
        cipher.updateAAD(AAD)
        val ciphertext = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val payload = Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
        check(preferences.edit().putString(PAYLOAD_KEY, payload).commit()) {
            "remote_adb_pin_store_write_failed"
        }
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

    internal companion object {
        val lock = Any()
        const val PREFS_NAME = "friday_remote_adb_transport_pins_v2"
        const val PAYLOAD_KEY = "encrypted_pins"
        const val KEY_ALIAS = "friday.remote-adb-transport-certificate-pins.v2"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = TAG_BITS / 8
        val AAD = "Friday.RemoteAdb.TransportCertificatePins.v2".toByteArray(Charsets.UTF_8)
        val PIN_PATTERN = Regex("^[0-9a-f]{64}$")
        val DEVICE_ID_PATTERN = Regex("^[A-Za-z0-9._:-]{1,64}$")
    }
}
