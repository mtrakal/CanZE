package lu.fisch.canze.domain.settings

import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.messages.MessageLevel

/**
 * The stored settings the settings load works with, read in one go by [SettingsRepository].
 */
data class AppSettings(
    /** Name of the chosen dongle ("HTTP Gateway" for the HTTP gateway). */
    val deviceName: String?,
    /** Address of the dongle; a prefix ("BLE:", "USB:", "WIFI:") selects the transport. */
    val deviceAddress: String?,
    val httpGatewayUrl: String?,
    /** ELM327, ELM327Wifi, ELM327Ble, USB, CanSee, Http, ... (see [DeviceTypes]); "Arduino" when not stored (no device). */
    val deviceType: String,
    val safeDrivingMode: Boolean,
    val backgroundMode: Boolean,
    val milesMode: Boolean,
    /** As stored; the settings load switches it off for cars without alternative fields. */
    val altFieldsMode: Boolean,
    val debugLog: Boolean,
    val fieldLog: Boolean,
    val toastLevel: MessageLevel,
    /** One of the `CarInfo.CAR_*` values. */
    val car: Int,
)
