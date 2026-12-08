package lu.fisch.canze.domain.connection

/** State of the connection to the dongle, as the Bluetooth icon shows it. */
enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}
