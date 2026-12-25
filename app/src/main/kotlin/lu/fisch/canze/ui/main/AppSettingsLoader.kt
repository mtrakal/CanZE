package lu.fisch.canze.ui.main

import android.content.Context
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.DataLogger
import lu.fisch.canze.data.connection.deviceReplaced
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.AppLog

/**
 * Reads the stored settings and applies them: modes, new device, car model, ecus, frames, fields
 * (was `loadSettings` of the old main activity). [dataLogger] is the logger of the running activity.
 */
class AppSettingsLoader(private val context: Context, private val dataLogger: () -> DataLogger?) {
    @Suppress("LongMethod", "TooGenericExceptionCaught", "PrintStackTrace")
    fun load() {
        AppLog.d("MainActivity: loadSettings")
        try {
            val container = CanZeApplication.container
            val appState = container.appState
            // old settings are migrated when the settings are read the first time (DataStoreSettingsRepository)
            val repository = container.settingsRepository

            VersionChange.check(repository, VersionChange.currentVersion(context)) { CanzeDataSource.instance?.clear() }
            val stored = repository.load()
            appState.bluetoothDeviceName = stored.deviceName
            appState.bluetoothDeviceAddress = stored.deviceAddress
            appState.gatewayUrl = stored.httpGatewayUrl
            appState.deviceType = stored.deviceType
            appState.safeDrivingMode = stored.safeDrivingMode
            appState.bluetoothBackgroundMode = stored.backgroundMode
            appState.milesMode = stored.milesMode
            appState.altFieldsMode = stored.altFieldsMode
            appState.debugLogMode = stored.debugLog
            appState.fieldLogMode = stored.fieldLog
            appState.toastLevel = stored.toastLevel

            // Set car model
            appState.car = stored.car

            // Ph2 and Spring have no altfields
            if (appState.car == CarInfo.CAR_X10PH2.toInt() || appState.car == CarInfo.CAR_SPRING.toInt()) {
                appState.altFieldsMode = false
            }

            // as the settings may have changed, we need to reload different things

            // create a new device
            // the demo mode keeps its made-up dongle until it is switched off
            val previous = container.device
            container.device = if (appState.demoMode) container.demoDevice() else container.deviceFactory.create(stored)
            val device = container.device
            // nobody holds the old device any more: a BLE, WiFi or USB link of its own would stay up next to the new one
            if (previous != null && previous !== device) {
                previous.release()
                container.bluetoothManager.deviceReplaced(previous, device)
            }
            // classic Bluetooth: go insecure if ELM and in altFieldsMode
            container.connectionManager.setBluetoothTarget(
                appState.bluetoothDeviceAddress,
                !(appState.altFieldsMode && device is ELM327),
            )

            // since the car type may have changed, reload the ecus (ze50 and non ze50), frame timings and fields
            Ecus.instance.load()
            Frames.instance.load()
            container.fields.load()
            // polling flows (Compose screens, Android Auto) look up the new Field objects
            container.definitionsReloaded()

            // initialise the connection
            device?.initConnection()

            // after loading PREFERENCES we may have new values for "debugLogMode"
            dataLogger()?.let { appState.debugLogMode = it.activate(appState.debugLogMode) }
        } catch (e: Exception) {
            if (BuildConfig.BRANCH == "master") {
                Crashlytics.logException(e)
            } else {
                e.printStackTrace()
            }
        }
    }
}
