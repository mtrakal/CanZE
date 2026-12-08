package lu.fisch.canze.data.connection

import android.bluetooth.BluetoothSocket
import java.security.InvalidParameterException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lu.fisch.canze.R
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.interfaces.BluetoothEvent

/**
 * Connects and disconnects the current [Device]: classic Bluetooth dongles through the
 * [BluetoothLink], USB / WiFi / BLE dongles through `Device.connect()`. [state] follows the
 * events of both (see [connectionEvents]).
 *
 * [connect] and [disconnect] can block for a while (joining the poller, closing sockets); a direct
 * dongle's own connect runs on a background thread.
 */
class ConnectionManager(
    private val device: () -> Device?,
    private val bluetooth: BluetoothLink = BluetoothManagerLink,
    private val messages: UserMessages = AppMessages,
    private val logger: Logger = AppLog,
    private val background: (Runnable) -> Unit = { Thread(it).start() },
) : ConnectionRestart {
    private val mutableState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = mutableState.asStateFlow()

    @Volatile
    private var bluetoothAddress: String? = null

    /** "Can't connect" was shown since the last connection: the poller retries endlessly, the message once. */
    private val cantConnectShown = AtomicBoolean(false)

    @Volatile
    private var secureBluetooth: Boolean = true

    /** Where [connect] connects a classic Bluetooth dongle to; set whenever the settings are loaded. */
    fun setBluetoothTarget(address: String?, secure: Boolean) {
        bluetoothAddress = address
        secureBluetooth = secure
    }

    /**
     * (Re)connects the dongle. [initConnection] restarts the poller first (if the device is
     * connected); pass false when that has just been done, e.g. by loading the settings.
     */
    fun connect(initConnection: Boolean = true) {
        val current = device()
        if (initConnection) current?.initConnection()

        // USB, WiFi and BLE devices connect themselves (blocking)
        if (current != null && !current.usesBluetoothManager()) {
            logger.d("ConnectionManager.connect: direct (USB / WiFi) device selected, connecting")
            background(
                Runnable {
                    if (!current.connect()) {
                        cantConnect()
                    }
                },
            )
            return
        }

        bluetooth.connect(bluetoothAddress, secureBluetooth)
    }

    /** Stops the poller and drops the connection; [reset] also clears the fields the device polls. */
    fun disconnect(reset: Boolean) {
        val current = device()
        if (current != null) {
            logger.d("ConnectionManager.disconnect > stopAndJoin")
            current.stopAndJoin()
            if (reset) current.clearFields()
        }
        // a full stop (leaving the app): the next failure is news again
        if (reset) cantConnectShown.set(false)

        // USB and WiFi devices manage their own connection
        if (current != null && !current.usesBluetoothManager()) {
            logger.d("ConnectionManager.disconnect: disconnecting direct (USB / WiFi) device")
            current.disconnect()
            return
        }

        logger.d("ConnectionManager.disconnect > BT disconnect")
        bluetooth.disconnect()
    }

    /**
     * Connects a dongle that is not connected (a screen opens): a direct dongle on a background
     * thread, a classic Bluetooth one to the last address. As `CanzeActivity.onCreate`.
     */
    fun ensureConnected() {
        val current = device() ?: return
        if (current.isConnected) return
        logger.d("ConnectionManager.ensureConnected: restarting connection")
        background(
            Runnable {
                try {
                    if (!current.usesBluetoothManager()) {
                        if (!current.connect()) cantConnect()
                    } else {
                        bluetooth.reconnect()
                    }
                } catch (e: InvalidParameterException) {
                    logger.w("ConnectionManager.ensureConnected: no dongle address", e)
                    cantConnect()
                }
            },
        )
    }

    /** Disconnects without clearing the polled fields and connects again. */
    override fun restart() {
        logger.i("ConnectionManager.restart")
        disconnect(reset = false)
        connect()
    }

    /** Stops the poller and waits for it, the connection stays (e.g. while testing the dongle). */
    fun stopPoller() {
        device()?.stopAndJoin()
    }

    /** Starts the poller again if the device is connected. */
    fun startPoller() {
        device()?.initConnection()
    }

    /** A device without a real link (the demo) is up. */
    fun reportConnected() {
        cantConnectShown.set(false)
        mutableState.value = ConnectionState.CONNECTED
    }

    private fun cantConnect() {
        if (cantConnectShown.compareAndSet(false, true)) {
            messages.show(UserMessage.Resource(R.string.message_CantConnect, MessageLevel.ALWAYS))
        }
    }

    /** The link went down outside of the events (e.g. Android reports the Bluetooth ACL gone). */
    fun reportDisconnected() {
        mutableState.value = ConnectionState.DISCONNECTED
    }

    /**
     * Listener for the `BluetoothManager` and for direct dongles that keeps [state] up to date.
     * [onConnected] runs before the state turns [ConnectionState.CONNECTED] (it starts the poller).
     */
    fun connectionEvents(onConnected: () -> Unit): BluetoothEvent = object : BluetoothEvent {
        override fun onBeforeConnect() {
            mutableState.value = ConnectionState.CONNECTING
        }

        override fun onAfterConnect(bluetoothSocket: BluetoothSocket?) {
            onConnected()
            cantConnectShown.set(false)
            mutableState.value = ConnectionState.CONNECTED
        }

        override fun onBeforeDisconnect(bluetoothSocket: BluetoothSocket?) {
            // nothing to do before a disconnect: the state changes after it
        }

        override fun onAfterDisconnect() {
            mutableState.value = ConnectionState.DISCONNECTED
        }
    }
}
