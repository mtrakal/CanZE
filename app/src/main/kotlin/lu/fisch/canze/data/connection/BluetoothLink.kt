package lu.fisch.canze.data.connection

/** The classic Bluetooth connection, set up and torn down by the [BluetoothManager]. */
interface BluetoothLink {
    /** Connects (and keeps reconnecting) to [address]. */
    fun connect(address: String?, secure: Boolean)

    /** Connects again to the last address (an IllegalStateException without one). */
    fun reconnect()

    fun disconnect()
}

/** [BluetoothLink] over the app-wide [BluetoothManager]. */
