package lu.fisch.canze.ui.main

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.ExecutionException
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.ForegroundCheckTask
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.AppConstants
import lu.fisch.canze.interfaces.BluetoothIconHandler

private val connectionManager get() = CanZeApplication.container.connectionManager

private fun toast(message: String) = AppToast.toast(AppConstants.TOAST_NONE.toInt(), message)

private fun toast(resource: Int) = AppToast.toast(AppConstants.TOAST_NONE.toInt(), resource)

/**
 * Connects the Bluetooth manager and the direct (USB, WiFi) connection to the device
 * (was `configureBluetoothManager` and `configureDirectConnectionListener` of the old main activity).
 * [isHomeVisible] tells whether the main menu is shown: after a connect the device then resets its fields.
 */
class BluetoothSetup(private val isHomeVisible: () -> Boolean, private val requestEnable: () -> Unit) {
    /** USB and WiFi dongles do not need any Bluetooth permission, so their listener is always set. */
    fun configureDirectConnectionListener() {
        ELM327.setDirectConnectionListener(connectionManager.connectionEvents { CanZeApplication.container.device?.init(isHomeVisible()) })
    }

    fun configureBluetoothManager() {
        // configure Bluetooth manager
        BluetoothManager.instance.setBluetoothEvent(
            connectionManager.connectionEvents { CanZeApplication.container.device?.init(isHomeVisible()) },
        )

        // detect hardware status
        val state = BluetoothManager.instance.hardwareState
        if (state == BluetoothManager.STATE_BLUETOOTH_NOT_AVAILABLE) {
            toast("Sorry, but your device doesn't seem to have Bluetooth support!")
        } else if (state == BluetoothManager.STATE_BLUETOOTH_NOT_ACTIVE) {
            requestEnable()
        }
    }
}

/** The enable-Bluetooth request of the system. */
fun enableBluetoothIntent() = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

/**
 * The classic Bluetooth connection was lost (the dongle went away): stop the poller, tell the user
 * and reconnect if the app is in the foreground or the background mode is on.
 */
class BluetoothLossReceiver(private val isFinishing: () -> Boolean) : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent) {
        if (BluetoothDevice.ACTION_ACL_DISCONNECTED != intent.action) return

        // jm: changed to always stop the poller and show state change
        connectionManager.stopPoller()

        // inform user
        connectionManager.reportDisconnected()
        if (!isFinishing()) {
            toast(R.string.toast_BluetoothLost)
        }

        try {
            // check if application is in foreground
            // OR
            // we use background mode
            if (ForegroundCheckTask().execute(context).get() == true ||
                CanZeApplication.container.appState.bluetoothBackgroundMode
            ) {
                // try to reconnect
                Thread { connectionManager.connect() }.start()
            } else {
                toast("CanZE is sleeping ...")
            }
        } catch (e: ExecutionException) {
            toast(e.message ?: e.toString())
        } catch (e: InterruptedException) {
            toast(e.message ?: e.toString())
        }
    }
}

/**
 * The Bluetooth icon in the app bar was tapped (any screen): toggle a USB / WiFi / BLE dongle,
 * reconnect a classic Bluetooth one. Runs on a background thread. [loadSettings] creates the device
 * if there is none yet.
 */
class BluetoothIconActions(private val loadSettings: () -> Unit) : BluetoothIconHandler {
    override fun onBluetoothIconClick() {
        Thread {
            val container = CanZeApplication.container
            // Ensure device is initialized
            if (container.device == null) {
                AppLog.d("MainActivity: Device is null, loading settings first")
                loadSettings()
            }

            // USB / WiFi: toggle the connection
            val directDevice = container.device
            if (directDevice != null && !directDevice.usesBluetoothManager()) {
                if (directDevice.isConnected) {
                    AppLog.d("MainActivity: direct device is connected, disconnecting...")
                    toast("Disconnecting...")
                    connectionManager.disconnect(reset = false) // This will call disconnect via event
                } else {
                    AppLog.d("MainActivity: direct device is disconnected, connecting...")
                    toast(AppStrings.getStringSingle(R.string.toast_Reconnecting))
                    connectionManager.disconnect(reset = false) // Stop any previous state

                    // a successful connect fires onAfterConnect, which starts the poller
                    if (!directDevice.connect()) {
                        toast(R.string.message_CantConnect)
                    }
                }
            } else {
                // Bluetooth - use original behavior (reconnect)
                toast(AppStrings.getStringSingle(R.string.toast_Reconnecting))
                connectionManager.disconnect(reset = false) // do NOT clear the activity queue
                connectionManager.connect() // no need to reload settings
            }
        }.start()
    }
}
