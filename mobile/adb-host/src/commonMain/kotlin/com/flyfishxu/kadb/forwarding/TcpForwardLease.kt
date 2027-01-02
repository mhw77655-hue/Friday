package com.flyfishxu.kadb.forwarding

import java.net.InetAddress

/**
 * A local TCP forwarding lease. The bound address is explicit so callers can
 * verify that private device services are never exposed to the LAN.
 */
class TcpForwardLease internal constructor(
    private val delegate: AutoCloseable,
    val localAddress: InetAddress,
    val localPort: Int
) : AutoCloseable {
    override fun close() = delegate.close()
}
