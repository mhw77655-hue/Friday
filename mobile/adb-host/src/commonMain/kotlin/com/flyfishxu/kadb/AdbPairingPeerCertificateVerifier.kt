package com.flyfishxu.kadb

/**
 * Verifier used only for the temporary ADB PAKE pairing endpoint.
 *
 * This is deliberately distinct from [AdbPeerCertificateVerifier], which must
 * enforce an exact certificate pin for the long-lived ADB connect transport.
 * The pairing endpoint is authenticated by the SPAKE2 PAKE exchange using the
 * temporary owner-provided pairing secret. Callers must still restrict the
 * expected private host and pairing port, and must never persist this endpoint's
 * certificate as the ADB transport pin.
 */
fun interface AdbPairingPeerCertificateVerifier {
    fun verify(host: String, port: Int, certificateDer: ByteArray): Boolean
}
