package lu.fisch.canze.data.connection

import lu.fisch.canze.bluetooth.BluetoothManager

/** The classic Bluetooth connection, set up and torn down by the [BluetoothManager]. */
interface BluetoothLink {
    /** Connects (and keeps reconnecting) to [address]. */
    fun connect(address: String?, secure: Boolean)

    /** Connects again to the last address (throws `InvalidParameterException` without one). */
    fun reconnect()

    fun disconnect()
}

/** [BluetoothLink] over the app-wide [BluetoothManager]. */
object BluetoothManagerLink : BluetoothLink {
    override fun connect(address: String?, secure: Boolean) =
        BluetoothManager.instance.connect(address, secure, BluetoothManager.RETRIES_INFINITE)

    override fun reconnect() = BluetoothManager.instance.connect()

    override fun disconnect() = BluetoothManager.instance.disconnect()
}
