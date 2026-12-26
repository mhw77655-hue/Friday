package ai.friday.assistant.remoteadb

import android.content.Context

internal data class RemoteAdbSavedEndpoint(
    val host: String,
    val connectPort: Int
)

/**
 * Remembers only the owner's private-LAN endpoint so reconnect survives app restarts.
 * The temporary six-digit PAKE pairing code is deliberately never accepted or stored.
 */
internal class RemoteAdbEndpointStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun read(): RemoteAdbSavedEndpoint? {
        val host = preferences.getString(HOST_KEY, null)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return null
        val port = preferences.getInt(CONNECT_PORT_KEY, 0)
        return runCatching {
            validate(host, port)
            RemoteAdbSavedEndpoint(host, port)
        }.getOrNull()
    }

    @Synchronized
    fun save(host: String, connectPort: Int) {
        val normalizedHost = host.trim()
        validate(normalizedHost, connectPort)
        check(
            preferences.edit()
                .putString(HOST_KEY, normalizedHost)
                .putInt(CONNECT_PORT_KEY, connectPort)
                .commit()
        ) { "remote_adb_endpoint_store_write_failed" }
    }

    private fun validate(host: String, connectPort: Int) {
        RemoteAdbHostPolicy.resolvePrivateHosts(host)
        require(connectPort in 1024..65535 && connectPort != LEGACY_ADB_PORT) {
            "remote_adb_connect_port_invalid"
        }
    }

    private companion object {
        const val LEGACY_ADB_PORT = 5555
        const val PREFERENCES_NAME = "friday_remote_adb_connection"
        const val HOST_KEY = "host"
        const val CONNECT_PORT_KEY = "connect_port"
    }
}
