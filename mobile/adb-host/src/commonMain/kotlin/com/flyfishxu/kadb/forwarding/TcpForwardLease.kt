package com.flyfishxu.kadb.forwarding

import java.net.InetAddress

/**
 * A local TCP forwarding lease. The local listener address is explicit so callers
 * can verify that sensitive device services are not exposed to the LAN.
 */
class TcpForwardLease internal constructor(
    private val delegate: AutoCloseable,
    val localAddress: InetAddress,
    val localPort: Int
) : AutoCloseable {
    override fun close() = delegate.close()
}
