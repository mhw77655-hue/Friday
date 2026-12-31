/*
 * Copyright (c) 2024 Flyfish-Xu
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.flyfishxu.kadb.pair

import com.flyfishxu.kadb.AdbPeerCertificateVerifier
import com.flyfishxu.kadb.AdbPairingPeerCertificateVerifier
import com.flyfishxu.kadb.cert.AdbKeyPair
import com.flyfishxu.kadb.cert.HostKeySet
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x500.style.BCStyle
import java.net.Socket
import java.security.NoSuchAlgorithmException
import java.security.Principal
import java.security.PrivateKey
import java.security.Provider
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Locale
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509ExtendedTrustManager

/**
 * ADB's self-signed TLS certificate is not trusted through the public CA store.
 * Long-lived connect transports require an exact pinned certificate. The
 * temporary pairing endpoint uses a distinct PAKE-specific verifier because
 * SPAKE2 authenticates that exchange before the transport pin is enrolled.
 */
internal object SslUtils {
    @Volatile
    var customConscrypt = false

    private data class ClientIdentity(
        val alias: String,
        val keyPair: AdbKeyPair,
        val adbTlsFingerprintHex: String
    )

    fun newClientEngine(sslContext: SSLContext, host: String?, port: Int): SSLEngine {
        val engine = if (host != null) sslContext.createSSLEngine(host, port) else sslContext.createSSLEngine()
        engine.useClientMode = true
        engine.enabledProtocols = arrayOf("TLSv1.3")
        return engine
    }

    fun getSslContext(
        hostKeySet: HostKeySet,
        peerCertificateVerifier: AdbPeerCertificateVerifier
    ): SSLContext = createSslContext(hostKeySet) { host, port, certificateDer ->
        peerCertificateVerifier.verify(host, port, certificateDer)
    }

    fun getPairingSslContext(
        keyPair: AdbKeyPair,
        pairingPeerCertificateVerifier: AdbPairingPeerCertificateVerifier
    ): SSLContext = createSslContext(HostKeySet.single(keyPair)) { host, port, certificateDer ->
        pairingPeerCertificateVerifier.verify(host, port, certificateDer)
    }

    private fun createSslContext(
        hostKeySet: HostKeySet,
        peerVerifier: (host: String, port: Int, certificateDer: ByteArray) -> Boolean
    ): SSLContext {
        var sslContext: SSLContext
        var isCustomConscrypt: Boolean
        try {
            val providerClass = Class.forName("org.conscrypt.OpenSSLProvider")
            val provider = providerClass.getDeclaredConstructor().newInstance() as Provider
            sslContext = SSLContext.getInstance("TLSv1.3", provider)
            isCustomConscrypt = true
        } catch (e: NoSuchAlgorithmException) {
            throw e
        } catch (_: Throwable) {
            sslContext = SSLContext.getInstance("TLSv1.3")
            isCustomConscrypt = false
        }

        sslContext.init(
            arrayOf<KeyManager>(newClientKeyManager(hostKeySet)),
            arrayOf(getPeerTrustManager(peerVerifier)),
            SecureRandom()
        )
        customConscrypt = isCustomConscrypt
        return sslContext
    }

    private fun getPeerTrustManager(
        verifier: (host: String, port: Int, certificateDer: ByteArray) -> Boolean
    ): X509ExtendedTrustManager = object : X509ExtendedTrustManager() {
        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?
        ): Unit = throw CertificateException("unexpected_adb_tls_client_auth_request")

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?
        ): Unit = throw CertificateException("adb_tls_peer_context_required")

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            socket: Socket?
        ): Unit = throw CertificateException("unexpected_adb_tls_client_auth_request")

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            socket: Socket?
        ) {
            val host = (socket as? SSLSocket)?.handshakeSession?.peerHost
                ?: socket?.inetAddress?.hostAddress
                ?: throw CertificateException("adb_tls_peer_host_unavailable")
            val port = socket?.port
                ?: throw CertificateException("adb_tls_peer_port_unavailable")
            verifyPeer(chain, authType, host, port, verifier)
        }

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            engine: SSLEngine?
        ): Unit = throw CertificateException("unexpected_adb_tls_client_auth_request")

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            engine: SSLEngine?
        ) {
            val host = engine?.peerHost?.takeIf { it.isNotBlank() }
                ?: throw CertificateException("adb_tls_peer_host_unavailable")
            val port = engine.peerPort
            verifyPeer(chain, authType, host, port, verifier)
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    private fun verifyPeer(
        chain: Array<out X509Certificate>?,
        authType: String?,
        host: String,
        port: Int,
        verifier: (host: String, port: Int, certificateDer: ByteArray) -> Boolean
    ) {
        if (authType.isNullOrBlank() || port !in 1..65535) {
            throw CertificateException("adb_tls_peer_identity_invalid")
        }
        val leaf = chain?.firstOrNull() ?: throw CertificateException("adb_tls_peer_certificate_missing")
        // AOSP adbd creates a new X.509 wrapper for each TLS handshake from
        // its process-wide RSA key. Certificate DER changes, while the
        // SubjectPublicKeyInfo remains the stable device identity. Pinning
        // leaf.encoded causes false mismatches on ordinary reconnects.
        val publicKeyDer = try {
            leaf.publicKey.encoded
        } catch (failure: Throwable) {
            throw CertificateException("adb_tls_peer_public_key_encoding_failed", failure)
        }
        if (publicKeyDer.isEmpty()) {
            throw CertificateException("adb_tls_peer_public_key_missing")
        }
        val accepted = try {
            verifier(host, port, publicKeyDer)
        } catch (failure: Throwable) {
            throw CertificateException("adb_tls_peer_verification_failed", failure)
        }
        if (!accepted) throw CertificateException("adb_peer_certificate_pin_mismatch")
    }

    internal fun newClientKeyManager(hostKeySet: HostKeySet): X509ExtendedKeyManager {
        val identities = hostKeySet.keyPairs.mapIndexed { index, keyPair ->
            ClientIdentity(
                alias = "key-$index",
                keyPair = keyPair,
                adbTlsFingerprintHex = com.flyfishxu.kadb.cert.CertUtils.adbTlsFingerprintHex(keyPair.publicKey)
            )
        }
        val identityByAlias = identities.associateBy { it.alias }
        val defaultAlias = identities.first().alias

        return object : X509ExtendedKeyManager() {
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> {
                if (!supportsKeyType(keyType)) return emptyArray()
                return identities.map { it.alias }.toTypedArray()
            }

            override fun chooseClientAlias(
                keyTypes: Array<out String>?,
                issuers: Array<out Principal>?,
                socket: Socket?
            ): String? = chooseAlias(keyTypes, issuers, defaultAlias, identities)

            override fun chooseEngineClientAlias(
                keyTypes: Array<out String>?,
                issuers: Array<out Principal>?,
                engine: SSLEngine?
            ): String? = chooseAlias(keyTypes, issuers, defaultAlias, identities)

            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null

            override fun chooseServerAlias(
                keyType: String?,
                issuers: Array<out Principal>?,
                socket: Socket?
            ): String? = null

            override fun getCertificateChain(alias: String?): Array<X509Certificate>? {
                val identity = identityByAlias[alias] ?: return null
                return arrayOf(identity.keyPair.certificate as X509Certificate)
            }

            override fun getPrivateKey(alias: String?): PrivateKey? =
                identityByAlias[alias]?.keyPair?.privateKey
        }
    }

    private fun chooseAlias(
        keyTypes: Array<out String>?,
        issuers: Array<out Principal>?,
        defaultAlias: String,
        identities: List<ClientIdentity>
    ): String? {
        val compatibleIdentities = if (keyTypes.isNullOrEmpty() || keyTypes.any(::supportsKeyType)) {
            identities
        } else {
            emptyList()
        }
        if (compatibleIdentities.isEmpty()) return null

        if (!issuers.isNullOrEmpty()) {
            for (issuer in issuers) {
                val fingerprintHex = parseAdbKeyFingerprintHexFromIssuer(issuer) ?: continue
                val matched = compatibleIdentities.firstOrNull { it.adbTlsFingerprintHex == fingerprintHex }
                if (matched != null) return matched.alias
            }
        }

        return compatibleIdentities.firstOrNull { it.alias == defaultAlias }?.alias
            ?: compatibleIdentities.first().alias
    }

    private fun supportsKeyType(keyType: String?): Boolean {
        if (keyType == null) return true
        return keyType.uppercase(Locale.US).contains("RSA")
    }

    internal fun parseAdbKeyFingerprintHexFromIssuer(issuer: Principal): String? {
        val name = runCatching { X500Name(issuer.name) }.getOrNull() ?: return null
        val organization = name.getRDNs(BCStyle.O).firstOrNull()?.first?.value?.toString() ?: return null
        if (organization != "AdbKey-0") return null
        val commonName = name.getRDNs(BCStyle.CN).firstOrNull()?.first?.value?.toString() ?: return null
        if (commonName.length != 64 ||
            commonName.any { !it.isDigit() && it !in 'a'..'f' && it !in 'A'..'F' }) return null
        return commonName.uppercase(Locale.US)
    }
}
