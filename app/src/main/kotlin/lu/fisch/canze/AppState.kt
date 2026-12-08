package lu.fisch.canze

import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.messages.MessageLevel

/**
 * The global settings state (car, modes, toast level, device). It is loaded by the settings load and
 * read everywhere through this holder. Owned by the [AppContainer]; the defaults are the values before
 * the settings load.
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

    /** The lower the level, the fewer toasts come through ([MessageLevel]). */
    var toastLevel: MessageLevel = MessageLevel.DEFAULT

    /** Type of device: ELM327, USB, Http, CanSee. */
    var deviceType: String? = null

    /**
     * The demo mode is on: a `DemoDevice` makes up the values instead of a dongle. Not stored (a restart
     * ends it); while it is on, field values are not written to the history database or the logs and
     * the safe driving mode ignores the made-up speed.
     */
    @Volatile
    var demoMode: Boolean = false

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
