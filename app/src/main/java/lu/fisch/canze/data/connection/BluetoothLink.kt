package lu.fisch.canze.data.connection

import lu.fisch.canze.bluetooth.BluetoothManager

/** The classic Bluetooth connection, set up and torn down by the [BluetoothManager]. */
interface BluetoothLink {
    /** Connects (and keeps reconnecting) to [address]. */
    fun connect(address: String?, secure: Boolean)

    fun disconnect()
}

/** [BluetoothLink] over the app-wide [BluetoothManager]. */
object BluetoothManagerLink : BluetoothLink {
    override fun connect(address: String?, secure: Boolean) =
        BluetoothManager.instance.connect(address, secure, BluetoothManager.RETRIES_INFINITE)

    override fun disconnect() = BluetoothManager.instance.disconnect()
}
