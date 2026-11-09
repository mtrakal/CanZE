package lu.fisch.canze

import lu.fisch.canze.activities.MainActivity

/**
 * The global settings state that used to live in the [MainActivity] companion. It is loaded by
 * `MainActivity.loadSettings` and read everywhere through the `MainActivity` properties, which
 * delegate here. Owned by the [AppContainer]; the defaults are the values before the settings load.
 */
class AppState {
    /** The car code (`MainActivity.CAR_*`). */
    var car: Int = MainActivity.CAR_NONE.toInt()
    var milesMode: Boolean = false
    var altFieldsMode: Boolean = false
    var safeDrivingMode: Boolean = true
    var bluetoothBackgroundMode: Boolean = false
    var debugLogMode: Boolean = false
    var fieldLogMode: Boolean = false

    /** The lower the level, the fewer toasts come through (`MainActivity.TOAST_*`). */
    var toastLevel: Int = MainActivity.TOAST_NONE.toInt()

    /** Type of device: ELM327, USB, Http, CanSee. */
    var deviceType: String? = null
}
