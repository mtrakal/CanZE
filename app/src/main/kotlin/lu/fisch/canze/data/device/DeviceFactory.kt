package lu.fisch.canze.data.device

import lu.fisch.canze.data.connection.AppConnectionRestart
import lu.fisch.canze.devices.CanSee
import lu.fisch.canze.devices.Device
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.devices.Http
import lu.fisch.canze.devices.transport.BleTransport
import lu.fisch.canze.devices.transport.BluetoothTransport
import lu.fisch.canze.devices.transport.UsbTransport
import lu.fisch.canze.devices.transport.WifiTransport
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.settings.AppSettings

/** Creates the [Device] (and for an ELM327 its transport) the settings ask for. */
class DeviceFactory(
    private val logger: Logger = AppLog,
    private val messages: UserMessages = AppMessages,
    private val connectionRestart: ConnectionRestart = AppConnectionRestart,
) {

    enum class Kind { NONE, CAN_SEE, HTTP, ELM327_BLUETOOTH, ELM327_BLE, ELM327_USB, ELM327_WIFI }

    /** Which device the settings select; an ELM327's transport follows from the stored address. */
    fun kindOf(settings: AppSettings): Kind {
        val address = settings.deviceAddress
        return when (settings.deviceType) {
            "Bob Due", "CanSee" -> Kind.CAN_SEE

            "ELM327", "ELM327Wifi", "ELM327Ble", "USB" -> when {
                address?.startsWith(BleTransport.ADDRESS_PREFIX) == true -> Kind.ELM327_BLE

                address?.startsWith(UsbTransport.ADDRESS_PREFIX) == true -> Kind.ELM327_USB

                settings.deviceType == "ELM327Wifi" ||
                    address?.startsWith(WifiTransport.ADDRESS_PREFIX) == true -> Kind.ELM327_WIFI

                else -> Kind.ELM327_BLUETOOTH
            }

            "ELM327Http", "Http" -> Kind.HTTP

            else -> Kind.NONE
        }
    }

    /** A new device, null when no (known) device type is configured. */
    fun create(settings: AppSettings): Device? {
        val address = settings.deviceAddress
        return when (kindOf(settings)) {
            Kind.NONE -> null
            Kind.CAN_SEE -> CanSee(logger, messages, connectionRestart)
            Kind.HTTP -> Http(logger, messages, connectionRestart)
            Kind.ELM327_BLUETOOTH -> ELM327(BluetoothTransport(), logger, messages, connectionRestart)
            Kind.ELM327_BLE -> ELM327(BleTransport(address, logger), logger, messages, connectionRestart)
            Kind.ELM327_USB -> ELM327(UsbTransport(address, logger), logger, messages, connectionRestart)
            Kind.ELM327_WIFI -> ELM327(WifiTransport(address, logger), logger, messages, connectionRestart)
        }
    }
}
