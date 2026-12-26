package com.flyfishxu.kadb

/**
 * Mandatory verifier for the remote adbd TLS server certificate.
 * Return true only when the exact DER certificate is pinned to the selected device.
 */
fun interface AdbPeerCertificateVerifier {
    fun verify(host: String, port: Int, certificateDer: ByteArray): Boolean
}
