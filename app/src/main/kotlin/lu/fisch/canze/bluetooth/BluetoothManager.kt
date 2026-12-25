package lu.fisch.canze.bluetooth

import java.io.IOException
import lu.fisch.canze.data.connection.BluetoothLink
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.interfaces.BluetoothEvent

/**
 * The classic Bluetooth (RFCOMM / SPP) connection to the dongle: [connect] keeps trying until it is
 * connected or [disconnect] is called, then bytes are read and written.
 */
interface BluetoothManager : BluetoothLink {
    /** Whether the phone has Bluetooth and it is switched on. */
    val state: BluetoothState

    val isConnected: Boolean

    /** Called around every connect and disconnect (the device initialises after a connect). */
    var events: BluetoothEvent?

    /** The bytes that can be read without blocking, 0 when not connected. */
    @Throws(IOException::class)
    fun available(): Int

    /** The next byte (blocking), -1 when not connected; an IOException when the connection is lost. */
    @Throws(IOException::class)
    fun read(): Int

    /** Writes [message]; dropped (and logged) when not connected. */
    fun write(message: String)
}

/**
 * Ends a connect that is still trying (and its retries), at once and on any thread: the connection lane runs the
 * first connect itself, so a dongle out of range holds everything queued after it (opening the settings) for every
 * socket type in turn. A link that is up stays: the poller is stopped first, then the link is closed in turn.
 */
fun BluetoothManager.cancelConnect() {
    if (!isConnected) disconnect()
}
