package lu.fisch.canze.androidauto

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import lu.fisch.canze.AppContainer
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.bluetooth.cancelConnect
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.ui.main.AppPermissions
import lu.fisch.canze.ui.main.AppSettingsLoader
import lu.fisch.canze.ui.main.switchDemo

/**
 * Android Auto connects the dongle itself: nothing has to be done on the phone while driving (Android for Cars quality
 * guidelines). Without the phone app opened before, the settings are loaded and the connection events set here. While
 * the car screen is shown the connection stays up as in the background mode ([CanZeCarScreen.isActive]); [end] drops
 * it again when the app is not open and the background mode is off. Everything runs on the connection lane.
 */
class AaConnection(context: Context, private val container: AppContainer = CanZeApplication.container) {
    private val appContext = context.applicationContext
    private val loader = AppSettingsLoader(appContext) { null }

    /** This car session started the demo: it ends with the session. */
    @Volatile
    private var demoStarted = false

    /** Whether a dongle is chosen in the settings (else the car screen offers the demo). */
    fun configured(): Boolean = container.deviceFactory.isConfigured(container.settingsRepository.load())

    /** Connects the chosen dongle, unless it is connected or the demo runs. */
    fun connect() = onLane {
        if (container.appState.demoMode) return@onLane
        // the phone app was not opened yet: no device, no fields
        if (container.device == null) loader.load()
        val device = container.device ?: return@onLane
        // without the app the connect reports to nobody: the device has to start its poller after the connect
        if (!container.activityBound) {
            val events = container.connectionManager.connectionEvents { container.device?.init(false) }
            container.bluetoothManager.events = events
            ELM327.setDirectConnectionListener(events)
        }
        if (device.usesBluetoothManager() && !bluetoothAllowed()) {
            AppLog.w("Android Auto: no Bluetooth permission, not connecting")
            return@onLane
        }
        if (!device.isConnected) container.connectionManager.connect()
    }

    /** Made-up values, for a car without a dongle (and the store review); ends with the car session. */
    fun startDemo() {
        container.bluetoothManager.cancelConnect()
        onLane {
            if (container.appState.demoMode) return@onLane
            switchDemo(container, start = true)
            demoStarted = true
            reload()
        }
    }

    /** The car screen is gone: the demo it started ends, the dongle is let go unless the app or the background mode keeps it. */
    fun end() = onLane {
        if (demoStarted) {
            demoStarted = false
            switchDemo(container, start = false)
            if (container.activityBound) reload()
        }
        if (!container.activityBound && !container.appState.bluetoothBackgroundMode && !CanZeCarScreen.isActive) {
            container.connectionManager.disconnect(reset = true)
            container.device?.disconnect()
            container.bluetoothManager.disconnect()
        }
    }

    private fun reload() {
        loader.load()
        container.connectionManager.connect(initConnection = false)
    }

    private fun bluetoothAllowed(): Boolean = AppPermissions.hasBluetoothAccess(Build.VERSION.SDK_INT) {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun onLane(block: () -> Unit) {
        container.backgroundScope.launch(container.connectionLane) { block() }
    }
}
