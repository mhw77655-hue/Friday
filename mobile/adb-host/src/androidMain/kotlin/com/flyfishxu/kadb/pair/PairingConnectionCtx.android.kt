package com.flyfishxu.kadb.pair

import android.os.Build
import java.security.NoSuchAlgorithmException

/**
 * Android 12+ exposes the TLS exporter through the public SSLSockets API.
 * Older platform Conscrypt access is hidden and is deliberately not exempted.
 * A custom Conscrypt provider may be supplied by a future explicitly reviewed build.
 */
internal actual fun PairingConnectionCtx.getConscryptClass(): Class<*> {
    return if (SslUtils.customConscrypt) {
        Class.forName("org.conscrypt.Conscrypt")
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Class.forName("android.net.ssl.SSLSockets")
    } else {
        throw NoSuchAlgorithmException(
            "Public TLS exporter requires Android 12/API 31 or a configured custom Conscrypt provider."
        )
    }
}