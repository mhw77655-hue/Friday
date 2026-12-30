package ai.friday.assistant.remoteadb

import java.security.SecureRandom

/**
 * Builds the AOSP Android Wireless Debugging QR payload.
 *
 * The QR is displayed by the ADB host (Friday); the tablet scans it from
 * Developer options -> Wireless debugging -> Pair device with QR code.
 * The payload is a temporary rendezvous name and secret, not a TLS identity.
 */
internal data class AdbQrPairingPayload(
    val serviceName: String,
    val secret: String,
    val wifiQrText: String,
    val expiresAtEpochMs: Long
) {
    companion object {
        const val QR_LIFETIME_MS = 120_000L
        private const val SERVICE_PREFIX = "studio-"
        private const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        private val random = SecureRandom()

        fun create(): AdbQrPairingPayload {
            val suffix = randomToken(10)
            val secret = randomDigits(10)
            val serviceName = SERVICE_PREFIX + suffix
            val expiresAt = System.currentTimeMillis() + QR_LIFETIME_MS
            // AOSP's QR handler interprets T=ADB, S as the exact
            // _adb-tls-pairing._tcp instance name, and P as the shared secret.
            val text = "WIFI:T:ADB;S:${escapeWifiField(serviceName)};P:${escapeWifiField(secret)};;"
            return AdbQrPairingPayload(serviceName, secret, text, expiresAt)
        }

        internal fun escapeWifiField(value: String): String = buildString(value.length) {
            value.forEach { ch ->
                if (ch in charArrayOf('\\', ';', ',', ':', '"')) append('\\')
                append(ch)
            }
        }

        private fun randomDigits(length: Int): String = buildString(length) {\n            repeat(length) { append(('0'.code + random.nextInt(10)).toChar()) }\n        }\n\n        private fun randomToken(length: Int): String = buildString(length) {
            repeat(length) {
                append(TOKEN_ALPHABET[random.nextInt(TOKEN_ALPHABET.length)])
            }
        }
    }
}
