package lu.fisch.canze.data.connection

/** The classic Bluetooth connection, as the ConnectionManager uses it (see `lu.fisch.canze.bluetooth.BluetoothManager`). */
interface BluetoothLink {
    /** Connects (and keeps reconnecting) to [address]. */
    fun connect(address: String?, secure: Boolean)

    /** Connects again to the last address (an IllegalStateException without one). */
    fun reconnect()

    fun disconnect()
}
