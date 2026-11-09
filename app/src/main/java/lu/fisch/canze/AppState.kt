package lu.fisch.canze

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.AppConstants

/**
 * The global settings state that used to live in the [MainActivity] companion. It is loaded by
 * the settings load and read everywhere through this holder (the `MainActivity` companion properties
 * delegate here too). Owned by the [AppContainer]; the defaults are the values before the settings load.
 */
class AppState {
    /** The car code (`CarInfo.CAR_*`). */
    var car: Int = CarInfo.CAR_NONE.toInt()
    var milesMode: Boolean = false
    var altFieldsMode: Boolean = false
    var safeDrivingMode: Boolean = true
    var bluetoothBackgroundMode: Boolean = false
    var debugLogMode: Boolean = false
    var fieldLogMode: Boolean = false

    /** The lower the level, the fewer toasts come through (`AppConstants.TOAST_*`). */
    var toastLevel: Int = AppConstants.TOAST_NONE.toInt()

    /** Type of device: ELM327, USB, Http, CanSee. */
    var deviceType: String? = null

    /** The car is moving (a field update showed a speed above 10). Read by the safe driving mode. */
    var isDriving: Boolean = false

    /** MAC address of the Bluetooth dongle from the settings. */
    var bluetoothDeviceAddress: String? = null
    var bluetoothDeviceName: String? = null

    /** URL of the HTTP gateway if in use. */
    var gatewayUrl: String? = null

    /** The address the dongle connects to: the gateway URL for an HTTP gateway, else the Bluetooth address. */
    fun dongleAddress(): String? = if ("HTTP Gateway" == bluetoothDeviceName) gatewayUrl else bluetoothDeviceAddress
}
