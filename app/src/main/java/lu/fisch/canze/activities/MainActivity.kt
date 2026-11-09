/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.activities

import lu.fisch.canze.AppState
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.SafeDriving
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.AppConstants
import lu.fisch.canze.domain.settings.FieldOptions

/**
 * Not an activity any more: `ui.ComposeMainActivity` is the launcher and owns the app lifecycle.
 * What is left are the static delegations to `AppContainer` / `CarInfo` / `AppToast` that old code
 * and tests still call; it is deleted with 5.1i.
 */
class MainActivity private constructor() {
    companion object {
        const val TAG: String = AppConstants.TAG

        // SPP UUID service
        // private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
        const val PREFERENCES_FILE: String = AppConstants.PREFERENCES_FILE
        const val DATA_FILE: String = AppConstants.DATA_FILE

        const val pokeSecureGateway: Boolean = CarInfo.POKE_SECURE_GATEWAY

        // public final static int RECEIVE_MESSAGE      = 1;
        const val CAR_NONE: Short = CarInfo.CAR_NONE
        const val CAR_TWINGO: Short = CarInfo.CAR_TWINGO
        const val CAR_ZOE_Q210: Short = CarInfo.CAR_ZOE_Q210
        const val CAR_TWIZY: Short = CarInfo.CAR_TWIZY
        const val CAR_X10PH2: Short = CarInfo.CAR_X10PH2
        const val CAR_ZOE_R240: Short = CarInfo.CAR_ZOE_R240
        const val CAR_ZOE_Q90: Short = CarInfo.CAR_ZOE_Q90
        const val CAR_ZOE_R90: Short = CarInfo.CAR_ZOE_R90
        const val CAR_SPRING: Short = CarInfo.CAR_SPRING

        const val FIELD_TYPE_MASK: Short = FieldOptions.FIELD_TYPE_MASK
        const val FIELD_TYPE_SIGNED: Short = FieldOptions.FIELD_TYPE_SIGNED
        const val FIELD_TYPE_STRING: Short = FieldOptions.FIELD_TYPE_STRING
        const val FIELD_TYPE_HEXSTRING: Short = FieldOptions.FIELD_TYPE_HEXSTRING
        const val FIELD_SELFPROPELLED: Short = FieldOptions.FIELD_SELFPROPELLED

        const val MENU_MAIN: Int = AppConstants.MENU_MAIN
        const val MENU_TECHNICAL: Int = AppConstants.MENU_TECHNICAL
        const val MENU_EXPERIMENTAL: Int = AppConstants.MENU_EXPERIMENTAL
        const val MENU_CUSTOM: Int = AppConstants.MENU_CUSTOM

        const val reduction: Double = CarInfo.REDUCTION

        // Held by the AppContainer; kept here so the existing callers keep working.
        val fields: Fields
            get() = CanZeApplication.container.fields

        var device: Device?
            get() = CanZeApplication.container.device
            set(value) {
                CanZeApplication.container.device = value
            }

        // Global settings state lives in AppState (AppContainer.appState); these delegate to it.
        private val appState: AppState
            get() = CanZeApplication.container.appState

        var safeDrivingMode: Boolean
            get() = appState.safeDrivingMode
            set(value) {
                appState.safeDrivingMode = value
            }

        var bluetoothBackgroundMode: Boolean
            get() = appState.bluetoothBackgroundMode
            set(value) {
                appState.bluetoothBackgroundMode = value
            }

        var debugLogMode: Boolean
            get() = appState.debugLogMode
            set(value) {
                appState.debugLogMode = value
            }

        var fieldLogMode: Boolean
            get() = appState.fieldLogMode
            set(value) {
                appState.fieldLogMode = value
            }

        @JvmStatic
        var car: Int
            get() = appState.car
            set(value) {
                appState.car = value
            }

        var milesMode: Boolean
            get() = appState.milesMode
            set(value) {
                appState.milesMode = value
            }

        var altFieldsMode: Boolean
            get() = appState.altFieldsMode
            set(value) {
                appState.altFieldsMode = value
            }

        var deviceType: String? // Type of device: ELM327, USB, Http, CanSee
            get() = appState.deviceType
            set(value) {
                appState.deviceType = value
            }

        const val storageIsAvailable: Boolean = AppConstants.STORAGE_IS_AVAILABLE
        const val TOAST_NONE: Short = AppConstants.TOAST_NONE
        const val TOAST_ELM: Short = AppConstants.TOAST_ELM
        const val TOAST_ELMCAR: Short = AppConstants.TOAST_ELMCAR

        // The lower toastlevel is set, the less messages come through
        var toastLevel: Int
            get() = appState.toastLevel
            set(value) {
                appState.toastLevel = value
            }

        @Deprecated(
            "Inject a Logger (lu.fisch.canze.domain.logging) or use AppLog until it can be injected",
            ReplaceWith("AppLog.d(text)", "lu.fisch.canze.domain.logging.AppLog"),
        )
        fun debug(text: String?) {
            AppLog.d(text)
        }

        // ***** Toasts: see AppToast *******
        fun toast(level: Int, message: String) = AppToast.toast(level, message)

        fun toast(level: Int, format: String, vararg arguments: Any?) = AppToast.toast(level, format, *arguments)

        fun toast(level: Int, resource: Int) = AppToast.toast(level, resource)

        private fun toast(message: String) = AppToast.toast(TOAST_NONE.toInt(), message)

        private fun toast(format: String, vararg arguments: Any?) = AppToast.toast(TOAST_NONE.toInt(), format, *arguments)

        private fun toast(resource: Int) = AppToast.toast(TOAST_NONE.toInt(), resource)

        val isSafe: Boolean
            get() = SafeDriving.isSafe

        val isZOE: Boolean
            get() = CarInfo.isZOE

        val isPh2: Boolean
            get() = CarInfo.isPh2

        @JvmStatic
        val isSpring: Boolean
            get() = CarInfo.isSpring

        val isTwingo: Boolean
            get() = CarInfo.isTwingo

        val isTwizy: Boolean
            get() = CarInfo.isTwizy

        @JvmStatic
        val assetPrefix: String
            get() = CarInfo.assetPrefix

        // public static boolean isFluKan() {
        //    return (car == CAR_FLUENCE || car == CAR_KANGOO);
        // }
        // public static boolean isTwizy() {
        //    return (car == CAR_TWIZY);
        // }
        fun getBluetoothDeviceAddress(): String? = appState.dongleAddress()

        fun getStringSingle(resId: Int): String = AppStrings.getStringSingle(resId)

        fun getStringList(resId: Int): Array<String?>? = AppStrings.getStringList(resId)
    }
}
