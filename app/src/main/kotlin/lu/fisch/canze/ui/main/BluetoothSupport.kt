package lu.fisch.canze.ui.main

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.androidauto.CanZeCarScreen
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.interfaces.BluetoothIconHandler

private val connectionManager get() = CanZeApplication.container.connectionManager

private fun toast(message: String) = AppToast.toast(MessageLevel.ALWAYS, message)

private fun toast(resource: Int) = AppToast.toast(MessageLevel.ALWAYS, resource)

/**
 * Connects the Bluetooth manager and the direct (USB, WiFi) connection to the device
 * (was `configureBluetoothManager` and `configureDirectConnectionListener` of the old main activity).
 * [isHomeVisible] tells whether the main menu is shown: after a connect the device then resets its fields.
 */
class BluetoothSetup(private val bluetooth: BluetoothManager, private val isHomeVisible: () -> Boolean, private val requestEnable: () -> Unit) {
    /** USB and WiFi dongles do not need any Bluetooth permission, so their listener is always set. */
    fun configureDirectConnectionListener() {
        ELM327.setDirectConnectionListener(connectionManager.connectionEvents { CanZeApplication.container.device?.init(isHomeVisible()) })
    }

    fun configureBluetoothManager() {
        // configure Bluetooth manager
        bluetooth.events = connectionManager.connectionEvents { CanZeApplication.container.device?.init(isHomeVisible()) }

        // detect hardware status
        when (bluetooth.state) {
            BluetoothState.MISSING -> toast("Sorry, but your device doesn't seem to have Bluetooth support!")
            BluetoothState.OFF -> requestEnable()
            BluetoothState.ON -> Unit
        }
    }
}

/** The enable-Bluetooth request of the system. */
fun enableBluetoothIntent() = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

/**
 * The classic Bluetooth connection was lost (the dongle went away): stop the poller, tell the user
 * and reconnect if the app is in the foreground, the background mode is on or Android Auto shows CanZE. Registered
 * once for the whole app (also without an activity, for Android Auto); [isFinishing]: no toast (no activity shown).
 */
class BluetoothLossReceiver(private val isFinishing: () -> Boolean) : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent) {
        if (BluetoothDevice.ACTION_ACL_DISCONNECTED != intent.action) return
        val appContext = context?.applicationContext

        // never on the main thread: stopping the poller waits for it (an ANR)
        val container = CanZeApplication.container
        // in turn with the other connects and disconnects (and with a loss right after the last one)
        container.backgroundScope.launch(container.connectionLane) { handleLoss(appContext) }
    }

    private fun handleLoss(appContext: Context?) {
        // jm: changed to always stop the poller and show state change; closing the dead socket
        // lets a poller blocked in a read return at once
        CanZeApplication.container.device?.abortPoller()

        // inform user
        connectionManager.reportDisconnected()
        if (!isFinishing()) {
            toast(R.string.toast_BluetoothLost)
        }

        // reconnect in the foreground or in the background mode
        // while Android Auto shows CanZE it is as in the background mode: the car screen has no other way to the dongle
        if (appContext?.let(::isInForeground) == true || CanZeApplication.container.appState.bluetoothBackgroundMode || CanZeCarScreen.isActive) {
            connectionManager.connect()
        } else {
            toast("CanZE is sleeping ...")
        }
    }
}

/** True when CanZE is the app in the foreground. */
private fun isInForeground(context: Context): Boolean {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return activityManager.runningAppProcesses.orEmpty().any {
        it.importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND && it.processName == context.packageName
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
