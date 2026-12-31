package com.flyfishxu.kadb

/**
 * Mandatory verifier for the remote adbd TLS server public key.
 *
 * AOSP adbd creates a fresh self-signed X.509 certificate for TLS handshakes
 * using its process-wide RSA key. Certificate DER is not a stable device
 * identity; callers receive the SubjectPublicKeyInfo encoding and pin that key.
 */
fun interface AdbPeerCertificateVerifier {
    fun verify(host: String, port: Int, publicKeyDer: ByteArray): Boolean
}
