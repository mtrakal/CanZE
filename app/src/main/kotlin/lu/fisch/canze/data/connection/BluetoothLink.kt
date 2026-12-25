package lu.fisch.canze.data.connection

import lu.fisch.canze.devices.Device

/** The classic Bluetooth connection, as the ConnectionManager uses it (see `lu.fisch.canze.bluetooth.BluetoothManager`). */
interface BluetoothLink {
    /** Connects (and keeps reconnecting) to [address]. */
    fun connect(address: String?, secure: Boolean)

    /** Connects again to the last address (an IllegalStateException without one). */
    fun reconnect()

    fun disconnect()
}

/**
 * The settings made [next] instead of [previous]: the classic Bluetooth link of the old one is closed when the new one does
 * not use it (a dual mode dongle takes no BLE connection while its Classic link is up). Never blocks.
 */
fun BluetoothLink.deviceReplaced(previous: Device, next: Device?) {
    if (previous.usesBluetoothManager() && next?.usesBluetoothManager() != true) disconnect()
}
