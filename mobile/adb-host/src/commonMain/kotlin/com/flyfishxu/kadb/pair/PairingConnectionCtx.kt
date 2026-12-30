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
 *
 */

package com.flyfishxu.kadb.pair

import com.flyfishxu.kadb.AdbPairingPeerCertificateVerifier

import com.flyfishxu.kadb.cert.AdbKeyPair
import com.flyfishxu.kadb.cert.AndroidPubkey.encodeWithName
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.interfaces.RSAPublicKey
import java.util.*
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.Throws

private const val EXPORTED_KEY_LABEL = "adb-label\u0000"
private const val EXPORT_KEY_SIZE = 64

internal class PairingConnectionCtx(
    host: String,
    private val mPort: Int,
    pwd: ByteArray,
    keyPair: AdbKeyPair,
    peerCertificateVerifier: AdbPairingPeerCertificateVerifier,
    deviceName: String,
    private val mConnectTimeoutMs: Int,
    private val mSocketTimeoutMs: Int
) : Closeable {
    init {
        require(mConnectTimeoutMs > 0) { "adb_pair_connect_timeout_invalid" }
        require(mSocketTimeoutMs > 0) { "adb_pair_socket_timeout_invalid" }
    }
    private val mHost: String = Objects.requireNonNull(host)
    private val mPwd: ByteArray = Objects.requireNonNull(pwd)
    private val mPeerInfo: PeerInfo = PeerInfo(
        PeerInfo.ADB_RSA_PUB_KEY, encodeWithName(
            (keyPair.certificate.publicKey as RSAPublicKey), Objects.requireNonNull(deviceName)
        )
    )
    private val mSslContext: SSLContext = SslUtils.getPairingSslContext(keyPair, peerCertificateVerifier)
    private val mRole = Role.Client
    private var mInputStream: DataInputStream? = null
    private var mOutputStream: DataOutputStream? = null
    private var mPairingAuthCtx: PairingAuthCtx? = null
    private var mSocket: Socket? = null
    private var mSslSocket: SSLSocket? = null
    private var mServerSocket: SSLServerSocket? = null
    private var mState = State.Ready

    @Throws(IOException::class)
    fun start() {
        if (mState != State.Ready) {
            throw IOException("Connection is not ready yet.")
        }
        mState = State.ExchangingMsgs

        // Start worker
        setupTlsConnection()
        while (true) {
            mState = when (mState) {
                State.ExchangingMsgs -> {
                    if (!doExchangeMsgs()) {
                        notifyResult()
                        throw IOException("Exchanging message wasn't successful.")
                    }
                    State.ExchangingPeerInfo
                }

                State.ExchangingPeerInfo -> {
                    if (!doExchangePeerInfo()) {
                        notifyResult()
                        throw IOException("Could not exchange peer info.")
                    }
                    notifyResult()
                    return
                }

                State.Ready, State.Stopped -> throw IOException(
                    "Connection closed with errors."
                )
            }
        }
    }

    private fun notifyResult() {
        mState = State.Stopped
    }

    @Throws(IOException::class)
    private fun setupTlsConnection() {
        val socket: Socket = if (mRole == Role.Server) {
            val serverSocket = mSslContext.serverSocketFactory.createServerSocket(mPort) as SSLServerSocket
            mServerSocket = serverSocket
            serverSocket.soTimeout = mSocketTimeoutMs
            serverSocket.accept().also { mSocket = it }
        } else { // role == Role.Client
            Socket().also { mSocket = it }.apply {
                connect(InetSocketAddress(mHost, mPort), mConnectTimeoutMs)
                soTimeout = mSocketTimeoutMs
            }
        }
        mSocket = socket
        socket.tcpNoDelay = true
        socket.soTimeout = mSocketTimeoutMs

        // The supplied peer verifier runs inside the TLS trust decision before PAKE.
        val sslSocket = mSslContext.socketFactory.createSocket(socket, mHost, mPort, true) as SSLSocket
        mSslSocket = sslSocket
        sslSocket.soTimeout = mSocketTimeoutMs
        sslSocket.startHandshake()
        mInputStream = DataInputStream(sslSocket.inputStream)
        mOutputStream = DataOutputStream(sslSocket.outputStream)

        // To ensure the connection is not stolen while we do the PAKE,
        // append the exported key material from the TLS connection to the password.
        val keyMaterial = exportKeyingMaterial(sslSocket, EXPORT_KEY_SIZE)
        val passwordBytes = ByteArray(mPwd.size + keyMaterial.size)
        System.arraycopy(mPwd, 0, passwordBytes, 0, mPwd.size)
        System.arraycopy(keyMaterial, 0, passwordBytes, mPwd.size, keyMaterial.size)
        val pairingAuthCtx =
            PairingAuthCtx.createAlice(passwordBytes) ?: throw IOException("Unable to create PairingAuthCtx.")
        mPairingAuthCtx = pairingAuthCtx
    }

    @Throws(SSLException::class)
    private fun exportKeyingMaterial(sslSocket: SSLSocket, length: Int): ByteArray {
        // Conscrypt#exportKeyingMaterial(SSLSocket socket, String label, byte[] context, int length): byte[]
        //          throws SSLException
        return try {
            val conscryptClass: Class<*> = getConscryptClass()
            val exportKeyingMaterial = conscryptClass.getMethod(
                "exportKeyingMaterial",
                SSLSocket::class.java,
                String::class.java,
                ByteArray::class.java,
                Int::class.javaPrimitiveType
            )
            exportKeyingMaterial.invoke(
                null, sslSocket, EXPORTED_KEY_LABEL, null, length
            ) as ByteArray
        } catch (e: SSLException) {
            throw e
        } catch (th: Throwable) {
            throw SSLException(th)
        }
    }

    @Throws(IOException::class)
    private fun writeHeader(header: PairingPacketHeader, payload: ByteArray) {
        val buffer =
            ByteBuffer.allocate(PairingPacketHeader.PAIRING_PACKET_HEADER_SIZE.toInt()).order(ByteOrder.BIG_ENDIAN)
        header.writeTo(buffer)
        mOutputStream!!.write(buffer.array())
        mOutputStream!!.write(payload)
    }

    @Throws(IOException::class)
    private fun readHeader(): PairingPacketHeader? {
        val bytes = ByteArray(PairingPacketHeader.PAIRING_PACKET_HEADER_SIZE.toInt())
        mInputStream!!.readFully(bytes)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        return PairingPacketHeader.readFrom(buffer)
    }

    private fun createHeader(type: Byte, payloadSize: Int): PairingPacketHeader {
        return PairingPacketHeader(
            PairingPacketHeader.CURRENT_KEY_HEADER_VERSION, type, payloadSize
        )
    }

    private fun checkHeaderType(expected: Byte, actual: Byte): Boolean {
        return expected == actual
    }

    @Throws(IOException::class)
    private fun doExchangeMsgs(): Boolean {
        val msg = mPairingAuthCtx!!.msg
        val ourHeader = createHeader(PairingPacketHeader.SPAKE2_MSG, msg.size)
        // Write our SPAKE2 msg
        writeHeader(ourHeader, msg)

        // Read the peer's SPAKE2 msg header
        val theirHeader = readHeader()
        if (theirHeader == null || !checkHeaderType(
                PairingPacketHeader.SPAKE2_MSG, theirHeader.type
            )
        ) return false

        // Read the SPAKE2 msg payload and initialize the cipher for encrypting the PeerInfo and certificate.
        val theirMsg = ByteArray(theirHeader.payloadSize)
        mInputStream!!.readFully(theirMsg)
        return try {
            mPairingAuthCtx!!.initCipher(theirMsg)
        } catch (e: Exception) {
            throw (IOException().initCause(e) as IOException)
        }
    }

    @Throws(IOException::class)
    private fun doExchangePeerInfo(): Boolean {
        // Encrypt PeerInfo
        val buffer = ByteBuffer.allocate(PeerInfo.MAX_PEER_INFO_SIZE).order(ByteOrder.BIG_ENDIAN)
        mPeerInfo.writeTo(buffer)
        val outBuffer = mPairingAuthCtx!!.encrypt(buffer.array()) ?: return false
        // Write out the packet header
        val ourHeader = createHeader(PairingPacketHeader.PEER_INFO, outBuffer.size)
        // Write out the encrypted payload
        writeHeader(ourHeader, outBuffer)

        // Read in the peer's packet header
        val theirHeader = readHeader()
        if (theirHeader == null || !checkHeaderType(
                PairingPacketHeader.PEER_INFO, theirHeader.type
            )
        ) return false

        // Read in the encrypted peer certificate
        val theirMsg = ByteArray(theirHeader.payloadSize)
        mInputStream!!.readFully(theirMsg)

        // Try to decrypt the certificate
        val decryptedMsg = mPairingAuthCtx!!.decrypt(theirMsg) ?: return false

        // The decrypted message should contain the PeerInfo.
        if (decryptedMsg.size != PeerInfo.MAX_PEER_INFO_SIZE) {
            return false
        }
        PeerInfo.readFrom(ByteBuffer.wrap(decryptedMsg))
        return true
    }

    override fun close() {
        Arrays.fill(mPwd, 0.toByte())
        try {
            mInputStream?.close()
        } catch (_: IOException) {
        }
        try {
            mOutputStream?.close()
        } catch (_: IOException) {
        }
        try {
            mSslSocket?.close()
        } catch (_: IOException) {
        }
        try {
            mSocket?.close()
        } catch (_: IOException) {
        }
        try {
            mServerSocket?.close()
        } catch (_: IOException) {
        }
        mSslSocket = null
        mSocket = null
        mServerSocket = null
        if (mState != State.Ready) {
            mPairingAuthCtx?.destroy()
        }
    }

    private enum class State {
        Ready, ExchangingMsgs, ExchangingPeerInfo, Stopped
    }

    internal enum class Role {
        Client, Server
    }

    private class PeerInfo(private val type: Byte, data: ByteArray) {
        private val data = ByteArray(MAX_PEER_INFO_SIZE - 1)

        init {
            System.arraycopy(data, 0, this.data, 0, data.size.coerceAtMost(MAX_PEER_INFO_SIZE - 1))
        }

        fun writeTo(buffer: ByteBuffer) {
            buffer.put(type).put(data)
        }

        override fun toString(): String {
            return "PeerInfo{" + "type=" + type + ", data=" + data.contentToString() + '}'
        }

        companion object {
            const val MAX_PEER_INFO_SIZE = 1 shl 13
            const val ADB_RSA_PUB_KEY: Byte = 0
            // AOSP pairing PeerInfoType uses 1 for ADB_DEVICE_GUID.
            // https://android.googlesource.com/platform/packages/modules/adb/+/1cf2f017d312f73b3dc53bda85ef2610e35a80e9/pairing_connection/include/adb/pairing/pairing_connection.h#50
            const val ADB_DEVICE_GUID: Byte = 1
            fun readFrom(buffer: ByteBuffer): PeerInfo {
                val type = buffer.get()
                val data = ByteArray(MAX_PEER_INFO_SIZE - 1)
                buffer[data]
                return PeerInfo(type, data)
            }
        }
    }

    private class PairingPacketHeader(
        private val version: Byte, val type: Byte, val payloadSize: Int
    ) {
        fun writeTo(buffer: ByteBuffer) {
            buffer.put(version).put(type).putInt(payloadSize)
        }

        override fun toString(): String {
            return "PairingPacketHeader{version=$version, type=$type, payloadSize=$payloadSize}"
        }

        companion object {
            const val CURRENT_KEY_HEADER_VERSION: Byte = 1
            const val MIN_SUPPORTED_KEY_HEADER_VERSION: Byte = 1
            const val MAX_SUPPORTED_KEY_HEADER_VERSION: Byte = 1
            const val MAX_PAYLOAD_SIZE = 2 * PeerInfo.MAX_PEER_INFO_SIZE
            const val PAIRING_PACKET_HEADER_SIZE: Byte = 6
            const val SPAKE2_MSG: Byte = 0
            const val PEER_INFO: Byte = 1
            fun readFrom(buffer: ByteBuffer): PairingPacketHeader? {
                val version = buffer.get()
                val type = buffer.get()
                val payload = buffer.getInt()
                if (version < MIN_SUPPORTED_KEY_HEADER_VERSION || version > MAX_SUPPORTED_KEY_HEADER_VERSION) {
                    return null
                }
                if (type != SPAKE2_MSG && type != PEER_INFO) {
                    return null
                }
                if (payload <= 0 || payload > MAX_PAYLOAD_SIZE) {
                    return null
                }
                return PairingPacketHeader(version, type, payload)
            }
        }
    }
}

internal expect fun PairingConnectionCtx.getConscryptClass(): Class<*>
